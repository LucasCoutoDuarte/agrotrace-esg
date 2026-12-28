# AgroTrace ESG

[![CI](https://github.com/LucasCoutoDuarte/agrotrace-esg/actions/workflows/ci.yml/badge.svg)](https://github.com/LucasCoutoDuarte/agrotrace-esg/actions/workflows/ci.yml)

**Um lote de soja saiu da fazenda. Como provar que ele foi produzido sem trabalho infantil, com o solo conservado e os resíduos no lugar certo?**

O AgroTrace ESG registra cada etapa da safra em uma trilha que acusa qualquer alteração, avalia o lote por regras ambientais e trabalhistas e emite um certificado que qualquer pessoa com o código pode conferir.

![Trilha do lote desenhada como um perfil de solo, com uma camada por evento, ao lado dos cinco requisitos ESG atendidos](docs/images/trilha-do-lote.png)

**Back-end:** Java 21, Spring Boot 3.5, PostgreSQL 16, RabbitMQ 3, Flyway<br>
**Front-end:** Angular 22, TypeScript<br>
**Qualidade e entrega:** JUnit, Testcontainers, Vitest, Docker Compose, GitHub Actions

[Finalidade](#para-que-serve) · [Telas](#a-plataforma-em-uso) · [Arquitetura](#arquitetura) · [Instalação](#instalação) · [Como usar](#como-usar) · [Destaques técnicos](#destaques-técnicos)

## Para que serve

Compradores, bancos e certificadoras pedem provas de que a produção rural respeita o ambiente e as pessoas. Na propriedade, essas provas costumam ficar em planilhas, recibos e cadernos, que podem ser alterados depois sem deixar rastro.

| Quem | O que ganha |
|------|-------------|
| Produtor ou cooperativa | Registra manejo, resíduos, atestados, colheita e NF-e em um só lugar e vê o que falta para certificar |
| Auditor | Confere a trilha inteira e descobre em qual evento um registro foi alterado |
| Comprador ou banco | Consulta o código do certificado e vê se ele é válido e o que foi avaliado |

Para receber o certificado, o lote precisa atender a cinco requisitos:

1. Trilha de eventos íntegra.
2. Atestado trabalhista válido, sem trabalho infantil nem análogo à escravidão.
3. Resíduos separados e destinados.
4. Prática de conservação do solo registrada.
5. Colheita com NF-e autorizada.

> Este é um projeto de portfólio. Os dados das telas são fictícios, a NF-e responde em modo simulado e o certificado não tem valor legal.

## A plataforma em uso

O painel mostra a trilha como um **perfil de solo**, o corte que o agrônomo abre no campo: cada evento é uma camada, apoiada no hash da camada de baixo.

### Um registro alterado não passa despercebido

Nesta tela, a colheita foi mudada de 48.000 para 58.000 kg direto no banco, com a proteção da tabela desligada, como faria um administrador mal-intencionado. A verificação recalculou os hashes, apontou o evento e a camada apareceu deslocada, com uma fenda.

![Camada da colheita deslocada e com uma fenda, no evento em que a cadeia se rompe](docs/images/adulteracao-detectada.png)

### Todos os lotes em uma lista

![Lista de lotes com cultura, situação, colheita e número de eventos](docs/images/lotes.png)

### Certificado conferível pelo código

A trama do topo é desenhada a partir do hash de verificação, então certificados diferentes têm desenhos diferentes. Se o certificado é revogado, ela perde a cor.

<img src="docs/images/certificado.png" alt="Certificado válido com os requisitos atendidos e o hash de verificação" width="720">

## Arquitetura

Três microsserviços, cada um com seu schema e seu usuário no PostgreSQL. Eles trocam eventos pelo RabbitMQ e não leem o banco um do outro.

```mermaid
flowchart LR
    user([Usuário]) --> web[Painel Angular<br/>nginx :8080]

    web --> trace[traceability-service<br/>trilha do lote]
    web --> comp[compliance-audit-service<br/>regras ESG e certificados]
    web --> fiscal[fiscal-integration-service<br/>validação de NF-e]

    trace --> dbT[(schema<br/>traceability)]
    comp --> dbC[(schema<br/>compliance)]
    fiscal --> dbF[(schema<br/>fiscal)]
    fiscal --> gov[Gateway NF-e<br/>sandbox ou HTTPS]

    trace -- eventos do lote --> mq{{RabbitMQ}}
    fiscal -- situação da NF-e --> mq
    mq --> comp
```

### Como a trilha acusa alterações

Cada evento guarda o hash do anterior. Mudar um registro antigo muda o hash dele, que deixa de bater com o que foi gravado.

```mermaid
flowchart LR
    A["Lote criado<br/>anterior: 0000…<br/>hash: b99f…"] --> B["Manejo do solo<br/>anterior: b99f…<br/>hash: 8a18…"]
    B --> C["Conservação<br/>anterior: 8a18…<br/>hash: 6fc4…"]
    C --> D["Próximo evento<br/>anterior: 6fc4…"]
```

### Do registro ao certificado

```mermaid
sequenceDiagram
    actor U as Usuário
    participant T as traceability
    participant F as fiscal
    participant Q as RabbitMQ
    participant C as compliance

    U->>T: Registra uma etapa da safra
    T->>T: Grava evento e outbox na mesma transação
    T-->>U: Evento aceito
    T->>Q: Publica e espera a confirmação
    Q->>C: Entrega o evento
    C->>C: Ignora repetidos e confere o hash
    U->>F: Consulta a NF-e
    F->>Q: Publica a situação da nota
    Q->>C: Entrega a situação
    U->>C: Pede o certificado
    alt Cinco requisitos atendidos
        C-->>U: Certificado com código e hash
    else Falta algum
        C-->>U: Lista de pendências
    end
```

| Módulo | Responsabilidade |
|--------|------------------|
| [`web-app`](web-app) | Painel em Angular: lotes, trilha, conformidade, NF-e e certificados |
| [`traceability-service`](traceability-service) | Event store, agregado do lote, projeção de leitura e outbox |
| [`compliance-audit-service`](compliance-audit-service) | Consumo dos eventos, regras ESG e certificados |
| [`fiscal-integration-service`](fiscal-integration-service) | Validação da chave de acesso e consulta da NF-e |
| [`shared-contracts`](shared-contracts) | Eventos versionados, JSON canônico e verificação da cadeia SHA-256 |

## Instalação

Requisitos: Git e Docker com Compose v2.

**1. Baixe o projeto**

```bash
git clone https://github.com/LucasCoutoDuarte/agrotrace-esg.git
cd agrotrace-esg
```

**2. Crie o `.env` com senhas aleatórias**

Linux, macOS ou Git Bash:

```bash
while IFS= read -r linha; do
  case "$linha" in *PASSWORD=) linha="$linha$(openssl rand -hex 24)" ;; esac
  echo "$linha"
done < .env.example > .env
```

PowerShell:

```powershell
Get-Content .env.example -Encoding UTF8 | ForEach-Object { if ($_ -match 'PASSWORD=$') { $_ + [guid]::NewGuid().ToString('N') } else { $_ } } | Set-Content .env -Encoding ASCII
```

**3. Suba tudo**

```bash
docker compose up --build --wait
```

Abra **http://localhost:8080**. Para parar, use `docker compose down`; com `--volumes`, os dados também são apagados.

| Endereço | O que é |
|----------|---------|
| http://localhost:8080 | Painel |
| http://localhost:8081/swagger-ui.html | API de rastreabilidade |
| http://localhost:8082/swagger-ui.html | API de conformidade |
| http://localhost:8083/swagger-ui.html | API fiscal |

## Como usar

O botão **Preencher com exemplo** completa qualquer formulário, então dá para percorrer o fluxo em poucos minutos.

1. Em **Lotes**, clique em **Criar lote** e informe propriedade, CAR, cultura e safra.
2. Na página do lote, escolha a **Etapa** e registre as seis: manejo do solo, prática de conservação, destinação de resíduos, atestado trabalhista, colheita e vínculo de NF-e.
3. Acompanhe **Conformidade ESG**. Neste ponto, só a NF-e fica pendente.
4. Clique em **Consultar situação da NF-e**. O quinto requisito é atendido.
5. Clique em **Emitir certificado** e abra o código gerado.
6. Volte ao lote e use **Verificar integridade** para recalcular a cadeia de hashes.

No modo sandbox, o último dígito do número da nota define a resposta: `8` é cancelada, `9` é denegada e os demais são autorizadas.

| Situação | Chave fictícia |
|----------|----------------|
| Autorizada | `51260211222333000181550010000012311123456783` |
| Cancelada | `51260211222333000181550010000012381123456784` |
| Denegada | `51260211222333000181550010000012391123456781` |

<details>
<summary><strong>O mesmo fluxo pela API, com curl</strong></summary>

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

</details>

<details>
<summary><strong>Endpoints</strong></summary>

| Método e rota | Descrição |
|---------------|-----------|
| `GET /api/v1/lots` | Os 100 lotes alterados mais recentemente |
| `POST /api/v1/lots` | Cria o lote |
| `POST /api/v1/lots/{lotId}/events` | Registra um evento; `expectedVersion` é opcional |
| `GET /api/v1/lots/{lotId}/timeline` | Estado atual e trilha completa |
| `GET /api/v1/lots/{lotId}/verify-integrity` | Recalcula a cadeia de hashes |
| `POST /api/v1/compliance/lots/{lotId}/evaluate` | Avalia as cinco regras ESG |
| `POST /api/v1/compliance/lots/{lotId}/certificate` | Emite o certificado ou responde 422 com as pendências |
| `GET /api/v1/compliance/lots/{lotId}/certificates` | Certificados do lote, do mais novo ao mais antigo |
| `GET /api/v1/compliance/certificates/{certificateCode}` | Consulta o certificado e confere seu hash |
| `POST /api/v1/compliance/certificates/{certificateCode}/revoke` | Revoga o certificado |
| `POST /api/v1/fiscal/nfe/validate` | Valida a NF-e e publica o resultado |
| `GET /api/v1/fiscal/nfe/{accessKey}` | Última situação conhecida da NF-e |

</details>

## Destaques técnicos

| Desafio | Solução |
|---------|---------|
| Histórico que não pode ser reescrito | Event Sourcing com cadeia SHA-256 e trigger que bloqueia `UPDATE`, `DELETE` e `TRUNCATE` |
| Não perder evento se o broker cair | Transactional Outbox: o evento é gravado com os dados e só sai da fila após a confirmação |
| Mensagem repetida ou fora de ordem | Consumidor idempotente, que chega ao mesmo resultado em qualquer ordem |
| Duas gravações ao mesmo tempo | Concorrência otimista: uma vence, a outra recebe 409 |
| Serviço fiscal externo instável | Timeout, novas tentativas e circuit breaker |
| Regras ESG fáceis de auditar | Função pura que devolve exatamente o que falta |
| Interface à frente da fila | O painel espera o RabbitMQ entregar os eventos e mostra que está atualizando |

### Problemas reais encontrados no caminho

- **O JSONB reordena as chaves**, e o hash recalculado deixava de bater. O hash passou a ser calculado sobre JSON canônico.
- **O RabbitMQ confirma mensagens sem destino.** Se nenhuma fila existe, o evento some com um `ack`. O publicador trata esse retorno como falha.
- **A cadeia não percebe a perda do último evento.** A verificação também compara o fim da cadeia com a projeção.
- **Uma requisição de 120 MB derrubava o serviço.** Um filtro agora corta o corpo em 64 KB antes do parser.

Sintoma, causa, solução e lição de cada caso: [diário técnico](docs/TASKS_AND_CHALLENGES.md#principais-dificuldades-na-criação).

### Decisões de arquitetura

- [ADR 001: Event Sourcing com hash chain](docs/adr/001-event-sourcing-hash-chain.md)
- [ADR 002: Transactional Outbox com RabbitMQ](docs/adr/002-transactional-outbox-rabbitmq.md)
- [ADR 003: Adapter de NF-e com sandbox](docs/adr/003-nfe-adapter-sandbox-strategy.md)

### Segurança

- Um usuário de banco por serviço, sem privilégios de administração e com acesso só ao próprio schema.
- Senhas obrigatórias e fora do repositório. O Compose não sobe com alguma em branco.
- Token da NF-e só trafega por HTTPS, exceto em `localhost`.
- Containers da aplicação sem root, sem capabilities e com sistema de arquivos somente leitura.
- Painel com Content Security Policy e na mesma origem das APIs, sem CORS aberto.

## Desenvolvimento e testes

Requisitos: JDK 21 e Node 24.

```bash
./mvnw clean test                              # 117 testes dos serviços
cd web-app && npm ci && npm test -- --watch=false    # 29 testes do painel
```

Os testes de integração rodam no H2 e, quando possível, também no PostgreSQL 16. Com Docker ativo, o Testcontainers cria o banco. Sem Docker, aponte para um servidor descartável com `TEST_POSTGRES_URL`, `TEST_POSTGRES_USER` e `TEST_POSTGRES_PASSWORD`; sem nenhum dos dois, os testes de PostgreSQL aparecem como ignorados.

Para editar o painel com recarga automática, deixe os serviços no ar e rode `npm start` em `web-app`. Ele abre em http://localhost:4200 e repassa as chamadas às APIs.

## Limites conhecidos

- O `actorId` é informado pelo cliente e não é verificado.
- As APIs não têm autenticação nem limite de requisições. O Compose publica as portas só em `127.0.0.1`; não as exponha à rede sem um gateway com autenticação na frente.
- O modo `government` fala com uma API HTTP/JSON intermediária. Os webservices da SEFAZ usam SOAP e certificado A1/A3 e exigiriam outro adapter.
- O certificado não é revogado automaticamente se a NF-e for cancelada depois da emissão.

## Autor

Lucas Couto Duarte, [@LucasCoutoDuarte](https://github.com/LucasCoutoDuarte)
