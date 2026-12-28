import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api, errorMessage } from '../core/api';
import { NFE_STATUS } from '../core/labels';
import { NfeRecord } from '../core/models';
import { Tag } from '../shared/tag';

@Component({
  selector: 'app-nfe-page',
  imports: [DatePipe, ReactiveFormsModule, Tag],
  template: `
    <section class="page page-narrow">
      <div class="page-head">
        <div>
          <h1>Consultar NF-e</h1>
          <p class="muted">
            Confere os 44 dígitos e o dígito verificador antes de consultar a situação da nota.
          </p>
        </div>
      </div>

      <form class="panel" [formGroup]="form" (ngSubmit)="validate()">
        <div class="field">
          <label for="accessKey">Chave de acesso</label>
          <input
            id="accessKey"
            class="mono"
            inputmode="numeric"
            autocomplete="off"
            [formControl]="accessKey"
            aria-describedby="accessKey-help"
          />
          @if (accessKey.touched && accessKey.invalid) {
            <small class="field-error" id="accessKey-help"
              >A chave deve ter 44 dígitos, sem espaços.</small
            >
          } @else {
            <small id="accessKey-help">Impressa no DANFE, abaixo do código de barras.</small>
          }
        </div>
        <div class="actions">
          <button class="button" [disabled]="busy()">
            {{ busy() ? 'Consultando…' : 'Consultar situação' }}
          </button>
        </div>
      </form>

      <div class="outcome" aria-live="polite">
        @if (error(); as message) {
          <p class="notice bad">{{ message }}</p>
        }
        @if (record(); as nfe) {
          <div class="panel">
            <dl class="facts">
              <div>
                <dt>Situação</dt>
                <dd>
                  <app-tag [tone]="status[nfe.status].tone">{{ status[nfe.status].label }}</app-tag>
                </dd>
              </div>
              <div>
                <dt>Protocolo</dt>
                <dd>{{ nfe.protocol ?? 'Não informado' }}</dd>
              </div>
              <div>
                <dt>Consultada em</dt>
                <dd>{{ nfe.validatedAt | date: 'dd/MM/yyyy HH:mm' }}</dd>
              </div>
            </dl>
            @if (nfe.source === 'SANDBOX') {
              <p class="muted">Resposta simulada: o serviço está em modo sandbox.</p>
            }
          </div>
        }
      </div>

      <h2>Chaves de teste do sandbox</h2>
      <ul>
        @for (sample of samples; track sample.key) {
          <li>
            <span>{{ sample.label }}</span>
            <button class="link mono" type="button" (click)="accessKey.setValue(sample.key)">
              {{ sample.key }}
            </button>
          </li>
        }
      </ul>
    </section>
  `,
  styles: `
    .outcome {
      margin: 1rem 0 2rem;
    }
    .outcome .muted {
      margin-top: 1rem;
    }
    ul {
      margin-top: 0.5rem;
      list-style: none;
    }
    li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0 1rem;
      border-top: 1px solid var(--line);
    }
    li span {
      min-width: 6rem;
    }
    .link {
      min-height: 2.75rem;
      padding: 0;
      border: 0;
      background: none;
      color: var(--soil);
      text-align: left;
      text-decoration: underline;
      text-underline-offset: 0.2em;
      cursor: pointer;
    }
  `,
})
export class NfePage {
  private readonly api = inject(Api);

  protected readonly status = NFE_STATUS;
  protected readonly samples = [
    { label: 'Autorizada', key: '51260211222333000181550010000012311123456783' },
    { label: 'Cancelada', key: '51260211222333000181550010000012381123456784' },
    { label: 'Denegada', key: '51260211222333000181550010000012391123456781' },
  ];
  protected readonly accessKey = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(/^\d{44}$/)],
  });
  protected readonly form = new FormGroup({ accessKey: this.accessKey });
  protected readonly busy = signal(false);
  protected readonly record = signal<NfeRecord | null>(null);
  protected readonly error = signal<string | null>(null);

  protected async validate(): Promise<void> {
    if (this.accessKey.invalid) {
      this.accessKey.markAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.record.set(null);
    try {
      this.record.set(await this.api.validateNfe(this.accessKey.value));
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
