import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api, errorMessage } from '../core/api';
import { ROLES } from '../core/labels';
import { Role, User } from '../core/models';
import { PASSWORD_HINT, newPasswordControl } from '../core/password';
import { Session } from '../core/session';

@Component({
  selector: 'app-users-page',
  imports: [DatePipe, ReactiveFormsModule],
  template: `
    <section class="page">
      <div class="page-head">
        <div>
          <h1>Usuários</h1>
          <p class="muted">
            Uma conta desativada não entra mais, e os eventos que ela registrou continuam na trilha.
          </p>
        </div>
      </div>
      <div class="columns">
        <div>
          @if (error(); as message) {
            <p class="notice bad" role="alert">{{ message }}</p>
          }
          @if (users(); as all) {
            <ul>
              @for (user of all; track user.username) {
                <li [class.inactive]="!user.active">
                  <div class="who">
                    <strong>{{ user.username }}</strong>
                    <span class="muted"
                      >{{ roles[user.role] }}, {{ user.active ? 'desde' : 'desativado, criado em' }}
                      {{ user.createdAt | date: 'dd/MM/yyyy' }}</span
                    >
                  </div>
                  @if (user.username !== session.user()?.username) {
                    <div class="row-actions">
                      @if (user.active) {
                        <button
                          class="button secondary"
                          type="button"
                          [disabled]="busy()"
                          (click)="startReset(user.username)"
                        >
                          Redefinir senha
                        </button>
                      }
                      <button
                        class="button secondary"
                        type="button"
                        [disabled]="busy()"
                        (click)="setActive(user, !user.active)"
                      >
                        {{ user.active ? 'Desativar' : 'Reativar' }}
                      </button>
                    </div>
                  } @else {
                    <span class="muted">Você</span>
                  }
                  @if (resetting() === user.username) {
                    <form class="reset" [formGroup]="resetForm" (ngSubmit)="reset(user.username)">
                      <div class="field">
                        <label for="resetPassword">Nova senha de {{ user.username }}</label>
                        <input
                          id="resetPassword"
                          type="password"
                          formControlName="password"
                          autocomplete="new-password"
                          aria-describedby="resetPassword-help"
                        />
                        <small
                          id="resetPassword-help"
                          [class.field-error]="
                            resetForm.controls.password.touched &&
                            resetForm.controls.password.invalid
                          "
                          >{{ hint }}</small
                        >
                      </div>
                      <div class="row-actions">
                        <button class="button" [disabled]="busy()">Salvar senha</button>
                        <button
                          class="button secondary"
                          type="button"
                          (click)="resetting.set(null)"
                        >
                          Cancelar
                        </button>
                      </div>
                    </form>
                  }
                  @if (resetDone() === user.username) {
                    <p class="notice ok reset" role="status">Senha redefinida</p>
                  }
                </li>
              }
            </ul>
          } @else if (!error()) {
            <div class="skeleton" role="status" aria-label="Carregando usuários"></div>
          }
        </div>

        <aside>
          <h2>Criar usuário</h2>
          <form [formGroup]="form" (ngSubmit)="create()">
            <div class="field">
              <label for="newUsername">Usuário</label>
              <input
                id="newUsername"
                formControlName="username"
                autocomplete="off"
                autocapitalize="none"
                spellcheck="false"
                aria-describedby="newUsername-help"
              />
              <small
                id="newUsername-help"
                [class.field-error]="
                  form.controls.username.touched && form.controls.username.invalid
                "
                >Letras minúsculas sem acento, números, ponto ou hífen. Não muda depois.</small
              >
            </div>
            <div class="field">
              <label for="newUserPassword">Senha inicial</label>
              <input
                id="newUserPassword"
                type="password"
                formControlName="password"
                autocomplete="new-password"
                aria-describedby="newUserPassword-help"
              />
              <small
                id="newUserPassword-help"
                [class.field-error]="
                  form.controls.password.touched && form.controls.password.invalid
                "
                >{{ hint }}</small
              >
            </div>
            <div class="field">
              <label for="role">Acesso</label>
              <select id="role" formControlName="role">
                <option value="OPERATOR">Operador</option>
                <option value="ADMIN">Administrador</option>
              </select>
              <small>O administrador também gerencia os usuários.</small>
            </div>
            @if (createError(); as message) {
              <p class="notice bad" role="alert">{{ message }}</p>
            }
            <button class="button" [disabled]="busy()">Criar usuário</button>
          </form>
        </aside>
      </div>
    </section>
  `,
  styles: `
    .columns {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 24rem;
      align-items: start;
      gap: 64px;
    }
    ul {
      list-style: none;
    }
    li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 12px 24px;
      min-height: 80px;
      padding: 16px 0;
      border-top: 1px solid var(--line);
    }
    .who {
      display: grid;
      overflow-wrap: anywhere;
    }
    strong {
      font-size: 1.125rem;
      font-weight: 500;
    }
    .inactive strong {
      color: var(--muted);
    }
    .row-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
    }
    .reset {
      flex-basis: 100%;
    }
    aside {
      padding: 24px;
      border-radius: 12px;
      background: var(--raised);
    }
    form {
      display: grid;
      gap: 20px;
    }
    aside form {
      margin-top: 20px;
    }
    aside .button {
      justify-self: start;
    }
    @media (max-width: 60rem) {
      .columns {
        grid-template-columns: minmax(0, 1fr);
        gap: 40px;
      }
    }
  `,
})
export class UsersPage {
  private readonly api = inject(Api);
  protected readonly session = inject(Session);

  protected readonly roles = ROLES;
  protected readonly hint = PASSWORD_HINT;
  protected readonly users = signal<User[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly createError = signal<string | null>(null);
  protected readonly resetting = signal<string | null>(null);
  protected readonly resetDone = signal<string | null>(null);

  protected readonly form = new FormGroup({
    username: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^[a-z0-9][a-z0-9._-]{2,49}$/)],
    }),
    password: newPasswordControl(),
    role: new FormControl<Role>('OPERATOR', { nonNullable: true }),
  });
  protected readonly resetForm = new FormGroup({ password: newPasswordControl() });

  constructor() {
    void this.run(this.error, async () => this.users.set(await this.api.users()));
  }

  protected async create(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { username, password, role } = this.form.getRawValue();
    await this.run(this.createError, async () => {
      this.replace(await this.api.createUser(username, password, role));
      this.form.reset();
    });
  }

  protected setActive(user: User, active: boolean): Promise<void> {
    this.resetting.set(null);
    return this.run(this.error, async () =>
      this.replace(await this.api.setUserActive(user.username, active)),
    );
  }

  protected startReset(username: string): void {
    this.resetForm.reset();
    this.resetDone.set(null);
    this.resetting.set(username);
  }

  protected async reset(username: string): Promise<void> {
    if (this.resetForm.invalid) {
      this.resetForm.markAllAsTouched();
      return;
    }
    await this.run(this.error, async () => {
      await this.api.resetPassword(username, this.resetForm.getRawValue().password);
      this.resetForm.reset();
      this.resetting.set(null);
      this.resetDone.set(username);
    });
  }

  private replace(user: User): void {
    this.users.update((all) =>
      [...(all ?? []).filter((u) => u.username !== user.username), user].sort((a, b) =>
        a.username < b.username ? -1 : 1,
      ),
    );
  }

  private async run(target: typeof this.error, work: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    target.set(null);
    try {
      await work();
    } catch (error) {
      target.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
