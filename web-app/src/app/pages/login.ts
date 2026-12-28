import { Component, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { errorMessage } from '../core/api';
import { EVENT_DEFINITIONS, LOT_CREATED } from '../core/event-definitions';
import { Session } from '../core/session';
import { SoilLayer } from '../shared/soil-layer';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, SoilLayer],
  template: `
    <section class="page">
      <div class="entry">
        <div class="profile" aria-hidden="true">
          @for (type of layers; track type) {
            <div><app-soil-layer [eventType]="type" [sequence]="$index + 1" /></div>
          }
        </div>
        <div>
          <h1>Entrar</h1>
          <p class="muted">Cada etapa registrada na trilha leva o nome de quem entrou.</p>
          <form [formGroup]="form" (ngSubmit)="enter()">
            <div class="field">
              <label for="username">Usuário</label>
              <input
                id="username"
                formControlName="username"
                autocomplete="username"
                autocapitalize="none"
                spellcheck="false"
              />
              @if (form.controls.username.touched && form.controls.username.invalid) {
                <small class="field-error">Informe seu usuário.</small>
              }
            </div>
            <div class="field">
              <label for="password">Senha</label>
              <input
                id="password"
                type="password"
                formControlName="password"
                autocomplete="current-password"
              />
              @if (form.controls.password.touched && form.controls.password.invalid) {
                <small class="field-error">Informe sua senha.</small>
              }
            </div>
            @if (error(); as message) {
              <p class="notice bad" role="alert">{{ message }}</p>
            }
            <button class="button" [disabled]="busy()">
              {{ busy() ? 'Entrando…' : 'Entrar' }}
            </button>
          </form>
          <p class="muted">Não tem acesso ou esqueceu a senha? Fale com o administrador.</p>
        </div>
      </div>
    </section>
  `,
  styles: `
    .entry {
      display: grid;
      grid-template-columns: 144px minmax(0, 24rem);
      gap: 64px;
    }
    .profile {
      display: grid;
      min-height: 32rem;
    }
    .profile div {
      position: relative;
    }
    h1 {
      margin-bottom: 8px;
    }
    form {
      display: grid;
      gap: 20px;
      margin: 32px 0;
    }
    form .button {
      justify-self: start;
    }
    @media (max-width: 40rem) {
      .entry {
        grid-template-columns: 40px minmax(0, 1fr);
        gap: 24px;
      }
    }
  `,
})
export class LoginPage {
  private readonly session = inject(Session);
  private readonly router = inject(Router);

  /** Página que pediu o login. */
  readonly voltar = input<string>();

  protected readonly layers = [...EVENT_DEFINITIONS]
    .reverse()
    .concat(LOT_CREATED)
    .map((d) => d.type);
  protected readonly form = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: Validators.required }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async enter(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { username, password } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.session.login(username, password);
      await this.router.navigateByUrl(this.voltar() ?? '/lotes');
    } catch (error) {
      this.form.controls.password.reset();
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
