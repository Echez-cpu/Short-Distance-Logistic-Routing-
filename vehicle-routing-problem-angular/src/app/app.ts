import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="flex h-screen flex-col text-gray-900">
      <nav class="flex shrink-0 gap-1 border-b border-gray-200 px-4 py-2" aria-label="Ansichten">
        @for (link of links; track link.path) {
          <a
            class="rounded px-3 py-1.5 text-sm font-medium hover:bg-gray-100"
            routerLinkActive="bg-blue-50 text-blue-800"
            ariaCurrentWhenActive="page"
            [routerLinkActiveOptions]="{ exact: true }"
            [routerLink]="link.path"
            >{{ link.label }}</a
          >
        }
      </nav>
      <div class="min-h-0 flex-1"><router-outlet /></div>
    </div>
  `,
})
export class App {
  protected readonly links = [
    { path: '/', label: 'Tourenplanung' },
    { path: '/disposition', label: 'Disposition' },
  ];
}
