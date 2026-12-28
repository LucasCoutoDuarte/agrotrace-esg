# Diário técnico de construção

Registro das principais tasks do AgroTrace ESG e das dificuldades encontradas ao construí-lo. Foi atualizado ao fim de cada marco. As dificuldades listadas aconteceram ou foram reproduzidas nesta implementação; a evidência aparece junto de cada uma.

## Mapa das principais tasks

| # | Módulo | Task | Marco |
|---|--------|------|-------|
| 1 | shared-contracts | [Contratos de eventos versionados](#1-contratos-de-eventos-versionados) | 1 |
| 2 | shared-contracts | [Hash chain SHA-256 sobre JSON canônico](#2-hash-chain-sha-256-sobre-json-canônico) | 1 |
| 3 | traceability-service | [Event store append-only com trigger SQL](#3-event-store-append-only-com-trigger-sql) | 2 |
| 4 | traceability-service | [Agregado `ProductionLot` por replay](#4-agregado-productionlot-por-replay) | 2 |
| 5 | traceability-service | [Concorrência otimista](#5-concorrência-otimista) | 2 |
| 6 | traceability-service | [Projeção CQRS e verificação de integridade](#6-projeção-cqrs-e-verificação-de-integridade) | 2 |
| 7 | traceability-service, fiscal-integration-service | [Transactional Outbox](#7-transactional-outbox) | 2 e 3 |
| 8 | fiscal-integration-service | [Chave de acesso e módulo 11](#8-chave-de-acesso-e-módulo-11) | 3 |
| 9 | fiscal-integration-service | [Gateway de NF-e e sandbox](#9-gateway-de-nf-e-e-sandbox) | 3 |
| 10 | compliance-audit-service | [Consumidor idempotente](#10-consumidor-idempotente) | 3 |
| 11 | compliance-audit-service | [Motor de regras ESG](#11-motor-de-regras-esg) | 3 |
| 12 | compliance-audit-service | [Certificado verificável](#12-certificado-verificável) | 3 |
| 13 | infraestrutura | [Compose, imagens e CI](#13-compose-imagens-e-ci) | 4 |
| 14 | web-app | [Painel em Angular](#14-painel-em-angular) | 5 |
| 15 | acesso | [Login com usuário e senha](#15-login-com-usuário-e-senha) | 5 |

### shared-contracts

#### 1. Contratos de eventos versionados

- **Objetivo:** dar aos três serviços a mesma definição dos eventos trocados pelo RabbitMQ.
- **Arquivos-chave:** `LotEventPayload.java` (sealed interface), os sete records de evento, `FiscalInvoiceValidated.java`, `MessagingTopology.java`.
- **Decisão de implementação:** o nome do record é o `eventType` no contrato e `eventVersion` começa em 1. Como a interface é selada, o compilador exige que o `switch` do replay trate todos os tipos.
- **Como foi testada:** `LotEventChainTest.wireNamesAreStable` fixa os sete nomes, para que renomear uma classe não quebre o contrato em silêncio.

#### 2. Hash chain SHA-256 sobre JSON canônico

- **Objetivo:** tornar detectável qualquer alteração em um evento já gravado.
- **Arquivos-chave:** `LotEventEnvelope.java`, `ContractJson.java`, `ChainVerification.java`.
- **Decisão de implementação:** o hash cobre todos os campos do evento e o hash do anterior. A entrada é JSON canônico (chaves ordenadas, números normalizados). O cálculo fica no módulo compartilhado porque o serviço de conformidade refaz a verificação por conta própria.
- **Como foi testada:** `LotEventChainTest` altera payload, ator e instante, recalcula o hash de um elo forjado e remove um evento do meio.

### traceability-service

#### 3. Event store append-only com trigger SQL

- **Objetivo:** impedir `UPDATE` e `DELETE` no histórico, mesmo fora da aplicação.
- **Arquivos-chave:** `V1__create_traceability_tables.sql`, `V2__make_event_store_immutable.sql`, `EventStoreRepository.java`.
- **Decisão de implementação:** trigger por linha para `UPDATE`/`DELETE` e por comando para `TRUNCATE`, que não dispara triggers de linha. O repositório só expõe inserção e leitura. A tabela tem `event_version`, além das colunas básicas, porque a versão entra no hash.
- **Como foi testada:** `LotFlowPostgresTest.triggerBlocksMutation` executa os três comandos no PostgreSQL 16.

#### 4. Agregado `ProductionLot` por replay

- **Objetivo:** reconstruir o estado do lote só a partir dos eventos e recusar eventos fora de ordem lógica.
- **Arquivos-chave:** `ProductionLot.java`, `LotStatus.java`.
- **Decisão de implementação:** o estado muda em um único método, `apply`, usado tanto no replay quanto em eventos novos. Uma nova NF-e pode substituir a anterior, já que uma nota cancelada precisa de outra no lugar.
- **Como foi testada:** `ProductionLotTest` compara o lote original com o reconstruído e cobre cada regra de recusa.

#### 5. Concorrência otimista

- **Objetivo:** garantir que duas gravações simultâneas não criem dois eventos na mesma posição.
- **Arquivos-chave:** `LotService.java`, constraint `uq_event_store_aggregate_sequence`.
- **Decisão de implementação:** a constraint `UNIQUE (aggregate_id, sequence_number)` decide quem vence, e o perdedor recebe 409. O cliente pode enviar `expectedVersion` para detectar que estava desatualizado.
- **Como foi testada:** `concurrentWritersNeverForkTheChain` dispara 8 gravações simultâneas: 1 é aceita, 7 recebem conflito e a cadeia continua válida, no H2 e no PostgreSQL.

#### 6. Projeção CQRS e verificação de integridade

- **Objetivo:** consultar o estado atual sem replay e detectar adulteração.
- **Arquivos-chave:** `LotReadModel.java`, `LotService.java`, `LotController.java`.
- **Decisão de implementação:** `lot_read_model` é gravado na mesma transação do evento e aparece no campo `lot` da timeline. A verificação também compara o último hash com o da projeção.
- **Como foi testada:** `detectsPayloadChangedDirectlyInTheDatabase` e `detectsRemovalOfTheLastEvent`. No PostgreSQL, o teste desliga a trigger antes de adulterar, como faria um administrador.

#### 7. Transactional Outbox

- **Objetivo:** não perder evento quando o broker está fora do ar nem publicar evento de transação desfeita.
- **Arquivos-chave:** `OutboxEvent.java`, `OutboxRepository.java`, `OutboxPublisher.java`, `OutboxConfig.java`.
- **Decisão de implementação:** o evento e a linha em `outbox_events` são gravados juntos. Um job envia os pendentes e só os marca como publicados após a confirmação do broker. `SKIP LOCKED` permite mais de uma instância.
- **Como foi testada:** `OutboxPublisherTest` cobre confirmação, broker fora do ar, recusa e ausência de fila.

### fiscal-integration-service

#### 8. Chave de acesso e módulo 11

- **Objetivo:** recusar chaves malformadas sem consultar o órgão autorizador.
- **Arquivos-chave:** `NfeAccessKey.java`.
- **Decisão de implementação:** a validação fica no construtor do record, então uma `NfeAccessKey` existente é sempre válida. O `traceability-service` só confere os 44 dígitos.
- **Como foi testada:** `NfeAccessKeyTest` usa somas calculadas à mão, inclusive restos 0 e 1 e o reinício dos pesos, e recusa os outros nove dígitos possíveis de uma chave válida. As chaves de exemplo foram geradas por um cálculo separado, em `awk`.

#### 9. Gateway de NF-e e sandbox

- **Objetivo:** consultar a situação da nota sem depender de certificado digital no desenvolvimento.
- **Arquivos-chave:** `NfeGateway.java`, `NfeGovernmentClient.java`, `SandboxNfeGovernmentClient.java`, `CircuitBreaker.java`, `NfeValidationService.java`.
- **Decisão de implementação:** a consulta externa acontece antes da transação, para não prender uma conexão do banco enquanto a rede responde. Respostas 4xx não são repetidas.
- **Como foi testada:** `NfeGovernmentClientTest` usa um servidor HTTP local para cobrir token, retry, 404, timeout e circuito aberto. `NfeFlowScenarios` cobre nota autorizada, cancelada e denegada. O cliente HTTP nunca foi testado contra uma API governamental real.

### compliance-audit-service

#### 10. Consumidor idempotente

- **Objetivo:** processar cada evento uma única vez, mesmo com reentrega.
- **Arquivos-chave:** `EventIngestionService.java`, `EventListeners.java`, `MessagingConfig.java`, tabela `processed_events`.
- **Decisão de implementação:** a marca de processado e o efeito são gravados na mesma transação. Eventos podem chegar em qualquer ordem, e uma situação antiga de NF-e não substitui a mais nova.
- **Como foi testada:** `ComplianceFlowScenarios` entrega o mesmo evento três vezes, inverte a ordem e simula falha no meio. Com um RabbitMQ 3.13 real, republicar 7 eventos manteve 7 linhas em `lot_events` e 8 em `processed_events`, e uma mensagem inválida terminou em `compliance.dead-letter`.

#### 11. Motor de regras ESG

- **Objetivo:** decidir a conformidade de forma repetível e explicar cada pendência.
- **Arquivos-chave:** `EsgRuleEngine.java`, `EsgRule.java`, `LotDossier.java`.
- **Decisão de implementação:** função pura que recebe os eventos, a situação das notas e a data. Vale o atestado trabalhista mais recente e, para cada tipo de resíduo, o registro mais recente, já que um evento errado só pode ser corrigido por outro.
- **Como foi testada:** `EsgRuleEngineTest` retira um requisito por vez e confere que só ele aparece como pendente. Também cobre o último dia de validade do atestado.

#### 12. Certificado verificável

- **Objetivo:** permitir que um terceiro confira o que foi certificado.
- **Arquivos-chave:** `ComplianceService.java`, `Certificate.java`, `CertificateSnapshot.java`, `V2__allow_one_active_certificate_per_lot.sql`.
- **Decisão de implementação:** o snapshot é guardado como texto, exatamente como entrou no hash. No PostgreSQL, um índice único parcial garante um só certificado ativo por lote.
- **Como foi testada:** emissão, recusa com pendências, duplicidade, revogação, reemissão e adulteração do snapshot em `ComplianceFlowScenarios`; o índice em `ComplianceFlowPostgresTest`.

### Infraestrutura

#### 13. Compose, imagens e CI

- **Objetivo:** subir a plataforma com um comando e repetir a validação a cada push.
- **Arquivos-chave:** `docker-compose.yml`, `*/Dockerfile`, `.env.example`, `.github/workflows/ci.yml`.
- **Decisão de implementação:** um PostgreSQL com um schema e um usuário por serviço. As senhas são obrigatórias e o Compose recusa subir sem elas. O healthcheck consulta `/v3/api-docs`, que só responde depois das migrations; o Spring Boot Actuator não foi usado por não constar da stack definida.
- **Como foi testada:** `docker compose config` validou o arquivo. O fluxo do README foi executado com os três serviços empacotados, PostgreSQL 16.14 e RabbitMQ 3.13.7, fora de containers. **As imagens não foram construídas nem os containers iniciados neste ambiente**, que não tinha um engine Docker ativo; o job `compose` do CI faz isso.

### web-app

#### 14. Painel em Angular

- **Objetivo:** permitir o fluxo completo, do lote ao certificado, sem usar a API diretamente.
- **Arquivos-chave:** `event-definitions.ts`, `event-form.ts`, `event-chain.ts`, `soil.ts`, `guilloche.ts`, `compliance-sync.ts`, `nginx.conf`.
- **Decisão de implementação:** um único formulário é gerado a partir da definição de cada evento, que espelha `shared-contracts`. Como a conformidade recebe os eventos pelo RabbitMQ, `ComplianceSync` reavalia o lote até alcançar a versão gravada, com limite de tentativas. O nginx entrega o painel e repassa as APIs na mesma origem, o que dispensa CORS. A trilha é desenhada em SVG como um perfil de solo, com textura por tipo de evento e semente fixa, e a trama do certificado sai dos bytes do hash de verificação. O painel exigiu dois endpoints de leitura: a lista de lotes e os certificados de um lote.
- **Como foi testada:** 34 testes no Vitest e o fluxo completo em um navegador real, com PostgreSQL e RabbitMQ, incluindo revogação e adulteração direta no banco.

### Acesso

#### 15. Login com usuário e senha

- **Objetivo:** só pessoas autorizadas registram eventos, e o autor gravado na trilha é quem de fato entrou.
- **Arquivos-chave:** `shared-security` (`ApiSecurity.java`, `SessionTokens.java`, `SessionFilter.java`), `traceability/access`, `V3__create_user_accounts.sql`, `session.ts`, `login.ts`, `users.ts`, `account.ts`.
- **Decisão de implementação:** as contas ficam no `traceability-service`, e a sessão é um JWT assinado em cookie `HttpOnly`, que cada serviço confere sozinho. Assim a conformidade e o fiscal não dependem de outro serviço para responder. Em troca, uma conta desativada ainda vale até o fim do prazo do token, que por isso é de 15 minutos. O filtro de bearer token do Spring Security não foi usado porque dispensa a proteção contra CSRF, necessária quando a credencial vai em cookie. O contrato dos eventos não mudou: `actorId` passou a ser preenchido com o usuário da sessão.
- **Como foi testada:** `SessionTokensTest` recusa sessão expirada, adulterada, sem assinatura ou assinada com outro segredo. `AccessFlowScenarios` faz o login real no H2 e no PostgreSQL e cobre CSRF, bloqueio por tentativas, papéis, desativação e troca de senha. Com os três serviços em execução, 20 tentativas simultâneas resultaram em 5 senhas conferidas e 15 bloqueios, e o tempo médio de resposta foi de 59 ms para usuário existente e 58 ms para inexistente.

## Principais dificuldades na criação

### 1. O JSONB não devolve o texto que recebeu

- **Sintoma/Desafio:** sem tratamento, `verify-integrity` acusava adulteração em eventos recém-gravados. Ao remover a canonicalização em uma cópia do projeto, 6 dos 11 testes de `LotFlowPostgresTest` falharam com `$.valid expected:<true> but was:<false>`.
- **Causa raiz verificada:** o PostgreSQL guarda o JSONB em formato próprio e devolve as chaves em outra ordem e com outros espaços. `jsonbReordersKeysButTheHashStillMatches` mostra `crop` e `season` antes de `carCode`, embora a ordem gravada fosse alfabética.
- **Solução adotada:** `ContractJson` gera uma forma canônica, aplicada antes de gravar e de novo ao ler.
- **Lição/Prevenção:** hash deve depender do conteúdo, nunca da formatação que o banco escolhe. O caso só aparece com o PostgreSQL real.

### 2. O instante perde precisão ao ser gravado

- **Sintoma/Desafio:** com o JSON já canônico, bastou retirar o truncamento de `occurred_at` em outra cópia para os mesmos 6 testes falharem.
- **Causa raiz verificada:** o `Instant` do Java 21 traz frações menores que um microssegundo e o PostgreSQL guarda no máximo microssegundos. O valor lido era diferente do valor usado no hash.
- **Solução adotada:** `LotEventEnvelope.seal` trunca para microssegundos antes de calcular o hash.
- **Lição/Prevenção:** todo campo que entra em um hash precisa sobreviver à ida e volta pelo banco.

### 3. A cadeia não percebe a perda dos últimos eventos

- **Sintoma/Desafio:** apagar o último evento deixa uma cadeia menor, porém válida.
- **Causa raiz verificada:** cada elo aponta para o anterior, então nada na cadeia indica que deveria haver um próximo.
- **Solução adotada:** `verifyIntegrity` compara a quantidade de eventos e o último hash com `lot_read_model`. O serviço de conformidade ainda guarda sua própria cópia dos eventos.
- **Lição/Prevenção:** hash chain precisa de uma referência externa para o fim da cadeia. Quem controla o banco inteiro ainda pode reescrever as duas tabelas; ver [ADR 001](adr/001-event-sourcing-hash-chain.md).

### 4. A trigger de imutabilidade não existe no H2

- **Sintoma/Desafio:** o ambiente de desenvolvimento não tinha um engine Docker ativo, e a trigger usa PL/pgSQL, que o H2 não executa.
- **Causa raiz verificada:** o modo PostgreSQL do H2 cobre parte da sintaxe SQL, mas não funções PL/pgSQL.
- **Solução adotada:** migrations comuns ficam em `db/migration/common` e as exclusivas em `db/migration/postgresql`, escolhidas pelo `{vendor}` do Spring Boot. Os mesmos cenários rodam nos dois bancos. `PostgresForTests` usa o servidor de `TEST_POSTGRES_URL` ou um container do Testcontainers.
- **Lição/Prevenção:** o H2 serve para retorno rápido, mas não valida o que depende do PostgreSQL. Sem um PostgreSQL disponível, esses testes aparecem como ignorados, e não como aprovados.

### 5. O RabbitMQ confirma mensagens que ninguém vai receber

- **Sintoma/Desafio:** com `traceability-service` e `fiscal-integration-service` no ar e o `compliance-audit-service` ainda parado, as filas não existiam. O outbox registrou `Nenhuma fila vinculada para lot.LotCreated`.
- **Causa raiz verificada:** as filas são declaradas pelo consumidor. Quando um exchange não tem fila para a mensagem, o broker a descarta e mesmo assim envia `ack`. Confiar só na confirmação marcaria o evento como publicado.
- **Solução adotada:** `mandatory: true` faz o broker devolver a mensagem, e `OutboxPublisher` trata a devolução como falha. Ao subir o consumidor, os pendentes foram enviados e o outbox zerou sem intervenção.
- **Lição/Prevenção:** confirmação do broker significa "recebi", não "entreguei a uma fila". A ordem de inicialização dos serviços não pode decidir se um evento se perde.

### 6. Acentos no `curl` do Windows viravam erro 400

- **Sintoma/Desafio:** no teste manual, `SoilManagementRecorded` com a técnica "Correção com calcário" recebeu 400, enquanto os eventos sem acento receberam 201.
- **Causa raiz verificada:** o mesmo corpo foi enviado de duas formas. Como argumento do `curl` no Git Bash, falhou; pela entrada padrão, foi aceito. O texto chega ao `curl` do Windows fora de UTF-8, e o Jackson recusa a sequência inválida.
- **Solução adotada:** a API não mudou, pois recusar UTF-8 inválido é o correto. Os exemplos do README não usam acentos no corpo.
- **Lição/Prevenção:** para enviar acentos pelo terminal do Windows, use um arquivo ou a entrada padrão com `--data-binary @-`. Os testes automatizados cobrem "Fazenda São João".

### 7. Validar a infraestrutura sem Docker

- **Sintoma/Desafio:** a máquina de desenvolvimento começou sem Docker. O Docker Desktop foi instalado durante a construção, mas o engine não iniciou porque a virtualização estava desabilitada. O H2 não valida triggers, JSONB nem mensageria.
- **Causa raiz verificada:** os testes de PostgreSQL dependiam só do Testcontainers, então seriam sempre ignorados ali.
- **Solução adotada:** `TEST_POSTGRES_URL` aponta os testes para um PostgreSQL já instalado. O fluxo completo foi executado com PostgreSQL e RabbitMQ portáteis, e o Compose foi validado com o binário avulso.
- **Lição/Prevenção:** isso não substitui construir as imagens. Essa etapa ficou para o CI, que construiu as imagens e subiu os containers dos três serviços com sucesso na primeira execução.

### 8. O build travava com o Docker Desktop aberto e o engine parado

- **Sintoma/Desafio:** sem `TEST_POSTGRES_URL`, `./mvnw clean test` parou por cerca de 5 minutos depois de `LotFlowH2Test`, sem erro nem mensagem, até o processo ser encerrado.
- **Causa raiz verificada:** o `jstack` mostrou a thread `main` em `DockerClientFactory.isDockerAvailable`, esperando a resposta de um ping. Com o engine parado, o named pipe do Docker Desktop aceitou a conexão e não respondeu, e a detecção do Testcontainers 1.21.4 não encerrou essa espera.
- **Solução adotada:** `PostgresForTests` limita a detecção a 20 segundos e, passado esse tempo, considera o Docker indisponível. No mesmo ambiente, o build passou a terminar com os testes de PostgreSQL ignorados.
- **Lição/Prevenção:** detecção de ambiente precisa de limite de tempo. Como um teste ignorado também pode esconder um problema, o CI falha se os testes de PostgreSQL não rodarem.

### 9. Uma requisição grande derrubava a memória do serviço

- **Sintoma/Desafio:** na revisão de segurança, um único `POST` de 120 MB no `traceability-service`, com heap de 256 MB, terminou em `OutOfMemoryError`.
- **Causa raiz verificada:** o limite de tamanho do Tomcat vale para formulários, não para JSON. O `payload` do evento era montado inteiro na memória antes de qualquer validação.
- **Solução adotada:** `RequestBodyLimitFilter` lê no máximo 64 KB e responde 413 acima disso. O mesmo ataque passou a receber 413, com e sem `Content-Length`.
- **Lição/Prevenção:** validar campos não protege contra o tamanho do corpo. O limite precisa vir antes do parser.

### 10. Os serviços usavam o superusuário do PostgreSQL

- **Sintoma/Desafio:** o Compose entregava aos três serviços o usuário criado por `POSTGRES_USER`. A separação por schema era só uma convenção.
- **Causa raiz verificada:** a imagem oficial cria esse usuário como superusuário, que ignora permissões e pode desligar a trigger do `event_store`.
- **Solução adotada:** `docker-compose.yml` cria um usuário por serviço, dono apenas do próprio schema. No PostgreSQL 16, o usuário `compliance` recebeu `permission denied` ao ler o `event_store` e ao tentar desligar a trigger.
- **Lição/Prevenção:** schema separado sem usuário separado não isola nada. O usuário `traceability` ainda é dono da tabela, porque executa as migrations, e poderia desligar a trigger.

### 11. Corrigir uma dependência trouxe outra vulnerável

- **Sintoma/Desafio:** a base OSV apontou falhas em Tomcat, Jackson, driver do PostgreSQL e cliente do RabbitMQ. Depois da atualização, surgiram três avisos novos, no Netty.
- **Causa raiz verificada:** o `amqp-client` 5.39 passou a depender do Netty, e o Spring Boot 3.5.16 o rebaixava para a 4.1.135, que tem essas falhas.
- **Solução adotada:** o `pom.xml` fixa o Netty na versão que o próprio cliente declara.
- **Lição/Prevenção:** repetir a análise depois de atualizar. Restam sete avisos no Spring Framework 6.2 e no Spring Boot 3.5, sem correção gratuita nessa linha. Eles dependem de recursos que o projeto não usa (SSE, `XsltView`, WebFlux com Jetty, telas HTML, binding de formulário, Spring Security e Actuator). Eliminá-los exige migrar para o Spring Boot 4. Com a entrada do login, a análise foi repetida: o Spring Security 6.5.11 tem mais dois avisos na mesma condição, um em `ELRequestMatcher`, que o projeto não usa, e outro em comparações de texto cujo tempo varia.

### 12. Dois formulários do painel recarregavam a página

- **Sintoma/Desafio:** na consulta de NF-e, o botão não mostrava resultado e o campo voltava vazio. O teste no navegador passou mesmo assim, porque procurava "Cancelada" na página toda e encontrou a palavra na lista de chaves de exemplo. A falha só apareceu na captura de tela.
- **Causa raiz verificada:** os formulários usavam `(ngSubmit)` sem `[formGroup]`. Só com `ReactiveFormsModule`, nenhuma diretiva assume o `<form>`, o evento nunca dispara e o navegador faz o envio nativo.
- **Solução adotada:** os dois formulários foram ligados a um `FormGroup`. `forms.spec.ts` falhou antes da correção e passou depois.
- **Lição/Prevenção:** a verificação precisa olhar para o lugar onde o resultado aparece, não para a página inteira.

### 13. O token CSRF mudava a cada resposta

- **Sintoma/Desafio:** o login funcionava no navegador, mas o roteiro com `curl` preparado para o CI recebeu 403 na primeira gravação depois de entrar.
- **Causa raiz verificada:** o registro dos cookies mostrou um `XSRF-TOKEN` novo em toda resposta autenticada. Sem sessão no servidor, o Spring Security trata cada requisição como um login recém-feito e troca o token. O painel relê o cookie antes de cada chamada, o que escondia o problema, mas duas chamadas simultâneas ainda poderiam se cruzar e falhar.
- **Solução adotada:** `ApiSecurity` desliga essa troca com `NullAuthenticatedSessionStrategy`. `theCsrfTokenStaysTheSameAcrossRequests` falhou antes da correção e passou depois.
- **Lição/Prevenção:** testar a API com um cliente diferente do painel revela dependências que o navegador encobre.
