import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { Dispatch } from './dispatch';
import { TourStore } from './tour-store';

const address = (id: number, name: string) => ({
  id,
  name,
  address: `${name}straße 1`,
  lon: 6.9,
  lat: 50.9,
  confidence: 'exact' as const,
});
const leg = (stopId: number) => ({
  stopId,
  distance: 1000,
  duration: 600,
  coordinates: [
    [6.9, 50.9],
    [6.91, 50.9],
  ],
  times: [0, 600],
});

describe('Dispatch', () => {
  it('verteilt vorhandene Adressen und zeigt den Fortschritt zur gewählten Uhrzeit', async () => {
    TestBed.configureTestingModule({
      imports: [Dispatch],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    TestBed.inject(TourStore).addresses.set([
      address(2, 'Depot'),
      address(3, 'Anna'),
      address(4, 'Bert'),
    ]);
    const fixture = TestBed.createComponent(Dispatch);
    const element = fixture.nativeElement as HTMLElement;
    http.expectOne('/api/config').flush({ mapboxToken: '' });
    TestBed.tick();

    const request = http.expectOne('/api/tours');
    expect(request.request.body.vehicles).toBe(6);
    request.flush([
      { vehicle: 1, distance: 2000, duration: 1200, legs: [leg(4), leg(2)] },
      { vehicle: 2, distance: 2000, duration: 1200, legs: [leg(3), leg(2)] },
    ]);
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();

    const cards = () => [...element.querySelectorAll('li')].map((card) => card.textContent);
    expect(cards()).toHaveLength(2);
    expect(cards()[0]).toContain('Startbereit');
    expect(cards()[0]).toContain('zurück um 08:23');

    const slider = element.querySelector<HTMLInputElement>('input[type=range]')!;
    const status = async (seconds: number) => {
      slider.value = `${seconds}`;
      slider.dispatchEvent(new Event('input'));
      await fixture.whenStable();
      return cards()[0];
    };
    expect(await status(300)).toContain('Unterwegs zu Bert');
    expect(await status(700)).toContain('Liefert bei Bert');
    expect(await status(800)).toContain('1/1 Stopps');
    expect(await status(1380)).toContain('Zurück am Depot');
  });
});
