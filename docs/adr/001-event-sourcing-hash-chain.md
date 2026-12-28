# ADR 001: Event Sourcing com hash chain

**Status:** aceito

## Contexto

A trilha do lote serve de prova para terceiros. Uma tabela com o estado atual não mostra o que mudou, quando e por quem, e uma alteração direta no banco passaria despercebida.

## Decisão

- Cada fato do lote é um evento inserido em `event_store`. O estado é reconstruído por replay.
- Cada evento guarda o hash SHA-256 do próprio conteúdo e o do evento anterior. O primeiro aponta para 64 zeros.
- O hash é calculado sobre JSON canônico, porque o JSONB não preserva a formatação original.
- Uma trigger bloqueia `UPDATE`, `DELETE` e `TRUNCATE`. A constraint `UNIQUE (aggregate_id, sequence_number)` resolve gravações simultâneas.
- A projeção `lot_read_model` é atualizada na mesma transação.

## Alternativas consideradas

- **Tabela de auditoria ao lado do estado atual:** mais simples, mas as duas fontes podem divergir.
- **Projeção assíncrona:** escala melhor a leitura, mas a consulta ficaria defasada. O volume por lote é de poucos eventos e não compensa.

## Consequências

- Uma alteração no histórico é detectada e localizada.
- Corrigir um registro exige um novo evento.
- A trigger protege contra erro e uso comum, não contra quem administra o banco. Essa pessoa pode desligá-la, reescrever a cadeia inteira e ajustar a projeção. O `compliance-audit-service` mantém sua própria cópia dos eventos, que não é afetada por essa reescrita, mas hoje nada compara as duas automaticamente.
- Mudar o formato canônico invalidaria os hashes existentes e exigiria uma nova `eventVersion`.
