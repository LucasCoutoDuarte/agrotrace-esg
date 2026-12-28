import { EsgRule, LotStatus, NfeStatus, Role } from './models';

export type Tone = 'ok' | 'warn' | 'bad' | 'neutral';

export const ROLES: Record<Role, string> = {
  ADMIN: 'Administrador',
  OPERATOR: 'Operador',
};

export const LOT_STATUS: Record<LotStatus, string> = {
  IN_CULTIVATION: 'Em cultivo',
  HARVESTED: 'Colhido',
  INVOICED: 'Com NF-e vinculada',
};

export const NFE_STATUS: Record<NfeStatus, { label: string; tone: Tone }> = {
  AUTHORIZED: { label: 'Autorizada', tone: 'ok' },
  CANCELLED: { label: 'Cancelada', tone: 'bad' },
  DENIED: { label: 'Denegada', tone: 'bad' },
};

export const ESG_RULES: Record<EsgRule, string> = {
  HASH_CHAIN_INTEGRITY: 'Trilha de eventos íntegra',
  LABOR_ATTESTATION: 'Atestado trabalhista válido',
  WASTE_DISPOSAL: 'Resíduos separados e destinados',
  SOIL_CONSERVATION: 'Prática de conservação do solo',
  HARVEST_WITH_VALID_NFE: 'Colheita com NF-e autorizada',
};
