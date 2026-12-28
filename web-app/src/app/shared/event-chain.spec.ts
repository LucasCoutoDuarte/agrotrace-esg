import { TestBed } from '@angular/core/testing';
import { LotEvent } from '../core/models';
import { EventChain } from './event-chain';

describe('EventChain', () => {
  const event = (sequenceNumber: number, previousHash: string, eventHash: string): LotEvent => ({
    eventId: String(sequenceNumber),
    sequenceNumber,
    eventType: 'HarvestRecorded',
    payload: { quantityKg: 1, harvestedOn: '2026-02-10' },
    actorId: 'Ana',
    occurredAt: '2026-02-10T12:00:00Z',
    previousHash,
    eventHash,
  });
  const a = 'a'.repeat(64);
  const b = 'b'.repeat(64);

  async function brokenItems(events: LotEvent[]): Promise<number> {
    const fixture = TestBed.createComponent(EventChain);
    fixture.componentRef.setInput('events', events);
    await fixture.whenStable();
    return fixture.nativeElement.querySelectorAll('li.broken').length;
  }

  it('mostra a cadeia encaixada sem alertas', async () => {
    expect(await brokenItems([event(1, '0'.repeat(64), a), event(2, a, b)])).toBe(0);
  });

  it('destaca o evento cujo hash anterior não confere', async () => {
    expect(await brokenItems([event(1, '0'.repeat(64), a), event(2, b, b)])).toBe(1);
  });
});
