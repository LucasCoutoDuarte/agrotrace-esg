import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api, errorMessage } from '../core/api';
import { PASSWORD_HINT, newPasswordControl } from '../core/password';
import { Session } from '../core/session';

@Component({
  selector: 'app-account-page',
  imports: [ReactiveFormsModule],
  template: `
    <section class="page">
      <div class="page-head">
        <div>
          <h1>Trocar senha</h1>
          <p class="muted">
            Você entrou como {{ session.user()?.username }}. A troca encerra as sessões abertas em
            outros aparelhos em até 15 minutos.
          </p>
        </div>
      </div>
      <form [formGroup]="form" (ngSubmit)="save()">
        <input
          class="visually-hidden"
          autocomplete="username"
          tabindex="-1"
          aria-hidden="true"
          [value]="session.user()?.username"
          readonly
        />
        <div class="field">
          <label for="currentPassword">Senha atual</label>
          <input
            id="currentPassword"
            type="password"
            formControlName="currentPassword"
            autocomplete="current-password"
          />
          @if (form.controls.currentPassword.touched && form.controls.currentPassword.invalid) {
            <small class="field-error">Informe a senha atual.</small>
          }
        </div>
        <div class="field">
          <label for="newPassword">Nova senha</label>
          <input
            id="newPassword"
            type="password"
            formControlName="newPassword"
            autocomplete="new-password"
            aria-describedby="newPassword-help"
          />
          <small
            id="newPassword-help"
            [class.field-error]="
              form.controls.newPassword.touched && form.controls.newPassword.invalid
            "
            >{{ hint }}</small
          >
        </div>
        <div aria-live="polite">
          @if (error(); as message) {
            <p class="notice bad">{{ message }}</p>
          }
          @if (saved()) {
            <p class="notice ok">Senha trocada</p>
          }
        </div>
        <button class="button" [disabled]="busy()">
          {{ busy() ? 'Salvando…' : 'Trocar senha' }}
        </button>
      </form>
    </section>
  `,
  styles: `
    form {
      display: grid;
      gap: 20px;
      max-width: 24rem;
    }
    .button {
      justify-self: start;
    }
  `,
})
export class AccountPage {
  private readonly api = inject(Api);
  protected readonly session = inject(Session);

  protected readonly hint = PASSWORD_HINT;
  protected readonly form = new FormGroup({
    currentPassword: new FormControl('', { nonNullable: true, validators: Validators.required }),
    newPassword: newPasswordControl(),
  });
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async save(): Promise<void> {
    this.saved.set(false);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { currentPassword, newPassword } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.api.changePassword(currentPassword, newPassword);
      this.form.reset();
      this.saved.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
