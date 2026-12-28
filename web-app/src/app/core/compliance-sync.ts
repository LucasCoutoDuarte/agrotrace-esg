import { Injectable, inject } from '@angular/core';
import { Api, isNotFound } from './api';
import { ComplianceReport } from './models';

const MAX_ATTEMPTS = 15;
export const RETRY_DELAY_MS = 1000;

/**
 * Os eventos chegam à conformidade pelo RabbitMQ, alguns instantes depois de gravados. Reavalia o lote até que a
 * condição seja atendida, entregando cada resultado parcial. Retorna falso se o tempo se esgotar.
 */
@Injectable({ providedIn: 'root' })
export class ComplianceSync {
  private readonly api = inject(Api);

  async waitUntil(
    lotId: string,
    done: (report: ComplianceReport) => boolean,
    onReport: (report: ComplianceReport) => void,
    cancelled: () => boolean,
  ): Promise<boolean> {
    for (let attempt = 0; attempt < MAX_ATTEMPTS && !cancelled(); attempt++) {
      if (attempt > 0) {
        await new Promise((resolve) => setTimeout(resolve, RETRY_DELAY_MS));
      }
      const report = await this.evaluate(lotId);
      if (cancelled()) {
        return true;
      }
      if (report) {
        onReport(report);
        if (done(report)) {
          return true;
        }
      }
    }
    return cancelled();
  }

  /** 404 significa que nenhum evento do lote chegou ainda. */
  private async evaluate(lotId: string): Promise<ComplianceReport | null> {
    try {
      return await this.api.evaluate(lotId);
    } catch (error) {
      if (isNotFound(error)) {
        return null;
      }
      throw error;
    }
  }
}
