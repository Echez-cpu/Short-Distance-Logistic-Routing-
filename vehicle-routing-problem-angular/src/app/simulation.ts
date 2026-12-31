import { Address, LngLat, VehicleTour } from './tour-api';

/** Annahme für die Simulation: So lange steht ein Fahrzeug an jedem Stopp. */
export const SERVICE_SECONDS = 180;

export interface FleetStop {
  id: number;
  label: string;
  name: string;
  address: string;
  position: LngLat;
  /** Sekunden seit Tourbeginn. */
  arrival: number;
  departure: number;
}

export interface FleetTour {
  vehicle: number;
  color: string;
  distance: number;
  /** Lieferstopps in Fahrreihenfolge, ohne Depot. */
  stops: FleetStop[];
  path: LngLat[];
  /** Sekunden seit Tourbeginn, ein Wert pro Punkt in `path`. */
  times: number[];
  /** Rückkehr am Depot. */
  end: number;
}

export function buildFleetTour(tour: VehicleTour, addresses: Address[], color: string): FleetTour {
  const byId = new Map(addresses.map((address) => [address.id, address]));
  const stops: FleetStop[] = [];
  const path: LngLat[] = [];
  const times: number[] = [];
  let start = 0;
  tour.legs.forEach((leg, index) => {
    leg.coordinates.forEach((point, i) => {
      path.push(point);
      times.push(start + leg.times[i]);
    });
    const arrival = times.at(-1) ?? 0;
    // Die letzte Teilstrecke führt zurück zum Depot.
    if (index === tour.legs.length - 1) return;
    start = arrival + SERVICE_SECONDS;
    const { id, name, address, lon, lat } = byId.get(leg.stopId)!;
    const label = `${index + 1}`;
    stops.push({ id, label, name, address, position: [lon, lat], arrival, departure: start });
  });
  const { vehicle, distance } = tour;
  return { vehicle, color, distance, stops, path, times, end: times.at(-1) ?? 0 };
}

export function positionAt({ path, times }: FleetTour, time: number): LngLat {
  // Binärsuche nach dem ersten Punkt, der erst nach `time` erreicht wird.
  let low = 0;
  let high = times.length;
  while (low < high) {
    const middle = (low + high) >> 1;
    if (times[middle] > time) high = middle;
    else low = middle + 1;
  }
  if (low === 0) return path[0];
  if (low === times.length) return path[low - 1];
  const [fromLon, fromLat] = path[low - 1];
  const [toLon, toLat] = path[low];
  const share = (time - times[low - 1]) / (times[low] - times[low - 1]);
  return [fromLon + (toLon - fromLon) * share, fromLat + (toLat - fromLat) * share];
}
