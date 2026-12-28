import { Component, computed, input } from '@angular/core';
import { SOIL_TILE, soilOf, surfaceLine } from '../core/soil';

let instances = 0;

/** Camada de solo de um evento. Ocupa a altura do elemento pai; quando rompida, aparece deslocada e com uma fenda. */
@Component({
  selector: 'app-soil-layer',
  host: { 'aria-hidden': 'true', '[class.broken]': 'broken()' },
  template: `
    <svg>
      <defs>
        <pattern
          [attr.id]="id"
          [attr.width]="tile"
          [attr.height]="tile"
          patternUnits="userSpaceOnUse"
        >
          <rect [attr.width]="tile" [attr.height]="tile" [attr.fill]="soil().base" />
          @for (marks of soil().marks; track $index) {
            <path
              [attr.d]="marks.path"
              [attr.fill]="marks.stroke ? 'none' : marks.color"
              [attr.stroke]="marks.stroke ? marks.color : 'none'"
              [attr.stroke-width]="marks.stroke ?? 0"
              stroke-linecap="round"
            />
          }
        </pattern>
        @if (broken()) {
          <pattern
            [attr.id]="id + '-crack'"
            width="24"
            height="48"
            patternUnits="userSpaceOnUse"
            x="60"
          >
            <path class="gap" d="M9 0L16 12 7 24 15 36 9 48" />
            <path class="crack" d="M9 0L16 12 7 24 15 36 9 48" />
          </pattern>
        }
      </defs>
      <path [attr.d]="surface()" [attr.fill]="fill" />
      <rect y="15" width="100%" height="100%" [attr.fill]="fill" />
      @if (broken()) {
        <rect
          class="fissure"
          x="60"
          y="10"
          width="24"
          height="100%"
          [attr.fill]="'url(#' + id + '-crack)'"
        />
      }
    </svg>
  `,
  styles: `
    :host {
      position: absolute;
      /* Avança sob a camada de baixo, que é desenhada por cima e cobre a emenda. */
      inset: -8px 0;
      overflow: hidden;
    }
    :host(.broken) {
      transform: translateX(12px);
    }
    svg {
      display: block;
      width: 144px;
      height: 100%;
    }
    .gap,
    .crack {
      fill: none;
      stroke: var(--page);
      stroke-width: 6;
    }
    .crack {
      stroke: var(--bad);
      stroke-width: 1.5;
    }
    @media (max-width: 40rem) {
      :host(.broken) {
        transform: translateX(6px);
      }
      .fissure {
        transform: translateX(-52px);
      }
    }
  `,
})
export class SoilLayer {
  readonly eventType = input.required<string>();
  readonly sequence = input(1);
  readonly broken = input(false);

  protected readonly id = `soil-${++instances}`;
  protected readonly fill = `url(#${this.id})`;
  protected readonly tile = SOIL_TILE;
  protected readonly soil = computed(() => soilOf(this.eventType()));
  protected readonly surface = computed(() => surfaceLine(this.sequence(), 144));
}
