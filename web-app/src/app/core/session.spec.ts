import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Component } from '@angular/core';
import { Api } from './api';
import { User } from './models';
import { Session, requireAdmin, requireLogin, sessionInterceptor } from './session';

@Component({ template: '' })
class Blank {}

describe('Session', () => {
  const ana: User = { username: 'ana', role: 'OPERATOR', active: true, createdAt: '' };
  let http: HttpTestingController;
  let session: Session;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([sessionInterceptor])),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'entrar', component: Blank },
          { path: 'lotes', component: Blank, canActivate: [requireLogin] },
          { path: 'usuarios', component: Blank, canActivate: [requireLogin, requireAdmin] },
        ]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    session = TestBed.inject(Session);
    router = TestBed.inject(Router);
  });

  it('sem login, leva para a entrada guardando a página pedida', async () => {
    await router.navigateByUrl('/lotes');

    expect(router.url).toBe('/entrar?voltar=%2Flotes');
  });

  it('só administradores abrem a tela de usuários', async () => {
    session.user.set(ana);
    await router.navigateByUrl('/usuarios');
    expect(router.url).toBe('/lotes');

    session.user.set({ ...ana, role: 'ADMIN' });
    await router.navigateByUrl('/usuarios');
    expect(router.url).toBe('/usuarios');
  });

  it('volta para a entrada quando a sessão expira no meio do uso', async () => {
    session.user.set(ana);
    await router.navigateByUrl('/lotes');

    const lots = TestBed.inject(Api).lots();
    http.expectOne('/api/v1/lots').flush(null, { status: 401, statusText: 'Unauthorized' });
    await expect(lots).rejects.toBeTruthy();

    await vi.waitFor(() => expect(router.url).toBe('/entrar?voltar=%2Flotes'));
    expect(session.user()).toBeNull();
  });

  it('falha de rede na renovação não encerra a sessão; conta desativada encerra', async () => {
    session.user.set(ana);
    const failed = session.renew();
    http.expectOne('/api/v1/session').error(new ProgressEvent('error'));
    await failed;
    expect(session.user()).toEqual(ana);

    const ended = session.renew();
    http.expectOne('/api/v1/session').flush(null, { status: 204, statusText: 'No Content' });
    await ended;
    expect(session.user()).toBeNull();
  });

  it('senha errada mostra o erro sem trocar de página', async () => {
    const login = session.login('ana', 'errada');
    http
      .expectOne('/api/v1/session')
      .flush({ detail: 'Usuário ou senha incorretos' }, { status: 401, statusText: '' });

    await expect(login).rejects.toBeTruthy();
    expect(session.user()).toBeNull();
    expect(router.url).toBe('/');
  });
});
