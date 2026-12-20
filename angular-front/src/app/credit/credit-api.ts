import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Status = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type Decision = Exclude<Status, 'PENDING'>;
export const creditTypeText = {
  PERSONAL: 'Crédit personnel',
  AUTO: 'Crédit auto',
  MORTGAGE: 'Crédit immobilier',
  BUSINESS: 'Crédit professionnel',
} as const;
export type CreditType = keyof typeof creditTypeText;
export const statusText: Record<Status, string> = {
  PENDING: 'En attente', ACCEPTED: 'Acceptée', REJECTED: 'Refusée',
};

export interface Credit {
  reference: string;
  channel: 'ANGULAR' | 'TELEGRAM';
  creditType: CreditType;
  amount: number;
  months: number;
  status: Status;
  submittedAt: string;
  decidedAt: string | null;
  reason: string | null;
}

export interface Submission {
  submissionId: string;
  creditType: CreditType;
  amount: number;
  months: number;
}

export interface Dashboard {
  pending: number;
  accepted: number;
  rejected: number;
  averageDecisionSeconds: number | null;
}

export interface Notice {
  eventId: string;
  reference: string;
  status: Decision;
  reason: string;
  decidedAt: string;
}

export interface LinkCode {
  code: string;
  expiresAt: string;
}

@Injectable({ providedIn: 'root' })
export class CreditApi {
  private readonly http = inject(HttpClient);

  submit(body: Submission) {
    return firstValueFrom(this.http.post<Credit>('/api/credits', body));
  }

  credits() {
    return firstValueFrom(this.http.get<Credit[]>('/api/credits'));
  }

  advisorCredits() {
    return firstValueFrom(this.http.get<Credit[]>('/api/advisor/credits'));
  }

  decide(reference: string, decision: Decision, reason: string) {
    return firstValueFrom(this.http.post<Credit>(`/api/advisor/credits/${reference}/decision`, { decision, reason }));
  }

  dashboard(from: string, to: string) {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return firstValueFrom(this.http.get<Dashboard>('/api/advisor/dashboard', { params }));
  }

  notifications() {
    return firstValueFrom(this.http.get<Notice[]>('/api/notifications'));
  }

  linkState() {
    return firstValueFrom(this.http.get<{ linked: boolean }>('/api/telegram-link'));
  }

  linkCode() {
    return firstValueFrom(this.http.post<LinkCode>('/api/telegram-link/code', {}));
  }

  unlink() {
    return firstValueFrom(this.http.delete<void>('/api/telegram-link'));
  }
}

export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 400) return 'Vérifiez les valeurs saisies.';
    if (error.status === 403) return 'Votre compte ne permet pas cette action.';
    if (error.status === 409) return error.error?.detail ?? 'Cette action entre en conflit avec l’état actuel.';
    return 'Le service est momentanément indisponible. Réessayez.';
  }
  return error instanceof Error ? error.message : 'Une erreur est survenue.';
}
