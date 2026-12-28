import { EventPayload, PayloadValue } from './models';

export interface EventField {
  key: string;
  label: string;
  type: 'text' | 'date' | 'number' | 'boolean';
  example: PayloadValue;
  optional?: boolean;
  hint?: string;
  maxLength?: number;
  pattern?: string;
  /** Datas de fatos já ocorridos não podem estar no futuro. */
  allowFuture?: boolean;
}

export interface EventDefinition {
  type: string;
  label: string;
  fields: EventField[];
}

/** Espelha os contratos de `shared-contracts`. O lote é criado por uma rota própria, por isso LotCreated é à parte. */
export const LOT_CREATED: EventDefinition = {
  type: 'LotCreated',
  label: 'Lote criado',
  fields: [
    {
      key: 'propertyName',
      label: 'Propriedade',
      type: 'text',
      maxLength: 200,
      example: 'Fazenda Boa Vista',
    },
    {
      key: 'carCode',
      label: 'Código do CAR',
      type: 'text',
      pattern: '[A-Z]{2}-\\d{7}-[0-9A-F]{32}',
      hint: 'UF, código do município e 32 caracteres: MT-5107925-A1A1…',
      example: 'MT-5107925-A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1',
    },
    { key: 'crop', label: 'Cultura', type: 'text', maxLength: 80, example: 'Soja' },
    { key: 'season', label: 'Safra', type: 'text', maxLength: 20, example: '2025/2026' },
  ],
};

export const EVENT_DEFINITIONS: EventDefinition[] = [
  {
    type: 'SoilManagementRecorded',
    label: 'Manejo do solo',
    fields: [
      {
        key: 'technique',
        label: 'Técnica',
        type: 'text',
        maxLength: 200,
        example: 'Correção com calcário',
      },
      {
        key: 'inputsUsed',
        label: 'Insumos usados',
        type: 'text',
        maxLength: 500,
        optional: true,
        example: '2 t/ha',
      },
      { key: 'performedOn', label: 'Realizado em', type: 'date', example: '2025-09-10' },
    ],
  },
  {
    type: 'ConservationPracticeRecorded',
    label: 'Prática de conservação',
    fields: [
      {
        key: 'practice',
        label: 'Prática',
        type: 'text',
        maxLength: 200,
        example: 'Plantio direto',
      },
      { key: 'areaHectares', label: 'Área em hectares', type: 'number', example: 120.5 },
      { key: 'performedOn', label: 'Realizada em', type: 'date', example: '2025-10-01' },
    ],
  },
  {
    type: 'WasteDisposalRecorded',
    label: 'Destinação de resíduos',
    fields: [
      {
        key: 'wasteType',
        label: 'Tipo de resíduo',
        type: 'text',
        maxLength: 100,
        example: 'Embalagens de defensivos',
      },
      {
        key: 'destination',
        label: 'Destino',
        type: 'text',
        maxLength: 200,
        example: 'Central de recebimento inpEV',
      },
      {
        key: 'receiptCode',
        label: 'Comprovante',
        type: 'text',
        maxLength: 100,
        example: 'INP-1029',
      },
      { key: 'disposedOn', label: 'Entregue em', type: 'date', example: '2025-12-05' },
      { key: 'segregated', label: 'Resíduo separado na origem', type: 'boolean', example: true },
    ],
  },
  {
    type: 'LaborComplianceAttested',
    label: 'Atestado trabalhista',
    fields: [
      {
        key: 'attestedBy',
        label: 'Atestado por',
        type: 'text',
        maxLength: 200,
        example: 'Auditoria independente',
      },
      { key: 'attestedOn', label: 'Emitido em', type: 'date', example: '2025-11-01' },
      {
        key: 'validUntil',
        label: 'Válido até',
        type: 'date',
        allowFuture: true,
        example: '2027-12-31',
      },
      { key: 'noChildLabor', label: 'Sem trabalho infantil', type: 'boolean', example: true },
      {
        key: 'noSlaveLikeLabor',
        label: 'Sem trabalho análogo à escravidão',
        type: 'boolean',
        example: true,
      },
    ],
  },
  {
    type: 'HarvestRecorded',
    label: 'Colheita',
    fields: [
      { key: 'quantityKg', label: 'Quantidade em kg', type: 'number', example: 48000 },
      { key: 'harvestedOn', label: 'Colhido em', type: 'date', example: '2026-02-10' },
    ],
  },
  {
    type: 'FiscalInvoiceLinked',
    label: 'Vínculo de NF-e',
    fields: [
      {
        key: 'accessKey',
        label: 'Chave de acesso',
        type: 'text',
        pattern: '\\d{44}',
        hint: '44 dígitos, sem espaços',
        example: '51260211222333000181550010000012311123456783',
      },
    ],
  },
];

export function definitionOf(type: string): EventDefinition | undefined {
  return [LOT_CREATED, ...EVENT_DEFINITIONS].find((definition) => definition.type === type);
}

/** Campos na ordem e com os rótulos do formulário, prontos para exibição. */
export function describePayload(
  type: string,
  payload: EventPayload,
): { label: string; value: string }[] {
  return (definitionOf(type)?.fields ?? [])
    .filter((field) => payload[field.key] !== null && payload[field.key] !== undefined)
    .map((field) => ({ label: field.label, value: formatValue(field, payload[field.key]) }));
}

function formatValue(field: EventField, value: PayloadValue): string {
  switch (field.type) {
    case 'boolean':
      return value ? 'Sim' : 'Não';
    case 'number':
      return Number(value).toLocaleString('pt-BR');
    case 'date':
      return String(value).split('-').reverse().join('/');
    default:
      return String(value);
  }
}
