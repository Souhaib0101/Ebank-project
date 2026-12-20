import { CurrencyPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Credit, CreditApi, CreditType, creditTypeText, errorMessage, Submission } from './credit-api';
import { CreditTable } from './credit-table';

@Component({
  selector: 'ebank-client',
  imports: [CurrencyPipe, FormsModule, CreditTable],
  template: `
    <section class="panel">
      <p class="eyebrow">Nouveau dossier</p>
      <h2>Demander un crédit</h2>
      @if (draft(); as review) {
        <p>Confirmez : <strong>{{ typeLabels[review.creditType] }}</strong> de
          <strong>{{ review.amount | currency:'MAD':'code' }}</strong>
          sur <strong>{{ review.months }} mois</strong>.</p>
        <div class="actions">
          <button [disabled]="submitting()" (click)="submit()">Confirmer le dépôt</button>
          <button class="secondary" [disabled]="submitting()" (click)="draft.set(null)">Modifier</button>
        </div>
      } @else {
        <form #creditForm="ngForm" (ngSubmit)="review()">
          <label>Type de crédit
            <select name="creditType" required [(ngModel)]="creditType">
              @for (type of creditTypes; track type) {
                <option [value]="type">{{ typeLabels[type] }}</option>
              }
            </select>
          </label>
          <label>Montant (MAD)
            <input name="amount" type="number" min="1" max="10000000" step="0.01" required [(ngModel)]="amount">
          </label>
          <label>Durée (mois)
            <input name="months" type="number" min="1" max="360" step="1" required [(ngModel)]="months">
          </label>
          <button [disabled]="creditForm.invalid">Vérifier la demande</button>
        </form>
      }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (receipt(); as reference) {
        <p class="success" role="status">Demande enregistrée. Référence : <code>{{ reference }}</code></p>
      }
    </section>
    <section class="panel">
      <div class="section-heading">
        <div><p class="eyebrow">Angular et Telegram</p><h2>Mes demandes</h2></div>
        <button class="secondary" [disabled]="loading()" (click)="refresh()">Actualiser les demandes</button>
      </div>
      @if (listError()) { <p class="error" role="alert">{{ listError() }}</p> }
      @if (loading() && !credits().length) { <p>Chargement…</p> }
      @else { <ebank-credit-table [credits]="credits()" /> }
    </section>
  `,
})
export class ClientPage implements OnInit {
  private readonly api = inject(CreditApi);
  readonly credits = signal<Credit[]>([]);
  readonly draft = signal<Submission | null>(null);
  readonly receipt = signal('');
  readonly error = signal('');
  readonly listError = signal('');
  readonly submitting = signal(false);
  readonly loading = signal(false);
  readonly typeLabels = creditTypeText;
  readonly creditTypes = Object.keys(creditTypeText) as CreditType[];
  creditType: CreditType = 'PERSONAL';
  amount: number | null = null;
  months: number | null = null;
  private previousDraft: Submission | null = null;

  ngOnInit() {
    void this.refresh();
  }

  async refresh() {
    this.loading.set(true);
    this.listError.set('');
    try {
      this.credits.set(await this.api.credits());
    } catch (error) {
      this.listError.set(errorMessage(error));
    } finally {
      this.loading.set(false);
    }
  }

  review() {
    this.error.set('');
    this.receipt.set('');
    const { amount, months, creditType } = this;
    if (amount === null || months === null || !/^\d+(\.\d{1,2})?$/.test(String(amount)) ||
        amount < 1 || amount > 10_000_000 || !Number.isInteger(months) || months < 1 || months > 360) {
      this.error.set('Saisissez un montant de 1 à 10 000 000 MAD (deux décimales) et une durée de 1 à 360 mois.');
      return;
    }
    if (this.previousDraft?.amount !== amount || this.previousDraft.months !== months ||
        this.previousDraft.creditType !== creditType) {
      this.previousDraft = { submissionId: crypto.randomUUID(), amount, months, creditType };
    }
    this.draft.set(this.previousDraft);
  }

  async submit() {
    const draft = this.draft();
    if (!draft || this.submitting()) return;
    this.submitting.set(true);
    this.error.set('');
    try {
      const saved = await this.api.submit(draft);
      this.receipt.set(saved.reference);
      this.draft.set(null);
      this.previousDraft = null;
      this.creditType = 'PERSONAL';
      this.amount = this.months = null;
      await this.refresh();
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.submitting.set(false);
    }
  }
}
