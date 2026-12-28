import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../core/api';
import { LOT_STATUS } from '../core/labels';
import { Lot } from '../core/models';

/** Acima disso a coluna em miniatura passaria da altura da linha. */
const MAX_LAYERS = 10;

@Component({
  selector: 'app-lots-page',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <section class="page">
      <div class="page-head">
        <div>
          <h1>Lotes de produção</h1>
          <p class="muted">
            Cada lote guarda a trilha completa da safra, do manejo do solo à nota fiscal.
          </p>
        </div>
        <a class="button" routerLink="/lotes/novo">Criar lote</a>
      </div>

      @if (error(); as message) {
        <p class="notice bad" role="alert">{{ message }}</p>
      } @else if (!lots()) {
        <div class="skeleton" role="status" aria-label="Carregando lotes"></div>
      } @else if (lots()!.length === 0) {
        <div class="empty">
          <h2>Comece pelo primeiro lote</h2>
          <p>
            Informe a propriedade, o CAR, a cultura e a safra. Depois registre cada etapa e
            acompanhe o que falta para o certificado.
          </p>
          <a class="button" routerLink="/lotes/novo">Criar lote</a>
        </div>
      } @else {
        <div class="table">
          <table>
            <thead>
              <tr>
                <th scope="col">Propriedade</th>
                <th scope="col">Situação</th>
                <th scope="col" class="number">Colheita (kg)</th>
                <th scope="col">Eventos</th>
                <th scope="col" class="number">Último registro</th>
              </tr>
            </thead>
            <tbody>
              @for (lot of lots(); track lot.lotId) {
                <tr>
                  <th scope="row">
                    <a [routerLink]="['/lotes', lot.lotId]">{{ lot.propertyName }}</a>
                    <span class="muted">{{ lot.crop }}, {{ lot.season }}</span>
                  </th>
                  <td>{{ status[lot.status] }}</td>
                  <td class="number">
                    @if (lot.harvestedKg === null) {
                      <span class="muted">Não colhido</span>
                    } @else {
                      {{ lot.harvestedKg | number }}
                    }
                  </td>
                  <td>
                    <div class="depth">
                      <span class="column" aria-hidden="true">
                        @for (layer of layers(lot); track layer) {
                          <i></i>
                        }
                      </span>
                      {{ lot.version }}
                    </div>
                  </td>
                  <td class="number">{{ lot.updatedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `,
  styles: `
    .table {
      overflow-x: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      font-variant-numeric: tabular-nums;
    }
    th,
    td {
      padding: 0 24px 0 0;
      font-weight: 400;
      text-align: left;
      white-space: nowrap;
    }
    th:last-child,
    td:last-child {
      padding-right: 0;
    }
    thead th {
      height: 40px;
      color: var(--ink-soft);
      font-size: 0.875rem;
    }
    tbody tr {
      height: 80px;
      border-top: 1px solid var(--line);
      transition: background-color 150ms var(--ease);
    }
    tbody tr:hover {
      background: var(--raised);
    }
    tbody a {
      display: block;
      color: var(--ink);
      font-size: 1.25rem;
      font-stretch: 82%;
      font-weight: 500;
      text-decoration: none;
    }
    tbody a:hover {
      color: var(--soil);
      text-decoration: underline;
    }
    .number {
      text-align: right;
    }
    .depth {
      display: flex;
      align-items: center;
      gap: 12px;
      line-height: 1;
    }
    .column {
      display: grid;
      gap: 1px;
      width: 32px;
    }
    .column i {
      height: 4px;
      background: var(--soil);
    }
    .empty {
      display: grid;
      justify-items: start;
      gap: 12px;
      padding-top: 24px;
      border-top: 1px solid var(--line);
    }
    .empty p {
      max-width: 60ch;
      margin-bottom: 8px;
    }
  `,
})
export class LotsPage {
  protected readonly status = LOT_STATUS;
  protected readonly lots = signal<Lot[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(Api)
      .lots()
      .then((lots) => this.lots.set(lots))
      .catch((error) => this.error.set(errorMessage(error)));
  }

  protected layers(lot: Lot): number[] {
    return Array.from({ length: Math.min(lot.version, MAX_LAYERS) }, (_, i) => i);
  }
}
