import { SERVICE_SECONDS, buildFleetTour, positionAt } from './simulation';
import { Address, VehicleTour } from './tour-api';

const address = (id: number, lon: number): Address => ({
  id,
  name: `Stopp ${id}`,
  address: '',
  lon,
  lat: 0,
  confidence: 'exact',
});
const tour: VehicleTour = {
  vehicle: 1,
  distance: 20,
  duration: 40,
  legs: [
    {
      stopId: 2,
      distance: 10,
      duration: 20,
      coordinates: [
        [0, 0],
        [1, 0],
        [1, 0],
        [2, 0],
      ],
      times: [0, 5, 10, 20],
    },
    {
      stopId: 1,
      distance: 10,
      duration: 20,
      coordinates: [
        [2, 0],
        [0, 0],
      ],
      times: [0, 20],
    },
  ],
};

describe('Simulation', () => {
  const fleetTour = buildFleetTour(tour, [address(1, 0), address(2, 2)], '#000000');

  it('rechnet die Standzeit in Ankunft und Tourende ein', () => {
    expect(fleetTour.stops).toHaveLength(1);
    expect(fleetTour.stops[0]).toMatchObject({ arrival: 20, departure: 20 + SERVICE_SECONDS });
    expect(fleetTour.end).toBe(40 + SERVICE_SECONDS);
  });

  it('fährt entlang der Strecke und wartet an Kreuzungen und Stopps', () => {
    const lon = (time: number) => positionAt(fleetTour, time)[0];
    expect(lon(0)).toBe(0);
    expect(lon(2.5)).toBe(0.5);
    expect(lon(7)).toBe(1);
    expect(lon(15)).toBe(1.5);
    expect(lon(20 + SERVICE_SECONDS / 2)).toBe(2);
    expect(lon(30 + SERVICE_SECONDS)).toBe(1);
    expect(lon(99999)).toBe(0);
  });
});
