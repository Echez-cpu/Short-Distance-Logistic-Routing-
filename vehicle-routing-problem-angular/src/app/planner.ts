import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';

import { ImportPanel } from './import-panel';
import { MapStop, MapView, TURN_LABELS } from './map-view';
import { LngLat } from './tour-api';
import { TourStore } from './tour-store';

@Component({
  selector: 'app-planner',
  imports: [DecimalPipe, ImportPanel, MapView],
  templateUrl: './planner.html',
  host: { class: 'block h-full' },
})
export class Planner {
  protected readonly store = inject(TourStore);

  protected readonly showTurns = signal(true);
  protected readonly turnLabels = TURN_LABELS;
  protected readonly focus = signal<LngLat | null>(null);

  /** Adressen in Fahrreihenfolge; ohne Route in der Reihenfolge der Datei. */
  protected readonly stops = computed<MapStop[]>(() => {
    const addresses = this.store.addresses();
    const byId = new Map(addresses.map((address) => [address.id, address]));
    // Die letzte Teilstrecke führt zurück zum Depot, das schon an erster Stelle steht.
    const visited = this.store
      .route()
      ?.legs.slice(0, -1)
      .map((leg) => byId.get(leg.stopId)!);
    const ordered = visited ? [addresses[0], ...visited] : addresses;
    return ordered.map((address, index) => ({
      id: address.id,
      label: index === 0 ? 'D' : `${index}`,
      name: address.name,
      address: address.address,
      position: [address.lon, address.lat],
    }));
  });

  protected readonly legs = computed(() => {
    const stops = this.stops();
    return (this.store.route()?.legs ?? []).map((leg, index) => ({
      ...leg,
      target: stops[index + 1] ?? stops[0],
    }));
  });

  /** Durchschnitt je Richtung über alle angesagten Kurven. */
  protected readonly turnSummary = computed(() => {
    const costs = (this.store.route()?.legs ?? []).flatMap((leg) =>
      leg.steps.map((s) => s.turnCost),
    );
    return (['right', 'left', 'uturn'] as const)
      .map((direction) => {
        const turns = costs.filter((cost) => cost.direction === direction);
        const average = (key: 'duration' | 'penalty') =>
          turns.reduce((sum, cost) => sum + cost[key], 0) / turns.length;
        return {
          direction,
          label: TURN_LABELS[direction],
          count: turns.length,
          duration: average('duration'),
          penalty: average('penalty'),
        };
      })
      .filter(({ count }) => count > 0);
  });

  constructor() {
    // Greift nach einem Import und beim Wechsel aus der Disposition.
    effect(() => {
      const addresses = this.store.addresses();
      untracked(() => {
        this.focus.set(null);
        if (addresses.length > 1 && !this.store.route()) this.store.calculateRoute();
      });
    });
  }

  protected setOptimize(optimize: boolean) {
    this.store.optimize.set(optimize);
    if (this.store.addresses().length > 1) this.store.calculateRoute();
  }

  /** Kopie, damit auch ein zweiter Klick auf dieselbe Stelle die Karte bewegt. */
  protected show(position: LngLat) {
    this.focus.set([...position]);
  }

  protected minutes(seconds: number) {
    return Math.max(1, Math.round(seconds / 60));
  }
}
