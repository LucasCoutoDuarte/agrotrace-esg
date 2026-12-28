import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api, errorMessage } from '../core/api';
import { LOT_CREATED } from '../core/event-definitions';
import { EventForm, EventSubmission } from '../shared/event-form';

@Component({
  selector: 'app-new-lot-page',
  imports: [EventForm],
  template: `
    <section class="page page-narrow">
      <div class="page-head">
        <div>
          <h1>Criar lote</h1>
          <p class="muted">
            Este é o primeiro evento da trilha. Depois de gravado, ele não pode ser alterado.
          </p>
        </div>
      </div>
      <div class="panel">
        <app-event-form
          [definition]="definition"
          submitLabel="Criar lote"
          [busy]="busy()"
          (submitted)="create($event)"
        />
        @if (error(); as message) {
          <p class="notice bad result" role="alert">{{ message }}</p>
        }
      </div>
    </section>
  `,
  styles: `
    .result {
      margin-top: 1rem;
    }
  `,
})
export class NewLotPage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);

  protected readonly definition = LOT_CREATED;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async create({ actorId, payload }: EventSubmission): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      const { lotId } = await this.api.createLot(actorId, payload);
      await this.router.navigate(['/lotes', lotId]);
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
