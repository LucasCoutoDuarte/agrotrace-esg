import { HttpErrorResponse } from '@angular/common/http';
import { errorMessage } from './api';

describe('errorMessage', () => {
  const failure = (status: number, error: unknown) =>
    errorMessage(new HttpErrorResponse({ status, error }));

  it('usa o detalhe enviado pelo serviço', () => {
    expect(failure(422, { detail: 'A colheita do lote já foi registrada' })).toBe(
      'A colheita do lote já foi registrada.',
    );
  });

  it('orienta a atualizar a página em caso de conflito', () => {
    expect(failure(409, { detail: 'Versão esperada 1, versão atual 2' })).toContain(
      'Atualize a página',
    );
  });

  it('lista os campos inválidos', () => {
    expect(
      failure(400, { detail: 'Invalid request', errors: ['lot.crop não deve estar em branco'] }),
    ).toContain('lot.crop');
  });

  it('não expõe detalhes de falhas internas', () => {
    expect(failure(500, { detail: 'NullPointerException' })).not.toContain('NullPointer');
  });
});
