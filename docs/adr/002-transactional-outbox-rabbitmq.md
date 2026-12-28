# ADR 002: Transactional Outbox com RabbitMQ

**Status:** aceito

## Contexto

Gravar no PostgreSQL e publicar no RabbitMQ são duas operações sem transação comum. Se a publicação falha depois do commit, o serviço de conformidade nunca recebe o evento.

## Decisão

- O evento é gravado em `outbox_events` na mesma transação dos dados. Um job lê os pendentes a cada segundo e publica no exchange `agrotrace.events`.
- A linha só é marcada como publicada depois do `ack` do broker e se a mensagem não foi devolvida por falta de fila.
- Na primeira falha o job interrompe o lote e tenta de novo no ciclo seguinte.
- O consumidor registra cada `event_id` em `processed_events`, na mesma transação do efeito.
- Mensagens que falham cinco vezes vão para a fila `compliance.dead-letter`.
- `traceability-service` e `fiscal-integration-service` têm cada um o seu outbox. O código é duplicado de propósito: compartilhá-lo criaria uma dependência de JPA e AMQP no módulo de contratos.

## Alternativas consideradas

- **Publicar direto após o commit:** perde eventos se o processo cair entre as duas operações.
- **Change Data Capture:** dispensa o job, mas acrescenta infraestrutura fora do escopo.

## Consequências

- A entrega é "pelo menos uma vez". Duplicatas são esperadas e tratadas.
- Com mais de uma instância, a ordem não é garantida. O consumidor aceita qualquer ordem e a avaliação acusa lacunas na cadeia.
- Se o `compliance-audit-service` nunca subiu, os eventos esperam no outbox até a fila existir.
- Um evento que o broker sempre recuse impede o envio dos seguintes. `attempts` e `last_error` mostram o caso.
- As linhas já publicadas não são removidas; uma rotina de limpeza seria necessária em produção.
