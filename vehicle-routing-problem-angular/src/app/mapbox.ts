import type { Map as MapboxMap } from 'mapbox-gl';

import { LngLat } from './tour-api';

export type Mapbox = typeof import('mapbox-gl').default;

// Zwischen Korschenbroich und Kleinenbroich.
const INITIAL_CENTER: LngLat = [6.535, 51.193];

export async function createMap(
  container: HTMLElement,
  token: string,
  onError: (message: string) => void,
): Promise<{ mapbox: Mapbox; map: MapboxMap }> {
  // Eigenes Bundle: mapbox-gl ist deutlich größer als der Rest der Anwendung.
  const mapbox = (await import('mapbox-gl')).default;
  const map = new mapbox.Map({
    container,
    accessToken: token,
    style: 'mapbox://styles/mapbox/streets-v12',
    center: INITIAL_CENTER,
    zoom: 12,
    language: 'de',
  });
  map.addControl(new mapbox.NavigationControl());
  map.on('error', ({ error }) => {
    const status = (error as Error & { status?: number }).status;
    if (status === 401 || status === 403) {
      onError(
        `Mapbox lehnt den Token ab (HTTP ${status}). Er braucht styles:read und fonts:read, ` +
          'und eine URL-Beschränkung muss diese Adresse erlauben.',
      );
    }
  });
  return { mapbox, map };
}
