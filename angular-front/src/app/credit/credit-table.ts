import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, input, output } from '@angular/core';
import { Credit, creditTypeText, statusText } from './credit-api';

@Component({
  selector: 'ebank-credit-table',
  imports: [CurrencyPipe, DatePipe],
  template: `
    @if (credits().length) {
      <div class="table-scroll">
        <table>
          <thead><tr>
            <th>Référence</th><th>Canal</th><th>Type</th><th>Montant / durée</th><th>Dépôt (UTC)</th><th>Statut / motif</th>
            @if (advisor()) { <th>Action</th> }
          </tr></thead>
          <tbody>
            @for (credit of credits(); track credit.reference) {
              <tr>
                <td><code>{{ credit.reference }}</code></td>
                <td>{{ credit.channel === 'ANGULAR' ? 'Angular' : 'Telegram' }}</td>
                <td>{{ typeLabels[credit.creditType] }}</td>
                <td>{{ credit.amount | currency:'MAD':'code' }} · {{ credit.months }} mois</td>
                <td>{{ credit.submittedAt | date:'dd/MM/yy HH:mm':'UTC' }}</td>
                <td>
                  <span [class]="'badge ' + credit.status">{{ labels[credit.status] }}</span>
                  @if (credit.reason) { <div class="reason">{{ credit.reason }}</div> }
                </td>
                @if (advisor()) {
                  <td>
                    @if (credit.status === 'PENDING') {
                      <button class="secondary" (click)="review.emit(credit)">Traiter</button>
                    } @else {
                      {{ credit.decidedAt | date:'dd/MM/yy HH:mm':'UTC' }}
                    }
                  </td>
                }
              </tr>
            }
          </tbody>
        </table>
      </div>
    } @else {
      <p class="muted">Aucune demande à afficher.</p>
    }
  `,
})
export class CreditTable {
  readonly credits = input.required<Credit[]>();
  readonly advisor = input(false);
  readonly review = output<Credit>();
  readonly labels = statusText;
  readonly typeLabels = creditTypeText;
}
