import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Address, ImportResult, TourApi, TourRoute, VehicleTour } from './tour-api';

export const VEHICLE_COUNT = 6;

/** Gemeinsamer Zustand beider Ansichten, damit ein Import beim Wechsel erhalten bleibt. */
@Injectable({ providedIn: 'root' })
export class TourStore {
  private readonly api = inject(TourApi);

  /** null, solange die Konfiguration noch lädt. */
  readonly token = signal<string | null>(null);
  /** Die erste Adresse ist das Depot. */
  readonly addresses = signal<Address[]>([]);
  readonly importErrors = signal<ImportResult['errors']>([]);
  /** Eine Route über alle Adressen. */
  readonly route = signal<TourRoute | null>(null);
  /** Dieselben Adressen, verteilt auf die Fahrzeuge. */
  readonly tours = signal<VehicleTour[] | null>(null);
  readonly optimize = signal(true);
  readonly busy = signal('');
  readonly error = signal('');

  constructor() {
    this.api.config().subscribe({
      next: ({ mapboxToken }) => this.token.set(mapboxToken),
      error: (error) => {
        this.token.set('');
        this.showError(error);
      },
    });
  }

  async importExample() {
    const csv = await this.run('Beispiel wird geladen …', () =>
      firstValueFrom(this.api.exampleCsv()),
    );
    if (csv) await this.importFile(new File([csv], 'beispiel-6-touren.csv'));
  }

  async importFile(file: File) {
    const result = await this.run('Adressen werden gesucht …', () =>
      firstValueFrom(this.api.importCsv(file)),
    );
    if (!result) return;
    this.route.set(null);
    this.tours.set(null);
    this.importErrors.set(result.errors);
    this.addresses.set(result.addresses);
  }

  async calculateRoute() {
    const addresses = this.addresses();
    const route = await this.run('Route wird berechnet …', () =>
      firstValueFrom(this.api.route(addresses, this.optimize())),
    );
    // Inzwischen kann in der anderen Ansicht eine neue Datei importiert worden sein.
    if (route && addresses === this.addresses()) this.route.set(route);
  }

  async planTours() {
    const addresses = this.addresses();
    const tours = await this.run('Touren werden verteilt …', () =>
      firstValueFrom(this.api.tours(addresses, VEHICLE_COUNT)),
    );
    if (tours && addresses === this.addresses()) this.tours.set(tours);
  }

  private async run<T>(label: string, action: () => Promise<T>): Promise<T | null> {
    this.busy.set(label);
    this.error.set('');
    try {
      return await action();
    } catch (error) {
      this.showError(error);
      return null;
    } finally {
      this.busy.set('');
    }
  }

  private showError(error: unknown) {
    const detail = error instanceof HttpErrorResponse ? error.error?.detail : null;
    this.error.set(detail ?? 'Das Backend ist nicht erreichbar.');
  }
}
