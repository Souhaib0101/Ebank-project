import { Component, inject, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { Auth } from '../services/auth';

@Component({
  template: `
    <section class="panel">
      <h1>Bienvenue dans votre espace E‑Bank</h1>
      <p>Connectez-vous pour déposer, suivre ou traiter une demande de crédit.</p>
      @if (auth.error()) { <p role="alert">{{ auth.error() }}</p> }
      @else if (auth.signedIn()) { <p>Ce compte ne dispose pas d’un rôle E‑Bank.</p> }
      @else { <button class="btn btn-primary" (click)="auth.login()">Se connecter</button> }
    </section>
  `,
})
export class LoginPage implements OnInit {
  readonly auth = inject(Auth);
  private readonly router = inject(Router);

  ngOnInit() {
    if (this.auth.has('advisor')) void this.router.navigateByUrl('/advisor');
    else if (this.auth.has('client')) void this.router.navigateByUrl('/credits');
  }
}
