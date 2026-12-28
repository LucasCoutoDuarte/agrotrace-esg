import { breakReason, groupKey, ruleDetail } from './format';

describe('formatos', () => {
  it('explica a ruptura sem nomes de campos', () => {
    expect(breakReason('event_hash não corresponde ao conteúdo do evento')).toBe(
      'O hash não corresponde ao conteúdo do evento',
    );
  });

  it('separa a chave da NF-e em onze blocos', () => {
    expect(groupKey('51260211222333000181550010000012311123456783')).toBe(
      '5126 0211 2223 3300 0181 5500 1000 0012 3111 2345 6783',
    );
  });

  it('não repete o título no detalhe da regra', () => {
    const detail = 'Resíduos separados e destinados: Embalagens de defensivos';
    expect(ruleDetail({ rule: 'WASTE_DISPOSAL', detail })).toBe('Embalagens de defensivos');
  });

  it('mostra datas e chaves de forma legível', () => {
    expect(
      ruleDetail({ rule: 'LABOR_ATTESTATION', detail: 'Atestado válido até 2027-12-31' }),
    ).toBe('Atestado válido até 31/12/2027');
    expect(
      ruleDetail({
        rule: 'HARVEST_WITH_VALID_NFE',
        detail: 'NF-e 51260211222333000181550010000012311123456783 autorizada',
      }),
    ).toBe('NF-e 5126…6783 autorizada');
  });
});
