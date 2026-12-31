import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { Planner } from './planner';

const address = (id: number, name: string) => ({
  id,
  name,
  address: `${name}straße 1`,
  lon: 6.9,
  lat: 50.9,
  confidence: 'exact',
});
const step = (direction: string, duration: number, penalty: number) => ({
  instruction: direction,
  distance: 10,
  location: [6.9, 50.9],
  turnCost: { direction, duration, penalty, unannouncedPenalty: 0, restrictedAccess: false },
});
const leg = (stopId: number, steps: object[] = []) => ({
  stopId,
  distance: 1500,
  duration: 120,
  steps,
});

describe('Planner', () => {
  it('importiert eine Datei und zeigt die Stopps in Fahrreihenfolge', async () => {
    TestBed.configureTestingModule({
      imports: [Planner],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Planner);
    const element = fixture.nativeElement as HTMLElement;
    http.expectOne('/api/config').flush({ mapboxToken: '' });
    await fixture.whenStable();
    expect(element.textContent).toContain('Kein Mapbox-Token gesetzt');

    const input = element.querySelector<HTMLInputElement>('input[type=file]')!;
    Object.defineProperty(input, 'files', { value: [new File(['x'], 'a.csv')] });
    input.dispatchEvent(new Event('change'));
    http.expectOne('/api/addresses/import').flush({
      addresses: [address(2, 'Depot'), address(3, 'Anna'), address(4, 'Bert')],
      errors: [{ row: 5, address: 'Nirgendwo', reason: 'Nicht gefunden' }],
    });
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();

    const request = http.expectOne('/api/route');
    expect(request.request.body.optimize).toBe(true);
    request.flush({
      distance: 4500,
      duration: 360,
      geometry: { type: 'LineString', coordinates: [] },
      legs: [
        leg(4, [step('left', 8, 29), step('left', 10, 31), step('right', 3, 0)]),
        leg(3),
        leg(2),
      ],
    });
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();

    const titles = [...element.querySelectorAll('summary .font-medium')].map((e) => e.textContent);
    expect(titles).toEqual(['1. Bert', '2. Anna', 'D. Depot']);
    const rows = [...element.querySelectorAll('tbody tr')].map((row) =>
      [...row.children].map((cell) => cell.textContent?.trim()).join('|'),
    );
    expect(rows).toEqual(['Rechts (1×)|3 s|+0 s|3 s', 'Links (2×)|9 s|+30 s|39 s']);
    expect(element.textContent).toContain('Zeile 5: Nicht gefunden Nirgendwo');
  });
});
