# ADR-018: Implementação da Proteção de Dados (Fase 9)

- **Status:** Aceito
- **Data:** 2026-12-14

## Contexto

[ADR-004](ADR-004-tokenizacao.md) decidiu que o módulo `dataprotection` identifica e
tokeniza campos sensíveis **antes** de qualquer persistência em MongoDB e de qualquer
publicação em `security.normalized-events`, e que a destokenização exige perfil,
justificativa e auditoria. Até a Fase 8 essa decisão existia apenas no papel:
`EventNormalizationService` atribuía `DataClassification.INTERNAL` fixo a todo evento
(valor provisório documentado em [ADR-013](ADR-013-pipeline-ingestao-normalizacao.md)) e
os valores de `metadata` iam para `security_events` e para o Kafka em texto puro.

Esta fase implementa ADR-004 e registra as decisões de detalhe que ele deixou em aberto:
como os tokens são derivados, onde fica o valor original, como as chaves são geridas,
como a classificação é calculada e como a destokenização é controlada (RF-04 a RF-07,
RF-19, RNF-02, RNF-12).

## Decisão

### Fronteira do módulo

`dataprotection` expõe ao pipeline uma única porta de entrada,
`EventDataProtection.protect(Map<caminho, valor>)`. `eventnormalization` passa a depender
do módulo (seta `NORM --> DP` do diagrama de [arquitetura](../architecture/overview.md)) e
envia, antes de montar o `EventEnvelope`, os campos de texto livre do evento:
`actor.userId`, `actor.unit`, `target.resourceId`, `device.deviceId` e todo `metadata.*`.
Recebe de volta os mesmos caminhos, com os valores sensíveis trocados por tokens, a
classificação do evento e a lista explicável dos campos tokenizados. Classificador,
chaves, cofre e destokenização permanecem internos a `dataprotection`; nenhum outro
módulo lê `token_vault`.

### Classificação determinística e explicável

`SensitiveDataClassifier` avalia cada campo com duas famílias de regra, nesta ordem:

1. **Nome do campo** (último segmento do caminho, normalizado): `cpf`, `cnpj`, `pix`,
   `email`, `telefone`/`phone`/`celular`, `cardNumber`/`cartao`/`pan`,
   `accountNumber`/`conta`, `agencia`/`agency`, nomes de pessoa (`nome`, `customerName`,
   `cardHolderName`…) e IP (`ip`, `clientIp`…). Vence mesmo com valor malformado: o
   produtor declarou a intenção.
2. **Formato do valor**: e-mail; CPF e CNPJ **com dígitos verificadores válidos**; cartão
   de 13 a 19 dígitos que **passa no Luhn**; telefone brasileiro formatado (DDD entre
   parênteses ou prefixo +55); IPv4. Os padrões são estritos de propósito, para não
   capturar `hourOfDay`, `httpStatus`, `recordCount` e demais chaves usadas pelas regras
   de detecção.

Cada tipo tem um nível: CPF, cartão, conta bancária e chave PIX são `RESTRICTED`; e-mail,
telefone, nome, CNPJ e agência são `SENSITIVE`; IP é `INTERNAL` (telemetria de rede
esperada em todo evento de segurança). A classificação do evento é o maior nível
encontrado, com piso `INTERNAL`. Nenhum nível novo foi criado em `DataClassification`.
Cada campo sensível carrega o método e a regra que o identificaram (ex.:
`field-name:cpf`, `value-pattern:card`), e valores que já são tokens são ignorados, o
que torna a proteção idempotente.

### Token determinístico com chave (HMAC-SHA256)

`token = "tok_" + código-do-tipo + "_" + base64url(HMAC-SHA256(chave, TIPO + "|" + valor
canônico))[0..24 bytes]`, por exemplo `tok_cpf_…` (32 caracteres no corpo).

ADR-004 menciona tokens "aleatórios". Esta implementação usa tokens **determinísticos
com chave secreta**, e a escolha é deliberada:

- O mesmo CPF gera sempre o mesmo token (o valor é canonicalizado antes: CPF com ou sem
  pontuação, e-mail em minúsculas). Isso preserva a **correlação**: detecção e risco
  continuam agrupando eventos por igualdade de valor sem nunca ver o valor.
- Sem a chave, o token é indistinguível de um valor aleatório e não permite ataque de
  dicionário, ao contrário de um hash sem chave. O tipo entra na derivação, então o mesmo
  número como CPF e como telefone gera tokens não relacionados.
- O prefixo legível (`tok_cpf_`) deixa explícito, em telas e logs, que ali há um dado
  protegido e de que tipo, sem revelar nada do valor.

### Cofre de tokens (AES-256-GCM)

O valor original fica apenas na coleção `token_vault`, cifrado com AES-256-GCM
(`AES/GCM/NoPadding` da JCA): IV aleatório de 96 bits por registro (`SecureRandom`), tag
de 128 bits e o **próprio token como dado associado (AAD)**, de modo que um valor cifrado
copiado para outro registro deixa de decifrar. Cada registro guarda o `keyId` da chave
usada. O token é o `_id` (unicidade nativa, sem depender de índice criado pela
aplicação); a gravação usa `insert` e trata chave duplicada como "já existe", o mesmo
padrão de idempotência de `security_events`. O cofre é gravado **antes** de o token sair
do serviço, então todo token persistido ou publicado é destokenizável.

### Chaves

Duas chaves separadas por finalidade: `COOPSHIELD_DATAPROTECTION_TOKEN_KEY` (HMAC, no
mínimo 32 bytes) e `COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEY` (AES-256, exatamente 32
bytes), ambas em base64, mais `COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEYID`. Chaves
anteriores podem ser registradas em
`coopshield.dataprotection.encryption.previous-keys.<keyId>` para decifrar registros
antigos durante uma rotação; valores novos usam sempre a chave ativa.

Seguindo o mesmo critério da chave JWT do módulo `identity` (`JwtProperties`), existem
chaves padrão sintéticas e públicas para a demonstração local. A aplicação **falha na
inicialização** se uma chave informada não for base64 válido, tiver tamanho incorreto ou
se as duas chaves forem iguais, e registra um **aviso** enquanto as chaves padrão
estiverem em uso. Mensagens de erro nunca contêm o valor da chave.

### Mascaramento e renderização segura para log

`DataMasker` mascara por tipo para exibição (`***.456.789-**`, `a***@d***.com`,
`**** **** **** 1234`, `(**) *****-5678`, `M*** d*** S***`, `203.***.***.***`), com
mascaramento genérico quando o valor não tem o formato esperado. `LogSafe.redact` varre
texto livre e mascara tudo o que o classificador reconhece pelo formato; é aplicado à
justificativa de destokenização, a tokens malformados enviados por engano e às mensagens
de violação da normalização (que vão para log e dead-letter).

### Destokenização controlada

`POST /api/v1/data-protection/detokenize` com `{token, justification, correlationId?}`:

1. perfil entre `SOC_ANALYST`, `SOC_MANAGER` e `AUDITOR`
   ([matriz de perfis](../architecture/roles-permissions.md)) — regra aplicada no
   `SecurityConfig` e reaplicada no serviço (defesa em profundidade);
2. justificativa com 20 a 500 caracteres após `trim`;
3. token em formato válido e `correlationId`, se informado, em formato UUID;
4. no máximo 30 tentativas por ator em janela deslizante de uma hora (tentativas já
   barradas pelo limite não contam);
5. token existente no cofre e valor íntegro (falha de tag GCM vira
   `INTEGRITY_FAILURE`).

Toda tentativa, concedida ou negada, gera `DETOKENIZATION_GRANTED` ou
`DETOKENIZATION_DENIED` na trilha de auditoria (`AuditPort`) com ator, perfil, token,
tipo, justificativa redigida, resultado, motivo e `correlationId`, e um registro na
coleção própria `detokenization_requests`, que o auditor consulta por
`GET /api/v1/data-protection/detokenizations` sem que `dataprotection` leia a coleção de
outro módulo. O valor em claro existe apenas no corpo da resposta concedida, servida com
`Cache-Control: no-store`; `toString()` dos tipos que o carregam nunca o inclui. Um perfil
não autorizado é barrado antes do controlador e auditado como `AUTHORIZATION_DENIED` com o
caminho da rota (comportamento já existente de `RestAccessDeniedHandler`).

## Alternativas Consideradas

- **Token aleatório com tabela de lookup valor→token:** exigiria guardar um índice
  pesquisável do valor (hash sem chave ou o próprio valor cifrado de forma determinística)
  para reaproveitar o token, reintroduzindo o problema que o HMAC resolve. Rejeitada.
- **Cifrar o campo diretamente no evento (sem token):** já rejeitada em ADR-004; além
  disso, AES-GCM com IV aleatório quebra a correlação por igualdade.
- **Mover o hash do IP de origem para `dataprotection` como token HMAC:** tecnicamente
  melhor, mas mudaria o formato de `networkContext.ipHash` consumido por detecção e pelos
  eventos já persistidos. Mantido o `IpHasher` (SHA-256) da Fase 4 por compatibilidade;
  a evolução está registrada abaixo.
- **Vault/KMS para as chaves:** fora do escopo obrigatório do MVP, conforme ADR-004 e
  [riscos técnicos](../architecture/technical-risks.md).

## Consequências

- `security_events` e `security.normalized-events` passam a conter apenas tokens nos
  campos sensíveis, e `dataClassification` reflete o dado efetivamente encontrado.
  Eventos sem dado sensível continuam `INTERNAL`, então detecção e risco não mudam de
  comportamento.
- Uma consulta de valor sensível no `security_events` passa a ser por token: quem tem a
  chave de token deriva o token do valor; quem não tem, não consegue.
- **Limitações conhecidas:** as chaves padrão são públicas e servem apenas para a
  demonstração local; sem Vault/KMS, a rotação é manual (registrar a chave antiga em
  `previous-keys` e trocar a ativa). Trocar a chave de **token** muda os tokens de novos
  eventos e quebra a correlação com eventos antigos — ela não deve ser rotacionada sem
  migração. O `ipHash` continua sendo SHA-256 sem chave (reversível por força bruta no
  espaço IPv4); a evolução natural é derivá-lo com HMAC em `dataprotection`. Mensagens
  que caem em `security.dead-letter` por falha de normalização mantêm o payload bruto
  original para revisão manual. O limite de destokenização conta registros de `detokenization_requests` sem
  operação atômica: solicitações simultâneas do mesmo ator podem ultrapassá-lo por poucas
  unidades.

## Referências

- [ADR-004: Tokenização Antes da Persistência e Publicação](ADR-004-tokenizacao.md)
- [ADR-013: Pipeline de Ingestão e Normalização](ADR-013-pipeline-ingestao-normalizacao.md)
- [Perfis e Permissões](../architecture/roles-permissions.md)
- [Catálogo de Eventos](../event-catalog/events.md)
- [Visão do Produto](../product/vision.md)
