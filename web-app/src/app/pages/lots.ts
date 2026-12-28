import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../core/api';
import { LOT_STATUS } from '../core/labels';
import { Lot } from '../core/models';
import { Tag } from '../shared/tag';

@Component({
  selector: 'app-lots-page',
  imports: [DatePipe, DecimalPipe, RouterLink, Tag],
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
        <div class="panel empty">
          <h2>Comece pelo primeiro lote</h2>
          <p>
            Informe a propriedade, o CAR, a cultura e a safra. Depois registre cada etapa e
            acompanhe o que falta para o certificado.
          </p>
          <a class="button" routerLink="/lotes/novo">Criar lote</a>
        </div>
      } @else {
        <div class="panel table">
          <table>
            <thead>
              <tr>
                <th scope="col">Propriedade</th>
                <th scope="col">Cultura e safra</th>
                <th scope="col">Situação</th>
                <th scope="col" class="number">Colheita (kg)</th>
                <th scope="col" class="number">Eventos</th>
                <th scope="col">Último registro</th>
              </tr>
            </thead>
            <tbody>
              @for (lot of lots(); track lot.lotId) {
                <tr>
                  <th scope="row">
                    <a [routerLink]="['/lotes', lot.lotId]">{{ lot.propertyName }}</a>
                  </th>
                  <td>{{ lot.crop }}, {{ lot.season }}</td>
                  <td>
                    <app-tag>{{ status[lot.status] }}</app-tag>
                  </td>
                  <td class="number">
                    {{ lot.harvestedKg === null ? 'Não colhido' : (lot.harvestedKg | number) }}
                  </td>
                  <td class="number">{{ lot.version }}</td>
                  <td>{{ lot.updatedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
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
      padding: 0;
      overflow-x: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
      font-variant-numeric: tabular-nums;
    }
    th,
    td {
      padding: 0.75rem 1rem;
      text-align: left;
      white-space: nowrap;
    }
    thead th {
      color: var(--ink-soft);
      font-size: 0.875rem;
      font-weight: 550;
    }
    tbody tr {
      border-top: 1px solid var(--line);
    }
    tbody tr:hover {
      background: var(--soil-tint);
    }
    .number {
      text-align: right;
    }
    .empty {
      display: grid;
      justify-items: start;
      gap: 0.75rem;
      padding: 2rem;
    }
    .empty p {
      max-width: 60ch;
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
}
