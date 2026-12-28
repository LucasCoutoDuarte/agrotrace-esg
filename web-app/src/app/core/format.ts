import { ESG_RULES } from './labels';
import { RuleResult } from './models';

/** Chave da NF-e em blocos de quatro dígitos, como no DANFE. */
export function groupKey(accessKey: string): string {
  return accessKey.replace(/(\d{4})(?=\d)/g, '$1 ');
}

/** Detalhe da regra sem repetir o título, com datas no formato brasileiro e a chave da NF-e abreviada. */
export function ruleDetail({ rule, detail }: Pick<RuleResult, 'rule' | 'detail'>): string {
  const title = `${ESG_RULES[rule]}: `;
  return (detail.startsWith(title) ? detail.slice(title.length) : detail)
    .replace(/(\d{4})-(\d{2})-(\d{2})/g, '$3/$2/$1')
    .replace(/\b(\d{4})\d{36}(\d{4})\b/g, '$1…$2')
    .replace(/\b1 eventos\b/, '1 evento');
}

/** Motivo da ruptura sem os nomes internos dos campos. */
export function breakReason(reason: string | null): string {
  return (reason ?? '').replace('previous_hash', 'O hash anterior').replace('event_hash', 'O hash');
}
