import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { CreditApi, errorMessage, Notice, statusText } from './credit-api';

@Component({
  selector: 'ebank-notifications',
  imports: [DatePipe],
  template: `
    <section class="panel">
      <div class="section-heading">
        <div><p class="eyebrow">Décisions sur vos demandes</p><h2>Notifications</h2></div>
        <button class="secondary" [disabled]="loading()" (click)="refresh()">Actualiser les notifications</button>
      </div>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
      @if (loading() && !notifications().length) { <p>Chargement…</p> }
      @else {
        <ul class="notices">
          @for (notice of notifications(); track notice.eventId) {
            <li>
              <span [class]="'badge ' + notice.status">{{ labels[notice.status] }}</span>
              <time [attr.datetime]="notice.decidedAt">{{ notice.decidedAt | date:'dd/MM/yyyy HH:mm' }}</time>
              <p><code>{{ notice.reference }}</code></p>
              <p>{{ notice.reason }}</p>
            </li>
          } @empty { <li class="muted">Aucune notification pour le moment.</li> }
        </ul>
      }
    </section>
  `,
})
export class NotificationsPage implements OnInit {
  private readonly api = inject(CreditApi);
  readonly notifications = signal<Notice[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly labels = statusText;

  ngOnInit() {
    void this.refresh();
  }

  async refresh() {
    this.loading.set(true);
    this.error.set('');
    try {
      this.notifications.set(await this.api.notifications());
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.loading.set(false);
    }
  }
}
