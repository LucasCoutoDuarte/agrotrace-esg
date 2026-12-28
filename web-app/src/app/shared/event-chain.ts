import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { definitionOf, describePayload } from '../core/event-definitions';
import { LotEvent } from '../core/models';
import { Icon } from './icon';

/** Trilha do lote. O elo entre dois eventos mostra o hash que o seguinte herdou do anterior. */
@Component({
  selector: 'app-event-chain',
  imports: [DatePipe, Icon],
  template: `
    <ol>
      @for (item of items(); track item.event.eventId) {
        <li [class.broken]="item.broken">
          <div class="joint" [title]="item.event.previousHash">
            <app-icon [name]="item.broken ? 'broken' : 'link'" />
            <span class="mono">{{
              item.first ? 'início da cadeia' : short(item.event.previousHash)
            }}</span>
          </div>
          <article>
            <div class="head">
              <h3>{{ item.label }}</h3>
              <p class="muted">
                {{ item.event.actorId }},
                <time [attr.datetime]="item.event.occurredAt">{{
                  item.event.occurredAt | date: 'dd/MM/yyyy HH:mm'
                }}</time>
              </p>
            </div>
            <dl class="facts">
              @for (fact of item.facts; track fact.label) {
                <div [class.long]="fact.value.length > 30">
                  <dt>{{ fact.label }}</dt>
                  <dd>{{ fact.value }}</dd>
                </div>
              }
            </dl>
            @if (item.broken) {
              <p class="notice bad">Este evento não confere com o hash registrado.</p>
            }
          </article>
        </li>
      }
    </ol>
    @if (lastHash(); as hash) {
      <div class="joint tail" [title]="hash">
        <app-icon name="link" />
        <span class="mono">{{ short(hash) }}</span>
        <span class="muted">aguardando o próximo evento</span>
      </div>
    }
  `,
  styles: `
    ol {
      list-style: none;
    }
    article {
      margin-left: 0.625rem;
      padding: 0.25rem 0 1rem 1.625rem;
      border-left: 1px solid var(--soil);
    }
    .joint {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.375rem 0;
      color: var(--soil);
    }
    .head {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      justify-content: space-between;
      gap: 0 1rem;
      margin-bottom: 0.625rem;
    }
    h3 {
      font-size: 1.0625rem;
      font-weight: 650;
    }
    .long {
      grid-column: 1 / -1;
    }
    .notice {
      margin-top: 0.75rem;
    }
    .broken article {
      border-left: 1px dashed var(--bad);
    }
    .broken .joint {
      color: var(--bad);
    }
  `,
})
export class EventChain {
  readonly events = input.required<LotEvent[]>();
  readonly firstInvalidSequence = input<number | null>(null);

  protected readonly items = computed(() =>
    this.events().map((event, index, all) => ({
      event,
      first: index === 0,
      label: definitionOf(event.eventType)?.label ?? event.eventType,
      facts: describePayload(event.eventType, event.payload),
      broken:
        event.sequenceNumber === this.firstInvalidSequence() ||
        (index > 0 && all[index - 1].eventHash !== event.previousHash),
    })),
  );
  protected readonly lastHash = computed(() => this.events().at(-1)?.eventHash);

  protected short(hash: string): string {
    return `${hash.slice(0, 10)}…${hash.slice(-6)}`;
  }
}
