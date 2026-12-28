import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'agrotrace.actor';

/** Nome gravado como autor dos eventos. A API não tem login, então ele é apenas declarado pelo usuário. */
@Injectable({ providedIn: 'root' })
export class Actor {
  readonly name = signal(localStorage.getItem(STORAGE_KEY) ?? '');

  remember(name: string): void {
    this.name.set(name);
    localStorage.setItem(STORAGE_KEY, name);
  }
}
