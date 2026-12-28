import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Api } from '../core/api';
import { CertificatePage } from './certificate';
import { NfePage } from './nfe';

/** Sem FormGroup, o (ngSubmit) nunca dispara e o navegador recarrega a página. */
describe('formulários de consulta', () => {
  const validateNfe = vi.fn();

  beforeEach(() => {
    validateNfe.mockReset().mockResolvedValue({
      accessKey: '',
      status: 'CANCELLED',
      protocol: null,
      source: 'SANDBOX',
      validatedAt: '2026-01-01T00:00:00Z',
    });
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: Api, useValue: { validateNfe } }],
    });
  });

  it('consulta a NF-e da chave de exemplo e mostra a situação', async () => {
    const fixture = TestBed.createComponent(NfePage);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    element.querySelectorAll<HTMLButtonElement>('button.link')[1].click();
    element.querySelector<HTMLButtonElement>('form button')!.click();
    await fixture.whenStable();

    expect(validateNfe).toHaveBeenCalledWith('51260211222333000181550010000012381123456784');
    expect(element.querySelector('.outcome')!.textContent).toContain('Cancelada');
  });

  it('abre o certificado digitado, em maiúsculas e sem espaços', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(CertificatePage);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const input = element.querySelector<HTMLInputElement>('#code')!;

    input.value = ' agt-2026-abc ';
    input.dispatchEvent(new Event('input'));
    element.querySelector<HTMLButtonElement>('form.search button')!.click();

    expect(navigate).toHaveBeenCalledWith(['/certificados', 'AGT-2026-ABC']);
  });
});
