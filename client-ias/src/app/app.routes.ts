import { Routes } from '@angular/router';
import { TransferPage } from './ui/pages/transfer-page';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'cuentas/0012340190' },
  { path: 'cuentas/:numero', component: TransferPage },
  { path: '**', redirectTo: 'cuentas/0012340190' }
];

