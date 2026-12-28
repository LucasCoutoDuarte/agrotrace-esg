# ADR 003: Adapter de NF-e com sandbox

**Status:** aceito

## Contexto

A consulta oficial de NF-e exige certificado digital A1/A3 e credenciamento. O projeto precisa rodar e ser testado sem nada disso, e nenhum certificado pode entrar no repositório.

## Decisão

- A porta `NfeGateway` isola a regra de negócio do órgão autorizador. `NFE_INTEGRATION_MODE` escolhe a implementação.
- `SandboxNfeGovernmentClient` é o padrão. O último dígito do número da nota define a resposta: 8 é cancelada, 9 é denegada e os demais são autorizadas.
- `NfeGovernmentClient` consulta `GET {NFE_API_URL}/nfe/{chave}` com token Bearer. Tem timeout de 3 segundos, até três tentativas em falhas de rede ou 5xx e um circuit breaker que abre após três consultas malsucedidas seguidas e testa de novo após 30 segundos.
- A chave é validada localmente (44 dígitos e módulo 11) antes de qualquer consulta.
- No modo `government`, o serviço não inicia sem URL e token, nem com URL `http` fora de `localhost`.

## Alternativas consideradas

- **Resilience4j:** mais completo, mas é uma biblioteca fora da stack definida. O circuit breaker necessário cabe em uma classe.
- **Mock HTTP externo no Compose:** acrescentaria um serviço só para simular respostas.

## Consequências

- O fluxo completo roda sem credenciais e com resultado previsível.
- O registro guarda a origem (`SANDBOX` ou `GOVERNMENT`), mas o evento publicado não a informa. Um ambiente real não deve usar o modo sandbox.
- O contrato HTTP pressupõe um intermediário que exponha JSON. Integrar direto com os webservices SOAP da SEFAZ exige outra implementação de `NfeGateway`.
- O estado do circuit breaker é por instância.
