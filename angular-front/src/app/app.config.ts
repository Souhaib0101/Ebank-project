import { ApplicationConfig, inject, LOCALE_ID, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { provideMarkdown } from 'ngx-markdown';
import { routes } from './app.routes';
import { loadingInterceptor } from './interceptors/loading.interceptor';
import { provideOAuthClient } from 'angular-oauth2-oidc';
import { Auth, bearer } from './services/auth';

registerLocaleData(localeFr);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([bearer, loadingInterceptor])),
    provideOAuthClient(),
    provideAppInitializer(() => inject(Auth).initialize()),
    { provide: LOCALE_ID, useValue: 'fr' },
    provideMarkdown(),
  ],
};
