import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { tap } from 'rxjs';
import { Api } from './api';
import { User } from './models';

/** A sessão vale 15 minutos no servidor e é renovada enquanto o painel está aberto. */
export const RENEW_INTERVAL_MS = 5 * 60 * 1000;

/** Usuário logado. A credencial fica em um cookie que o JavaScript não consegue ler. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly api = inject(Api);
  private readonly router = inject(Router);

  readonly user = signal<User | null>(null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  /** Recupera a sessão ao abrir o painel e passa a renová-la. */
  async start(): Promise<void> {
    setInterval(() => void this.renew(), RENEW_INTERVAL_MS);
    await this.api.session().then(
      (user) => this.user.set(user),
      () => this.user.set(null),
    );
  }

  async login(username: string, password: string): Promise<void> {
    this.user.set(await this.api.login(username, password));
  }

  async logout(): Promise<void> {
    await this.api.logout();
    this.user.set(null);
    await this.router.navigateByUrl('/entrar');
  }

  /** Volta ao login guardando a página atual, para retomar de onde parou. */
  expire(): void {
    if (!this.user()) return;
    this.user.set(null);
    void this.router.navigate(['/entrar'], { queryParams: { voltar: this.router.url } });
  }

  async renew(): Promise<void> {
    if (!this.user()) return;
    try {
      const user = await this.api.session();
      if (user) {
        this.user.set(user);
      } else {
        this.expire();
      }
    } catch {
      // Falha de rede: a próxima renovação ou a próxima chamada decide.
    }
  }
}

export const requireLogin: CanActivateFn = (_route, state) =>
  !!inject(Session).user() ||
  inject(Router).createUrlTree(['/entrar'], { queryParams: { voltar: state.url } });

export const requireAdmin: CanActivateFn = () =>
  inject(Session).isAdmin() || inject(Router).createUrlTree(['/lotes']);

/** Um 401 fora do login significa que a sessão acabou enquanto a página estava aberta. */
export const sessionInterceptor: HttpInterceptorFn = (request, next) => {
  if (request.url === '/api/v1/session') return next(request);
  const session = inject(Session);
  return next(request).pipe(
    tap({
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 401) session.expire();
      },
    }),
  );
};
