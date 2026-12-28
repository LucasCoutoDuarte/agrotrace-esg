import { DecimalPipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../core/api';
import { ComplianceSync } from '../core/compliance-sync';
import { EVENT_DEFINITIONS } from '../core/event-definitions';
import { breakReason, groupKey, ruleDetail } from '../core/format';
import { ESG_RULES, LOT_STATUS, NFE_STATUS } from '../core/labels';
import {
  Certificate,
  ChainVerification,
  ComplianceReport,
  NfeRecord,
  Timeline,
} from '../core/models';
import { EventChain } from '../shared/event-chain';
import { EventForm, EventSubmission } from '../shared/event-form';
import { Icon } from '../shared/icon';
import { Tag } from '../shared/tag';

type Action = 'event' | 'verify' | 'nfe' | 'certificate';

@Component({
  selector: 'app-lot-page',
  imports: [DecimalPipe, EventChain, EventForm, Icon, RouterLink, Tag],
  templateUrl: './lot.html',
  styleUrl: './lot.css',
})
export class LotPage {
  private readonly api = inject(Api);
  private readonly sync = inject(ComplianceSync);
  private syncRun = 0;

  readonly lotId = input.required<string>();

  protected readonly definitions = EVENT_DEFINITIONS;
  protected readonly status = LOT_STATUS;
  protected readonly nfeStatus = NFE_STATUS;
  protected readonly groupKey = groupKey;
  protected readonly breakReason = breakReason;

  protected readonly timeline = signal<Timeline | null>(null);
  protected readonly report = signal<ComplianceReport | null>(null);
  protected readonly certificates = signal<Certificate[]>([]);
  protected readonly verification = signal<ChainVerification | null>(null);
  protected readonly nfe = signal<NfeRecord | null>(null);
  protected readonly eventType = signal(EVENT_DEFINITIONS[0].type);
  protected readonly formRun = signal(0);

  protected readonly busy = signal<Action | null>(null);
  protected readonly syncing = signal(false);
  protected readonly loadError = signal<string | null>(null);
  protected readonly actionError = signal<{ action: Action; message: string } | null>(null);
  protected readonly syncError = signal<string | null>(null);

  protected readonly definition = computed(() => {
    this.formRun();
    return { ...EVENT_DEFINITIONS.find((definition) => definition.type === this.eventType())! };
  });
  protected readonly activeCertificate = computed(() =>
    this.certificates().find((c) => c.status === 'ACTIVE'),
  );
  protected readonly rules = computed(() => {
    const report = this.report();
    const results = report ? [...report.satisfiedRequirements, ...report.pendingRequirements] : [];
    return (Object.keys(ESG_RULES) as (keyof typeof ESG_RULES)[]).map((rule) => {
      const result = results.find((r) => r.rule === rule);
      return {
        rule,
        label: ESG_RULES[rule],
        satisfied: result?.satisfied ?? false,
        detail: result && ruleDetail(result),
      };
    });
  });
  protected readonly satisfiedCount = computed(
    () => this.rules().filter((rule) => rule.satisfied).length,
  );

  constructor() {
    effect(() => {
      const lotId = this.lotId();
      untracked(() => this.open(lotId));
    });
    inject(DestroyRef).onDestroy(() => this.syncRun++);
  }

  protected errorOf(action: Action): string | null {
    const error = this.actionError();
    return error?.action === action ? error.message : null;
  }

  protected selectEvent(type: string): void {
    this.eventType.set(type);
    this.actionError.set(null);
  }

  protected record({ actorId, payload }: EventSubmission): Promise<void> {
    return this.run('event', async () => {
      const lotId = this.lotId();
      await this.api.recordEvent(lotId, {
        actorId,
        eventType: this.eventType(),
        expectedVersion: this.timeline()!.lot.version,
        payload,
      });
      this.verification.set(null);
      this.nfe.set(null);
      this.formRun.update((run) => run + 1);
      const timeline = await this.api.timeline(lotId);
      this.timeline.set(timeline);
      void this.waitForCompliance((report) => report.evaluatedVersion >= timeline.lot.version);
    });
  }

  protected verify(): Promise<void> {
    return this.run('verify', async () =>
      this.verification.set(await this.api.verifyIntegrity(this.lotId())),
    );
  }

  protected validateNfe(accessKey: string): Promise<void> {
    return this.run('nfe', async () => {
      const nfe = await this.api.validateNfe(accessKey);
      this.nfe.set(nfe);
      const invoiceRule = (report: ComplianceReport | null) =>
        [...(report?.satisfiedRequirements ?? []), ...(report?.pendingRequirements ?? [])].find(
          (result) => result.rule === 'HARVEST_WITH_VALID_NFE',
        );
      const before = invoiceRule(this.report())?.detail;
      const expected = nfe.status === 'AUTHORIZED';
      void this.waitForCompliance((report) => {
        const current = invoiceRule(report);
        return current?.detail !== before || (expected && current?.satisfied === true);
      });
    });
  }

  protected issue(): Promise<void> {
    return this.run('certificate', async () => {
      const certificate = await this.api.issueCertificate(this.lotId());
      this.certificates.update((all) => [certificate, ...all]);
    });
  }

  private async open(lotId: string): Promise<void> {
    this.timeline.set(null);
    this.report.set(null);
    this.certificates.set([]);
    this.verification.set(null);
    this.nfe.set(null);
    this.loadError.set(null);
    try {
      const timeline = await this.api.timeline(lotId);
      if (lotId !== this.lotId()) return;
      this.timeline.set(timeline);
      void this.waitForCompliance((report) => report.evaluatedVersion >= timeline.lot.version);
      const certificates = await this.api.certificatesOf(lotId);
      if (lotId === this.lotId()) this.certificates.set(certificates);
    } catch (error) {
      this.loadError.set(errorMessage(error));
    }
  }

  private async waitForCompliance(done: (report: ComplianceReport) => boolean): Promise<void> {
    const run = ++this.syncRun;
    const cancelled = () => run !== this.syncRun;
    this.syncing.set(true);
    this.syncError.set(null);
    try {
      const finished = await this.sync.waitUntil(
        this.lotId(),
        done,
        (report) => this.report.set(report),
        cancelled,
      );
      if (!finished) {
        this.syncError.set(
          'O serviço de conformidade ainda não recebeu os últimos eventos. Recarregue em instantes.',
        );
      }
    } catch (error) {
      if (!cancelled()) this.syncError.set(errorMessage(error));
    } finally {
      if (!cancelled()) this.syncing.set(false);
    }
  }

  private async run(action: Action, work: () => Promise<void>): Promise<void> {
    this.busy.set(action);
    this.actionError.set(null);
    try {
      await work();
    } catch (error) {
      this.actionError.set({ action, message: errorMessage(error) });
    } finally {
      this.busy.set(null);
    }
  }
}
