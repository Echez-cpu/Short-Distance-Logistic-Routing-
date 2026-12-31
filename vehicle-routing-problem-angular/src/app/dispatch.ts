import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';

import { FleetMap } from './fleet-map';
import { ImportPanel } from './import-panel';
import { FleetTour, SERVICE_SECONDS, buildFleetTour } from './simulation';
import { LngLat } from './tour-api';
import { TourStore, VEHICLE_COUNT } from './tour-store';

const COLORS = ['#2563eb', '#ea580c', '#16a34a', '#9333ea', '#db2777', '#0891b2'];

/** Alle Fahrzeuge starten in der Simulation um 8 Uhr. */
const START_SECONDS = 8 * 3600;

@Component({
  selector: 'app-dispatch',
  imports: [DecimalPipe, FleetMap, ImportPanel],
  templateUrl: './dispatch.html',
  host: { class: 'block h-full' },
})
export class Dispatch {
  protected readonly store = inject(TourStore);
  protected readonly vehicleCount = VEHICLE_COUNT;
  protected readonly serviceMinutes = SERVICE_SECONDS / 60;
  protected readonly speeds = [10, 30, 60, 120];

  /** Simulierte Sekunden seit Tourbeginn. */
  protected readonly time = signal(0);
  protected readonly speed = signal(60);
  protected readonly playing = signal(false);
  protected readonly selected = signal<number | null>(null);

  protected readonly tours = computed(() =>
    (this.store.tours() ?? []).map((tour, index) =>
      buildFleetTour(tour, this.store.addresses(), COLORS[index % COLORS.length]),
    ),
  );
  protected readonly end = computed(() => Math.max(0, ...this.tours().map(({ end }) => end)));
  protected readonly depot = computed<LngLat | null>(() => {
    const depot = this.store.addresses()[0];
    return depot ? [depot.lon, depot.lat] : null;
  });
  protected readonly vehicles = computed(() =>
    this.tours().map((tour) => ({ ...tour, ...this.progress(tour, this.time()) })),
  );

  constructor() {
    // Greift nach einem Import und beim Wechsel aus der Tourenplanung.
    effect(() => {
      const addresses = this.store.addresses();
      untracked(() => {
        this.reset();
        this.selected.set(null);
        if (addresses.length > 1 && !this.store.tours()) this.store.planTours();
      });
    });

    effect((onCleanup) => {
      if (!this.playing()) return;
      let last = performance.now();
      const tick = (now: number) => {
        // Im Hintergrund pausiert der Browser die Animation; danach nicht vorspringen.
        const elapsed = Math.min(Math.max(now - last, 0), 250) / 1000;
        last = now;
        this.time.update((time) => Math.min(time + elapsed * this.speed(), this.end()));
        if (this.time() >= this.end()) this.playing.set(false);
        else frame = requestAnimationFrame(tick);
      };
      let frame = requestAnimationFrame(tick);
      onCleanup(() => cancelAnimationFrame(frame));
    });
  }

  protected togglePlay() {
    if (!this.playing() && this.time() >= this.end()) this.time.set(0);
    this.playing.update((playing) => !playing);
  }

  protected reset() {
    this.playing.set(false);
    this.time.set(0);
  }

  protected toggleSelected(vehicle: number) {
    this.selected.update((selected) => (selected === vehicle ? null : vehicle));
  }

  protected clock(seconds: number) {
    const minutes = Math.floor((START_SECONDS + seconds) / 60);
    const pad = (value: number) => `${value}`.padStart(2, '0');
    return `${pad(Math.floor(minutes / 60) % 24)}:${pad(minutes % 60)}`;
  }

  private progress({ stops, end }: FleetTour, time: number) {
    const done = stops.filter(({ departure }) => time >= departure).length;
    const next = stops[done];
    let status: string;
    if (time >= end) status = 'Zurück am Depot';
    else if (time === 0) status = 'Startbereit';
    else if (!next) status = 'Rückfahrt zum Depot';
    else if (time >= next.arrival) status = `Liefert bei ${next.name}`;
    else status = `Unterwegs zu ${next.name}`;
    return { done, status, percent: end ? Math.min(100, (time / end) * 100) : 0 };
  }
}
