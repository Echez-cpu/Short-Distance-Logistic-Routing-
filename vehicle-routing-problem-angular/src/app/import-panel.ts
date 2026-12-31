import { Component, computed, inject } from '@angular/core';

import { TourStore } from './tour-store';

/** Datei-Import samt Lade-, Fehler- und Prüfhinweisen. */
@Component({
  selector: 'app-import-panel',
  host: { class: 'flex flex-col gap-4' },
  template: `
    <label
      class="cursor-pointer rounded bg-blue-700 px-4 py-2 text-center font-medium text-white focus-within:ring-2 focus-within:ring-blue-400 focus-within:ring-offset-2 hover:bg-blue-800"
      [class.opacity-50]="store.busy()"
    >
      Adressen importieren
      <input
        class="sr-only"
        type="file"
        accept=".csv,text/csv"
        [disabled]="!!store.busy()"
        (change)="importFile($event)"
      />
    </label>

    <p class="text-sm text-gray-600 empty:hidden" role="status">{{ store.busy() }}</p>
    @if (store.error()) {
      <p class="rounded bg-red-50 p-3 text-sm text-red-800" role="alert">{{ store.error() }}</p>
    }

    @if (store.importErrors().length) {
      <div class="rounded bg-amber-50 p-3 text-sm text-amber-900">
        <p class="font-medium">Nicht importiert</p>
        <ul>
          @for (item of store.importErrors(); track item.row) {
            <li>Zeile {{ item.row }}: {{ item.reason }} {{ item.address }}</li>
          }
        </ul>
      </div>
    }
    @if (uncertain().length) {
      <div class="rounded bg-amber-50 p-3 text-sm text-amber-900">
        <p class="font-medium">Ungenaue Treffer, bitte prüfen</p>
        <ul>
          @for (item of uncertain(); track item.id) {
            <li>{{ item.name }}: {{ item.address }}</li>
          }
        </ul>
      </div>
    }
  `,
})
export class ImportPanel {
  protected readonly store = inject(TourStore);

  protected readonly uncertain = computed(() =>
    this.store
      .addresses()
      .filter(({ confidence }) => confidence === 'medium' || confidence === 'low'),
  );

  protected importFile(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // Zurücksetzen, damit dieselbe Datei nach einer Korrektur erneut gewählt werden kann.
    input.value = '';
    if (file) this.store.importFile(file);
  }
}
