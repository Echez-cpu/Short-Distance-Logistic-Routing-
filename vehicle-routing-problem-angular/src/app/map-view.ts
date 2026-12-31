import {
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import type { GeoJSONSource, Map as MapboxMap, Marker } from 'mapbox-gl';

import { Mapbox, createMap } from './mapbox';
import { LngLat, TourRoute } from './tour-api';

export interface MapStop {
  id: number;
  label: string;
  name: string;
  address: string;
  position: LngLat;
}

export const TURN_LABELS = { left: 'Links', right: 'Rechts', uturn: 'Wenden' };

@Component({
  selector: 'app-map-view',
  template: `
    <div #container class="h-full w-full"></div>
    @if (error(); as message) {
      <p class="absolute inset-x-4 top-4 rounded bg-red-50 p-3 text-sm text-red-800 shadow">
        {{ message }}
      </p>
    }
  `,
  host: { class: 'relative block' },
})
export class MapView {
  readonly token = input.required<string>();
  readonly stops = input<MapStop[]>([]);
  readonly route = input<TourRoute | null>(null);
  readonly showTurns = input(true);
  readonly focus = input<LngLat | null>(null);

  protected readonly error = signal('');

  private readonly container = viewChild.required<ElementRef<HTMLElement>>('container');
  private readonly map = signal<MapboxMap | null>(null);
  private readonly styleLoaded = signal(false);
  private mapbox?: Mapbox;
  private markers: Marker[] = [];
  private destroyed = false;

  constructor() {
    afterNextRender(() => {
      this.start().catch(() =>
        this.error.set('Die Karte konnte nicht gestartet werden. Ist WebGL im Browser aktiv?'),
      );
    });
    inject(DestroyRef).onDestroy(() => {
      this.destroyed = true;
      this.map()?.remove();
    });

    effect(() => this.showStops(this.map(), this.stops()));
    effect(() => this.showRoute(this.styleLoaded() ? this.map() : null, this.route()));
    effect(() => {
      const visibility = this.showTurns() ? 'visible' : 'none';
      if (this.styleLoaded()) this.map()?.setLayoutProperty('turns', 'visibility', visibility);
    });
    effect(() => {
      const center = this.focus();
      if (center) this.map()?.flyTo({ center, zoom: 17 });
    });
  }

  private async start() {
    const { mapbox, map } = await createMap(
      this.container().nativeElement,
      this.token(),
      (message) => this.error.set(message),
    );
    if (this.destroyed) {
      map.remove();
      return;
    }
    this.mapbox = mapbox;
    map.on('load', () => {
      map.addSource('route', {
        type: 'geojson',
        data: { type: 'FeatureCollection', features: [] },
      });
      map.addLayer({
        id: 'route',
        type: 'line',
        source: 'route',
        layout: { 'line-join': 'round', 'line-cap': 'round' },
        paint: { 'line-color': '#2563eb', 'line-width': 5, 'line-opacity': 0.8 },
      });
      // Pfeile zeigen die Fahrtrichtung, auch wo Hin- und Rückweg übereinander liegen.
      map.addLayer({
        id: 'route-direction',
        type: 'symbol',
        source: 'route',
        layout: {
          'symbol-placement': 'line',
          'symbol-spacing': 80,
          'text-field': '▶',
          'text-size': 12,
          'text-keep-upright': false,
        },
        paint: { 'text-color': '#ffffff', 'text-halo-color': '#1e3a8a', 'text-halo-width': 1 },
      });
      map.addSource('turns', {
        type: 'geojson',
        data: { type: 'FeatureCollection', features: [] },
      });
      // Teure Kurven zuerst: Bei Platzmangel blendet Mapbox die übrigen aus.
      map.addLayer({
        id: 'turns',
        type: 'symbol',
        source: 'turns',
        minzoom: 11.5,
        layout: {
          'text-field': ['get', 'label'],
          'text-size': 16,
          'text-offset': [0, -1],
          'symbol-sort-key': ['-', 0, ['get', 'penalty']],
        },
        paint: {
          'text-color': [
            'match',
            ['get', 'direction'],
            'left',
            '#b91c1c',
            'uturn',
            '#7e22ce',
            '#15803d',
          ],
          'text-halo-color': '#ffffff',
          'text-halo-width': 2,
        },
      });
      this.styleLoaded.set(true);
    });
    this.map.set(map);
  }

  private showStops(map: MapboxMap | null, stops: MapStop[]) {
    if (!map || !this.mapbox) return;
    const { Marker, Popup, LngLatBounds } = this.mapbox;

    this.markers.forEach((marker) => marker.remove());
    this.markers = stops.map((stop, index) => {
      const element = document.createElement('div');
      element.className = index === 0 ? 'stop-marker stop-marker-depot' : 'stop-marker';
      element.textContent = stop.label;
      return new Marker({ element })
        .setLngLat(stop.position)
        .setPopup(new Popup({ offset: 18 }).setText(`${stop.name} – ${stop.address}`))
        .addTo(map);
    });

    if (stops.length > 0) {
      const bounds = new LngLatBounds();
      stops.forEach((stop) => bounds.extend(stop.position));
      map.fitBounds(bounds, { padding: 70, maxZoom: 15 });
    }
  }

  private showRoute(map: MapboxMap | null, route: TourRoute | null) {
    map?.getSource<GeoJSONSource>('route')?.setData({
      type: 'FeatureCollection',
      features: route ? [{ type: 'Feature', properties: {}, geometry: route.geometry }] : [],
    });
    const turns = (route?.legs ?? [])
      .flatMap((leg) => leg.steps)
      .filter(({ turnCost }) => turnCost.direction);
    map?.getSource<GeoJSONSource>('turns')?.setData({
      type: 'FeatureCollection',
      features: turns.map(({ location, turnCost }) => ({
        type: 'Feature',
        properties: {
          direction: turnCost.direction,
          penalty: turnCost.penalty,
          label: `${TURN_LABELS[turnCost.direction!]} +${Math.round(turnCost.penalty)} s`,
        },
        geometry: { type: 'Point', coordinates: location },
      })),
    });
  }
}
