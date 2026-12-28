# AgroTrace ESG

Plataforma de rastreabilidade da produção rural, do manejo do solo à colheita. Cada etapa do lote vira um evento imutável, a conformidade trabalhista e ambiental é avaliada por regras fixas e o lote aprovado recebe um certificado verificável.

Java 21 · Spring Boot 3.5 · PostgreSQL 16 · RabbitMQ 3 · Flyway · Maven multi-módulo

## O problema

Compradores, bancos e certificadoras pedem provas de que a produção respeita o solo, destina corretamente as embalagens de defensivos e não usa trabalho infantil ou análogo à escravidão. Na propriedade, essas provas costumam ficar em planilhas, recibos e cadernos, que podem ser alterados depois sem deixar rastro.

O que muda na operação:

- **Registro no momento do fato.** Manejo, práticas conservacionistas, resíduos, atestados, colheita e NF-e entram na mesma trilha do lote.
- **Histórico que acusa alteração.** Mudar um registro antigo quebra a cadeia de hashes, e a API aponta em qual evento.
- **Pendências explícitas.** A avaliação lista o que falta para certificar o lote.
- **Certificado conferível.** Quem recebe o código consulta a situação e o conteúdo que foi avaliado.

## Arquitetura

```mermaid
flowchart LR
    client([Cliente da API])

    subgraph trace[traceability-service :8081]
        lot[Agregado ProductionLot]
        relayT[Publicador do outbox]
    end
    subgraph fiscal[fiscal-integration-service :8083]
        nfe[Validação de NF-e]
        relayF[Publicador do outbox]
    end
    subgraph comp[compliance-audit-service :8082]
        consumer[Consumidor idempotente]
        rules[Motor de regras ESG]
    end
    subgraph pg[PostgreSQL 16]
        dbT[(schema traceability<br/>event_store, lot_read_model, outbox_events)]
        dbF[(schema fiscal<br/>nfe_records, outbox_events)]
        dbC[(schema compliance<br/>lot_events, processed_events, certificates)]
    end
    mq{{RabbitMQ<br/>agrotrace.events}}
    gov[Gateway NF-e<br/>sandbox ou HTTP]

    client --> lot
    client --> nfe
    client --> rules
    lot --> dbT
    dbT --> relayT --> mq
    nfe --> gov
    nfe --> dbF
    dbF --> relayF --> mq
    mq --> consumer --> dbC
    dbC --> rules
```

| Módulo | Responsabilidade |
|--------|------------------|
| `shared-contracts` | Eventos versionados, JSON canônico e verificação da cadeia SHA-256 |
| `traceability-service` | Event store, agregado do lote, projeção de leitura e outbox |
| `compliance-audit-service` | Consumo dos eventos, regras ESG e certificados |
| `fiscal-integration-service` | Validação da chave de acesso e consulta da NF-e |

## Como executar

Requisito: Docker com Compose v2.

```bash
cp .env.example .env    # preencha todas as senhas antes de subir
docker compose up --build --wait
```

| Serviço | Swagger UI |
|---------|------------|
| traceability-service | http://localhost:8081/swagger-ui.html |
| compliance-audit-service | http://localhost:8082/swagger-ui.html |
| fiscal-integration-service | http://localhost:8083/swagger-ui.html |

### Fluxo ponta a ponta

Os comandos são para bash (no Windows, use o Git Bash). A chave de NF-e é fictícia.

```bash
JSON='Content-Type: application/json'
NFE=51260211222333000181550010000012311123456783

# 1. Criar o lote
LOT=$(curl -s localhost:8081/api/v1/lots -H "$JSON" -d '{
  "actorId": "ana.souza",
  "lot": {
    "propertyName": "Fazenda Boa Vista",
    "carCode": "MT-5107925-A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1A1",
    "crop": "Soja",
    "season": "2025/2026"
  }}' | sed -E 's/.*"lotId":"([^"]+)".*/\1/')

# 2. Registrar as etapas da safra
registrar() {
  curl -s localhost:8081/api/v1/lots/$LOT/events -H "$JSON" \
    -d "{\"actorId\":\"ana.souza\",\"eventType\":\"$1\",\"payload\":$2}"; echo
}
registrar SoilManagementRecorded '{"technique":"Calagem","inputsUsed":"2 t/ha","performedOn":"2025-09-10"}'
registrar ConservationPracticeRecorded '{"practice":"Plantio direto","areaHectares":120.5,"performedOn":"2025-10-01"}'
registrar WasteDisposalRecorded '{"wasteType":"Embalagens de defensivos","segregated":true,"destination":"Central inpEV","receiptCode":"INP-1029","disposedOn":"2025-12-05"}'
registrar LaborComplianceAttested '{"noChildLabor":true,"noSlaveLikeLabor":true,"attestedBy":"Auditoria independente","attestedOn":"2025-11-01","validUntil":"2099-12-31"}'
registrar HarvestRecorded '{"quantityKg":48000,"harvestedOn":"2026-02-10"}'
registrar FiscalInvoiceLinked "{\"accessKey\":\"$NFE\"}"

# 3. Avaliar antes de validar a NF-e: a nota aparece como pendente
sleep 3    # tempo para os eventos chegarem pelo RabbitMQ
curl -s -X POST localhost:8082/api/v1/compliance/lots/$LOT/evaluate; echo

# 4. Validar a NF-e e emitir o certificado
curl -s localhost:8083/api/v1/fiscal/nfe/validate -H "$JSON" -d "{\"accessKey\":\"$NFE\"}"; echo
sleep 3
CERT=$(curl -s -X POST localhost:8082/api/v1/compliance/lots/$LOT/certificate \
  | sed -E 's/.*"certificateCode":"([^"]+)".*/\1/')

# 5. Conferir o certificado, a trilha e a integridade
curl -s localhost:8082/api/v1/compliance/certificates/$CERT; echo
curl -s localhost:8081/api/v1/lots/$LOT/timeline; echo
curl -s localhost:8081/api/v1/lots/$LOT/verify-integrity; echo
```

No modo sandbox, o último dígito do número da nota define a resposta: `8` é cancelada, `9` é denegada e os demais são autorizadas.

| Situação | Chave fictícia |
|----------|----------------|
| Autorizada | `51260211222333000181550010000012311123456783` |
| Cancelada | `51260211222333000181550010000012381123456784` |
| Denegada | `51260211222333000181550010000012391123456781` |

### Endpoints

| Método e rota | Descrição |
|---------------|-----------|
| `POST /api/v1/lots` | Cria o lote |
| `POST /api/v1/lots/{lotId}/events` | Registra um evento; `expectedVersion` é opcional |
| `GET /api/v1/lots/{lotId}/timeline` | Estado atual e trilha completa |
| `GET /api/v1/lots/{lotId}/verify-integrity` | Recalcula a cadeia de hashes |
| `POST /api/v1/compliance/lots/{lotId}/evaluate` | Avalia as cinco regras ESG |
| `POST /api/v1/compliance/lots/{lotId}/certificate` | Emite o certificado ou responde 422 com as pendências |
| `GET /api/v1/compliance/certificates/{certificateCode}` | Consulta o certificado e confere seu hash |
| `POST /api/v1/compliance/certificates/{certificateCode}/revoke` | Revoga o certificado |
| `POST /api/v1/fiscal/nfe/validate` | Valida a NF-e e publica o resultado |
| `GET /api/v1/fiscal/nfe/{accessKey}` | Última situação conhecida da NF-e |

## Testes

Requisito: JDK 21.

```bash
./mvnw clean test
```

Os testes de integração rodam no H2 e, quando possível, também no PostgreSQL 16. Com Docker ativo, o Testcontainers cria o banco. Sem Docker, dá para apontar para um servidor descartável com `TEST_POSTGRES_URL`, `TEST_POSTGRES_USER` e `TEST_POSTGRES_PASSWORD`. Se nenhum dos dois existir, os testes de PostgreSQL aparecem como ignorados.

## Segurança

- **Um usuário de banco por serviço**, sem privilégios de administração e com acesso só ao próprio schema.
- **Corpo de requisição limitado a 64 KB**, inclusive em envios sem `Content-Length`.
- **Senhas obrigatórias e fora do repositório.** O Compose não sobe com alguma em branco.
- **Token da NF-e só trafega por HTTPS**, exceto em `localhost`.
- **Containers** sem root, sem capabilities e com sistema de arquivos somente leitura nos três serviços.
- **Dependências** com correções fixadas no `pom.xml` onde o Spring Boot 3.5 ainda não as traz.

## Principais tasks

| Task | Resumo |
|------|--------|
| Event store imutável | Hash chain SHA-256 e trigger que bloqueia `UPDATE`, `DELETE` e `TRUNCATE` |
| Agregado por replay | Estado do lote reconstruído só a partir dos eventos |
| Concorrência otimista | Constraint única por posição; o perdedor recebe 409 |
| Transactional Outbox | Evento gravado com os dados e publicado após confirmação do broker |
| Consumo idempotente | Reentrega e entrega fora de ordem não alteram o resultado |
| Motor de regras ESG | Função pura que lista exatamente as pendências |
| Gateway de NF-e | Módulo 11, sandbox, retry, timeout e circuit breaker |

Arquivos, decisões e testes de cada uma: [mapa das principais tasks](docs/TASKS_AND_CHALLENGES.md#mapa-das-principais-tasks).

## Principais dificuldades superadas

- **O JSONB reordena as chaves**, e o hash recalculado deixava de bater. A solução foi calcular o hash sobre JSON canônico.
- **O PostgreSQL guarda microssegundos** e o `Instant` do Java é mais preciso. O instante é truncado antes do hash.
- **O RabbitMQ confirma mensagens sem destino.** Se nenhuma fila existe, o evento some com um `ack`. O publicador trata esse retorno como falha.
- **A cadeia não percebe a perda do último evento.** A verificação também compara o fim da cadeia com a projeção.

Sintoma, causa, solução e lição de cada caso: [principais dificuldades](docs/TASKS_AND_CHALLENGES.md#principais-dificuldades-na-criação).

## Decisões de arquitetura

- [ADR 001: Event Sourcing com hash chain](docs/adr/001-event-sourcing-hash-chain.md)
- [ADR 002: Transactional Outbox com RabbitMQ](docs/adr/002-transactional-outbox-rabbitmq.md)
- [ADR 003: Adapter de NF-e com sandbox](docs/adr/003-nfe-adapter-sandbox-strategy.md)

## Limites conhecidos

- O `actorId` é informado pelo cliente e não é verificado.
- As APIs não têm autenticação nem limite de requisições. O Compose publica as portas só em `127.0.0.1`; não as exponha à rede sem um gateway com autenticação na frente.
- O modo `government` fala com uma API HTTP/JSON intermediária. Os webservices da SEFAZ usam SOAP e certificado A1/A3 e exigiriam outro adapter.
- O certificado não é revogado automaticamente se a NF-e for cancelada depois da emissão.
