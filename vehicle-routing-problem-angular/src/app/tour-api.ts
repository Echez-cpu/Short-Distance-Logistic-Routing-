import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type LngLat = [number, number];

export interface Address {
  id: number;
  name: string;
  address: string;
  lon: number;
  lat: number;
  confidence: 'exact' | 'high' | 'medium' | 'low' | null;
}

export interface ImportResult {
  addresses: Address[];
  errors: { row: number; address: string; reason: string }[];
}

/** Sekunden, siehe TurnCost.java. */
export interface TurnCost {
  direction: 'left' | 'right' | 'uturn' | null;
  duration: number;
  penalty: number;
  unannouncedPenalty: number;
  restrictedAccess: boolean;
}

export interface RouteStep {
  instruction: string;
  distance: number;
  location: LngLat;
  turnCost: TurnCost;
}

export interface RouteLeg {
  stopId: number;
  distance: number;
  duration: number;
  steps: RouteStep[];
}

export interface TourRoute {
  distance: number;
  duration: number;
  geometry: { type: 'LineString'; coordinates: LngLat[] };
  legs: RouteLeg[];
}

/** Tour eines Fahrzeugs ab und bis Depot, siehe TourController.java. */
export interface VehicleTour {
  vehicle: number;
  distance: number;
  duration: number;
  legs: VehicleLeg[];
}

export interface VehicleLeg {
  stopId: number;
  distance: number;
  duration: number;
  coordinates: LngLat[];
  /** Sekunden seit Beginn der Teilstrecke, ein Wert pro Koordinate. */
  times: number[];
}

@Injectable({ providedIn: 'root' })
export class TourApi {
  private readonly http = inject(HttpClient);

  config() {
    return this.http.get<{ mapboxToken: string }>('/api/config');
  }

  /** 36 Stopps für die Disposition, sechs pro Fahrzeug. */
  exampleCsv() {
    return this.http.get('beispiel-6-touren.csv', { responseType: 'blob' });
  }

  importCsv(file: File) {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<ImportResult>('/api/addresses/import', body);
  }

  /** Die erste Adresse ist das Depot. */
  route(addresses: Address[], optimize: boolean) {
    return this.http.post<TourRoute>('/api/route', { stops: toStops(addresses), optimize });
  }

  /** Verteilt die Adressen auf mehrere Fahrzeuge. Die erste Adresse ist das Depot. */
  tours(addresses: Address[], vehicles: number) {
    return this.http.post<VehicleTour[]>('/api/tours', { stops: toStops(addresses), vehicles });
  }
}

function toStops(addresses: Address[]) {
  return addresses.map(({ id, name, lon, lat }) => ({ id, name, lon, lat }));
}
