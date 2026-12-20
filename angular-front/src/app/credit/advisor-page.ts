import { DecimalPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Credit, CreditApi, Dashboard, Decision, errorMessage } from './credit-api';
import { CreditTable } from './credit-table';

@Component({
  selector: 'ebank-advisor',
  imports: [DecimalPipe, FormsModule, CreditTable],
  template: `
    <section class="panel">
      <p class="eyebrow">Pilotage</p>
      <h2>Tableau de bord</h2>
      <form (ngSubmit)="refresh()">
        <label>Déposées du <input type="date" name="from" [(ngModel)]="from"></label>
        <label>Au (inclus, UTC) <input type="date" name="to" [(ngModel)]="to"></label>
        <button [disabled]="loading() || deciding()">Appliquer le filtre</button>
      </form>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (metrics(); as dashboard) {
        <div class="metrics">
          <article><span>En attente</span><strong>{{ dashboard.pending }}</strong></article>
          <article><span>Acceptées</span><strong>{{ dashboard.accepted }}</strong></article>
          <article><span>Refusées</span><strong>{{ dashboard.rejected }}</strong></article>
          <article><span>Délai moyen</span>
            <strong>{{ dashboard.averageDecisionSeconds === null ? '—' :
              (dashboard.averageDecisionSeconds | number:'1.0-1') + ' s' }}</strong>
          </article>
        </div>
      }
    </section>
    @if (selected(); as request) {
      <section class="panel">
        <h2>Traiter la demande</h2>
        <p>Référence : <code>{{ request.reference }}</code></p>
        <form class="decision-form" #decisionForm="ngForm" (ngSubmit)="save(request)">
          <label>Décision
            <select name="decision" [(ngModel)]="decision">
              <option value="ACCEPTED">Accepter</option><option value="REJECTED">Refuser</option>
            </select>
          </label>
          <label>Motif <textarea name="reason" required maxlength="1000" [(ngModel)]="reason"></textarea></label>
          <div class="actions">
            <button [disabled]="decisionForm.invalid || !reason.trim() || deciding()">Enregistrer la décision</button>
            <button type="button" class="secondary" [disabled]="deciding()" (click)="selected.set(null)">Annuler</button>
          </div>
        </form>
        @if (decisionError()) { <p class="error" role="alert">{{ decisionError() }}</p> }
      </section>
    }
    <section class="panel">
      <div class="section-heading">
        <div><p class="eyebrow">Tous canaux · toutes dates</p><h2>Demandes de crédit</h2></div>
        <button class="secondary" [disabled]="loading() || deciding()" (click)="refresh()">Actualiser</button>
      </div>
      @if (notice()) { <p class="success" role="status">{{ notice() }}</p> }
      @if (loading() && !credits().length) { <p>Chargement…</p> }
      @else { <ebank-credit-table [credits]="credits()" [advisor]="!deciding()" (review)="choose($event)" /> }
    </section>
  `,
})
export class AdvisorPage implements OnInit {
  private readonly api = inject(CreditApi);
  readonly credits = signal<Credit[]>([]);
  readonly metrics = signal<Dashboard | null>(null);
  readonly selected = signal<Credit | null>(null);
  readonly loading = signal(false);
  readonly deciding = signal(false);
  readonly error = signal('');
  readonly decisionError = signal('');
  readonly notice = signal('');
  from = '';
  to = '';
  decision: Decision = 'ACCEPTED';
  reason = '';

  ngOnInit() {
    void this.refresh();
  }

  async refresh() {
    if (this.from && this.to && this.from > this.to) {
      this.error.set('La date de début dépasse la date de fin.');
      return;
    }
    this.error.set('');
    this.loading.set(true);
    try {
      const [credits, dashboard] = await Promise.all([
        this.api.advisorCredits(), this.api.dashboard(this.from, this.to),
      ]);
      this.credits.set(credits);
      this.metrics.set(dashboard);
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.loading.set(false);
    }
  }

  choose(request: Credit) {
    this.decision = 'ACCEPTED';
    this.reason = '';
    this.notice.set('');
    this.decisionError.set('');
    this.selected.set(request);
  }

  async save(request: Credit) {
    if (!this.reason.trim() || this.deciding()) return;
    this.deciding.set(true);
    this.decisionError.set('');
    try {
      await this.api.decide(request.reference, this.decision, this.reason.trim());
      this.selected.set(null);
      this.notice.set(`Décision enregistrée pour ${request.reference}.`);
      await this.refresh();
    } catch (error) {
      this.decisionError.set(errorMessage(error));
    } finally {
      this.deciding.set(false);
    }
  }
}
