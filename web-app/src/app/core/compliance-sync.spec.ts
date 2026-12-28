import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Api } from './api';
import { ComplianceSync } from './compliance-sync';
import { ComplianceReport } from './models';

describe('ComplianceSync', () => {
  const report = (evaluatedVersion: number) => ({ evaluatedVersion }) as ComplianceReport;
  const evaluate = vi.fn();
  const upToDate = (r: ComplianceReport) => r.evaluatedVersion >= 2;
  let sync: ComplianceSync;

  beforeEach(() => {
    vi.useFakeTimers();
    evaluate.mockReset();
    TestBed.configureTestingModule({ providers: [{ provide: Api, useValue: { evaluate } }] });
    sync = TestBed.inject(ComplianceSync);
  });

  afterEach(() => vi.useRealTimers());

  it('espera o lote chegar e depois alcançar a última versão', async () => {
    evaluate
      .mockRejectedValueOnce(new HttpErrorResponse({ status: 404 }))
      .mockResolvedValueOnce(report(1))
      .mockResolvedValueOnce(report(2));
    const seen: number[] = [];

    const result = sync.waitUntil(
      'lote',
      upToDate,
      (r) => seen.push(r.evaluatedVersion),
      () => false,
    );
    await vi.runAllTimersAsync();

    expect(await result).toBe(true);
    expect(seen).toEqual([1, 2]);
  });

  it('desiste quando os eventos não chegam', async () => {
    evaluate.mockResolvedValue(report(1));

    const result = sync.waitUntil(
      'lote',
      upToDate,
      () => undefined,
      () => false,
    );
    await vi.runAllTimersAsync();

    expect(await result).toBe(false);
  });

  it('repassa falhas que não são de espera', async () => {
    evaluate.mockRejectedValue(new HttpErrorResponse({ status: 503 }));

    await expect(
      sync.waitUntil(
        'lote',
        upToDate,
        () => undefined,
        () => false,
      ),
    ).rejects.toMatchObject({ status: 503 });
  });
});
