import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { CreditApi, errorMessage, LinkCode } from './credit-api';

@Component({
  selector: 'ebank-telegram',
  imports: [DatePipe],
  template: `
    <section class="panel">
      <p class="eyebrow">Deuxième canal</p>
      <h2>Associer Telegram</h2>
      <p>Utilisez uniquement votre conversation privée avec le chatbot E‑Bank choisi pour la démonstration.</p>
      @if (linked() === true) {
        <p class="success" role="status">Votre compte Telegram est associé.</p>
        <p>Envoyez <code>/credit</code> pour faire une demande, ou <code>/statut</code> pour la suivre.</p>
        <button class="secondary" [disabled]="busy()" (click)="unlink()">Dissocier Telegram</button>
      } @else if (linked() === false) {
        <button [disabled]="busy()" (click)="generate()">Générer un code</button>
        @if (code(); as entry) {
          <p>Copiez cette commande dans la conversation privée avant {{ entry.expiresAt | date:'HH:mm:ss' }} :</p>
          <div class="command"><code>/lier {{ entry.code }}</code></div>
          <p>Ce code à usage unique expire après cinq minutes. Ne le partagez pas.</p>
        }
      }
      <div class="actions">
        <button class="secondary" [disabled]="busy()" (click)="refresh()">Vérifier l’association</button>
      </div>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </section>
  `,
})
export class TelegramPage implements OnInit {
  private readonly api = inject(CreditApi);
  readonly linked = signal<boolean | null>(null);
  readonly code = signal<LinkCode | null>(null);
  readonly busy = signal(false);
  readonly error = signal('');

  ngOnInit() {
    void this.refresh();
  }

  refresh() {
    return this.run(async () => {
      const state = await this.api.linkState();
      this.linked.set(state.linked);
      if (state.linked) this.code.set(null);
    });
  }

  generate() {
    return this.run(async () => this.code.set(await this.api.linkCode()));
  }

  unlink() {
    return this.run(async () => {
      await this.api.unlink();
      this.linked.set(false);
      this.code.set(null);
    });
  }

  private async run(action: () => Promise<void>) {
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
