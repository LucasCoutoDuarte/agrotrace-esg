import { Component, input } from '@angular/core';
import { Tone } from '../core/labels';

@Component({
  selector: 'app-tag',
  template: `<ng-content />`,
  host: { '[class]': 'tone()' },
  styles: `
    :host {
      display: inline-block;
      padding: 0.125rem 0.5rem;
      border-radius: 4px;
      background: var(--raised);
      font-size: 0.875rem;
      font-weight: 500;
      white-space: nowrap;
    }
    :host(.ok) {
      background: var(--ok-tint);
      color: var(--ok);
    }
    :host(.warn) {
      background: var(--warn-tint);
      color: var(--warn);
    }
    :host(.bad) {
      background: var(--bad-tint);
      color: var(--bad);
    }
  `,
})
export class Tag {
  readonly tone = input<Tone>('neutral');
}
