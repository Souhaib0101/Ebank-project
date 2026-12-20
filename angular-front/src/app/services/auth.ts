import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { OAuthService } from 'angular-oauth2-oidc';

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly oidc = inject(OAuthService);
  readonly signedIn = signal(false);
  readonly roles = signal<string[]>([]);
  readonly error = signal('');

  async initialize() {
    this.oidc.configure({
      issuer: `${location.origin}/auth/realms/ebank`,
      clientId: 'ebank-ui',
      responseType: 'code',
      scope: 'openid',
      redirectUri: `${location.origin}/`,
      postLogoutRedirectUri: `${location.origin}/`,
      disablePKCE: false,
      requireHttps: 'remoteOnly',
      showDebugInformation: false,
    });
    this.oidc.events.subscribe(() => this.sync());
    try {
      await this.oidc.loadDiscoveryDocumentAndTryLogin();
      this.oidc.setupAutomaticSilentRefresh();
    } catch {
      this.error.set('Keycloak est indisponible. Rechargez la page pour réessayer.');
    }
    this.sync();
  }

  login() {
    this.oidc.initCodeFlow();
  }

  logout() {
    this.oidc.logOut();
  }

  token() {
    return this.oidc.hasValidAccessToken() ? this.oidc.getAccessToken() : '';
  }

  has(role: string) {
    return this.signedIn() && this.roles().includes(role);
  }

  private sync() {
    const token = this.token();
    this.signedIn.set(!!token);
    try {
      const part = token.split('.')[1].replaceAll('-', '+').replaceAll('_', '/');
      this.roles.set(JSON.parse(atob(part)).realm_access?.roles ?? []);
    } catch {
      this.roles.set([]);
    }
  }
}

export const access = (role: 'client' | 'advisor'): CanActivateFn => () => {
  const auth = inject(Auth);
  const router = inject(Router);
  if (auth.has(role)) return true;
  if (auth.signedIn()) {
    if (auth.has('advisor')) return router.createUrlTree(['/advisor']);
    if (auth.has('client')) return router.createUrlTree(['/credits']);
  }
  return router.createUrlTree(['/login']);
};

export const bearer: HttpInterceptorFn = (request, next) => {
  const token = inject(Auth).token();
  if (!token || !request.url.startsWith('/api/')) return next(request);
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
