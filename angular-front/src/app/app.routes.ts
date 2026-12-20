import { Routes } from '@angular/router';
import { access } from './services/auth';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: 'login', loadComponent: () => import('./credit/login-page').then(m => m.LoginPage) },
  { path: 'credits', canActivate: [access('client')], loadComponent: () => import('./credit/client-page').then(m => m.ClientPage) },
  { path: 'telegram', canActivate: [access('client')], loadComponent: () => import('./credit/telegram-page').then(m => m.TelegramPage) },
  { path: 'notifications', canActivate: [access('client')], loadComponent: () => import('./credit/notifications-page').then(m => m.NotificationsPage) },
  { path: 'advisor', canActivate: [access('advisor')], loadComponent: () => import('./credit/advisor-page').then(m => m.AdvisorPage) },
  {
    path: 'accounts/new',
    canActivate: [access('advisor')],
    loadComponent: () => import('./pages/account-form/account-form').then((m) => m.AccountForm),
  },
  {
    path: 'accounts',
    canActivate: [access('advisor')],
    loadComponent: () => import('./pages/accounts/accounts').then((m) => m.Accounts),
  },
  {
    path: 'customers/new',
    canActivate: [access('advisor')],
    loadComponent: () => import('./pages/customer-form/customer-form').then((m) => m.CustomerForm),
  },
  {
    path: 'customers',
    canActivate: [access('advisor')],
    loadComponent: () => import('./pages/customers/customers').then((m) => m.Customers),
  },
  {
    path: 'bot',
    canActivate: [access('advisor')],
    loadComponent: () => import('./pages/bot/bot').then((m) => m.Bot),
  },
  {
    path: '**',
    loadComponent: () => import('./pages/not-found/not-found').then((m) => m.NotFound),
  },
];
