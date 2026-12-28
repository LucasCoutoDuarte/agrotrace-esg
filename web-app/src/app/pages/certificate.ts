import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Actor } from '../core/actor';
import { Api, errorMessage, isNotFound } from '../core/api';
import { ruleDetail } from '../core/format';
import { GUILLOCHE_HEIGHT, GUILLOCHE_WIDTH, guilloche } from '../core/guilloche';
import { ESG_RULES } from '../core/labels';
import { Certificate } from '../core/models';
import { Icon } from '../shared/icon';

@Component({
  selector: 'app-certificate-page',
  imports: [DatePipe, Icon, ReactiveFormsModule, RouterLink],
  templateUrl: './certificate.html',
  styleUrl: './certificate.css',
})
export class CertificatePage {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly actor = inject(Actor);

  readonly code = input<string>();

  protected readonly rules = ESG_RULES;
  protected readonly ruleDetail = ruleDetail;
  protected readonly weaveBox = `0 0 ${GUILLOCHE_WIDTH} ${GUILLOCHE_HEIGHT}`;
  protected readonly weave = computed(() => guilloche(this.certificate()?.verificationHash ?? ''));
  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly searchForm = new FormGroup({ code: this.search });
  protected readonly revocation = new FormGroup({
    reason: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(500)],
    }),
    actorId: new FormControl(this.actor.name(), {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)],
    }),
  });

  protected readonly certificate = signal<Certificate | null>(null);
  protected readonly loading = signal(false);
  protected readonly revoking = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly revokeError = signal<string | null>(null);

  constructor() {
    effect(() => {
      const code = this.code();
      untracked(() => this.load(code));
    });
  }

  protected find(): void {
    const code = this.search.value.trim().toUpperCase();
    if (code) {
      void this.router.navigate(['/certificados', code]);
    }
  }

  protected async revoke(code: string): Promise<void> {
    if (this.revocation.invalid) {
      this.revocation.markAllAsTouched();
      return;
    }
    const { reason, actorId } = this.revocation.getRawValue();
    this.revoking.set(true);
    this.revokeError.set(null);
    try {
      this.certificate.set(await this.api.revoke(code, actorId.trim(), reason.trim()));
      this.actor.remember(actorId.trim());
    } catch (error) {
      this.revokeError.set(errorMessage(error));
    } finally {
      this.revoking.set(false);
    }
  }

  private async load(code: string | undefined): Promise<void> {
    this.certificate.set(null);
    this.error.set(null);
    this.search.setValue(code ?? '');
    if (!code) return;
    this.loading.set(true);
    try {
      const certificate = await this.api.certificate(code);
      if (code === this.code()) this.certificate.set(certificate);
    } catch (error) {
      if (code === this.code()) {
        this.error.set(
          isNotFound(error)
            ? 'Nenhum certificado com este código. Confira se ele foi digitado por inteiro.'
            : errorMessage(error),
        );
      }
    } finally {
      this.loading.set(false);
    }
  }
}
