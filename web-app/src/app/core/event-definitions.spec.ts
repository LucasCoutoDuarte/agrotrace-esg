import { describePayload } from './event-definitions';

describe('describePayload', () => {
  it('formata datas, números e booleanos na ordem do formulário', () => {
    const facts = describePayload('HarvestRecorded', {
      harvestedOn: '2026-02-10',
      quantityKg: 48000.5,
    });

    expect(facts).toEqual([
      { label: 'Quantidade em kg', value: '48.000,5' },
      { label: 'Colhido em', value: '10/02/2026' },
    ]);
  });

  it('omite campos opcionais não informados', () => {
    const facts = describePayload('SoilManagementRecorded', {
      technique: 'Calagem',
      inputsUsed: null,
      performedOn: '2025-09-10',
    });

    expect(facts.map((fact) => fact.label)).toEqual(['Técnica', 'Realizado em']);
  });
});
