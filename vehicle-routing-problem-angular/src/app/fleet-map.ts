import {
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import type { GeoJSONSource, Map as MapboxMap, Marker } from 'mapbox-gl';

import { Mapbox, createMap } from './mapbox';
import { FleetStop, FleetTour, positionAt } from './simulation';
import { LngLat } from './tour-api';

const ROUTE_OPACITY = 0.55;

@Component({
  selector: 'app-fleet-map',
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
export class FleetMap {
  readonly token = input.required<string>();
  readonly depot = input<LngLat | null>(null);
  readonly tours = input<FleetTour[]>([]);
  /** Sekunden seit Tourbeginn. */
  readonly time = input(0);
  /** Hervorgehobenes Fahrzeug; die übrigen werden blasser. */
  readonly selected = input<number | null>(null);
  readonly vehicleClick = output<number>();

  protected readonly error = signal('');

  private readonly container = viewChild.required<ElementRef<HTMLElement>>('container');
  private readonly map = signal<MapboxMap | null>(null);
  private readonly styleLoaded = signal(false);
  private mapbox?: Mapbox;
  private depotMarker?: Marker;
  private stops: { vehicle: number; stop: FleetStop; marker: Marker }[] = [];
  private vehicles: { tour: FleetTour; marker: Marker }[] = [];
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

    // Reihenfolge wichtig: Erst die Marker anlegen, dann bewegen und hervorheben.
    effect(() => this.showMarkers(this.map(), this.tours(), this.depot()));
    effect(() => this.showRoutes(this.styleLoaded() ? this.map() : null, this.tours()));
    effect(() => {
      this.map();
      this.tours();
      this.moveTo(this.time());
    });
    effect(() => {
      this.map();
      this.tours();
      this.highlight(this.styleLoaded() ? this.map() : null, this.selected());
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
      map.addSource('routes', {
        type: 'geojson',
        data: { type: 'FeatureCollection', features: [] },
      });
      map.addLayer({
        id: 'routes',
        type: 'line',
        source: 'routes',
        layout: { 'line-join': 'round', 'line-cap': 'round' },
        paint: {
          'line-color': ['get', 'color'],
          'line-width': 6,
          'line-opacity': ROUTE_OPACITY,
        },
      });
      this.styleLoaded.set(true);
    });
    this.map.set(map);
  }

  private showMarkers(map: MapboxMap | null, tours: FleetTour[], depot: LngLat | null) {
    if (!map || !this.mapbox) return;
    const { Marker, Popup, LngLatBounds } = this.mapbox;

    this.depotMarker?.remove();
    [...this.stops, ...this.vehicles].forEach(({ marker }) => marker.remove());

    if (depot) {
      const element = document.createElement('div');
      element.className = 'stop-marker stop-marker-depot';
      element.textContent = 'D';
      this.depotMarker = new Marker({ element }).setLngLat(depot).addTo(map);
    }
    this.stops = tours.flatMap(({ vehicle, color, stops }) =>
      stops.map((stop) => {
        const element = document.createElement('div');
        element.className = 'stop-marker';
        element.style.background = color;
        element.textContent = stop.label;
        const popup = new Popup({ offset: 18 }).setText(
          `Fahrzeug ${vehicle}, Stopp ${stop.label}: ${stop.name} – ${stop.address}`,
        );
        const marker = new Marker({ element }).setLngLat(stop.position).setPopup(popup).addTo(map);
        return { vehicle, stop, marker };
      }),
    );
    this.vehicles = tours.map((tour) => {
      const element = document.createElement('div');
      element.className = 'vehicle-marker';
      element.style.background = tour.color;
      element.textContent = `🚚 ${tour.vehicle}`;
      element.addEventListener('click', (event) => {
        event.stopPropagation();
        this.vehicleClick.emit(tour.vehicle);
      });
      const marker = new Marker({ element }).setLngLat(tour.path[0]).addTo(map);
      return { tour, marker };
    });

    if (tours.length > 0) {
      const bounds = new LngLatBounds();
      tours.forEach(({ path }) => path.forEach((point) => bounds.extend(point)));
      map.fitBounds(bounds, { padding: 60, maxZoom: 15 });
    }
  }

  private showRoutes(map: MapboxMap | null, tours: FleetTour[]) {
    map?.getSource<GeoJSONSource>('routes')?.setData({
      type: 'FeatureCollection',
      features: tours.map(({ vehicle, color, path }) => ({
        type: 'Feature',
        properties: { vehicle, color },
        geometry: { type: 'LineString', coordinates: path },
      })),
    });
  }

  private moveTo(time: number) {
    this.vehicles.forEach(({ tour, marker }) => marker.setLngLat(positionAt(tour, time)));
    this.stops.forEach(({ stop, marker }) =>
      marker.getElement().classList.toggle('stop-marker-done', time >= stop.departure),
    );
  }

  private highlight(map: MapboxMap | null, selected: number | null) {
    const mark = (marker: Marker, vehicle: number) =>
      marker
        .getElement()
        .classList.toggle('marker-dimmed', selected !== null && vehicle !== selected);
    this.stops.forEach(({ vehicle, marker }) => mark(marker, vehicle));
    this.vehicles.forEach(({ tour, marker }) => mark(marker, tour.vehicle));
    map?.setPaintProperty(
      'routes',
      'line-opacity',
      selected === null
        ? ROUTE_OPACITY
        : ['case', ['==', ['get', 'vehicle'], selected], 0.85, 0.15],
    );
  }
}
