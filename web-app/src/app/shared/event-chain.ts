import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { definitionOf, describePayload } from '../core/event-definitions';
import { LotEvent } from '../core/models';
import { SoilLayer } from './soil-layer';

/** Trilha do lote como um perfil de solo: cada evento é uma camada, apoiada no hash da camada de baixo. */
@Component({
  selector: 'app-event-chain',
  imports: [DatePipe, SoilLayer],
  template: `
    <p class="next">O próximo evento entra aqui</p>
    <ol reversed>
      @for (item of items(); track item.event.eventId) {
        <li [class.broken]="item.broken">
          <div class="soil">
            <app-soil-layer
              [eventType]="item.event.eventType"
              [sequence]="item.event.sequenceNumber"
              [broken]="item.broken"
            />
          </div>
          <article>
            <header>
              <h3>{{ item.label }}</h3>
              <p>
                {{ item.event.actorId }},
                <time [attr.datetime]="item.event.occurredAt">{{
                  item.event.occurredAt | date: 'dd/MM/yyyy HH:mm'
                }}</time>
              </p>
            </header>
            <dl class="facts">
              @for (fact of item.facts; track fact.label) {
                <div [class.long]="fact.value.length > 30">
                  <dt>{{ fact.label }}</dt>
                  <dd>{{ fact.value }}</dd>
                </div>
              }
            </dl>
            @if (item.broken) {
              <p class="notice bad">A cadeia se rompe neste registro</p>
            }
            <p class="hashes mono">
              <span [title]="item.event.eventHash">hash {{ short(item.event.eventHash) }}</span>
              @if (item.event.sequenceNumber > 1) {
                <span [title]="item.event.previousHash"
                  >sobre {{ short(item.event.previousHash) }}</span
                >
              }
            </p>
          </article>
        </li>
      }
    </ol>
  `,
  styles: `
    :host {
      --column: 144px;
      display: block;
    }
    .next {
      display: grid;
      place-items: center start;
      height: 40px;
      margin-bottom: 12px;
      padding-left: calc(var(--column) + 24px);
      color: var(--muted);
      font-size: 0.875rem;
      background: linear-gradient(var(--line-strong), var(--line-strong)) 0 100% / var(--column) 1px
        no-repeat;
    }
    ol {
      list-style: none;
    }
    li {
      display: grid;
      grid-template-columns: var(--column) minmax(0, 1fr);
      gap: 24px;
    }
    .soil {
      position: relative;
    }
    article {
      padding: 16px 0 24px;
      border-top: 1px solid var(--line);
    }
    li:first-child article {
      border-top-color: transparent;
    }
    header {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      justify-content: space-between;
      gap: 0 16px;
      margin-bottom: 12px;
    }
    header p {
      color: var(--ink-soft);
      font-size: 0.875rem;
      font-variant-numeric: tabular-nums;
    }
    h3 {
      font-size: 1.125rem;
      font-weight: 500;
      line-height: 1.5rem;
    }
    .long {
      grid-column: 1 / -1;
    }
    .notice {
      margin-top: 16px;
    }
    .hashes {
      display: flex;
      flex-wrap: wrap;
      gap: 0 24px;
      margin-top: 12px;
      color: var(--muted);
      font-size: 0.75rem;
    }
    .broken .hashes {
      color: var(--bad);
    }
    @media (max-width: 40rem) {
      :host {
        --column: 40px;
      }
      li {
        gap: 20px;
      }
      .next {
        padding-left: calc(var(--column) + 20px);
      }
    }
  `,
})
export class EventChain {
  readonly events = input.required<LotEvent[]>();
  readonly firstInvalidSequence = input<number | null>(null);

  protected readonly items = computed(() =>
    this.events()
      .map((event, index, all) => ({
        event,
        label: definitionOf(event.eventType)?.label ?? event.eventType,
        facts: describePayload(event.eventType, event.payload),
        broken:
          event.sequenceNumber === this.firstInvalidSequence() ||
          (index > 0 && all[index - 1].eventHash !== event.previousHash),
      }))
      .reverse(),
  );

  protected short(hash: string): string {
    return `${hash.slice(0, 8)}…${hash.slice(-6)}`;
  }
}
