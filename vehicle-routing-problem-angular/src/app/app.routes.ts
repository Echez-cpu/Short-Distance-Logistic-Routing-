import { Routes } from '@angular/router';

import { Dispatch } from './dispatch';
import { Planner } from './planner';

export const routes: Routes = [
  { path: '', component: Planner, title: 'Tourenplanung' },
  { path: 'disposition', component: Dispatch, title: 'Disposition' },
  { path: '**', redirectTo: '' },
];
