import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api, errorMessage } from '../core/api';
import { LOT_CREATED } from '../core/event-definitions';
import { EventForm, EventSubmission } from '../shared/event-form';
import { SoilLayer } from '../shared/soil-layer';

@Component({
  selector: 'app-new-lot-page',
  imports: [EventForm, SoilLayer],
  template: `
    <section class="page">
      <div class="page-head">
        <div>
          <h1>Criar lote</h1>
          <p class="muted">
            Esta é a primeira camada da trilha. Depois de gravada, ela não pode ser alterada.
          </p>
        </div>
      </div>
      <div class="layer">
        <div class="soil"><app-soil-layer [eventType]="definition.type" /></div>
        <div>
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
      </div>
    </section>
  `,
  styles: `
    .layer {
      display: grid;
      grid-template-columns: 144px minmax(0, 44rem);
      gap: 40px;
    }
    .soil {
      position: relative;
      margin: 8px 0;
    }
    @media (max-width: 40rem) {
      .layer {
        grid-template-columns: minmax(0, 1fr);
      }
      .soil {
        height: 48px;
      }
    }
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
