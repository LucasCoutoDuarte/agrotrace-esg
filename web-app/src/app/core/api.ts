import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  Certificate,
  ChainVerification,
  ComplianceReport,
  EventPayload,
  EventReceipt,
  Lot,
  NfeRecord,
  Timeline,
} from './models';

@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  lots(): Promise<Lot[]> {
    return this.get('lots');
  }

  createLot(actorId: string, lot: EventPayload): Promise<EventReceipt> {
    return this.post('lots', { actorId, lot });
  }

  timeline(lotId: string): Promise<Timeline> {
    return this.get(`lots/${lotId}/timeline`);
  }

  recordEvent(
    lotId: string,
    event: { actorId: string; eventType: string; expectedVersion: number; payload: EventPayload },
  ): Promise<EventReceipt> {
    return this.post(`lots/${lotId}/events`, event);
  }

  verifyIntegrity(lotId: string): Promise<ChainVerification> {
    return this.get(`lots/${lotId}/verify-integrity`);
  }

  evaluate(lotId: string): Promise<ComplianceReport> {
    return this.post(`compliance/lots/${lotId}/evaluate`, null);
  }

  certificatesOf(lotId: string): Promise<Certificate[]> {
    return this.get(`compliance/lots/${lotId}/certificates`);
  }

  issueCertificate(lotId: string): Promise<Certificate> {
    return this.post(`compliance/lots/${lotId}/certificate`, null);
  }

  certificate(code: string): Promise<Certificate> {
    return this.get(`compliance/certificates/${encodeURIComponent(code)}`);
  }

  revoke(code: string, actorId: string, reason: string): Promise<Certificate> {
    return this.post(`compliance/certificates/${encodeURIComponent(code)}/revoke`, {
      actorId,
      reason,
    });
  }

  validateNfe(accessKey: string): Promise<NfeRecord> {
    return this.post('fiscal/nfe/validate', { accessKey });
  }

  private get<T>(path: string): Promise<T> {
    return firstValueFrom(this.http.get<T>(`/api/v1/${path}`));
  }

  private post<T>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.post<T>(`/api/v1/${path}`, body));
  }
}

export function isNotFound(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 404;
}

/** Converte a falha em uma frase para o usuário, aproveitando o ProblemDetail enviado pelos serviços. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const problem = error.error as { detail?: string; errors?: string[] } | null;
    if (error.status === 409 && problem?.detail) {
      return `${problem.detail}. Atualize a página e tente novamente.`;
    }
    if (problem?.errors?.length) {
      return `Revise os dados: ${problem.errors.join('; ')}.`;
    }
    if (problem?.detail && error.status < 500) {
      return `${problem.detail}.`;
    }
    if (error.status === 0 || error.status >= 500) {
      return 'O serviço não respondeu. Confira se a aplicação está no ar e tente novamente.';
    }
  }
  return 'Não foi possível concluir a operação. Tente novamente.';
}
