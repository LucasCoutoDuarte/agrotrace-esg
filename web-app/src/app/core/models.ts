export type LotStatus = 'IN_CULTIVATION' | 'HARVESTED' | 'INVOICED';
export type NfeStatus = 'AUTHORIZED' | 'CANCELLED' | 'DENIED';
export type EsgRule =
  | 'HASH_CHAIN_INTEGRITY'
  | 'LABOR_ATTESTATION'
  | 'WASTE_DISPOSAL'
  | 'SOIL_CONSERVATION'
  | 'HARVEST_WITH_VALID_NFE';

export type Role = 'ADMIN' | 'OPERATOR';

export interface User {
  username: string;
  role: Role;
  active: boolean;
  createdAt: string;
}

export interface Lot {
  lotId: string;
  propertyName: string;
  carCode: string;
  crop: string;
  season: string;
  status: LotStatus;
  harvestedKg: number | null;
  invoiceAccessKey: string | null;
  version: number;
  lastEventHash: string;
  updatedAt: string;
}

export interface NewLot {
  propertyName: string;
  carCode: string;
  crop: string;
  season: string;
}

export type PayloadValue = string | number | boolean | null;
export type EventPayload = Record<string, PayloadValue>;

export interface LotEvent {
  eventId: string;
  sequenceNumber: number;
  eventType: string;
  payload: EventPayload;
  actorId: string;
  occurredAt: string;
  previousHash: string;
  eventHash: string;
}

export interface Timeline {
  lot: Lot;
  events: LotEvent[];
}

export interface EventReceipt {
  lotId: string;
  version: number;
}

export interface ChainVerification {
  valid: boolean;
  eventsChecked: number;
  firstInvalidSequence: number | null;
  reason: string | null;
}

export interface RuleResult {
  rule: EsgRule;
  satisfied: boolean;
  detail: string;
}

export interface ComplianceReport {
  lotId: string;
  compliant: boolean;
  evaluatedVersion: number;
  lastEventHash: string;
  evaluatedAt: string;
  satisfiedRequirements: RuleResult[];
  pendingRequirements: RuleResult[];
}

export interface Certificate {
  certificateCode: string;
  lotId: string;
  status: 'ACTIVE' | 'REVOKED';
  issuedAt: string;
  verificationHash: string;
  authentic: boolean;
  revokedAt: string | null;
  revokedBy: string | null;
  revocationReason: string | null;
  snapshot: { lot: NewLot; report: ComplianceReport };
}

export interface NfeRecord {
  accessKey: string;
  status: NfeStatus;
  protocol: string | null;
  source: 'SANDBOX' | 'GOVERNMENT';
  validatedAt: string;
}
