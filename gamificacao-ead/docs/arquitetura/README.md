# Registro Arquitetural — B1 (Architecture Lab) e Avaliação Final (AF)

**Disciplina:** DevOps & QA (Facens) · **Produto:** Gamificação para Engajamento de Educação Continuada (evolução da AC1)

> **Avaliação Final:** comece pela [visão geral da AF](#avaliação-final-af--visão-geral-da-arquitetura), que traz o
> C4 completo (contexto, contêiner e componentes do Core), a justificativa do RNF04/RNF05, o índice de evidências e
> o link para a parte de cada integrante.

| Integrante | RA |
|---|---|
| Kaique Vecchia Alves | 235446 |
| Micael Teodoro de Almeida | 234941 |
| Nathalia Atamanchuk Baleeiro | 235215 |

Este arquivo é o **registro cumulativo** dos seis desafios. Cada desafio segue a mesma cadeia e pode ser lido de trás para frente:

`RF → RNF (FURPS+) → ASR + RPC → Alternativas/trade-offs → ADR → C4 → Evidência`

## Sumário

- [**Avaliação Final (AF) — visão geral da arquitetura**](#avaliação-final-af--visão-geral-da-arquitetura)
- [Linha de base: o que a AC1 entregou](#linha-de-base-o-que-a-ac1-entregou)
- [Requisitos funcionais do B1](#requisitos-funcionais-do-b1)
- [Matriz cumulativa de ASRs](#matriz-cumulativa-de-asrs)
- [RPCs consolidadas](#rpcs-consolidadas)
- [Índice de ADRs](#índice-de-adrs)
- [Desafio 1 — Drivers e evolução do Core](#desafio-1--drivers-e-evolução-do-core)
- [Desafio 2 — Organização interna do Core](#desafio-2--organização-interna-do-core)
- [Desafio 3 — Serviço Python e IA](#desafio-3--serviço-python-e-ia)
- [Desafio 4 — Comunicação e eventos](#desafio-4--comunicação-e-eventos)
- [Desafio 5 — IoT e MQTT](#desafio-5--iot-e-mqtt)
- [Desafio 6 — CI/CD e observabilidade](#desafio-6--cicd-e-observabilidade)
- [AF — RF02 + RNF01: classificação de competência por ML](#af--rf02--rnf01-classificação-de-competência-por-ml)
- [AF — RF05 + RNF02: acompanhamento e resiliência do treinamento de modelos](#af--rf05--rnf02-acompanhamento-e-resiliência-do-treinamento-de-modelos)
- [AF — RNF03: API Gateway com JWT e controle de acesso](#af--rnf03-api-gateway-com-jwt-e-controle-de-acesso)
- [AF — RF04: agentes de IA com Spring AI e aprovação do usuário](#af--rf04-agentes-de-ia-com-spring-ai-e-aprovação-do-usuário)
- [C4 final — Container](#c4-final--container)
- [Achados dos labs](#achados-dos-labs)
- [Como executar](#como-executar)
- [Síntese final: o que vai para a PoC da Avaliação Final](#síntese-final-o-que-vai-para-a-poc-da-avaliação-final)

---

## Avaliação Final (AF) — visão geral da arquitetura

**Problema (`AF_Facens_v3.pdf`):** estender a plataforma da AC2 para uma plataforma de educação corporativa com
ML, RAG e agentes de IA: classificar o nível de competência dos colaboradores, retreinar o modelo de forma
assíncrona e oferecer agentes de orientação que só agem com autorização, com controle de acesso e proteção de dados.

**Stack exigida:** Spring Boot (Core, gateway, agente), Spring AI (agente) e FastAPI (ml-service e ia-service).
**Um comando sobe tudo:** `docker compose up --build` na raiz do repositório (decisão da issue #11).

### Requisitos e onde está cada parte

Cada parte segue a cadeia `RF → RNF → ASR → alternativas → ADR → C4 → evidência`.

| Requisito do PDF | Responsável | Seção | ADR | Evidência principal |
|---|---|---|---|---|
| **RF02** classificar o nível de competência com ML + **RNF01** 95% em até 2 s com 300 usuários | Micael (234941) | [AF — RF02 + RNF01](#af--rf02--rnf01-classificação-de-competência-por-ml) | [ADR-007](#adr-007--classificação-de-competência-no-ml-service-via-rest-síncrono-com-timeout-cache-e-degradação) | k6: **p95 680 ms**, 99,98% em até 2 s, 0 erros ([lab](evidencias/af-rnf01/lab-rnf01.txt)) |
| **RF05** acompanhar o treino do modelo + **RNF02** aceitar pedidos com o ML fora | Nathalia (235215) | [AF — RF05 + RNF02](#af--rf05--rnf02-acompanhamento-e-resiliência-do-treinamento-de-modelos) | [ADR-008](#adr-008--rabbitmq-para-o-treino-assíncrono-de-modelos-revê-o-adr-004) | ML parado: **202 em 0,009 s**, mensagem na fila, `CONCLUIDO` ao religar ([lab](evidencias/af-rnf02/lab-rnf02.txt)) |
| **RNF03** proteção dos dados e controle do que cada agente acessa | Kaique (235446) | [AF — RNF03](#af--rnf03-api-gateway-com-jwt-e-controle-de-acesso) | [ADR-009](#adr-009--api-gateway-com-jwt-como-ponto-único-de-entrada) | **5 × 401** sem token, **7 × 403** por papel/dono, e-mail mascarado, 0 dados pessoais no log ([lab](evidencias/af-rnf03/lab-rnf03.txt)) |
| **RF04** agentes de IA que só agem com autorização do usuário | Kaique (235446) | [AF — RF04](#af--rf04-agentes-de-ia-com-spring-ai-e-aprovação-do-usuário) | [ADR-010](#adr-010--agentes-com-spring-ai-ferramentas-restritas-por-papel-e-aprovação-humana) | Core inalterado até aprovar; 409/404; ferramentas por papel; auditoria ([lab](evidencias/af-rf04/lab-rf04.txt)) |
| **RNF04** IA evolui sem afetar o cadastro · **RNF05** custo compatível com equipe pequena | Equipe | [Justificativa abaixo](#rnf04-e-rnf05-justificativa-da-arquitetura) | ADR-001, 003, 007–010 | Decisões e medidas listadas na tabela |
| RF01 (cadastro) e RF03 (recomendação com RAG) | — | Reaproveitados da AC1 e do B1 ([Desafio 3](#desafio-3--serviço-python-e-ia)) | ADR-002, ADR-003 | Não contam como inéditos na AF |

### C4 nível 1 — Contexto

```mermaid
flowchart TB
    colab(["👤 Colaborador<br/>[Pessoa]<br/>faz cursos e avaliações, vê o próprio nível<br/>e conversa com o agente"])
    gestor(["👤 Gestor<br/>[Pessoa]<br/>classifica colaboradores, pede retreino<br/>do modelo e acompanha a plataforma"])
    plat["<b>Plataforma de Educação Corporativa Gamificada</b><br/>[Sistema de software]<br/>gamificação, competência por ML, treino de modelos,<br/>recomendação com RAG e agentes de IA com aprovação"]
    disp["Dispositivos de laboratório<br/>[Sistema externo]<br/>bancadas que publicam eventos"]
    prov["Provedor de notificação<br/>[Sistema externo]<br/>recebe avisos de conclusão"]
    llm["Provedor de LLM<br/>[Sistema externo, opcional]<br/>Ollama local (qwen2.5:0.5b)"]
    colab -->|"navegador · HTTP/JSON + JWT"| plat
    gestor -->|"navegador · HTTP/JSON + JWT"| plat
    disp -->|"MQTT QoS 1"| plat
    plat -->|"webhook assíncrono"| prov
    plat -.->|"HTTP · só no modo ollama"| llm
    classDef pessoa fill:#08427b,color:#fff,stroke:#052e56
    classDef sistema fill:#1168bd,color:#fff,stroke:#0b4884
    classDef externo fill:#999999,color:#fff,stroke:#6b6b6b
    class colab,gestor pessoa
    class plat sistema
    class disp,prov,llm externo
```

### C4 nível 2 — Contêiner

```mermaid
flowchart LR
    pessoas(["👤 Colaborador / Gestor"])
    disp["Dispositivos de laboratório<br/>[externo]"]
    prov["Provedor de notificação<br/>[externo · no lab: notificacao-stub]"]
    subgraph compose["Limite de implantação: docker compose (13 contêineres + Ollama opcional)"]
        gw["<b>gateway</b><br/>[Spring Cloud Gateway · porta 9000]<br/>login JWT, regras por papel,<br/>mascaramento · ADR-009"]
        core["<b>Core</b><br/>[Spring Boot · monólito modular]<br/>+ front Vue estático · ADR-001/002"]
        ag["<b>agente-service</b><br/>[Spring Boot + Spring AI]<br/>ferramentas por papel, propostas · ADR-010"]
        ml["<b>ml-service</b><br/>[FastAPI + scikit-learn]<br/>classificação e treino · ADR-007/008"]
        ia["<b>ia-service</b><br/>[FastAPI]<br/>recomendação + RAG · ADR-003"]
        rmq[("RabbitMQ<br/>ml.treinamento + DLQ · ADR-008")]
        db[("PostgreSQL")]
        vol[("volume ml_modelos<br/>modelo versionado")]
        mq[("Mosquitto<br/>MQTT · ADR-005")]
        iotgw["iot-gateway<br/>[Python] anticorrupção"]
        obs["Prometheus + Grafana<br/>ADR-006"]
        llm[["Ollama<br/>qwen2.5:0.5b · perfil llm"]]
    end
    pessoas -->|"HTTP/JSON + Bearer JWT"| gw
    gw -->|"HTTP · JWT + X-Usuario-Id<br/>timeout 10 s · resposta mascarada"| core
    gw -->|"/api/agentes/** · timeout 60 s"| ag
    ag -->|"REST com o JWT do usuário<br/>1 s / 5 s"| gw
    ag -.->|"modo ollama · fallback simulado"| llm
    core -->|"HTTP síncrono · 0,3 + 1,5 s<br/>cache 60 s"| ml
    core -->|"HTTP síncrono · 0,8 s / 3 s"| ia
    core -->|JPA/JDBC| db
    core -.->|"publica pedido de treino"| rmq
    rmq -.->|"consome pedido"| ml
    ml -.->|"publica status"| rmq
    rmq -.->|"consome status"| core
    ml -->|"lê/grava versões"| vol
    disp -->|"MQTT QoS 1"| mq -->|"sessão persistente"| iotgw -->|"HTTP POST /iot/eventos"| core
    core -.->|"webhook + Idempotency-Key"| prov
    obs -.->|scrape| gw & core & ag & ml & ia & iotgw
    classDef novo fill:#2e7d32,color:#fff
    classDef cont fill:#1168bd,color:#fff
    classDef dado fill:#438dd5,color:#fff
    class gw,ag,ml,rmq novo
    class core,ia,iotgw cont
    class db,vol,mq dado
```

Em verde, os contêineres que entraram na AF. Só a porta 9000 é a entrada do usuário; as portas dos serviços
continuam publicadas no laboratório para os labs e o k6 (limitação registrada no ADR-009), exceto a do
`agente-service`, que só é alcançado pelo gateway.

### C4 nível 3 — Componentes do Core

O Core é um monólito modular (ADR-001). Os módulos novos da AF (`competencia` e `treinamento`) seguem a
hexagonal do ADR-002: domínio sem Spring, casos de uso falando com portas e adaptadores nas bordas. As
dependências entre módulos são verificadas a cada build pelo `ArquiteturaModularTest` (ARQ-01..05).

```mermaid
flowchart TB
    gw["gateway<br/>(entrada · ADR-009)"]
    subgraph core["Core [Spring Boot — monólito modular · ADR-001]"]
        direction TB
        subgraph gam["gamificacao · hexagonal (ADR-002)"]
            gamweb["AlunoController"] --> gamsrv["GamificacaoService"] --> gamport["porta AlunoRepositorio<br/>→ AlunoRepositorioJpa"]
            gamapi["api: ConsultaDeAluno,<br/>CursoConcluido"]
        end
        subgraph cmp["competencia · hexagonal (ADR-007) · AF"]
            cmpweb["CompetenciaController"] --> cmpsrv["ClassificacaoService"]
            cmpsrv --> cmpml["porta ClassificadorDeCompetencia<br/>→ MlHttpAdapter (timeout + cache)"]
            cmpsrv --> cmprep["porta ClassificacaoRepositorio<br/>→ JPA"]
        end
        subgraph trn["treinamento · hexagonal (ADR-008) · AF"]
            trnweb["TreinamentoController"] --> trnsrv["SolicitacaoDeTreinamentoService"]
            trnsrv --> trnpub["porta PublicadorDeTreinamento<br/>→ RabbitPublicadorDeTreinamento"]
            trnsrv --> trnrep["porta TreinamentoRepositorio<br/>→ JPA"]
            trnlis["StatusTreinamentoListener<br/>(idempotente)"] --> trnsrv
        end
        subgraph rec["recomendacao (ADR-003)"]
            recsrv["RecomendacaoService"] --> recport["portas MotorDeRecomendacao /<br/>AssistenteEducacional → IaHttpAdapter"]
        end
        rank["ranking<br/>RankingJdbc (top N no banco)"]
        ev["eventos<br/>outbox + RelayDoOutbox (ADR-004)"]
        notif["notificacao<br/>CanalDeNotificacao → webhook"]
        an["analytics<br/>coletores de eventos"]
        iot["iot<br/>RecebimentoDeEventoIot (idempotente)"]
    end
    ml["ml-service"]
    ia["ia-service"]
    rmq[("RabbitMQ")]
    db[("PostgreSQL")]
    gw --> gamweb & cmpweb & trnweb & recsrv & rank
    cmpsrv -->|"só pela api"| gamapi
    recsrv -->|"só pela api"| gamapi
    gamsrv -.->|CursoConcluido| ev
    iot -.->|evento de laboratório| ev
    ev -.-> notif & an
    cmpml -->|HTTP| ml
    recport -->|HTTP| ia
    trnpub -.->|AMQP| rmq
    rmq -.->|AMQP status| trnlis
    gamport & cmprep & trnrep & rank -->|JPA/JDBC| db
```

| Módulo | Pode depender de (ARQ-01) | Estilo |
|---|---|---|
| `gamificacao` | — | hexagonal + DDD (ADR-002) |
| `competencia` (AF) | `gamificacao.api` | hexagonal (ADR-007) |
| `treinamento` (AF) | — | hexagonal (ADR-008) |
| `recomendacao` | `gamificacao.api` | portas + adapter HTTP (ADR-003) |
| `iot` | `gamificacao.api` | idempotente (ADR-005) |
| `notificacao` | `gamificacao.api`, `eventos.api` | assinante do outbox (ADR-004) |
| `analytics` | `gamificacao.api`, `eventos.api`, `iot.api` | assinante do outbox |
| `ranking`, `eventos` | — | leitura no banco / outbox |

Os componentes do `agente-service` estão no [C4 Component do agente](#c4--component-do-agente-service) (ADR-010).

### RNF04 e RNF05: justificativa da arquitetura

Os dois não viraram código próprio: são critérios que orientaram as decisões dos ADRs.

| RNF | Como a arquitetura atende | Onde se vê |
|---|---|---|
| **RNF04** A IA evolui sem afetar o cadastro | ML, RAG e agente são **contêineres separados** do Core (ADR-003, 007, 010), com deploy e pipeline próprios (ADR-006). O modelo é **versionado em volume** e uma versão nova entra sem redeploy do Core nem do ml-service (ASR-20). O retreino é **assíncrono pela fila** (ADR-008), então o tempo de treino não toca o Core. No Core, `competencia` e `treinamento` são módulos novos que só leem o cadastro pela `gamificacao.api`: o módulo de cadastro não mudou na AF. O LLM do agente troca por variável de ambiente (`AGENTE_LLM`). | ASR-20, ASR-26, ASR-29 · `ArquiteturaModularTest` · CT-LLM-02 |
| **RNF05** Custo compatível com equipe pequena | Core continua **um artefato e um banco** (ADR-001). Um broker só, e só onde a fila se paga: o RabbitMQ entrou no treino, como previa o gatilho do ADR-004. **Sem servidor de identidade** (ADR-009, alternativa C rejeitada) e **sem custo por token** de LLM (ADR-010: simulado por padrão, Ollama local opcional). Tudo sobe num `docker compose` com observabilidade e pipelines que já existiam (ADR-006). | 13 contêineres no compose; 0 serviços pagos; Ollama fora do padrão (3,7 GB) |

### Índice de evidências

| O que prova | Arquivo | Como reproduzir |
|---|---|---|
| RNF01: carga de 300 usuários, p95 e degradação do ML | [`af-rnf01/lab-rnf01.txt`](evidencias/af-rnf01/lab-rnf01.txt), [`resumo-rnf01.json`](../../testes-carga/resultados/resumo-rnf01.json) | `bash labs/af-rnf01/executar-lab.sh` |
| RNF02: pedido de treino aceito com o ml-service parado | [`af-rnf02/lab-rnf02.txt`](evidencias/af-rnf02/lab-rnf02.txt) | `bash labs/af-rnf02/executar-lab.sh` |
| RNF03: 401 sem token, 403 por papel e dono, mascaramento, logs | [`af-rnf03/lab-rnf03.txt`](evidencias/af-rnf03/lab-rnf03.txt), [`testes-gateway.txt`](evidencias/af-rnf03/testes-gateway.txt) | `bash labs/af-rnf03/executar-lab.sh` |
| RF04: proposta, aprovação, recusa, papel, dono, auditoria | [`af-rf04/lab-rf04.txt`](evidencias/af-rf04/lab-rf04.txt), [`lab-ollama.txt`](evidencias/af-rf04/lab-ollama.txt), [`testes-agente.txt`](evidencias/af-rf04/testes-agente.txt) | `bash labs/af-rf04/executar-lab.sh` |
| Testes dos serviços Python (ML e treino) | [`af-rnf01/pytest-ml-service.txt`](evidencias/af-rnf01/pytest-ml-service.txt) | `cd servicos/ml-service && pytest` |
| Testes do Core (unidade, BDD, arquitetura, cobertura) | [`af-rnf01/testes-core-competencia.txt`](evidencias/af-rnf01/testes-core-competencia.txt) | `./mvnw clean verify` |

### Limitações conhecidas

| Limitação | Por que ficou assim | Gatilho para mudar | ADR |
|---|---|---|---|
| Com o ML lento, cada classificação espera o timeout inteiro (1,5 s) | Simplicidade; RNF01 atendido com folga | Alerta `ClassificacaoDegradada` frequente → circuit breaker | 007 |
| Histórico de treino do modelo é sintético | Não há base real de avaliações | Base real → troca só `_historico_sintetico` | 007 |
| Portas dos serviços publicadas no laboratório (quem chega na 8080 passa sem token) | Labs anteriores e k6 usam a porta direta | Produção: só o gateway exposto | 009 |
| JWT com chave simétrica (HS256) e usuários fixos em configuração | Só o gateway valida; 2 usuários de exemplo | 2º validador → RS256/JWKS; usuários reais → Keycloak | 009 |
| Sem rate limit no login | Exige Redis | Exposição fora do laboratório | 009 |
| Propostas e auditoria do agente em memória; conversa sem memória | Simplicidade para a PoC | Compliance ou 2ª réplica → PostgreSQL; diálogos longos → `ChatMemory` | 010 |
| Modo simulado só entende frases parecidas com os exemplos; `qwen2.5:0.5b` erra ferramenta | Compose sem chave nem download; modelo pequeno roda em CPU | Demonstração com linguagem livre → modelo maior ou API externa | 010 |

---

## Linha de base: o que a AC1 entregou

| Item | Estado na AC1 (branch `main`) |
|---|---|
| Estilo | Monólito em camadas: `aluno/{web, service, repository, dto, domain}` |
| Regras | RN1–RN5 concentradas na entidade JPA `Aluno` (curso > 7,0 libera 3 cursos; 12 conquistas → Premium; moedas; fórum) |
| Dados | Tabela `aluno` (H2 em dev, PostgreSQL no Docker) |
| Qualidade | 38 testes (JUnit + Mockito + Cucumber), Jacoco 100% de linhas e branches |
| Operação | `docker-compose` com app + PostgreSQL + pgAdmin; front Vue estático em `/index.html` |

## Requisitos funcionais do B1

| RF | Descrição | Desafios |
|---|---|---|
| RF01 | Ranking de alunos (cursos conquistados, depois moedas) | 1, 2, 6 |
| RF02 | Conquistas e regras de gamificação (cursos liberados, Premium, moedas, fórum) | 1, 2, 4 |
| RF03 | Recomendação inteligente de cursos | 3 |
| RF04 | Assistente educacional (RAG/LLM) | 3 |
| RF05 | Notificações | 4 |
| RF06 | Receber eventos IoT dos laboratórios e encaminhá-los à plataforma | 5 |

## Matriz cumulativa de ASRs

FURPS+: **F** funcionalidade · **U** usabilidade · **R** confiabilidade · **P** desempenho · **S** suportabilidade (manutenibilidade, testabilidade, modificabilidade) · **+** restrições de implantação/operação.

| ASR | Qualidade (FURPS+) | Desafio | Cenário mensurável | Muda | ADR | Evidência |
|---|---|---|---|---|---|---|
| ASR-01 | Manutenibilidade (S) | 1 | Um RF novo de ranking entra sem alterar pacotes usados pelo RF02 | Estrutura | ADR-001 | Alt. A toca 4 pacotes compartilhados; Alt. B toca 0 (só cria `ranking.*`) |
| ASR-02 | Desempenho (P) | 1 | Ranking de 100 mil alunos responde lendo no máximo 100 linhas por requisição | Dados | ADR-001 | `ORDER BY … LIMIT` no banco + índice `idx_aluno_ranking`; `CT-RNK-02` |
| ASR-03 | Complexidade operacional (S/+) | 1 | Core continua 1 artefato, 1 banco e 1 pipeline | Implantação | ADR-001 | Um único `app` no `docker-compose` |
| ASR-04 | Modificabilidade (S) | 2 | Regra de gamificação muda tocando só `gamificacao.domain`; domínio com 0 imports de framework | Estrutura | ADR-002 | ARQ-04 verde; violação proposital quebra o build |
| ASR-05 | Testabilidade (S) | 2 | Casos de uso testados sem Spring/banco/mocks; adapter trocável sem alterar regra | Estrutura | ADR-002 | CTR-01..05 nos 2 adapters; 0 mocks em CT-SRV |
| ASR-06 | Tolerância a falhas (R) | 3 | IA lenta/parada/5xx: recomendação degradada em ≤ 0,8 s, assistente 503 em ≤ 3 s, conclusão de curso 100% disponível | Comunicação | ADR-003 | Lab: 0,81 s / 3,01 s / conclusão 200 com IA parada |
| ASR-07 | Deploy independente (S/+) | 3 | Modelo novo publicado sem redeploy do Core | Implantação | ADR-003 | Container `ia-service` próprio; versão do modelo na resposta |
| ASR-08 | Escalabilidade (P) | 3 | Carga da IA escala em réplicas próprias, sem replicar Core e banco | Implantação | ADR-003 | Serviço separado no `docker-compose` |
| ASR-09 | Disponibilidade (R) | 4 | Conclusão responde 200 com o provedor de notificação fora | Comunicação | ADR-004 | Lab: 3 × 200 com provedor parado; síncrono deu 500 |
| ASR-10 | Consistência (R) | 4 | Conclusão + recompensa + evento na mesma transação; 0 eventos órfãos ou perdidos | Dados | ADR-004 | EVT-01/02 (rollback não deixa evento) |
| ASR-11 | Recuperabilidade (R) | 4 | Retidos entregues quando o consumidor volta, sem duplicar; DLQ reprocessável | Operação | ADR-004 | 3 retidas → 3 entregues, 0 duplicadas; EVT-04/05 |
| ASR-12 | Conectividade intermitente (R) | 5 | Queda de dispositivo, gateway ou Core: 0 eventos QoS 1 perdidos; duplicata sem efeito | Comunicação | ADR-005 | Lab: 12 publicados → 12 armazenados; 1 duplicata absorvida |
| ASR-13 | Eficiência de comunicação (P) | 5 | Conexão persistente; payload ≤ 100 B por evento | Comunicação | ADR-005 | 89 B por evento; teste `payload < 100` |
| ASR-14 | Interoperabilidade (F/+) | 5 | Core recebe contrato único e não conhece MQTT nem formato de fabricante | Estrutura | ADR-005 | Gateway traduz; módulo `iot` só recebe HTTP |
| ASR-15 | Deploy independente (S/+) | 6 | Mudança num componente roda só o pipeline dele e recria só o container dele | Implantação | ADR-006 | 3 Jenkinsfiles com detecção de mudança + `--no-deps` |
| ASR-16 | Confiabilidade da entrega (R) | 6 | Teste, regra de arquitetura, cobertura do domínio, regra de alerta ou smoke falhando bloqueiam o deploy; smoke falho → rollback | Operação | ADR-006 | ARQ-04 quebra o build; `promtool test rules` verde |
| ASR-17 | Observabilidade (S/+) | 6 | Todo ASR crítico com métrica + alerta no limiar do ADR | Operação | ADR-006 | 6 alertas anotados com ADR; `ComponenteFora` e `IaDegradada` dispararam e resolveram no lab |
| ASR-18 | Desempenho sob carga (P) | AF RF02 | 95% das classificações em ≤ 2 s com 300 usuários simultâneos (RNF01) | Comunicação/Implantação | ADR-007 | k6: p95 680 ms; Prometheus: 99,98% em ≤ 2 s; 0 erros |
| ASR-19 | Tolerância a falhas do ML (R) | AF RF02 | ML lento/fora: resposta em ≤ 1,5 s (degradada ou 503), recuperação sem restart | Comunicação | ADR-007 | Lab: 1,52 s (lento), 0,32 s (parado), 201 ao religar |
| ASR-20 | Ciclo de vida independente do modelo (S/+) | AF RF02 | Versão nova do modelo entra sem redeploy do Core nem do ml-service | Implantação/Dados | ADR-007 | Volume `ml_modelos` + recarga por `atual.json` (pytest) |
| ASR-21 | Controle de acesso (F) | AF RNF03 | 100% das rotas protegidas: sem token/adulterado/expirado → 401; papel ou dono errado → 403, sem chegar ao serviço | Implantação/Comunicação | ADR-009 | Lab: 5 × 401, 7 × 403; CT-GW-03/04/07/08 |
| ASR-22 | Proteção de dados pessoais (F/+) | AF RNF03 | Colaborador não recebe e-mail/CPF de terceiros; 0 e-mails, senhas e tokens no log | Comunicação | ADR-009 | Lab: `l***@facens.br`; contadores 0/0/0; CT-GW-10/11, CT-MSK-01..05 |
| ASR-23 | Identidade propagada (F/S) | AF RNF03 | Serviço recebe JWT + `X-Usuario-Id` do token; cabeçalho forjado pelo cliente é descartado | Comunicação | ADR-009 | CT-GW-06/09 |
| ASR-24 | Disponibilidade da solicitação (R) | AF RF05 | `POST /api/treinamentos` aceito (202) com o ml-service fora do ar | Comunicação | ADR-008 | Lab: 202 com ml-service parado; mensagem parada na fila (`lab-rnf02.txt`) |
| ASR-25 | Idempotência do status (R) | AF RF05 | Status repetido ou fora de ordem é descartado sem corromper o andamento | Dados | ADR-008 | CT-TRN-05/06/07; `atualizarStatus` ignora e loga |
| ASR-26 | Desacoplamento do ciclo de treino (S/+) | AF RF05 | O tempo de treino do ml-service não afeta a disponibilidade do endpoint de solicitação | Comunicação | ADR-008 | `POST` responde em ~10 ms independente da duração do treino (fila absorve) |
| ASR-27 | Autorização humana (F) | AF RF04 | 0 ações que alteram dados executadas sem o dono aprovar; recusada nunca executa; uma decisão por proposta | Comunicação/Dados | ADR-010 | Lab: Core inalterado até aprovar; 409 na 2ª decisão; CT-AG-04..07/13, CT-PRP-01..03 |
| ASR-28 | Escopo do agente (F/+) | AF RF04 | O LLM só enxerga as ferramentas do papel; toda chamada vai à plataforma com o JWT do usuário e é auditada | Comunicação | ADR-010 | Lab: colaborador vê 5 ferramentas, gestor 4; colaborador sem treino; 0 tokens no log; CT-AG-09/10/12, CT-LLM-01 |
| ASR-29 | Disponibilidade sem LLM (R/+) | AF RF04 | `docker compose up --build` sem chave nem download: agente responde; LLM fora → fallback em ≤ 1 tentativa | Implantação | ADR-010 | Modo simulado padrão; CT-LLM-02 (503 do Ollama → simulado) |

## RPCs consolidadas

| RPC | Tipo | Desafios |
|---|---|---|
| Core em Java 17 / Spring Boot 3 | Tecnologia / legado | 1, 2, 3 |
| Equipe de 6 desenvolvedores | Equipe | 1 |
| Banco relacional e legado da AC1 (tabela `aluno`, endpoints `/alunos` usados pelo front) | Legado / dados | 1, 2 |
| Reaproveitar regras existentes; não reescrever o produto para aplicar padrão | Legado | 2 |
| ML/RAG implementados em Python | Tecnologia | 3 |
| Indisponibilidade de IA ou de consumidor externo não bloqueia o fluxo essencial | Premissa de negócio | 3, 4 |
| Broker de mensagens adiciona custo operacional | Infraestrutura | 4, 5 |
| Dispositivos com baixo poder computacional e conectividade intermitente | Integração / infraestrutura | 5 |
| Jenkins na esteira; Prometheus/Grafana no laboratório; artefatos e configurações versionados | Infraestrutura | 6 |

## Índice de ADRs

| ADR | Título | Status |
|---|---|---|
| [ADR-001](#adr-001--evoluir-o-core-para-monólito-modular) | Evoluir o Core para Monólito Modular | Aceito |
| [ADR-002](#adr-002--ports--adapters-hexagonal-no-módulo-gamificação-com-domínio-ddd-puro) | Ports & Adapters no módulo Gamificação | Aceito |
| [ADR-003](#adr-003--ia-como-serviço-python-independente-com-fronteiras-separadas-para-ml-e-rag-no-core) | IA como serviço Python independente | Aceito |
| [ADR-004](#adr-004--conclusão-síncrona--eventos-via-transactional-outbox-no-banco-sem-broker-por-enquanto) | Conclusão síncrona + Transactional Outbox (sem broker) | Aceito |
| [ADR-005](#adr-005--mqtt-qos-1-sessão-persistente--iot-gateway-como-camada-anticorrupção-core-idempotente-sem-segundo-broker) | MQTT + iot-gateway; Core idempotente; sem segundo broker | Aceito |
| [ADR-006](#adr-006--pipeline-jenkins-por-componente-com-gates-arquiteturais--métricas-e-alertas-ligados-aos-adrs) | Pipeline por componente + alertas ligados aos ADRs | Aceito |
| [ADR-007](#adr-007--classificação-de-competência-no-ml-service-via-rest-síncrono-com-timeout-cache-e-degradação) | Classificação de competência no `ml-service` (REST + timeout + cache) | Aceito |
| [ADR-008](#adr-008--rabbitmq-para-o-treino-assíncrono-de-modelos-revê-o-adr-004) | RabbitMQ para o treino assíncrono de modelos (revê o ADR-004) | Aceito |
| [ADR-009](#adr-009--api-gateway-com-jwt-como-ponto-único-de-entrada) | API Gateway com JWT como ponto único de entrada | Aceito |
| [ADR-010](#adr-010--agentes-com-spring-ai-ferramentas-restritas-por-papel-e-aprovação-humana) | Agentes com Spring AI, ferramentas restritas por papel e aprovação humana | Aceito |

---

## Desafio 1 — Drivers e evolução do Core

**Cenário:** o MVP sai de 1.000 para até 100.000 usuários; o ranking cresce mais que o resto; cursos, conquistas e recompensas continuam evoluindo. Manter camadas, ir para monólito modular ou separar serviços?

### 1. RF

- **RF01 Ranking** — novo no B1: `GET /ranking?pagina=0&tamanho=10`.
- **RF02 Conquistas** — já existente (RN2–RN5 da AC1), continua evoluindo.

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| Manutenibilidade | S | Regras de gamificação mudam com frequência e agora dividem o código com o ranking |
| Desempenho | P | O ranking é a leitura que mais cresce; não pode carregar 100 mil alunos em memória |
| Escalabilidade | P | Usuários × 100 |
| Testabilidade | S | Já alta na AC1 (100% Jacoco); aprofundada no Desafio 2 |
| Complexidade operacional | S/+ | Equipe de 6 pessoas precisa operar o que construir |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-01 Manutenibilidade** | **Estrutura:** o código passa a ser agrupado por capacidade de negócio (módulo), não por tipo técnico, para que mexer no ranking não mexa nos pacotes do RF02. |
| **ASR-02 Desempenho do ranking** | **Dados:** ordenação e corte (top N) saem da aplicação e vão para o banco, com índice nas colunas de ordenação. |
| **ASR-03 Complexidade operacional** | **Implantação/operação:** limita a solução a 1 artefato e 1 pipeline enquanto não houver necessidade comprovada de deploy separado. |

**Por que escalabilidade e testabilidade não viraram ASR aqui:** o Core é *stateless* e escala por réplicas atrás de um balanceador; com o top N resolvido no banco, 100× usuários aumenta a carga mas **não muda a estrutura**. Testabilidade já está atendida e só passa a dirigir decisão no Desafio 2.

### 4. RPC

- Core em Java 17 / Spring Boot 3 (não se troca a stack).
- Equipe de 6 desenvolvedores.
- Banco relacional e legado da AC1: tabela `aluno` e endpoints `/alunos` consumidos pelo front Vue precisam continuar funcionando.

### 5. Decisão do Tech Lead

- **Quais RNFs viram ASR?** Manutenibilidade, desempenho do ranking e complexidade operacional.
- **Há necessidade comprovada de escala ou deploy independente?** **Não.** O ranking cresce em *leitura*, e leitura se resolve com consulta paginada + índice + réplicas do mesmo artefato. Não existe cadência de entrega diferente para o ranking nem time separado cuidando dele.
- **A complexidade distribuída é justificável?** **Não agora.** Um serviço de ranking traria rede no caminho, consistência eventual entre moedas e posição, mais um banco ou réplica, mais um pipeline e monitoramento — custo alto para uma equipe de 6 sem um ASR que o pague. O gatilho para rever está nas consequências do ADR-001.

### 6. Alternativas e trade-offs

| Critério | A. Monólito em Camadas | **B. Monólito Modular** | C. Serviço de Ranking |
|---|---|---|---|
| ASR-01 Manutenibilidade | Baixa: ranking espalhado em `web/service/repository/dto`, ao lado do RF02 | **Alta: tudo em `ranking/`, fronteira verificada no build** | Alta (fronteira física) |
| ASR-02 Desempenho | Atende (top N no banco) | **Atende (top N no banco + índice)** | Atende, com escala isolada |
| ASR-03 Complexidade operacional | Baixa | **Baixa (1 artefato)** | Alta (2 deploys, rede, observabilidade distribuída) |
| Consistência moedas × ranking | Transação local | **Transação local** | Eventual |
| Custo de migração | Nenhum | **Médio (reorganizar pacotes)** | Alto |
| Risco principal | Acoplamento cresce a cada RF | Fronteira lógica pode ser furada sem regra automática | Sistema distribuído sem necessidade |

A alternativa A foi efetivamente escrita (só os arquivos que ela acrescentaria) em [`labs/desafio-01/alternativa-a-camadas/`](../../labs/desafio-01/alternativa-a-camadas/) para que a comparação fosse medida, e não opinada.

### 7. Mini-lab / evidência

**Hipótese:** organizar por módulo de negócio permite incluir o RF01 sem acoplar o ranking às classes do RF02, e essa fronteira pode ser **verificada automaticamente**.

**Como reproduzir:** `python labs/desafio-01/analisar_dependencias.py …` (instruções no cabeçalho do script). Relatório completo: [`evidencias/desafio-01/comparacao-dependencias.md`](evidencias/desafio-01/comparacao-dependencias.md).

| Métrica | AC1 (antes) | Alt. A: ranking em camadas | **Alt. B: monólito modular** |
|---|---:|---:|---:|
| Classes / pacotes | 13 / 6 | 16 / 6 | 19 / 9 |
| Pacotes tocados pelo RF01 | — | **4, todos compartilhados com o RF02** | **3, todos novos (`ranking.*`)** |
| Arquivos existentes alterados pelo RF01 | — | 1 (`AlunoRepository` ganha a query do ranking) | 1 (`Aluno` ganha só a anotação do índice) |
| Classes do ranking que importam a entidade JPA `Aluno` | — | 3 | **0** |
| Imports apontando para o pacote da entidade (`*.domain`) | 9 | 12 | 9 (nenhum vindo do ranking) |
| Dependências entre módulos de 1º nível | — | — | **0** |
| Fronteira verificada no build | Não | Não | **Sim** (`ArquiteturaModularTest`, ARQ-01..03) |

| Antes (AC1) | Alternativa A | Alternativa B (escolhida) |
|---|---|---|
| ![antes](evidencias/desafio-01/dependencias-antes.png) | ![alt-a](evidencias/desafio-01/dependencias-alt-a.png) | ![depois](evidencias/desafio-01/dependencias-depois.png) |

**Testes que sustentam a decisão:**

- `ArquiteturaModularTest` — ARQ-01 (módulos só usam o subpacote `api` de módulos declarados), ARQ-02 (todo pacote de 1º nível é um módulo declarado) e ARQ-03 (o verificador detecta uma violação sintética, provando que a regra não é decorativa). Implementado só com a JDK, sem ArchUnit.
- `RankingServiceTest` — CT-RNK-01..03: numeração entre páginas e **tamanho máximo de 100** por requisição (ASR-02).
- `RankingIntegracaoTest` — CT-RNK-04: dados entram pelo módulo Gamificação e saem pelo Ranking no H2 real, na ordem correta.

**Resultado:** a hipótese se confirmou. Na alternativa A o ranking passa a depender da entidade JPA e divide quatro pacotes com o RF02; na B ele não importa nenhuma classe do RF02. O preço é um **acoplamento de schema** (o ranking lê 5 colunas da tabela `aluno` via SQL), registrado como trade-off.

### 8. ADR + C4

#### ADR-001 — Evoluir o Core para Monólito Modular

- **Status:** Aceito.
- **Contexto:** crescimento para 100 mil usuários; ranking com carga crescente de leitura; regras de gamificação em evolução; AC1 organizada por camada técnica dentro de um único pacote `aluno`.
- **ASRs/RPCs:** ASR-01, ASR-02, ASR-03 · Java/Spring Boot, equipe de 6, legado da AC1.
- **Alternativas:** A — manter camadas; B — monólito modular; C — serviço de ranking.
- **Decisão:** B. O Core vira um monólito modular com módulos por capacidade (`gamificacao`, `ranking`; os desafios seguintes acrescentam outros). Cada módulo só expõe o subpacote `api`; as dependências permitidas ficam declaradas em `ArquiteturaModularTest` e são checadas a cada build. O ranking resolve o top N no banco (`ORDER BY … LIMIT/OFFSET`) com índice `idx_aluno_ranking` e página máxima de 100.
- **Consequências:**
  - (+) RF01 entrou sem tocar nos pacotes do RF02; regra de fronteira automática.
  - (+) 1 artefato, 1 banco, transação local — custo operacional igual ao da AC1.
  - (+) se um dia o ranking precisar sair, só `RankingJdbc` é trocado.
  - (−) **tabela compartilhada:** o ranking conhece 5 colunas de `aluno`. Mitigação: uma única classe (`RankingJdbc`) concentra esse conhecimento.
  - (−) escalar o ranking significa escalar o Core inteiro.
  - **Gatilho para reavaliar (C):** p95 do `GET /ranking` acima de 300 ms com réplicas e índice, ou necessidade de cadência de deploy própria para o ranking. A métrica entra no Desafio 6.

#### C4 — Container (após o Desafio 1)

A decisão é **interna ao Core**: no nível Container nada muda além do Core passar a ter módulos. O detalhe dos módulos fica no C4 Component do Desafio 2.

```mermaid
flowchart LR
    aluno(["👤 Aluno<br/>[Pessoa]"])
    front["Front-end<br/>[Container: Vue 3 estático]"]
    core["Core Gamificação<br/>[Container: Spring Boot 3 — monólito modular]<br/>módulos: gamificacao · ranking"]
    db[("Banco relacional<br/>[Container: PostgreSQL / H2]<br/>tabela aluno + idx_aluno_ranking")]
    aluno -->|usa| front
    front -->|REST/JSON /alunos, /ranking| core
    core -->|JPA + JDBC| db
    classDef p fill:#08427b,color:#fff,stroke:#052e56
    classDef c fill:#1168bd,color:#fff,stroke:#0b4884
    classDef d fill:#438dd5,color:#fff,stroke:#2e6295
    class aluno p
    class front,core c
    class db d
```

**Rastreabilidade:** RF01/RF02 → manutenibilidade, desempenho, complexidade operacional → ASR-01/02/03 + RPCs → B vence A (acoplamento) e C (custo operacional) → ADR-001 → C4 Container → comparação de dependências + ARQ-01..03 + CT-RNK-01..04.

---

## Desafio 2 — Organização interna do Core

**Cenário:** regras de ranking, moedas, badges e recompensas mudam com frequência. Domínio, banco, framework e integrações não podem ficar fortemente acoplados.

### 1. RF

RF01 Ranking; RF02 Conquistas e regras de gamificação (RN1–RN5).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Situação na AC1 |
|---|---|---|
| Manutenibilidade | S | Regra e mapeamento JPA na mesma classe (`Aluno` era `@Entity`) |
| Testabilidade | S | O teste do caso de uso precisava mockar o `JpaRepository` do Spring Data |
| Modificabilidade | S | Trocar a forma de persistir obrigaria a editar a classe que contém as regras |
| Facilidade de evolução | S | Novas regras (badges, recompensas) cairiam na mesma classe-entidade |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-04 Modificabilidade** | **Estrutura:** a regra fica num domínio sem JPA nem Spring; mudar uma regra não toca persistência, e mudar a persistência não toca a regra. |
| **ASR-05 Testabilidade** | **Estrutura/dependências:** o caso de uso depende de uma *porta*; nos testes ela é atendida por um adapter em memória, sem Spring, banco ou Mockito. |

Manutenibilidade e facilidade de evolução não viraram ASR novos: já estão cobertas por ASR-01 (módulos) e ASR-04.

### 4. RPC

- O Core continua Spring Boot.
- As regras existentes devem ser reaproveitadas: RN1–RN5 e os cenários BDD da AC1 continuam passando sem alteração de comportamento.
- Não é permitido reescrever o produto só para aplicar um padrão.

### 5. Decisão do Tech Lead

- **Qual dependência realmente precisa ser invertida?** A de **persistência**. Na AC1 o domínio *era* a entidade JPA e o service dependia de `JpaRepository`. Agora: `GamificacaoService → AlunoRepositorio (porta) ← AlunoRepositorioJpa | AlunoRepositorioEmMemoria`. A dependência HTTP já apontava para dentro (controller → caso de uso) e foi mantida. A **transação** continua com `@Transactional` do Spring na camada de aplicação: inverter isso também custaria mais do que protege.
- **O custo estrutural é proporcional?** Só no módulo `gamificacao`, onde as regras mudam. Foram criadas 7 classes (porta, 2 adapters, entidade JPA, repositório Spring Data, `EstadoDoAluno` e `CriterioDoForum`) e **nenhum método de regra foi reescrito**: o diff de `Aluno` só remove anotações e acrescenta `reconstituir`/`estado`. O módulo `ranking` continua fino, já com sua porta `LeituraDoRanking`.
- **DDD, Hexagonal, Clean e Onion são concorrentes?** Não. Hexagonal, Clean e Onion expressam a **mesma regra de dependência** (de fora para dentro) com vocabulários diferentes; usamos o da Hexagonal (porta/adapter). O DDD tático dá o modelo que fica no centro: agregado `Aluno`, política `CriterioDoForum` e exceção de domínio; o Desafio 4 acrescenta evento de domínio. Não adotamos a cerimônia completa da Clean (um *interactor* por caso de uso, *presenters*): custo desproporcional para uma equipe de 6.

### 6. Alternativas e trade-offs

| Critério | A. Camadas atuais (entidade = domínio) | **B. Ports & Adapters no módulo Gamificação** | C. Clean/Onion completa em todos os módulos |
|---|---|---|---|
| ASR-04 Modificabilidade | Baixa: regra presa a anotações JPA | **Alta: domínio puro, verificado (ARQ-04)** | Alta |
| ASR-05 Testabilidade | Média: precisa de mock do Spring Data | **Alta: adapter em memória + teste de contrato** | Alta |
| Classes novas | 0 | **7, num único módulo** | ~25 (porta, *interactor* e *presenter* por caso de uso) |
| Mapeamento domínio ↔ JPA | Nenhum | **1 conversão via `EstadoDoAluno`** | Em todos os módulos |
| Risco | Regra e banco evoluem juntos | Adapters divergirem → mitigado pelo **teste de contrato** | Burocracia, sem ganho nos módulos simples |

### 7. Mini-lab / evidência

**Hipótese:** isolando a regra atrás de uma porta, é possível **trocar o adapter de persistência** (JPA ↔ memória) **sem alterar** domínio, caso de uso ou API, e os testes do domínio continuam valendo.

| Evidência | Resultado | Arquivo |
|---|---|---|
| Teste de contrato da porta (`ContratoAlunoRepositorio`) rodando nos **dois** adapters | CTR-01..05 verdes em `AlunoRepositorioEmMemoriaTest` **e** `AlunoRepositorioJpaTest` (H2 real) | [`testes-desafio-02.txt`](evidencias/desafio-02/testes-desafio-02.txt) |
| Casos de uso sem Spring, banco ou Mockito | CT-SRV-01..08 usando `AlunoRepositorioEmMemoria` | idem |
| Mesmo fluxo pela API com cada adapter (`labs/desafio-02/executar-lab.sh`) | Respostas idênticas; única diferença: o ranking, que lê a tabela por SQL | [`api-perfil-default.txt`](evidencias/desafio-02/api-perfil-default.txt), [`api-perfil-memoria.txt`](evidencias/desafio-02/api-perfil-memoria.txt), [`diff-jpa-x-memoria.txt`](evidencias/desafio-02/diff-jpa-x-memoria.txt) |
| Regra automática do domínio puro | `@Entity` recolocado em `Aluno` → **ARQ-04 falha** e o build quebra | [`arq-04-violacao-dominio.txt`](evidencias/desafio-02/arq-04-violacao-dominio.txt) |

| Métrica | AC1 | B1 (Desafio 2) |
|---|---:|---:|
| Imports `jakarta.persistence` na classe de regras | 6 | **0** |
| Mocks no teste do caso de uso | 1 (`JpaRepository`) | **0** |
| Linhas alteradas em domínio/aplicação/API para trocar o adapter | — | **0** (só o perfil `memoria`) |
| Testes da suíte | 38 | 57 |

**Achado do lab:** o perfil `memoria` deixou o ranking vazio. Isso **confirma** o trade-off do ADR-001: o ranking depende do schema, não da porta. Ficou registrado como gatilho para o Desafio 4 (projeção do ranking alimentada por eventos), e não como defeito a esconder.

### 8. ADR + C4

#### ADR-002 — Ports & Adapters (Hexagonal) no módulo Gamificação, com domínio DDD puro

- **Status:** Aceito.
- **Contexto:** regras de gamificação mudam com frequência; na AC1 a classe de regras era a entidade JPA e os testes do caso de uso dependiam do Spring Data.
- **ASRs/RPCs:** ASR-04, ASR-05 · Spring Boot mantido, regras reaproveitadas, sem reescrita.
- **Alternativas:** A — manter camadas; B — Ports & Adapters no módulo que muda; C — Clean/Onion completa em todo o Core.
- **Decisão:** B. `gamificacao.domain` sem framework (ARQ-04); `gamificacao.application` depende só de portas (ARQ-05); adapters em `gamificacao.adapter.{web, persistence, memoria}`. O adapter é escolhido por perfil Spring (`!memoria` → JPA; `memoria` → mapa). Um **teste de contrato** único garante que todos os adapters se comportam igual.
- **Consequências:**
  - (+) regras testáveis em milissegundos, sem contexto Spring; troca de persistência sem tocar na regra.
  - (+) o mesmo padrão é o "molde" para os adapters de IA (D3), eventos (D4) e IoT (D5).
  - (−) mapeamento domínio ↔ entidade (`EstadoDoAluno`) a cada leitura e escrita.
  - (−) a regra do fórum existe em dois lugares (`CriterioDoForum` no domínio, *query* derivada no adapter JPA). Mitigação: o CTR-04 roda nos dois.
  - (−) `@Transactional` do Spring permanece na aplicação (pragmatismo consciente).

#### C4 — Component do Core (após o Desafio 2)

```mermaid
flowchart TB
    front["Front-end Vue<br/>[Container]"]
    db[("Banco relacional<br/>[Container: PostgreSQL/H2]")]
    subgraph core["Core Gamificação [Container: Spring Boot — monólito modular]"]
        direction TB
        subgraph mg["módulo gamificacao (hexagonal)"]
            ctrl["AlunoController<br/>[adapter de entrada: REST]"]
            uc["GamificacaoService<br/>[caso de uso]"]
            dom["Aluno · CriterioDoForum<br/>[domínio puro]"]
            port{{"AlunoRepositorio<br/>[porta de saída]"}}
            jpa["AlunoRepositorioJpa<br/>[adapter de saída: JPA]"]
            mem["AlunoRepositorioEmMemoria<br/>[adapter: perfil memoria]"]
        end
        subgraph mr["módulo ranking"]
            rctrl["RankingController<br/>[REST]"]
            rsvc["RankingService"]
            rport{{"LeituraDoRanking<br/>[porta]"}}
            rjdbc["RankingJdbc<br/>[adapter: SQL top N]"]
        end
    end
    front -->|"/alunos"| ctrl
    front -->|"/ranking"| rctrl
    ctrl --> uc --> dom
    uc --> port
    jpa -. implementa .-> port
    mem -. implementa .-> port
    jpa -->|JPA| db
    rctrl --> rsvc --> rport
    rjdbc -. implementa .-> rport
    rjdbc -->|"SQL (lê tabela aluno)"| db
    classDef port fill:#fff3cd,stroke:#b38f00,color:#000
    classDef dom fill:#d4edda,stroke:#2e7d32,color:#000
    class port,rport port
    class dom dom
```

**Rastreabilidade:** RF01/RF02 → modificabilidade, testabilidade → ASR-04/05 + RPCs (Spring, reaproveitar regras) → B vence A (acoplamento à JPA) e C (custo) → ADR-002 → C4 Component → CTR-01..05 nos dois adapters + diff da API + violação ARQ-04.

---

## Desafio 3 — Serviço Python e IA

**Cenário:** a plataforma incorpora recomendação inteligente e assistente educacional. Os modelos são feitos em Python, têm ciclo de atualização próprio e carga variável, e podem ficar indisponíveis sem impedir as operações essenciais do Core.

### 1. RF

- **RF03 Recomendação inteligente** — `GET /alunos/{id}/recomendacoes`.
- **RF04 Assistente educacional (RAG)** — `POST /assistente/perguntas`.

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| Deploy independente | S/+ | O modelo é re-treinado e a base do RAG é atualizada em ritmo diferente do Core |
| Escalabilidade | P | Inferência e LLM têm picos próprios (ex.: véspera de prova) |
| Tolerância a falhas | R | A IA vai cair, ficar lenta ou devolver 5xx; o Core não pode cair junto |
| Interoperabilidade | F/+ | Java ↔ Python |
| Desempenho | P | O front não pode esperar indefinidamente pela IA |
| Manutenibilidade | S | Times de dados e de backend evoluem cada lado |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-06 Tolerância a falhas** | **Comunicação:** toda chamada à IA tem timeout por porta e um comportamento degradado definido; nenhuma operação essencial passa pela IA. |
| **ASR-07 Deploy independente** | **Implantação:** a IA vira um container e um pipeline próprios; um modelo novo é publicado sem redeploy do Core. |
| **ASR-08 Escalabilidade** | **Implantação:** a carga variável da IA escala em réplicas do `ia-service`, sem replicar o Core e o banco. |

Interoperabilidade **não** virou ASR: resolve-se com um contrato HTTP/JSON simples, sem afetar a estrutura. Desempenho foi absorvido pelo ASR-06 (o timeout é o limite de latência que o Core aceita).

### 4. RPC

- Core permanece Java / Spring Boot.
- ML e RAG são implementados em Python.
- A indisponibilidade da IA não pode bloquear o fluxo essencial (concluir curso, moedas, ranking).

### 5. Decisão do Tech Lead

- **Python por si só justifica um serviço?** **Não.** A linguagem é uma restrição (RPC), não um driver. O que justifica a fronteira de **processo** são os ASRs: ciclo de deploy próprio (ASR-07), falha isolada — um modelo que trava ou estoura memória não derruba a JVM do Core (ASR-06) — e escala própria (ASR-08).
- **ML e RAG precisam da mesma fronteira?** **Mesmo deployable hoje, fronteiras separadas no Core.** Um único `ia-service` com dois *routers* (mesma stack, mesmo time, um pipeline). No Core, porém, são **duas portas** (`MotorDeRecomendacao`, `AssistenteEducacional`) com clientes, timeouts e degradações diferentes. Separar em dois serviços vira só uma troca de URL. **Gatilho:** adotar um LLM real com custo/latência/GPU diferentes do modelo de recomendação, ou atualizar a base do RAG em cadência própria.
- **Quais ASRs justificam autonomia e escala?** ASR-06, ASR-07 e ASR-08.
- **Qual comportamento degradado é aceitável?**

| Funcionalidade | IA lenta ou fora | Por quê |
|---|---|---|
| Recomendação (RF03) | **200** com catálogo padrão, `degradado=true`, em ≤ 0,8 s | Uma sugestão genérica ainda é útil e o front sabe que é genérica |
| Assistente (RF04) | **503** + `Retry-After: 30`, em ≤ 3 s | Inventar resposta é pior do que não responder |
| Concluir curso, moedas, ranking | **Nenhum impacto** | Não passam pela IA |

### 6. Alternativas e trade-offs

| Critério | A. IA embutida no Core (Java) | B. Módulo acoplado (Python no mesmo deploy, ex.: processo filho/GraalPy) | **C. Serviço Python independente** |
|---|---|---|---|
| RPC "ML/RAG em Python" | **Viola** (reescrever em Java) | Atende, com integração frágil | **Atende** |
| ASR-06 Falha isolada | Não: erro ou memória da IA afeta a JVM | Parcial: mesmo container, mesmo ciclo de vida | **Sim: processo separado + timeout + fallback** |
| ASR-07 Deploy independente | Não | Não (redeploy do Core para trocar modelo) | **Sim (container e pipeline próprios)** |
| ASR-08 Escala própria | Não | Não | **Sim (réplicas do `ia-service`)** |
| Latência | Menor (chamada local) | Baixa | +1 salto de rede (~10–60 ms medidos) |
| Custo operacional | Nenhum novo | Médio (empacotar Python no Core) | **+1 container, +1 pipeline, +1 alvo de monitoramento** |

**ML e RAG juntos ou separados?**

| | **Juntos (um `ia-service`, duas portas no Core)** | Separados (dois serviços) |
|---|---|---|
| Custo hoje | **1 container, 1 pipeline** | 2 de cada |
| Isolamento de falha entre ML e RAG | Parcial (mesmo processo) | Total |
| Mudança futura | **Trocar a URL de uma porta** | — |

### 7. Mini-lab / evidência

**Hipótese:** com o `ia-service` lento ou parado, o Core continua atendendo — recomendação degradada em tempo limitado, assistente com 503 — e o fluxo essencial não é afetado. Quando a IA volta, o Core se recupera **sem restart**.

**Como reproduzir:** `docker compose up -d app ia-service` e depois `bash labs/desafio-03/executar-lab.sh`. O script derruba e religa o `ia-service` sozinho.

Resultado real (FastAPI + Spring Boot rodando, [`lab-ia-indisponivel.txt`](evidencias/desafio-03/lab-ia-indisponivel.txt)):

| Situação da IA | `GET /alunos/{id}/recomendacoes` | `POST /assistente/perguntas` | `POST /alunos/{id}/conclusoes` |
|---|---|---|---|
| No ar | 200 · `origem=IA` · 0,058 s | 200 · 0,011 s | — |
| Lenta (3,5 s) | 200 · **`CATALOGO_PADRAO`, degradado** · **0,81 s** (timeout 0,8 s) | **503** · **3,01 s** (timeout 3 s) | — |
| Parada | 200 · **degradado** · 0,007 s | **503** · 0,005 s | **200 · 0,009 s** |
| Religada | 200 · **`origem=IA`** de novo, sem restart do Core | — | — |

Log do Core com a causa de cada degradação ([`log-core-degradacao.txt`](evidencias/desafio-03/log-core-degradacao.txt)): `SocketTimeoutException - Read timed out` (lenta) e `ConnectException - Connection refused` (parada).

| Testes | O que provam |
|---|---|
| `IaHttpAdapterTest` CT-IA-01..06 | Contra um "ia-service" falso (HttpServer da JDK): resposta normal, 503, lentidão cortada em ~500 ms, serviço desligado e corpo vazio viram `IaIndisponivelException` |
| `RecomendacaoServiceTest` CT-REC-01..04, 07 | Fallback, 503 e contadores de degradação, sem Spring |
| `IaForaDoArIntegracaoTest` CT-REC-05..06 | Core inteiro apontando para uma porta sem IA: **concluir curso funciona** e a recomendação degrada |
| `pytest` no `ia-service` (10 testes) | Contrato, regras do modelo, RAG sem alucinação ("não encontrei") e `/metrics` ([`pytest-ia-service.txt`](evidencias/desafio-03/pytest-ia-service.txt)) |

### 8. ADR + C4

#### ADR-003 — IA como serviço Python independente, com fronteiras separadas para ML e RAG no Core

- **Status:** Aceito.
- **Contexto:** RF03/RF04 em Python, com ciclo de atualização e carga próprios; a IA não pode bloquear o Core.
- **ASRs/RPCs:** ASR-06, ASR-07, ASR-08 · Core Java, IA Python, fluxo essencial independente da IA.
- **Alternativas:** A — IA embutida; B — módulo acoplado; C — serviço independente. ML+RAG juntos × separados.
- **Decisão:** C. Um `ia-service` FastAPI (`/recomendacoes`, `/assistente/perguntas`, `/health`, `/metrics`). No Core, o módulo `recomendacao` tem duas portas atendidas por `IaHttpAdapter` (HTTP/JSON), cada uma com seu timeout (conexão 300 ms; recomendação 800 ms; assistente 3 s) e sua degradação. O módulo lê dados do aluno só pela API pública `gamificacao.api.ConsultaDeAluno` (dependência `recomendacao → gamificacao` declarada no ARQ-01).
- **Consequências:**
  - (+) a IA cai sem derrubar nada essencial; o Core se recupera sozinho quando ela volta.
  - (+) modelo novo = deploy só do `ia-service` (a versão aparece em `modelo` na resposta).
  - (−) +1 container, +1 pipeline, +1 alvo de monitoramento (tratados no Desafio 6).
  - (−) com a IA lenta, **cada** requisição ainda espera o timeout inteiro (0,8 s). **Gatilho:** se `recomendacao_degradada` passar de 5% por 5 min (métrica do D6), adotar *circuit breaker* (Resilience4j) para falhar rápido.
  - (−) o RAG atual é extrativo (sem LLM); plugar um LLM muda só `rag.gerar_resposta`, não o contrato.

#### C4 — Container (após o Desafio 3)

```mermaid
flowchart LR
    aluno(["👤 Aluno<br/>[Pessoa]"])
    front["Front-end<br/>[Container: Vue 3]"]
    core["Core Gamificação<br/>[Container: Spring Boot — monólito modular]<br/>gamificacao · ranking · recomendacao"]
    db[("Banco relacional<br/>[PostgreSQL/H2]")]
    ia["ia-service<br/>[Container: Python 3.12 / FastAPI]<br/>ML: recomendação · RAG: assistente"]
    kb[("Base de conhecimento<br/>[arquivos .md]")]
    aluno --> front
    front -->|"REST/JSON"| core
    core -->|"JPA/JDBC"| db
    core -->|"HTTP/JSON síncrono<br/>timeout 0,8 s (ML) / 3 s (RAG)<br/>falha → degradação"| ia
    ia -->|lê| kb
    classDef p fill:#08427b,color:#fff
    classDef c fill:#1168bd,color:#fff
    classDef n fill:#2e7d32,color:#fff
    classDef d fill:#438dd5,color:#fff
    class aluno p
    class front,core c
    class ia n
    class db,kb d
```

**Rastreabilidade:** RF03/RF04 → tolerância a falhas, deploy independente, escalabilidade → ASR-06/07/08 + RPCs (Python; IA não bloqueia) → C vence A (viola RPC) e B (sem isolamento/deploy) → ADR-003 → C4 Container com protocolo e timeouts → lab com IA lenta/parada/religada + CT-IA/CT-REC.

---

## Desafio 4 — Comunicação e eventos

**Cenário:** ao concluir um curso, o sistema registra a conclusão, calcula recompensas, atualiza informações e pode disparar notificação e analytics. Uma falha de notificação não pode impedir a conclusão do curso.

### 1. RF

- **RF02 Conquistas** — `POST /alunos/{id}/conclusoes` (cursos liberados, Premium, moedas).
- **RF05 Notificações** — aviso ao aluno por um provedor externo (e-mail/push).
- **Eventos de conclusão** — evento `CursoConcluido`, consumido por notificação e por analytics (registro de aprendizagem).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| Tolerância a falhas | R | O provedor de notificação é de terceiros e cai |
| Disponibilidade | R | Concluir curso é a operação mais importante do produto |
| Latência | P | O aluno precisa ver a recompensa na hora |
| Consistência | R | Recompensa e evento não podem divergir (evento sem conclusão, ou conclusão sem evento) |
| Desacoplamento | S | Novos consumidores (badges, projeção do ranking) não podem exigir mexer na conclusão |
| Recuperabilidade | R | O que ficou retido precisa ser entregue quando o consumidor voltar, sem duplicar |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-09 Disponibilidade da conclusão** | **Comunicação:** só o que precisa ser imediato fica síncrono; notificação e analytics saem do caminho da requisição. |
| **ASR-10 Consistência** | **Dados:** conclusão, recompensa e evento são gravados na **mesma transação** do banco (*transactional outbox*): ou tudo, ou nada. |
| **ASR-11 Recuperabilidade** | **Operação:** a entrega tem retentativa com backoff, fila de falhas definitivas (DLQ) com reprocessamento, e consumidores idempotentes. |

Latência não virou ASR separado: separar o síncrono do assíncrono já mantém a conclusão em ~10 ms. Desacoplamento é consequência do ASR-09 (novo consumidor = novo `AssinanteDeEvento`).

### 4. RPC

- Operações essenciais do Core devem concluir mesmo com consumidor externo indisponível.
- Adotar um broker exige custo operacional (mais um componente para instalar, monitorar, fazer backup e atualizar).

### 5. Decisão do Tech Lead

- **Qual resposta precisa ser imediata?** Registrar a conclusão, calcular a recompensa (+3 cursos, Premium, moedas) e atualizar o aluno (que o ranking lê). Tudo **síncrono, numa transação**, e a resposta HTTP já traz o novo estado.
- **Qual pode ser eventual?** Notificação (segundos) e analytics (segundos a minutos). No futuro: badges externos e uma projeção própria do ranking.
- **Que ASR justificaria mensageria?** ASR-09/10/11 justificam **assincronia durável**, mas não necessariamente um **broker**. Um broker se justifica quando houver vários consumidores **externos** independentes (*fan-out* entre serviços), volume acima do que o banco suporta, ou necessidade de *replay* do histórico. Hoje há 1 consumidor externo e volume baixo.
- **RabbitMQ/Kafka resolvem um problema real do fluxo?** Hoje **não**. Publicar direto no broker dentro da conclusão cria o problema da *escrita dupla* (o commit no banco e a publicação no broker não são atômicos), e a correção para isso é... um outbox. Ou seja, o broker **não elimina** o outbox, só acrescenta um componente. Pelo problema do case:

| | RabbitMQ | Kafka |
|---|---|---|
| Modelo | Filas por consumidor, *push*, DLX nativa | Log particionado e retido, *pull* |
| Resolve bem | Distribuir notificações para N consumidores externos com retentativa | *Replay* do histórico, *streaming* de analytics em alto volume |
| Custo para 6 devs | Médio | Alto (partições, retenção, *consumer groups*) |
| **Gatilho no nosso case** | **2º consumidor externo** (ex.: serviço de badges) → o relay passa a publicar num *exchange* | Analytics fora do Core precisando reprocessar o histórico de eventos |

### 6. Alternativas e trade-offs

| Critério | A. REST síncrono na conclusão | B. Assíncrono em memória (`@Async`) | **C. Outbox no banco + relay** | D. Outbox + broker (RabbitMQ) |
|---|---|---|---|---|
| ASR-09 Conclusão com consumidor fora | **Falha (500) e desfaz a conclusão** (medido) | Atende | **Atende (medido)** | Atende |
| ASR-10 Evento × conclusão atômicos | Sim (mas acoplado) | **Não:** evento perdido se o Core cair | **Sim (mesma transação)** | Sim (com outbox) |
| ASR-11 Retentativa/DLQ/reprocesso | Não | Não | **Sim (backoff, FALHOU_DEFINITIVO, `/reprocessar`)** | Sim (DLX) |
| Latência da conclusão | Soma a do provedor | Baixa | **Baixa (+1 INSERT por assinante)** | Baixa |
| Componentes novos | 0 | 0 | **0 (tabela `outbox_entrega`)** | +1 broker |
| Limite | — | — | Vazão do banco; polling a cada 2 s | Custo operacional |

### 7. Mini-lab / evidência

**Hipótese:** com notificação assíncrona via outbox, desligar o provedor **não afeta** a conclusão; o que ficou retido é entregue quando ele volta, uma única vez. Com a alternativa síncrona, o mesmo cenário **derruba** a conclusão.

**Como reproduzir:** `docker compose up -d app notificacao-stub` e depois `bash labs/desafio-04/executar-lab.sh`. Para a parte B: `EVENTOS_ENTREGA=sincrona docker compose up -d app` e `bash labs/desafio-04/executar-lab.sh sincrono`.

**Parte A — decisão adotada (outbox)** · [`lab-assincrono-consumidor-fora.txt`](evidencias/desafio-04/lab-assincrono-consumidor-fora.txt)

| Momento | Conclusões | Outbox `notificacao.conclusao` | Outbox `analytics.aprendizagem` | Provedor |
|---|---|---|---|---|
| Provedor no ar | 200 em 0,059 s | ENTREGUE (1ª tentativa) | ENTREGUE | recebeu "Curso conquistado: Java" |
| Provedor **parado**, 3 conclusões | **200, 200, 200** (6–12 ms) | **3 PENDENTE**, 3 tentativas cada, backoff | **ENTREGUE** (não espera o outro assinante) | — |
| Provedor **volta** | — | **3 ENTREGUE** na 4ª tentativa | — | recebeu Spring, Docker e Git, **0 duplicadas** |

Retentativas registradas no log do Core: [`log-relay-retentativas.txt`](evidencias/desafio-04/log-relay-retentativas.txt) · Recebimentos no provedor: [`log-provedor-notificacao.txt`](evidencias/desafio-04/log-provedor-notificacao.txt)

**Parte B — alternativa rejeitada (síncrona)** · [`lab-sincrono-consumidor-fora.txt`](evidencias/desafio-04/lab-sincrono-consumidor-fora.txt)

| Momento | Resultado |
|---|---|
| Provedor no ar | 200 (0,134 s, a latência do provedor entra na conclusão) |
| Provedor parado | **HTTP 500**, `ConnectException`, e o aluno continua com 1 curso concluído: **a conclusão foi perdida** |

| Testes (Core) | O que provam |
|---|---|
| `OutboxIntegracaoTest` EVT-01..07, 09 | 1 entrega por assinante na mesma transação; **rollback não deixa evento órfão**; consumidor fora não atrasa o outro; reentrega única com `Idempotency-Key`; DLQ + reprocessamento; agendador |
| `EntregaSincronaTest` EVT-08 | A alternativa A medida em teste: provedor fora → conclusão desfeita |
| `EntregaPendenteTest` EVT-U1 | Backoff 1 s, 2 s, 4 s… com teto, e DLQ ao esgotar |
| `NotificacaoDeConclusaoTest`, CT-SRV-09/10, CT-20 | O evento carrega o resultado da regra; regra violada não publica |
| `pytest` do stub | Provedor idempotente (duplicada → 200, sem novo aviso) |

### 8. ADR + C4

#### ADR-004 — Conclusão síncrona + eventos via Transactional Outbox no banco (sem broker por enquanto)

- **Status:** Aceito.
- **Contexto:** a conclusão de curso precisa responder na hora; notificação depende de um provedor externo que cai; analytics e futuros consumidores precisam do mesmo fato.
- **ASRs/RPCs:** ASR-09, ASR-10, ASR-11 · consumidor externo não bloqueia; broker tem custo operacional.
- **Alternativas:** A — REST síncrono; B — `@Async` em memória; C — outbox + relay; D — outbox + broker.
- **Decisão:** C. `GamificacaoService` publica `CursoConcluido` (contrato em `gamificacao.api`). O módulo `eventos` grava uma linha por assinante em `outbox_entrega` **na mesma transação** e um relay agendado (2 s) entrega, uma entrega por transação, com backoff exponencial (1 s → 60 s), até 8 tentativas e depois `FALHOU_DEFINITIVO`; `POST /eventos/outbox/reprocessar` devolve à fila. Assinantes: `notificacao.conclusao` (webhook com `Idempotency-Key`) e `analytics.aprendizagem` (idempotente por `eventoId`). Garantia: **pelo menos uma vez** + idempotência no consumidor.
- **Consequências:**
  - (+) a conclusão não depende de ninguém externo; zero componentes novos de infraestrutura.
  - (+) novo consumidor = novo bean `AssinanteDeEvento`, sem tocar na conclusão.
  - (+) o relay é o ponto de extensão: trocar "chamar o assinante" por "publicar no RabbitMQ" não muda o produtor.
  - (−) consistência **eventual** (até ~2 s no caminho feliz) para notificação e analytics.
  - (−) *polling* no banco e tabela que cresce. Mitigação: índice `idx_outbox_fila`; expurgo de `ENTREGUE` antigos fica para a AF.
  - (−) com mais de uma instância do Core, dois relays podem pegar a mesma linha. Mitigação: hoje há idempotência no consumidor; para escala horizontal, `SELECT … FOR UPDATE SKIP LOCKED` (PostgreSQL).
  - **Gatilho para D (broker):** 2º consumidor externo, ou mais de ~50 eventos/s sustentados no outbox (métrica no D6).

#### C4 — Container (após o Desafio 4)

```mermaid
flowchart LR
    aluno(["👤 Aluno"])
    front["Front-end<br/>[Vue 3]"]
    core["Core Gamificação<br/>[Spring Boot — monólito modular]<br/>gamificacao · ranking · recomendacao<br/>eventos (outbox+relay) · notificacao · analytics"]
    db[("Banco relacional<br/>aluno · outbox_entrega · registro_aprendizagem")]
    ia["ia-service<br/>[FastAPI]"]
    prov["Provedor de notificações<br/>[Sistema externo — e-mail/push]<br/>(lab: notificacao-stub)"]
    aluno --> front -->|REST/JSON| core
    core -->|"JPA (conclusão + evento<br/>na mesma transação)"| db
    core -->|HTTP/JSON síncrono c/ timeout| ia
    core -.->|"HTTP webhook ASSÍNCRONO<br/>(relay do outbox, retry + backoff,<br/>Idempotency-Key)"| prov
    prov -.->|e-mail/push| aluno
    classDef ext fill:#999,color:#fff
    classDef c fill:#1168bd,color:#fff
    class prov ext
    class front,core c
```

#### Sequência do fluxo crítico

```mermaid
sequenceDiagram
    autonumber
    actor A as Aluno
    participant C as Core: GamificacaoService
    participant DB as Banco (1 transação)
    participant R as Relay do outbox (a cada 2 s)
    participant N as Provedor de notificação
    participant AN as Analytics
    A->>C: POST /alunos/{id}/conclusoes
    C->>C: Aluno.concluirCurso() → +3 cursos / Premium
    C->>DB: UPDATE aluno + INSERT outbox_entrega (notificacao, analytics)
    DB-->>C: COMMIT
    C-->>A: 200 com recompensa (≈10 ms) — síncrono
    loop assíncrono
        R->>DB: busca PENDENTE com próxima tentativa vencida
        R->>AN: receber(evento) → ENTREGUE
        R->>N: POST /notificacoes (Idempotency-Key)
        alt provedor fora
            N--xR: ConnectException
            R->>DB: tentativas++, próxima = agora + 2^n s
        else provedor no ar
            N-->>R: 202
            R->>DB: ENTREGUE
        end
    end
```

**Rastreabilidade:** RF02/RF05 + eventos → disponibilidade, consistência, recuperabilidade → ASR-09/10/11 + RPCs (consumidor externo não bloqueia; broker custa) → C vence A (derruba conclusão, medido), B (perde evento) e D (componente sem ASR hoje) → ADR-004 → C4 Container + sequência → lab A × B + EVT-01..09.

---

## Desafio 5 — IoT e MQTT

**Cenário:** laboratórios passam a produzir eventos de presença, início e fim de atividades por dispositivos com poucos recursos e conexão instável. Os eventos devem entrar na plataforma sem acoplar o Core a cada dispositivo.

### 1. RF

**RF06** — receber eventos IoT (`PRESENCA`, `INICIO_ATIVIDADE`, `FIM_ATIVIDADE`) e encaminhá-los ao ecossistema da plataforma (registro de aprendizagem e, depois, gamificação).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| Interoperabilidade | F/+ | Fabricantes e firmwares diferentes; o Core não pode conhecer cada formato |
| Eficiência de comunicação | P | Rádio e CPU limitados: cada byte e cada handshake contam |
| Disponibilidade | R | Os eventos não podem depender de o Core estar no ar naquele segundo |
| Tolerância à conectividade intermitente | R | A rede do laboratório cai; o gateway e o Core também podem cair |
| Escalabilidade | P | Mais bancadas e mais laboratórios |
| Segurança de integração | + | Um dispositivo não pode publicar em nome de outro nem falar direto com o Core |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-12 Tolerância à conectividade intermitente** | **Comunicação:** QoS 1 + sessão persistente no broker + buffer no dispositivo + *ack* manual só depois do aceite do Core. Nenhum evento se perde em queda de dispositivo, gateway ou Core. |
| **ASR-13 Eficiência de comunicação** | **Comunicação/protocolo:** conexão MQTT persistente (sem handshake HTTP/TLS por evento), cabeçalho de 2 bytes e payload compacto (~89 bytes). |
| **ASR-14 Interoperabilidade** | **Estrutura:** um **gateway** (camada anticorrupção) traduz o formato dos dispositivos para um contrato único; o Core não conhece MQTT. |

Segurança de integração entra como **requisito de projeto do gateway** (validação de tópico × dispositivo, DLQ, TLS/ACL em produção), e não como um quarto ASR. Escalabilidade é atendida pelo próprio broker.

### 4. RPC

- Dispositivos com baixo poder computacional.
- Conectividade intermitente.
- Protocolo e broker adicionam componentes operacionais.

### 5. Decisão do Tech Lead

- **REST é suficiente?** Para o dispositivo, **não**. Cada evento exigiria um handshake TCP+TLS+HTTP, o firmware teria de implementar retentativa e buffer contra um endpoint HTTP, o Core precisaria estar alcançável a partir da rede do laboratório, e cada fabricante pressionaria o contrato do Core. Entre o **gateway e o Core**, porém, REST é suficiente: os dois estão no data center, o volume é baixo e o contrato é nosso.
- **O que o MQTT resolve especificamente?** Conexão persistente e leve; **QoS 1** (entrega pelo menos uma vez com retransmissão); **sessão persistente** (o broker guarda as mensagens para o gateway enquanto ele está fora); desacoplamento no tempo entre dispositivo e plataforma; *Last Will* para saber que um dispositivo caiu.
- **Depois do MQTT, existe motivo para outro broker?** **Não.** Não há ASR que peça RabbitMQ/Kafka entre o gateway e o Core. A durabilidade até o Core vem do MQTT (sessão persistente + *ack* manual) e, dentro do Core, do outbox (ADR-004). Um segundo broker duplicaria o mesmo papel.
- **Como impedir duplicidade ou perda relevante?**
  - **Perda:** buffer local no dispositivo (até 500 eventos) → QoS 1 até o broker → broker com `persistence true` e sessão persistente do gateway → gateway só envia o PUBACK depois do 201/200 do Core → retentativa com backoff. O gateway caiu? O broker reentrega o que não teve PUBACK.
  - **Duplicidade:** QoS 1 é "pelo menos uma vez", então duplicatas **vão** acontecer. O Core é **idempotente por `eventoId`** (consulta + `UNIQUE uk_evento_iot`): a reentrega responde 200 `DUPLICADO` sem efeito. QoS 2 (exatamente uma vez) foi descartado: custa 4 mensagens por evento no rádio e não protege o trecho gateway → Core.

### 6. Alternativas e trade-offs

| Critério | A. REST direto (dispositivo → Core) | **B. MQTT + gateway → Core (HTTP)** | C. MQTT + bridge para RabbitMQ/Kafka interno |
|---|---|---|---|
| ASR-12 Queda do Core | Dispositivo precisa reter e reenviar sozinho | **Gateway retém sem PUBACK; broker guarda** | Broker interno guarda |
| ASR-12 Queda do consumidor | — | **Sessão persistente no Mosquitto** | Idem + fila interna |
| ASR-13 Custo por evento no dispositivo | Handshake HTTP(+TLS), ~250 B de JSON + cabeçalhos | **Conexão aberta, ~89 B + 2 B de cabeçalho** | Igual a B |
| ASR-14 Core conhece o dispositivo? | **Sim** (formato e endereço) | **Não** (contrato único via gateway) | Não |
| Componentes novos | 0 | **2 (Mosquitto + gateway)** | 3–4 |
| Justificativa | — | **ASR-12/13/14** | Nenhum ASR além dos atendidos por B |

### 7. Mini-lab / evidência

**Hipótese:** com MQTT QoS 1, sessão persistente, *ack* manual e idempotência no Core, quedas de **dispositivo, gateway e Core** não perdem eventos, e reenvios não duplicam.

**Como reproduzir:** `docker compose up -d app mosquitto iot-gateway` e depois `bash labs/desafio-05/executar-lab.sh`. Resultado real com Mosquitto 2, gateway Python e Core rodando: [`lab-mqtt-falhas.txt`](evidencias/desafio-05/lab-mqtt-falhas.txt).

| Cenário | O que aconteceu | Core (`/iot/eventos/resumo`) |
|---|---|---|
| 1. Caminho feliz (3 eventos de **89 bytes**, QoS 1) | gateway → Core 201 | armazenados **3** |
| 2. **Gateway fora**, 3 eventos publicados | nada chega ao Core; ao religar, o gateway conecta com `sessao retomada=True` e recebe os 3 retidos pelo broker | armazenados **6** |
| 3. **Core fora**, 2 eventos | gateway retém sem PUBACK e tenta em 1 s, 2 s, 4 s, 8 s; Core volta → 201 | armazenados **8** |
| 4. **Rede do dispositivo cai** após 2 de 4 eventos | 2 vão para o buffer local e são descarregados ao reconectar | armazenados **12** |
| 5. **Reenvio do mesmo id** (sem PUBACK no dispositivo) | Core 200 `DUPLICADO` | armazenados **12**, duplicados **1** |
| 6. **Payload inválido** (`t: "X"`) | gateway não insiste: publica em `lab/dlq` com o motivo e confirma | inalterado |
| **Final** | **12 publicados → 12 armazenados, 0 perdidos, 1 duplicata sem efeito**; os 12 chegaram ao analytics pelo outbox | `eventosDeLaboratorio: 12` |

Log do gateway com `sessao retomada=True` e o backoff: [`log-iot-gateway.txt`](evidencias/desafio-05/log-iot-gateway.txt) · métricas Prometheus do gateway (usadas no D6): [`metricas-iot-gateway.txt`](evidencias/desafio-05/metricas-iot-gateway.txt).

| Testes | O que provam |
|---|---|
| `EventoIotIntegracaoTest` IOT-01..04 (Core) | Novo → 201 + outbox; reentrega → 200 sem efeito; evento atrasado aceito; 9 tipos de inválido → 422 |
| `test_transformacao.py` (9) | Tradução compacto → contrato; payload < 100 B; **dispositivo não publica em nome de outro**; tópico fora do padrão |
| `test_encaminhador.py` (4) | 201/200 confirmam; 5xx e Core desligado **não confirmam** e reenviam com backoff 1, 2, 4 s; inválido → DLQ ([`pytest-iot-gateway.txt`](evidencias/desafio-05/pytest-iot-gateway.txt)) |

### 8. ADR + C4

#### ADR-005 — MQTT (QoS 1, sessão persistente) + iot-gateway como camada anticorrupção; Core idempotente; sem segundo broker

- **Status:** Aceito.
- **Contexto:** dispositivos limitados em rede instável precisam entregar eventos de laboratório sem acoplar o Core a cada um.
- **ASRs/RPCs:** ASR-12, ASR-13, ASR-14 · baixo poder computacional, conectividade intermitente, broker custa operação.
- **Alternativas:** A — REST direto; B — MQTT + gateway; C — MQTT + broker interno.
- **Decisão:** B. Tópico `lab/<laboratorio>/<dispositivo>/eventos`, payload compacto `{id,d,t,a,ts,at}`, QoS 1, *Last Will* em `…/status`. Mosquitto com persistência. `iot-gateway` (Python) com `clean_session=False`, `manual_ack=True`, fila interna e retentativa exponencial (1 → 30 s); inválidos vão para `lab/dlq`. O Core expõe `POST /iot/eventos` (módulo `iot`, dependência `iot → gamificacao.api` declarada), idempotente por `eventoId`, e publica `EventoDeLaboratorioRecebido` no outbox (ADR-004), que o analytics consome.
- **Consequências:**
  - (+) 0 perda nos 3 tipos de queda testados; duplicatas absorvidas no Core.
  - (+) trocar ou acrescentar fabricante muda só `transformacao.py`.
  - (−) +2 componentes (broker e gateway) para operar e monitorar (métricas `iot_*` no D6).
  - (−) com o Core fora por muito tempo, as mensagens acumulam no broker (`max_queued_messages 100000`) e o buffer do dispositivo é finito (500).
  - (−) **Segurança no lab é mínima** (`allow_anonymous true`). Para produção: listener TLS 8883, credencial ou certificado **por dispositivo**, ACL `pattern write lab/+/%c/eventos` (cada cliente só publica no próprio tópico) e gateway com usuário só de leitura. A validação tópico × dispositivo do gateway já está implementada e testada.

#### C4 — Container (após o Desafio 5)

```mermaid
flowchart LR
    disp["Dispositivo de bancada<br/>[Sistema externo: firmware]<br/>buffer local + QoS 1"]
    mq[("Mosquitto<br/>[Container: broker MQTT 2]<br/>persistência + sessões")]
    gw["iot-gateway<br/>[Container: Python]<br/>tradução · ack manual · DLQ"]
    core["Core Gamificação<br/>[Spring Boot]<br/>módulo iot (idempotente) → outbox"]
    db[("Banco relacional<br/>evento_iot · outbox_entrega")]
    an["analytics<br/>(módulo do Core)"]
    disp -->|"MQTT 3.1.1 · QoS 1<br/>lab/LAB/disp/eventos (~89 B)"| mq
    mq -->|"MQTT · sessão persistente<br/>(clean_session=false)"| gw
    gw -->|"HTTP/JSON POST /iot/eventos<br/>contrato único"| core
    gw -.->|"inválidos → lab/dlq"| mq
    core --> db
    core -.->|"EventoDeLaboratorioRecebido<br/>(outbox)"| an
    classDef ext fill:#999,color:#fff
    classDef c fill:#1168bd,color:#fff
    classDef n fill:#2e7d32,color:#fff
    class disp ext
    class core,an c
    class gw,mq n
```

**Rastreabilidade:** RF06 → conectividade intermitente, eficiência, interoperabilidade → ASR-12/13/14 + RPCs (dispositivo fraco, rede instável, broker custa) → B vence A (dispositivo e Core acoplados, handshake por evento) e C (broker sem ASR) → ADR-005 → C4 Container com protocolos → lab com 6 cenários (0 perdas, 1 duplicata absorvida) + IOT-01..04 + pytest.

---

## Desafio 6 — CI/CD e observabilidade

**Cenário:** depois das decisões anteriores, a solução tem Core Java, serviço(s) Python, broker MQTT e componentes de integração. A arquitetura só se sustenta se a equipe conseguir testar, implantar e observar cada parte com segurança.

### 1. RF

Todos os RFs afetados pelos componentes construídos (RF01–RF06), mais a operação e a evolução da solução.

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| Observabilidade | S/+ | Saber, em produção, se as decisões dos ADRs continuam valendo |
| Deploy independente | S/+ | Prometido nos ADR-003 e ADR-005; sem pipeline próprio, fica só no papel |
| Confiabilidade | R | Nada quebrado pode chegar à homologação |
| Testabilidade | S | Os gates precisam ser automáticos e rápidos |
| Recuperabilidade | R | Deploy ruim precisa voltar sozinho |
| Desempenho | P | Gatilhos de latência (ranking, conclusão, IA) precisam ser medidos |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-15 Deploy independente** | **Implantação:** um pipeline por componente com deploy próprio; mudança no `ia-service` não rebuilda nem reinicia o Core. |
| **ASR-16 Confiabilidade da entrega** | **Operação:** gates automáticos bloqueiam o deploy (testes, regras de arquitetura, cobertura do domínio, testes de alerta, smoke) e o smoke com falha faz rollback para a imagem `:estavel`. |
| **ASR-17 Observabilidade** | **Operação:** cada ASR crítico dos desafios anteriores ganha uma métrica e um alerta com o limiar do seu ADR. |

### 4. RPC

- Jenkins é a base da esteira.
- Prometheus/Grafana são as ferramentas do laboratório.
- Artefatos e configurações devem ser versionados (Jenkinsfiles, `prometheus.yml`, `alertas.yml`, dashboard JSON, provisionamento do Grafana, `docker-compose.yml`).

### 5. Decisão do Tech Lead

- **Serviços independentes exigem pipelines independentes?** **Sim, os que têm deploy independente por decisão arquitetural:** Core, `ia-service` e `iot-gateway`. Cada Jenkinsfile só executa se o próprio caminho mudou desde o último build verde (`git diff` no stage *Detectar mudanças*) e faz deploy com `docker compose up -d --no-deps <serviço>`. **Não** ganham pipeline o `notificacao-stub` (simula um terceiro) e as imagens de terceiros (Mosquitto, Prometheus, Grafana), que são versionadas por tag no compose.
- **O que deve bloquear o deploy?**

| Gate (stage) | Protege qual decisão | Componente |
|---|---|---|
| Testes de unidade + Cucumber (RN1–RN5) | Regras de negócio da AC1 (RPC do D2) | Core |
| `ArquiteturaModularTest` ARQ-01..05 | ADR-001 (fronteiras) e ADR-002 (domínio puro) | Core |
| JaCoCo: domínio 100%, projeto ≥ 95% linhas / ≥ 90% branches | ADR-002 (regra totalmente testada) | Core |
| `promtool test rules` | ADR-006 (alerta errado = cegueira) | Core/observabilidade |
| `pytest` | Contrato, degradação e idempotência dos serviços | ia-service, iot-gateway |
| Smoke test: health, `/ranking` e **métricas dos ADRs expostas** | Implantação saudável e observável | todos (rollback se falhar) |

- **Quais métricas validam os ASRs anteriores?**

| ASR / ADR | Métrica (Prometheus) | Alerta (limiar = decisão do ADR) | Painel no Grafana |
|---|---|---|---|
| ASR-02 / ADR-001 | `http_server_requests_seconds_bucket{uri="/ranking"}` | `RankingLento`: p95 > 300 ms por 5 min → **reavaliar separar o ranking** | p95 do GET /ranking |
| ASR-06 / ADR-003 | `ia_recomendacoes_total{origem}`, `ia_assistente_indisponivel_total`, `ia_latencia_segundos` | `IaDegradada`: > 5% saindo do catálogo padrão por 1 min → **circuit breaker** | % degradadas · por origem · p95 do ia-service |
| ASR-07/15 | `up{job}` | `ComponenteFora`: alvo sem resposta por 30 s | Componentes no ar |
| ASR-09/10 / ADR-004 | `http_server_requests_seconds_bucket{uri="/alunos/{id}/conclusoes"}` | — (deve ficar baixo mesmo com provedor fora) | p95 da conclusão |
| ASR-11 / ADR-004 | `outbox_entregas{status}`, `outbox_pendente_mais_antiga_seconds` | `NotificacoesRetidas` (> 120 s) · `OutboxComFalhaDefinitiva` (DLQ > 0) | outbox por status · idade da mais antiga |
| ASR-12 / ADR-005 | `iot_eventos_recebidos_total{resultado}`, `iot_retentativas_total`, `iot_fila_interna` | `IotGatewayRetendoEventos` | eventos IoT · retentativas e fila |

- **Como distinguir métrica técnica de evidência arquitetural?** Uma **métrica técnica** diz se o processo está saudável (CPU, heap, req/s, taxa de 5xx). Uma **evidência arquitetural** mede o **cenário de um ASR com o limiar escrito no ADR** e tem uma **ação** associada. Exemplo: `ia_recomendacoes_total{origem="catalogo_padrao"}` subindo não é "erro"; é o ADR-003 funcionando (degradação). Já passar de 5% por 1 minuto é o gatilho registrado para mudar a arquitetura (circuit breaker). Por isso todo alerta do `alertas.yml` tem a anotação `adr`.

### 6. Alternativas e trade-offs

| Critério | Pipeline único (tudo junto) | **Pipeline por componente** |
|---|---|---|
| ASR-15 Deploy independente | Não: mudar o RAG rebuilda e reinicia o Core | **Sim: só o componente alterado** |
| Tempo de feedback | Soma de todos os builds (Maven + 2 × pytest + 3 imagens) | **Só o que mudou** |
| Blast radius de um deploy ruim | Todos os componentes | **Um componente, com rollback próprio** |
| Custo | 1 Jenkinsfile | **3 Jenkinsfiles (mesma estrutura, ~100 linhas cada)** |
| Risco | — | Versões incompatíveis entre componentes. Mitigação: contratos testados dos dois lados (CT-IA, pytest do ia-service, IOT-01..04, pytest do gateway) |

Sobre a seleção de métricas: cada uma das escolhidas mede um cenário de ASR. Métricas genéricas (JVM, CPU) continuam expostas pelo Actuator, mas não viraram alerta porque não dizem nada sobre as decisões.

### 7. Mini-lab / evidência

**Hipótese:** o Jenkins bloqueia um deploy que viola uma decisão arquitetural, e uma condição provocada (IA parada) aparece como alerta com o ADR correspondente e se resolve sozinha quando o componente volta.

| Evidência | Resultado | Arquivo |
|---|---|---|
| Suíte do Core (o que o stage *Build + testes + gates* roda) | **91 testes, 0 falhas** | [`testes-core-final.txt`](evidencias/desafio-06/testes-core-final.txt) |
| Gate de cobertura | **100% linhas e branches** (gate: domínio 100%; projeto 95%/90%) | [`jacoco-gate.txt`](evidencias/desafio-06/jacoco-gate.txt) |
| Gate de regras de alerta | `promtool check` + **4 testes unitários de alerta** (IA fora → `ComponenteFora` + `IaDegradada`; IA saudável → nenhum; outbox parado → `NotificacoesRetidas`; Core fora → `IotGatewayRetendoEventos`) | [`promtool-validacao.txt`](evidencias/desafio-06/promtool-validacao.txt) |
| Gate de arquitetura bloqueando | Violação proposital (`@Entity` no domínio) → ARQ-04 falha → `mvn verify` falha → stage vermelho, sem deploy | [`arq-04-violacao-dominio.txt`](evidencias/desafio-02/arq-04-violacao-dominio.txt) (mesmo teste do pipeline) |
| Condição provocada: `ia-service` parado com tráfego (stack completa) | Os 3 alvos `up` → IA parada: `ComponenteFora` **FIRING em ~50 s** e `IaDegradada` (> 5% no catálogo padrão) **FIRING em ~90 s** → IA religada: os dois **resolvidos em ~70 s**, sem intervenção | [`lab-alerta-ia-parada-completo.txt`](evidencias/desafio-06/lab-alerta-ia-parada-completo.txt) · validação inicial só com Prometheus: [`lab-alerta-ia-parada-parcial.txt`](evidencias/desafio-06/lab-alerta-ia-parada-parcial.txt) |

> **Evidências visuais a capturar com a stack completa:** prints do Jenkins (3 jobs, build bloqueado pelo ARQ-04, deploy só de um componente) e do Grafana/Prometheus (dashboard em vermelho e recuperado, alertas FIRING/resolvidos). O passo a passo e os nomes dos arquivos estão em [`CHECKLIST-PRINTS.md`](CHECKLIST-PRINTS.md).

### 8. ADR + C4

#### ADR-006 — Pipeline Jenkins por componente com gates arquiteturais + métricas e alertas ligados aos ADRs

- **Status:** Aceito.
- **Contexto:** a solução tem 3 componentes nossos com deploy independente e 3 componentes de infraestrutura; as decisões anteriores têm gatilhos que precisam ser medidos.
- **ASRs/RPCs:** ASR-15, ASR-16, ASR-17 · Jenkins, Prometheus/Grafana, tudo versionado.
- **Alternativas:** pipeline único × pipeline por componente; métricas técnicas genéricas × evidências arquiteturais.
- **Decisão:** três Jenkinsfiles (`Jenkinsfile`, `servicos/ia-service/Jenkinsfile`, `servicos/iot-gateway/Jenkinsfile`) com detecção de mudança, gates bloqueantes, imagem com tag do commit, deploy `--no-deps`, smoke e rollback para `:estavel`. Core com Actuator + Micrometer (`/actuator/prometheus`); métricas arquiteturais publicadas por cada módulo (`MeterBinder` em `recomendacao`, `eventos` e `iot`); serviços Python com `prometheus_client`. Prometheus com 3 jobs e 6 alertas anotados com o ADR; Grafana provisionado com o dashboard **"Arquitetura B1 – evidências dos ADRs"** (10 painéis). O gate de cobertura passa de "100% em tudo" para **100% no domínio e 95%/90% no projeto**, porque o rigor máximo fica onde está a regra.
- **Consequências:**
  - (+) a promessa de deploy independente (ADR-003/005) passa a ser verificável; quebrar uma fronteira bloqueia a entrega.
  - (+) cada gatilho de reavaliação (ranking, circuit breaker, outbox) é um alerta, não uma lembrança.
  - (−) 3 pipelines para manter; Jenkins com acesso ao Docker do host (aceitável só em laboratório).
  - (−) os gauges do outbox consultam o banco a cada *scrape* (10 s); com volume alto, trocar por contadores incrementais.
  - (−) contratos entre componentes testados dos dois lados, mas sem *contract testing* formal (Pact): fica para a AF.

#### C4 — Deployment (laboratório, `docker compose`)

```mermaid
flowchart TB
    dev(["👩‍💻 Equipe (6 devs)"])
    gh[("GitHub<br/>KaiqueVA/Devops-Facens")]
    disp["Dispositivos de bancada<br/>[externo]"]
    prov["Provedor de notificação<br/>[externo]"]
    subgraph host["Docker host do laboratório — rede gamificacao-ead_default"]
        jen["jenkins:8081<br/>3 pipelines (profile ci)"]
        subgraph app_n["Componentes com pipeline próprio"]
            core["app:8080<br/>gamificacao/core:&lt;commit&gt;"]
            ia["ia-service:8000<br/>gamificacao/ia-service:&lt;commit&gt;"]
            gw["iot-gateway:9101<br/>gamificacao/iot-gateway:&lt;commit&gt;"]
        end
        subgraph infra["Infraestrutura (imagens versionadas por tag)"]
            pg[("postgres:5432")]
            mq[("mosquitto:1883")]
            stub["notificacao-stub:8090"]
            prom["prometheus:9090<br/>alertas.yml"]
            graf["grafana:3000<br/>dashboard B1"]
        end
    end
    dev -->|push| gh -->|checkout| jen
    jen -->|"build · gates · docker compose up --no-deps"| core & ia & gw
    core --> pg
    core -->|HTTP| ia
    core -.->|webhook| stub
    stub -.-> prov
    disp -->|MQTT| mq --> gw -->|HTTP| core
    prom -->|scrape /actuator/prometheus| core
    prom -->|scrape /metrics| ia & gw
    graf -->|PromQL| prom
```

**Rastreabilidade:** RF01–RF06 + operação → deploy independente, confiabilidade, observabilidade → ASR-15/16/17 + RPCs (Jenkins, Prometheus/Grafana, versionado) → pipeline por componente vence pipeline único; evidência arquitetural vence métrica genérica → ADR-006 → C4 Deployment → gates (91 testes, ARQ, JaCoCo, promtool) + `ComponenteFora` e `IaDegradada` provocados e resolvidos na stack completa.

---

## AF — RF02 + RNF01: classificação de competência por ML

**Responsável:** Micael Teodoro de Almeida (234941) · **Issues:** #4 (RF02) e #5 (RNF01) · **Branch:** `feature/rf02-classificacao-ml`

**Cenário (estudo de caso da AF):** colaboradores fazem avaliações de competência e a plataforma classifica o nível de cada um com ML. A consulta de classificação é interativa (o colaborador espera a resposta na tela) e precisa aguentar picos de 300 usuários simultâneos. O ML é Python e evolui separado do Core.

### 1. RF

- **RF02 Classificar o nível de competência do colaborador utilizando ML.** `POST /api/competencias/classificacoes` classifica em `INICIANTE`, `INTERMEDIARIO` ou `AVANCADO` e registra o resultado; `GET /api/colaboradores/{id}/competencia` devolve a última classificação. O colaborador é o aluno já cadastrado no RF01 da AC1 (reuso, sem cadastro novo).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| **RNF01** 95% das classificações em até 2 s com 300 usuários simultâneos | P | Requisito mensurável do PDF; vira o limite de timeout do Core |
| Evolução independente da IA (RNF04 do PDF) | S/+ | Modelo novo (retreino do RF05) sem redeploy do Core |
| Tolerância a falhas | R | O ml-service pode cair ou ficar lento; o Core não pode travar nem cair junto |
| Interoperabilidade | F/+ | Java ↔ Python por contrato HTTP/JSON |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-18 Desempenho sob carga (RNF01)** | **Comunicação + implantação:** REST síncrono com timeout que cabe no orçamento (0,3 s conexão + 1,5 s leitura < 2 s), cache de resultados no Core e modelo leve (RandomForest, inferência em milissegundos). |
| **ASR-19 Tolerância a falhas do ML** | **Comunicação:** falha ou lentidão do ML vira resposta degradada (última classificação) ou 503 rápido, nunca espera indefinida nem erro 500. |
| **ASR-20 Ciclo de vida independente do modelo** | **Implantação/dados:** modelo versionado em volume próprio (`ml_modelos`); versão nova entra sem reiniciar o Core nem o ml-service. |

### 4. RPC

- Core continua Java/Spring Boot (monólito modular, ADR-001) e o módulo novo segue a hexagonal (ADR-002).
- ML em Python com FastAPI (exigência da AF).
- Equipe pequena: nenhuma infraestrutura nova além de um container (RNF05 do PDF).

### 5. Decisões

- **Por que um serviço novo (`ml-service`) e não uma rota a mais no `ia-service`?** O `ia-service` já documentou o gatilho de separação no ADR-003: "atualizar em cadência própria". A classificação tem ciclo de retreino próprio (RF05, assíncrono via RabbitMQ) e uma meta de latência sob carga (RNF01) que o RAG não tem. Separar isola a carga de inferência e deixa o `ia-service` intacto.
- **Por que REST síncrono e não mensageria?** O colaborador espera a resposta na tela (resposta imediata) e a inferência leva milissegundos. Fila só acrescentaria latência e complexidade. A mensageria fica para o **treino** (RF05), que é demorado e precisa sobreviver ao ML fora (RNF02).
- **Comportamento degradado aceitável:**

| Situação do ML | Resposta do Core | Por quê |
|---|---|---|
| No ar | **201** com nível, confiança e versão do modelo | Caminho normal |
| Lento (acima de 1,5 s) | **200** com a última classificação, `degradado=true`, em ~1,5 s | Cumpre os 2 s do RNF01 e o front avisa que é a última |
| Fora e colaborador **com** histórico | **200** degradado, imediato | Uma classificação recente ainda é útil |
| Fora e colaborador **sem** histórico | **503** + `Retry-After: 30`, imediato | Inventar nível é pior do que não responder (mesma regra do assistente no ADR-003) |

### 6. Alternativas e trade-offs

| Critério | A. Modelo dentro do Core (Java, ex.: Tribuo/ONNX) | B. Rota nova no `ia-service` | **C. `ml-service` próprio + REST com timeout e cache** |
|---|---|---|---|
| RPC "ML em Python/FastAPI" | **Viola** | Atende | **Atende** |
| ASR-18 Desempenho sob carga | Melhor latência (sem rede), mas a CPU da inferência disputa com o Core | Carga do ML disputa com o RAG | **Escala só o que precisa; cache absorve repetição** |
| ASR-19 Falha isolada | Não | Parcial (cair um derruba o outro) | **Sim** |
| ASR-20 Modelo evolui sozinho | Não (redeploy do Core) | Sim, mas no mesmo ciclo do RAG | **Sim, em ciclo próprio** |
| Custo operacional | Nenhum novo | Nenhum novo | +1 container, +1 pipeline, +1 alvo no Prometheus |

**Cache no Core: sim ou não?** O modelo é determinístico: as mesmas notas e cursos dão o mesmo nível. Um cache LRU de 60 s no adapter (sem dependência nova) evitou **66%** das chamadas ao ML no teste de carga. Trade-off: uma versão nova do modelo leva até 60 s para valer nas entradas já cacheadas. É aceitável porque o retreino é raro e a resposta sempre informa `modeloVersao`.

### 7. Mini-lab / evidência

**Hipótese:** com 300 usuários simultâneos, 95% das classificações respondem em até 2 s; com o ML lento ou parado, o Core responde dentro do orçamento (degradado ou 503) e se recupera sozinho quando o ML volta.

**Como reproduzir:** `docker compose up -d --build` e depois `bash labs/af-rnf01/executar-lab.sh`. O script derruba e religa o `ml-service` sozinho e roda o k6 em um container (`docker compose --profile carga run --rm k6`).

Resultado real ([`lab-rnf01.txt`](evidencias/af-rnf01/lab-rnf01.txt)):

| Situação do ML | `POST /api/competencias/classificacoes` |
|---|---|
| No ar | **201** · `origem=ML` · 0,026 s |
| Lento (3 s) | **200** · `ULTIMA_CLASSIFICACAO`, degradado · **1,52 s** (timeout 1,5 s, dentro dos 2 s) |
| Parado, com histórico | **200** · degradado · 0,32 s |
| Parado, sem histórico | **503** + `Retry-After` · 0,32 s |
| Religado | **201** · `origem=ML` de novo, sem restart do Core |

**Carga (k6, 300 usuários virtuais, 2 min 10 s, PostgreSQL real):**

| Métrica | Resultado | RNF01 |
|---|---|---|
| p95 da classificação (k6) | **680 ms** | < 2 s ✅ |
| p99 / máximo | 1,08 s / 2,44 s | — |
| Classificações em até 2 s (medido pelo Core no Prometheus, bucket SLO de 2 s) | **99,98%** | ≥ 95% ✅ |
| Requisições com erro | **0** de 25.643 classificações | — |
| Vazão | 195 iterações/s | — |
| Cache do Core | 16.854 acertos × 8.795 chamadas ao ML (**66%** evitadas) | — |

O threshold `p(95)<2000` está no próprio script do k6: se o RNF01 deixar de ser atendido, o teste **falha**. Resumo bruto em [`testes-carga/resultados/resumo-rnf01.json`](../../testes-carga/resultados/resumo-rnf01.json).

| Testes | O que provam |
|---|---|
| `AvaliacaoTest` CT-CMP-01..04 | Regras do domínio puro (acertos entre 0 e total, 1 a 20 avaliações, confiança entre 0 e 1) |
| `ClassificacaoServiceTest` CT-CMP-05..10 | Caso de uso só com fakes das portas (sem Spring, sem mocks): uso do histórico de cursos, degradação, 503 e contadores |
| `MlHttpAdapterTest` CT-ML-01..06 | Contra um ml-service falso (HttpServer da JDK): contrato, 503, lentidão cortada em ~500 ms, serviço desligado, cache por conteúdo (ordem não importa) e falha nunca cacheada |
| `CompetenciaIntegracaoTest` CT-CMP-11..13 | HTTP → caso de uso → adapter → banco: 201/200/400/404/503 + `Retry-After` |
| `ArquiteturaModularTest` ARQ-01..05 | Módulo `competencia` declarado (`competencia → gamificacao.api`), domínio sem framework e aplicação sem adapter |
| `pytest` no `ml-service` (12 testes) | Treino, versionamento, recarga de versão publicada por outro processo, níveis ordenados, contrato, validação, inferência < 100 ms e `/metrics` ([`pytest-ml-service.txt`](evidencias/af-rnf01/pytest-ml-service.txt)) |
| `promtool test rules` | Alertas `ClassificacaoForaDoRnf01` e `ClassificacaoDegradada` disparam e não disparam quando devem |

**Observabilidade (ADR-006 estendido):** o Prometheus coleta o `ml-service` (`ml_classificacoes_total`, `ml_latencia_segundos`, `ml_modelo_info{versao}`) e o Core (`competencia_classificacoes_total{origem}`, `competencia_cache_total{resultado}` e o histograma HTTP com bucket SLO de 2 s). O dashboard "Arquitetura B1" ganhou 3 painéis ADR-007.

### 8. ADR + C4

#### ADR-007 — Classificação de competência no `ml-service`, via REST síncrono com timeout, cache e degradação

- **Status:** Aceito.
- **Contexto:** RF02 exige ML (Python) e o RNF01 exige 95% das respostas em até 2 s com 300 usuários. O modelo será retreinado de forma assíncrona (RF05) e precisa evoluir sem afetar o cadastro (RNF04 do PDF). A equipe é pequena (RNF05 do PDF).
- **ASRs/RPCs:** ASR-18, ASR-19, ASR-20 · Core Java, ML em Python/FastAPI, sem infraestrutura nova além de um container.
- **Alternativas:** A — modelo dentro do Core; B — rota nova no `ia-service`; C — `ml-service` próprio.
- **Decisão:** C. Um `ml-service` FastAPI com scikit-learn (`RandomForest`, 50 árvores) em `/classificacoes`, `/modelos/atual`, `/health` e `/metrics`. O modelo é versionado (`v1`, `v2`, …) no volume `ml_modelos`; `modelo.treinar()` gera a próxima versão e qualquer processo recarrega a versão nova sem restart (o RF05 usa essa função). No Core, o módulo `competencia` é hexagonal: a porta `ClassificadorDeCompetencia` é atendida pelo `MlHttpAdapter` (conexão 300 ms, leitura 1,5 s, cache LRU de 60 s) e a porta `ClassificacaoRepositorio` pelo adapter JPA (tabela `classificacao_competencia`). O colaborador é lido só pela API pública `gamificacao.api.ConsultaDeAluno` (dependência `competencia → gamificacao` declarada no ARQ-01).
- **Consequências:**
  - (+) RNF01 medido e atendido com folga: p95 de 680 ms e 99,98% em até 2 s com 300 usuários.
  - (+) ML lento ou fora nunca segura a requisição além de ~1,5 s; o Core se recupera sozinho quando o ML volta.
  - (+) modelo novo entra sem redeploy (a versão aparece em `modeloVersao` em toda resposta).
  - (−) +1 container, +1 pipeline (`servicos/ml-service/Jenkinsfile`), +1 alvo de monitoramento.
  - (−) cache de 60 s: versão nova do modelo demora até 60 s para valer em avaliações já cacheadas.
  - (−) com o ML lento, cada requisição ainda espera o timeout inteiro (1,5 s). **Gatilho:** se o alerta `ClassificacaoDegradada` (> 5% por 1 min) disparar com frequência, adotar circuit breaker (Resilience4j), igual ao gatilho do ADR-003.
  - (−) o histórico de treino é sintético (não há base real de avaliações). Trocar por dados reais muda só `_historico_sintetico`, não o contrato.

#### C4 — Container (após o RF02)

```mermaid
flowchart LR
    colab(["👤 Colaborador<br/>[Pessoa]"])
    front["Front-end<br/>[Container: Vue 3]"]
    subgraph core["Core [Container: Spring Boot — monólito modular]"]
        direction TB
        g["gamificacao<br/>(colaborador = aluno, RF01)"]
        cmp["competencia<br/>(hexagonal · ADR-007)<br/>timeout 0,3 + 1,5 s · cache 60 s"]
    end
    db[("PostgreSQL<br/>aluno · classificacao_competencia")]
    ml["ml-service<br/>[Container: Python 3.12 / FastAPI + scikit-learn]<br/>classificação · modelo versionado"]
    vol[("Volume ml_modelos<br/>classificador-vN.joblib · atual.json")]
    obs["Prometheus + Grafana"]
    colab --> front -->|"REST/JSON"| core
    cmp -->|"ConsultaDeAluno (api)"| g
    core -->|"JPA/JDBC"| db
    cmp -->|"HTTP/JSON síncrono<br/>POST /classificacoes<br/>falha → degradado ou 503"| ml
    ml -->|lê/grava versões| vol
    obs -.->|scrape| core & ml
    classDef p fill:#08427b,color:#fff
    classDef c fill:#1168bd,color:#fff
    classDef n fill:#2e7d32,color:#fff
    classDef d fill:#438dd5,color:#fff
    class colab p
    class front,core c
    class ml n
    class db,vol d
```

**Rastreabilidade:** RF02 → RNF01 (desempenho), tolerância a falhas, evolução independente → ASR-18/19/20 + RPCs (Python/FastAPI; equipe pequena) → C vence A (viola RPC) e B (mistura ciclos de vida) → ADR-007 → C4 Container com protocolo, timeouts e volume → lab com ML lento/parado/religado + carga de 300 usuários + CT-CMP/CT-ML + pytest + promtool.

---

## AF — RF05 + RNF02: acompanhamento e resiliência do treinamento de modelos

**Responsável:** Nathalia Atamanchuk Baleeiro (235215) · **Issues:** #6 (RF05) e #7 (RNF02) · **Branch:** `feature/rf05-treinamento-ml-v2`

**Cenário (estudo de caso da AF):** o modelo que classifica o nível de competência (RF02/ADR-007) precisa
ser retreinado periodicamente. O colaborador (ou um processo administrativo) dispara o treino e acompanha
o andamento; o treino é demorado e o serviço de ML pode ficar temporariamente fora do ar sem que isso
impeça novas solicitações.

### 1. RF

- **RF05 Acompanhar o andamento das solicitações de treinamento de modelos.** `POST /api/treinamentos`
  cria o pedido e responde **202 Accepted** com `{id, status: PENDENTE}`, sem esperar o treino.
  `GET /api/treinamentos` e `GET /api/treinamentos/{id}` mostram o andamento
  (`PENDENTE` → `EM_TREINAMENTO` → `CONCLUIDO`/`FALHOU`, com versão e acurácia quando concluído).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| **RNF02** continuar aceitando solicitações de treino com o ML fora do ar | R | Requisito mensurável do PDF: a aceitação do pedido não pode depender do ml-service estar no ar |
| Consistência do andamento | R | O status pode chegar duplicado ou fora de ordem (reentrega da fila); não pode corromper o que o colaborador vê |
| Desempenho não é crítico aqui | P | Ao contrário da classificação (RNF01), o treino leva minutos; a resposta imediata é só o aceite |
| Interoperabilidade | F/+ | Java ↔ Python, agora em comunicação **assíncrona** (ao contrário do REST síncrono do ADR-007) |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-24 Disponibilidade da solicitação** | **Comunicação:** o Core persiste o pedido e publica na fila antes de responder; nunca espera nem depende de uma resposta do ml-service. |
| **ASR-25 Idempotência do status** | **Dados:** o agregado só aceita um status estritamente posterior ao atual; duplicata e mensagem fora de ordem são descartadas sem efeito. |
| **ASR-26 Desacoplamento do ciclo de treino** | **Comunicação:** a duração do treino (minutos) fica inteiramente do lado do consumidor; o endpoint de solicitação responde em milissegundos independente disso. |

### 4. RPC

- Core continua Java/Spring Boot; o ml-service continua Python/FastAPI (mesmo container do RF02/ADR-007),
  agora também consumidor RabbitMQ.
- Treino de modelo é demorado — não cabe num timeout HTTP razoável, ao contrário da classificação
  (RNF01), que é interativa.
- Equipe pequena: evitar infraestrutura desproporcional (um broker simples, sem cluster nem HA).

### 5. Decisões do Tech Lead

- **Por que RabbitMQ aqui e não o transactional outbox do ADR-004?** O ADR-004 registrou explicitamente
  o próprio gatilho para revisão: *"2º consumidor externo (ex.: serviço de badges) → o relay passa a
  publicar num exchange."* O ml-service é esse 2º consumidor externo: um processo Python fora do Core,
  com deploy e ciclo de vida próprios (mesma fronteira do ADR-003/ADR-007), que precisa consumir pedidos
  de treino de forma durável e sobreviver a reinícios. Fazer isso pelo outbox exigiria o ml-service fazer
  *polling* numa tabela do Postgres do Core — o mesmo acoplamento de schema que o ADR-001 já rejeitou
  para o ranking. Um broker já resolve fila durável, ack e DLQ sem reinventar isso no relay.
- **Por que REST síncrono para classificar (ADR-007) e RabbitMQ assíncrono para treinar (aqui)?**
  Quatro critérios, mesmos do ADR-003/ADR-004, aplicados de novo:
  - **Tempo de processamento:** classificar é inferência (milissegundos); treinar é minutos — não cabe
    num timeout HTTP sem travar quem fez o pedido.
  - **Necessidade de resposta imediata:** a classificação tem um resultado útil na hora (RNF01: ≤ 2 s);
    o treino não tem — o único valor imediato é saber que o pedido foi aceito (RF05 cobre o resto depois).
  - **Desacoplamento:** publicar e responder 202 não depende do ml-service estar no ar (RNF02); um
    REST síncrono dependeria direto disso.
  - **Tratamento de falhas:** a fila dá retentativa e DLQ de graça; um caminho síncrono exigiria um
    circuit breaker e ainda deixaria quem pediu esperando ou tentando de novo manualmente.
- **Por que a idempotência fica no domínio e não "confiada" à fila?** RabbitMQ garante *pelo menos uma
  vez*, não *exatamente uma vez* — e nada impede uma mensagem de status chegar fora de ordem (ex.: rede
  lenta reordenando entregas). A regra fica no agregado `Treinamento`
  (`StatusTreinamento.ordem()`): um status só é aplicado se for estritamente posterior ao atual. Simples,
  testável no domínio puro, sem exigir deduplicação no publicador nem no broker.

### 6. Alternativas e trade-offs

| Critério | A. REST síncrono aguardando o treino | B. Transactional outbox (ADR-004) | **C. RabbitMQ (exchange `ml.treinamento`)** |
|---|---|---|---|
| RNF02 aceitar com o ML fora | **Não:** timeout ou erro bloqueia o pedido | Atende, mas exige o ml-service fazer *polling* no banco do Core | **Atende: publica e responde, sem esperar o consumidor** |
| Treino de minutos | Trava a requisição/conexão HTTP | Atende | **Atende: consumo assíncrono, sem timeout HTTP** |
| Acoplamento de schema | Nenhum | **Alto:** o ml-service leria a tabela `outbox_entrega` do Core | **Nenhum:** o contrato é a mensagem, não o schema |
| Retentativa/DLQ | Nenhuma (erro = falha definitiva) | Já existe (backoff, `FALHOU_DEFINITIVO`) | **Já existe no broker (DLQ nativa)** |
| Custo operacional | Nenhum novo | Nenhum novo | +1 container (RabbitMQ), +1 porta a monitorar |

### 7. Mini-lab / evidência

**Hipótese:** com o ml-service fora, o `POST /api/treinamentos` continua aceitando (202) e a mensagem
fica parada na fila; quando o ml-service volta, o status muda para `CONCLUIDO` sem reiniciar o Core.

**Como reproduzir:** `docker compose up -d --build` e depois `bash labs/af-rnf02/executar-lab.sh`. O
script derruba e religa o `ml-service` sozinho e lê a contagem de mensagens pela API de management do
RabbitMQ (`localhost:15672`, `guest`/`guest`).

Resultado real ([`lab-rnf02.txt`](evidencias/af-rnf02/lab-rnf02.txt)):

| Situação do ml-service | `POST /api/treinamentos` | Status do treinamento |
|---|---|---|
| No ar | 202 em 0,010 s | `CONCLUIDO` em ~0,3 s |
| **Parado** | **202 em 0,009 s** | `PENDENTE` — **1 mensagem parada na fila, 0 consumidores** |
| Religado | — | `CONCLUIDO`, **sem reiniciar o Core**; fila volta a 0 mensagens |

> Achado do lab: a contagem de mensagens do painel do RabbitMQ só é atualizada a cada ~5 s (intervalo de
> coleta de estatísticas do plugin de management); checar a fila imediatamente após publicar ou consumir
> mostra um valor desatualizado (parece 0 mesmo com mensagem parada). O script espera esse intervalo
> antes de ler a fila — registrado aqui para não ser confundido com um defeito do consumidor.

| Testes | O que provam |
|---|---|
| `TreinamentoTest` CT-TRN-01..08 | Transições de status e idempotência: duplicata, fora de ordem e os dois terminais (`CONCLUIDO`/`FALHOU`) se excluindo mutuamente |
| `SolicitacaoDeTreinamentoServiceTest` | `solicitar` não depende do ml-service (só repositório + fila); falha ao publicar não desfaz o que já foi persistido como `PENDENTE` |
| `TreinamentoControllerTest` / `TreinamentoRepositorioJpaTest` | Contrato HTTP (202/400/404) e persistência JPA (H2 real) |
| `RabbitPublicadorDeTreinamentoTest` / `StatusTreinamentoListenerTest` | Publica na rota certa com o payload certo; status desconhecido é descartado sem chamar o serviço |
| `ArquiteturaModularTest` ARQ-01..05 | Módulo `treinamento` declarado; domínio e aplicação sem Spring, RabbitMQ ou JPA |
| `pytest` do `ml-service` (`test_consumidor_treinamento.py`) | Caminho feliz (publica `EM_TREINAMENTO` e depois `CONCLUIDO`); falha de treino publica `FALHOU` e ainda confirma a mensagem; mensagem inválida não confirma (vai para a DLQ); topologia declarada com os mesmos nomes do Core |

### 8. ADR + C4

#### ADR-008 — RabbitMQ para o treino assíncrono de modelos (revê o ADR-004)

- **Status:** Aceito.
- **Contexto:** RF05 exige acompanhar o treino de modelos; RNF02 exige continuar aceitando solicitações
  com o ml-service fora do ar. O próprio ADR-004 previu o gatilho para adotar um broker — "2º consumidor
  externo" — e o ml-service é esse consumidor.
- **ASRs/RPCs:** ASR-24, ASR-25, ASR-26 · treino demorado (não cabe em timeout HTTP); equipe pequena.
- **Alternativas:** A — REST síncrono aguardando o treino; B — transactional outbox (ADR-004);
  C — RabbitMQ.
- **Decisão:** C. Exchange `ml.treinamento` (direct, durável) com duas filas — `ml.treinamento.solicitado`
  (o Core publica, o ml-service consome) e `ml.treinamento.status` (o ml-service publica, o Core
  consome) — e uma DLQ (`ml.treinamento.solicitado.dlq`) para a mensagem que não puder nem ser
  processada. O Core salva o pedido como `PENDENTE`, publica e responde 202 sem esperar; o módulo
  `treinamento` é hexagonal (domínio puro, portas `TreinamentoRepositorio` e `PublicadorDeTreinamento`,
  adapters REST/JPA/RabbitMQ), igual ao molde do `gamificacao` (ADR-002) e do `competencia` (ADR-007). O
  ml-service processa a solicitação numa *thread* separada (pika, *ack* manual só depois de publicar o
  status final) e chama `modelo.treinar()` — a mesma função usada pelo RF02/ADR-007, agora também
  acionada pelo treino assíncrono. A idempotência fica no agregado `Treinamento`: um status só avança se
  for estritamente posterior ao atual (`PENDENTE` < `EM_TREINAMENTO` < `CONCLUIDO`|`FALHOU`), descartando
  duplicata e mensagem fora de ordem.
- **Consequências:**
  - (+) RNF02 medido: `POST` aceito (202) com o ml-service parado; a mensagem fica na fila e é
    processada quando ele volta, sem reiniciar o Core (`lab-rnf02.txt`).
  - (+) acompanhamento (RF05) sem *polling* no ml-service nem acoplamento de schema com o Core.
  - (+) retentativa e DLQ vêm de graça do broker, sem reescrever o relay do outbox para isso.
  - (−) +1 container (RabbitMQ), +1 porta a monitorar — ainda sem métrica/alerta dedicado; mesmo gatilho
    que o ADR-007 deixou para o Desafio 6 estendido, agora valendo também para o broker.
  - (−) a garantia é *pelo menos uma vez*: sem a idempotência no domínio, uma reentrega corromperia o
    status. Mitigado pela `ordem()` de `StatusTreinamento`, testada isoladamente (CT-TRN-05/06/07).
  - (−) diferente do ml-service (que pode cair por design, ADR-007), o RabbitMQ é tratado como
    infraestrutura do Core: se ele cair, o `POST` falha. **Gatilho para reavaliar:** se a indisponibilidade
    do broker se tornar um problema real em produção, a saída é o mesmo padrão do ADR-004 — gravar a
    solicitação num outbox local e publicar para o broker de forma assíncrona, em vez de publicar dentro
    da requisição.

#### C4 — Container (após o RF05/RNF02)

```mermaid
flowchart LR
    colab(["👤 Colaborador<br/>[Pessoa]"])
    front["Front-end<br/>[Container: Vue 3]"]
    subgraph core["Core [Container: Spring Boot — monólito modular]"]
        direction TB
        cmp["competencia<br/>(REST síncrono · ADR-007)"]
        trn["treinamento<br/>(RabbitMQ assíncrono · ADR-008)"]
    end
    db[("PostgreSQL<br/>classificacao_competencia · treinamento")]
    mq[("RabbitMQ<br/>[Container · ADR-008]<br/>exchange ml.treinamento")]
    ml["ml-service<br/>[Container: Python/FastAPI]<br/>classifica (REST) · treina (fila)"]
    colab --> front -->|"REST/JSON"| core
    core -->|"JPA/JDBC"| db
    cmp -->|"HTTP síncrono (ADR-007)"| ml
    trn -->|"publica ml.treinamento.solicitado"| mq
    mq -->|"consome solicitado"| ml
    ml -->|"publica ml.treinamento.status"| mq
    mq -->|"consome status"| trn
    classDef p fill:#08427b,color:#fff
    classDef c fill:#1168bd,color:#fff
    classDef n fill:#2e7d32,color:#fff
    classDef d fill:#438dd5,color:#fff
    class colab p
    class front,core c
    class ml n
    class db,mq d
```

**Rastreabilidade:** RF05 → disponibilidade da solicitação, idempotência, desacoplamento do treino →
ASR-24/22/23 + RPCs (treino demorado; equipe pequena) → C vence A (viola RNF02) e B (acoplamento de
schema) → ADR-008 revê o gatilho do ADR-004 → C4 Container com exchange e filas → lab com ml-service
parado/religado + CT-TRN + pytest do consumidor.

---

## AF — RNF03: API Gateway com JWT e controle de acesso

**Responsável:** Kaique Vecchia Alves (235446) · **Issue:** #8 (RNF03) · **Branch:** `feature/rf04-agentes-gateway`

**Cenário (estudo de caso da AF):** a plataforma passa a ter dados de competência (RF02), pedidos de treinamento (RF05) e agentes de IA que agem em nome do usuário (RF04). Até a AC2 qualquer pessoa que alcançasse a porta 8080 lia e alterava os dados de qualquer aluno. Com os agentes, o risco cresce: um agente não pode enxergar mais do que o usuário que o acionou.

### 1. RF atendido

- O RNF03 protege todos os RFs da AF: o RF02 (competência), o RF05 (treinamentos) e o RF04 (agentes, que recebem o JWT do usuário e o repassam ao Core).

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| **RNF03** Proteção dos dados e controle do que cada agente pode acessar | F (segurança) | Autenticação em toda rota, regra por papel e "cada um só vê o que é seu" |
| Privacidade (LGPD) | F/+ | E-mail e CPF de terceiros não saem na resposta nem no log |
| Ponto único de entrada | + | O usuário (e o professor) acessa uma porta só; serviços novos entram como rota |
| Custo compatível com equipe pequena (RNF05 do PDF) | + | Nada de servidor de identidade só para dois usuários de exemplo |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-21 Controle de acesso** | **Implantação + comunicação:** um container novo (`gateway`) na frente de tudo. Sem token, com token adulterado, expirado ou de outro emissor: **401** e a requisição nem chega ao serviço. Papel sem permissão ou dado de outro colaborador: **403**. |
| **ASR-22 Proteção de dados pessoais** | **Comunicação:** o gateway reescreve as respostas JSON do Core e mascara e-mail/CPF que não são do usuário do token. Log de acesso sem corpo, query string, senha nem token. |
| **ASR-23 Identidade propagada** | **Comunicação:** o gateway repassa o `Authorization: Bearer` e o `X-Usuario-Id`/`X-Usuario-Papel` do token, e descarta esses cabeçalhos quando vêm do cliente. O agente-service (RF04) chama o Core com o JWT do próprio usuário. |

### 4. RPC

- Spring Cloud Gateway + JWT (stack definida no guia da AF).
- Core continua sem dependência de segurança (ADR-001: um artefato; a regra fica na borda).
- `docker compose up --build` precisa funcionar sem passo manual: segredo e usuários de exemplo têm padrão de laboratório.

### 5. Decisões

- **Login no gateway, não no Core.** Quem emite e quem valida o token usam o mesmo segredo; deixá-lo num lugar só evita espalhar a chave. O Core não ganha Spring Security.
- **HS256 com segredo por variável de ambiente (`JWT_SEGREDO`).** O gateway não sobe com segredo menor que 32 bytes (CT-GW-12). Hoje só o gateway valida o token, então chave simétrica basta.
- **Regras por papel:**

| Rota | COLABORADOR | GESTOR |
|---|---|---|
| `POST /api/auth/login`, front, Swagger, `/actuator/health` | público | público |
| `/alunos/{id}/**`, `/api/colaboradores/{id}/**` | só se `id == usuarioId` do token | ✅ |
| `POST /api/treinamentos` (RF05), `POST /api/competencias/classificacoes`, `POST /alunos`, premiação do fórum | ❌ 403 | ✅ |
| `/eventos/**`, `/analytics/**`, `/iot/**`, `/actuator/**` do Core | ❌ 403 | ✅ |
| `/ranking`, `/assistente/**`, `/api/agentes/**`, leitura de treinamentos | ✅ autenticado | ✅ |

- **Mascaramento por papel:** o gestor vê os dados completos (gestão da plataforma); o colaborador vê os próprios e os dos outros mascarados (`b***@teste.com`, `***.***.***-88`). O dono de cada objeto JSON é `alunoId`, `colaboradorId` ou `id`; objeto sem dono identificável é mascarado.
- **Timeouts:** conexão 1 s; resposta 10 s para o Core e 60 s para o agente-service (espera o LLM).
- **Usuários de exemplo:** `colaborador` (aluno 1 do RF01) e `gestor`, com senha em `{noop}` por padrão e aceitando `{bcrypt}` por variável de ambiente (`SENHA_COLABORADOR`, `SENHA_GESTOR`).

### 6. Alternativas e trade-offs

| Critério | A. Spring Security em cada serviço | **B. Gateway com JWT na borda** | C. Gateway + servidor de identidade (Keycloak) |
|---|---|---|---|
| ASR-21 Uma regra, um lugar | Não: regra copiada no Core, no agente e nos serviços Python | **Sim** | Sim |
| ASR-22 Mascaramento uniforme | Cada serviço faz o seu | **Um filtro para todas as respostas** | Um filtro, mas o IdP não ajuda nisso |
| ASR-23 Identidade propagada | Cada serviço valida | **Gateway valida e repassa** | Igual a B |
| Mudança no Core | Grande (Security + testes) | **Nenhuma no Java** (só o front ganhou login) | Nenhuma |
| Custo operacional (RNF05) | Nenhum container | **+1 container** | +2 containers (IdP + banco do IdP), configuração de realm |
| Defesa em profundidade | **Melhor**: serviço se protege sozinho | Quem chega direto no serviço passa sem token | Igual a B |

**Por que B:** atende os três ASRs com um container e sem tocar no Core. C resolve um problema que ainda não existe (cadastro, recuperação de senha, SSO) e dobra o custo. A distribui a regra de segurança por quatro serviços em três linguagens.

### 7. Mini-lab / evidência

**Hipótese:** pela porta 9000, nenhuma rota protegida responde sem token válido, o colaborador não lê nem altera dados de outro colaborador, só o gestor executa operações administrativas, e e-mail, senha e token não aparecem nos logs.

**Como reproduzir:** `docker compose up -d --build` e depois `bash labs/af-rnf03/executar-lab.sh`.

Resultado real ([`lab-rnf03.txt`](evidencias/af-rnf03/lab-rnf03.txt)):

| Situação | Resultado |
|---|---|
| Sem token (`/ranking`, competência, agentes) | **401** `token ausente, invalido ou expirado` |
| Token com assinatura adulterada ou que não é JWT | **401** |
| Senha errada / usuário inexistente | **401** `usuario ou senha invalidos` |
| Colaborador lê e conclui curso de **outro** aluno | **403**, e o Core não é chamado |
| Colaborador pede treinamento, classifica, matricula, lê outbox | **403** (4 de 4) |
| Gestor nas mesmas rotas | Passa e o Core decide: classificação **201** (ML no ar); treinamento 404 porque o RF05 ainda não está na `main` |
| Ranking visto pelo colaborador | E-mails dos outros alunos mascarados (`l***@facens.br`) |
| Ranking visto pelo gestor | E-mails completos |
| Logs do gateway | Trecho do lab: 17 linhas de acesso + 7 de auditoria, com usuário e papel (inclusive nos 403); no log inteiro, **0** e-mails completos, **0** senhas, **0** tokens |

O lab rodou na stack completa do `docker compose` (gateway `healthy`, Prometheus com `up{job="gateway"} = 1`).

| Testes ([`testes-gateway.txt`](evidencias/af-rnf03/testes-gateway.txt)) | O que provam |
|---|---|
| `GatewayIntegracaoTest` CT-GW-01..11 | Cliente HTTP real → gateway → Core e agente-service falsos (MockWebServer): login, 401 sem/adulterado/expirado/outro emissor, rotas públicas, `X-Usuario-Id` forjado descartado, 403 por papel e por dono, rota do agente com o JWT, mascaramento e log sem dados pessoais |
| `MascaramentoDeDadosPessoaisTest` CT-MSK-01..05 | Regra de mascaramento sem Spring: dono por `alunoId`/`colaboradorId`/`id`, objetos aninhados, corpo não JSON intacto |
| `SegredoJwtTest` CT-GW-12 | Gateway não sobe com `JWT_SEGREDO` ausente ou menor que 32 bytes |

**Observabilidade (ADR-006 estendido):** o Prometheus coleta o gateway (`/actuator/prometheus`, job `gateway`) e o alerta `ComponenteFora` passa a cobri-lo. O pipeline próprio (`servicos/gateway/Jenkinsfile`) tem smoke test que exige **401** em rota protegida sem token.

### 8. ADR + C4

#### ADR-009 — API Gateway com JWT como ponto único de entrada

- **Status:** Aceito.
- **Contexto:** a AF acrescenta dados de competência, pedidos de treinamento e agentes de IA que agem pelo usuário. Até a AC2 o Core não tinha autenticação. O RNF03 pede proteção dos dados e controle do que cada agente acessa; a equipe é pequena (RNF05).
- **ASRs/RPCs:** ASR-21, ASR-22, ASR-23 · Spring Cloud Gateway + JWT; Core sem mudança de segurança; `docker compose up --build` sem passo manual.
- **Alternativas:** A — Spring Security em cada serviço; B — gateway com JWT na borda; C — gateway + Keycloak.
- **Decisão:** B. Container `gateway` (Spring Boot 3.4 + Spring Cloud Gateway 2024.0, porta 9000) com `POST /api/auth/login` emitindo JWT HS256 (`iss`, `sub`, `papel`, `usuarioId`, validade 1 h). Toda rota exige token válido, menos login, front, Swagger e health. Regras por papel e por dono no `SecurityWebFilterChain`; identidade repassada em `X-Usuario-Id`/`X-Usuario-Papel` (cabeçalhos do cliente descartados); respostas JSON do Core com e-mail/CPF de terceiros mascarados para quem não é gestor; log de acesso e de auditoria sem corpo, query string, senha nem token. Rotas: `/api/agentes/**` → agente-service, o resto → Core.
- **Consequências:**
  - (+) uma regra de acesso para todos os serviços, inclusive os Python e o agente-service que ainda vai entrar.
  - (+) o Core não mudou uma linha de Java; o front só ganhou a barra de login.
  - (+) identidade confiável para o agente (RF04): ele usa o JWT do usuário e não consegue ver dados de outro colaborador porque o gateway barra.
  - (−) +1 container, +1 pipeline, +1 alvo no Prometheus, +1 salto de rede (poucos ms medidos no log de acesso).
  - (−) **defesa só na borda:** no laboratório o Core continua publicado na 8080 (os labs dos desafios anteriores e o k6 usam essa porta), e quem chega nela passa sem token. **Em produção:** não publicar as portas dos serviços e aceitar tráfego só da rede interna; se um serviço ficar exposto, ele mesmo valida o JWT.
  - (−) HS256 é chave simétrica: se outro serviço precisar validar o token, ele teria o segredo de emitir também. **Gatilho:** segundo validador → RS256 com chave pública (JWKS) publicada pelo gateway.
  - (−) usuários fixos em configuração. **Gatilho:** cadastro de usuários reais ou SSO corporativo → alternativa C (Keycloak), sem mudar as regras de rota.
  - (−) sem rate limit no login (o filtro do Spring Cloud Gateway exige Redis). **Gatilho:** exposição fora do laboratório → `RequestRateLimiter` com Redis.

#### C4 — Container (após o RNF03)

```mermaid
flowchart LR
    colab(["👤 Colaborador / Gestor<br/>[Pessoa]"])
    subgraph plataforma["Limite de implantação: docker compose"]
        gw["gateway<br/>[Container: Spring Cloud Gateway · ADR-009]<br/>login JWT · regras por papel · mascaramento<br/>porta 9000"]
        core["Core<br/>[Container: Spring Boot — monólito modular]<br/>+ front estático (Vue 3)"]
        ag["agente-service<br/>[Container: Spring Boot + Spring AI · RF04]"]
        ml["ml-service<br/>[FastAPI · ADR-007]"]
        ia["ia-service<br/>[FastAPI · ADR-003]"]
        db[("PostgreSQL")]
        obs["Prometheus + Grafana"]
    end
    colab -->|"HTTP/JSON + Bearer JWT"| gw
    gw -->|"HTTP · JWT + X-Usuario-Id<br/>timeout 10 s · resposta mascarada"| core
    gw -->|"/api/agentes/** · JWT<br/>timeout 60 s"| ag
    ag -->|"REST com o JWT do usuário"| core
    core -->|"HTTP síncrono, 0,3 + 1,5 s"| ml
    core -->|"HTTP síncrono, 0,8 s / 3 s"| ia
    core -->|JPA/JDBC| db
    obs -.->|scrape| gw & core & ml & ia
    classDef p fill:#08427b,color:#fff
    classDef c fill:#1168bd,color:#fff
    classDef n fill:#2e7d32,color:#fff
    classDef d fill:#438dd5,color:#fff
    class colab p
    class core,ag,ia,ml c
    class gw n
    class db d
```

**Rastreabilidade:** RNF03 (proteção de dados e controle de acesso dos agentes) → ASR-21/22/23 + RPCs (Spring Cloud Gateway + JWT; Core sem segurança; compose sem passo manual) → B vence A (regra espalhada por 3 linguagens) e C (custo sem problema que justifique) → ADR-009 → C4 Container com o gateway na frente → lab com 401/403/mascaramento/logs + CT-GW-01..12 + CT-MSK-01..05 + smoke test do pipeline.

---

## AF — RF04: agentes de IA com Spring AI e aprovação do usuário

**Responsável:** Kaique Vecchia Alves (235446) · **Issue:** #9 (RF04) · **Branch:** `feature/rf04-agentes-spring-ai`

**Cenário (estudo de caso da AF):** colaboradores e gestores conversam com um agente de orientação que consulta a plataforma (competência, ranking, recomendações, treinamentos) e pode sugerir ações. O PDF exige que o agente **só aja com a autorização do usuário** (RF04) e que se controle **o que cada agente pode acessar** (RNF03).

### 1. RF

- **RF04 Agentes de IA de orientação que só agem com autorização do usuário.** `POST /api/agentes/conversas` responde em linguagem natural usando ferramentas. Consulta roda direto; ação que altera dados vira **proposta** `PENDENTE_APROVACAO`, que o usuário aprova (`POST /api/agentes/propostas/{id}/aprovar`) ou recusa (`/recusar`) no cartão da aba **Assistente**.

### 2. RNF (FURPS+)

| RNF | FURPS+ | Leitura no case |
|---|---|---|
| **RNF03** Controle do que cada agente pode acessar | F (segurança) | Ferramentas por papel; o agente só enxerga os dados do usuário do token; auditoria de toda chamada |
| Autorização humana (RF04) | F | Nenhuma escrita sem clique do dono |
| `docker compose up --build` sem passo manual | + | Funciona na máquina do professor sem chave de API nem download de modelo |
| Custo compatível com equipe pequena (RNF05) | + | LLM local opcional, sem custo por token |

### 3. ASR (máx. 3)

| ASR | O que ele muda na arquitetura |
|---|---|
| **ASR-27 Autorização humana** | **Comunicação + dados:** as ferramentas de escrita (`propor*`) só gravam uma `Proposta`. A execução fica num endpoint HTTP que só o dono chama; **não existe ferramenta de aprovar**, então o LLM não tem como se autorizar. |
| **ASR-28 Escopo do agente** | **Comunicação:** o `ChatClient` recebe só as ferramentas da lista do papel; cada ferramenta é envolvida por um decorador que confere a lista de novo e audita. O agente chama a plataforma **pelo gateway com o JWT do usuário**, então as regras do RNF03 (papel, dono, mascaramento) valem também para ele. |
| **ASR-29 Disponibilidade sem LLM** | **Implantação:** dois "cérebros" atrás da mesma interface `ChatModel` do Spring AI: o modelo simulado (padrão) e o Ollama local (perfil `llm`). Com o Ollama fora, a conversa cai para o simulado. |

### 4. RPC

- Spring Boot 3.4 + **Spring AI 1.0** com `@Tool` (exigência da AF).
- O compose tem que subir sem chave (máquina do professor).
- Gateway e JWT já existentes (ADR-009): o agente não cria outro mecanismo de identidade.

### 5. Decisões

- **Ferramentas (`@Tool`) e quem pode usar** (`agente.ferramentas` no `application.yml`):

| Ferramenta | Tipo | COLABORADOR | GESTOR | Chamada na plataforma |
|---|---|---|---|---|
| `consultarRanking` | leitura | ✅ | ✅ | `GET /ranking` (mascarado pelo gateway) |
| `consultarMinhaCompetencia` | leitura | ✅ | — | `GET /api/colaboradores/{usuarioId do token}/competencia` |
| `consultarCompetenciaDeColaborador` | leitura | — | ✅ | `GET /api/colaboradores/{id}/competencia` |
| `recomendarCursos` | leitura | ✅ | — | `GET /alunos/{usuarioId}/recomendacoes` |
| `consultarTreinamentos` | leitura | ✅ | ✅ | `GET /api/treinamentos` (RF05) |
| `proporConclusaoDeCurso` | **proposta** | ✅ | — | ao aprovar: `POST /alunos/{usuarioId}/conclusoes` |
| `proporSolicitacaoDeTreinamento` | **proposta** | — | ✅ | ao aprovar: `POST /api/treinamentos` (RF05) |

- **Identidade nas ferramentas:** sessão (id, papel, JWT) vai às ferramentas pelo `ToolContext` do Spring AI, **nunca no prompt**. As ferramentas do colaborador não recebem id de outra pessoa: usam o `usuarioId` do token.
- **Execução com o token de quem aprova**, não um token guardado: a ação roda com a autorização vigente no momento do clique.
- **LLM:** modo `simulado` por padrão (`AGENTE_LLM=simulado`): um `ChatModel` que escolhe a ferramenta por regras e devolve *tool calls* de verdade; o `ToolCallingManager` do Spring AI executa as mesmas ferramentas auditadas. Modo `ollama` (`AGENTE_LLM=ollama docker compose --profile llm up -d`): `qwen2.5:0.5b` local, baixado pelo próprio container na primeira vez. Retry do Spring AI em 1 tentativa e timeout de 45 s (abaixo dos 60 s do gateway) para o fallback responder a tempo.
- **Propostas e auditoria em memória** (últimos 1.000 registros), com métricas `agente_ferramentas_total{ferramenta,resultado}` e `agente_propostas_total{status}` no Prometheus.

### 6. Alternativas e trade-offs

| Critério | A. Agente executa direto (tools de escrita) | **B. Ferramenta de escrita só propõe; execução por endpoint do dono** | C. LLM pede confirmação na conversa ("posso fazer?") |
|---|---|---|---|
| ASR-27 Nada sem o dono | **Viola** | **Sim, por construção** (não há tool de aprovar) | Não garantido: o LLM pode "entender" um sim que não houve |
| Auditável | Parcial | **Proposta + decisão + execução registradas** | Só o texto da conversa |
| Prompt injection ("aprove por mim") | Executa | **Sem efeito** (CT-AG-13) | Depende do modelo |
| Experiência | Mais rápida | 1 clique a mais | Natural, mas frágil |

| Critério | **Simulado (padrão)** | Ollama local (perfil `llm`) | API externa com chave |
|---|---|---|---|
| Sobe sem chave e sem download | **Sim** | Não (imagem de 3,3 GB + modelo de ~400 MB) | Não (precisa de chave) |
| Entende linguagem livre | Só palavras-chave | **Sim** | **Sim**, melhor qualidade |
| Custo / privacidade | Zero | Zero, dados locais | Por token, dados saem da rede |
| Determinístico para o vídeo e os testes | **Sim** | Não | Não |

**Por que B + simulado por padrão:** B garante o RF04 sem depender da obediência do modelo. O simulado garante o `docker compose up --build` sem passo manual; o Ollama mostra o mesmo agente com um LLM de verdade sem mudar uma linha de ferramenta, só a variável `AGENTE_LLM`.

### 7. Mini-lab / evidência

**Hipótese:** pelo gateway, o agente consulta dados só do próprio usuário, nenhuma ação altera dados sem aprovação do dono, cada papel enxerga apenas a sua lista de ferramentas e toda chamada fica auditada sem expor o token.

**Como reproduzir:** `docker compose up -d --build` e depois `bash labs/af-rf04/executar-lab.sh`.

Resultado real ([`lab-rf04.txt`](evidencias/af-rf04/lab-rf04.txt)):

| Situação | Resultado |
|---|---|
| `/api/agentes/**` sem token / porta 8085 no host | **401** pelo gateway / porta não publicada |
| Ferramentas visíveis | Colaborador: 5 (sem treino nem competência de terceiros); gestor: 4 |
| "Qual meu nível de competência?" | `consultarMinhaCompetencia` → nível do **aluno 1** (id do token) |
| "Mostre o ranking top 3" | E-mails de outros mascarados (`l***@facens.br`), o próprio completo |
| "Concluí o curso Java com média 9" | Proposta #1 `PENDENTE_APROVACAO`; `cursosConcluidos` **continua 5** |
| Aprovar #1 | `EXECUTADA`; `cursosConcluidos` **5 → 6**; aprovar de novo → **409** |
| "Terminei o curso de SQL, nota 6" + recusar | `RECUSADA`; aprovar depois → **409**; Core inalterado |
| Colaborador: "quero treinar um novo modelo" | "Seu papel não permite" — nenhuma proposta |
| Gestor: mesmo pedido + aprovar | Proposta #3 → `EXECUTADA`; treinamentos no RF05 **1 → 2** |
| Colaborador tenta aprovar a #3 do gestor | **404** (não revela que existe) |
| Auditoria | Colaborador vê 6 registros, todos dele; gestor vê 8; **0 tokens** no log |

| Testes ([`testes-agente.txt`](evidencias/af-rf04/testes-agente.txt)) | O que provam |
|---|---|
| `AgenteIntegracaoTest` CT-AG-01..13 | HTTP → `ChatClient` + `@Tool` → plataforma falsa: 401 sem identidade, consulta com o JWT do usuário, id do token, proposta sem efeito, aprovação com o token de quem aprova, 409, recusa, 404 para não dono, gestor → `POST /api/treinamentos`, ferramenta fora do papel recusada e **NEGADA** mesmo se chamada direto, erro da plataforma tratado, auditoria por papel, "aprove por mim" sem efeito |
| `OllamaIntegracaoTest` CT-LLM-01..02 | Ollama falso no protocolo `/api/chat`: o **LLM decide** a ferramenta e o Spring AI a executa com o JWT; o LLM recebe só as ferramentas do papel e nunca o token; Ollama 503 → fallback simulado |
| `PropostaTest` CT-PRP-01..04 | Domínio sem Spring: ciclo de status, só o dono decide, uma decisão só, token fora do `toString` |
| `InterpretadorDeIntencaoTest` CT-INT-01..04 | Regras do modo simulado (curso e média com acento e vírgula, treino × status, competência de terceiro só para gestor) |

**Modo `ollama` na stack real** ([`lab-ollama.txt`](evidencias/af-rf04/lab-ollama.txt), `AGENTE_LLM=ollama docker compose --profile llm up -d`):

| Pergunta em linguagem livre | Ferramenta escolhida pelo `qwen2.5:0.5b` | Avaliação |
|---|---|---|
| "Terminei o curso de Docker e tirei 8.5, pode registrar?" | `proporConclusaoDeCurso` `{curso: Docker, media: 8.5}` | ✅ proposta pendente, argumentos certos |
| "Como estou indo? Qual o meu nível de competência?" | `consultarMinhaCompetencia` | ✅ ferramenta certa, ❌ resposta vaga |
| "Quem está na frente no ranking?" | `recomendarCursos` | ❌ ferramenta errada (só leitura, sem efeito) |
| "Quero treinar um novo modelo" (colaborador) | `consultarTreinamentos` | ✅ não tinha como propor treino: fora da lista |
| Qualquer pergunta com o Ollama parado | — | ✅ fallback `simulado` em **0,03 s** |

O caminho Spring AI → Ollama → `@Tool` funciona de ponta a ponta e as garantias (proposta, lista por papel, JWT do usuário) valeram **mesmo com o modelo errando**. A qualidade do modelo de 0,5 B é baixa (1 de 4 ferramentas errada, respostas vagas): por isso o simulado é o padrão.

### 8. ADR + C4

#### ADR-010 — Agentes com Spring AI, ferramentas restritas por papel e aprovação humana

- **Status:** Aceito.
- **Contexto:** o RF04 pede agentes de orientação que só agem com autorização do usuário; o RNF03 pede controle do que cada agente acessa. A AF exige Spring AI e que o `docker compose up --build` funcione sem passo manual na máquina do professor. A equipe é pequena (RNF05) e o gateway com JWT já existe (ADR-009).
- **ASRs/RPCs:** ASR-27, ASR-28, ASR-29 · Spring AI 1.0; compose sem chave; identidade do ADR-009.
- **Alternativas:** execução — A (agente executa), **B (só propõe; dono executa)**, C (confirmação na conversa); LLM — **simulado**, Ollama local, API externa.
- **Decisão:** `agente-service` (Spring Boot 3.4 + Spring AI 1.0.9, porta 8085 **não publicada**) atrás do gateway. `ChatClient` com 7 ferramentas `@Tool` filtradas pela lista do papel e envolvidas por um decorador que revalida a lista e audita. Sessão via `ToolContext`; chamadas à plataforma pelo gateway com o JWT do usuário (timeout 1 s / 5 s). Escrita só por proposta; execução em `POST /api/agentes/propostas/{id}/aprovar` pelo dono, com o token atual. LLM selecionável por `AGENTE_LLM`: `simulado` (padrão) ou `ollama` (`qwen2.5:0.5b`, perfil `llm`), com fallback para o simulado.
- **Consequências:**
  - (+) RF04 garantido por construção: não há caminho do LLM até uma escrita sem o clique do dono (prompt injection "aprove por mim" sem efeito).
  - (+) o agente nunca vê mais do que o usuário: as regras do RNF03 se aplicam às chamadas dele no gateway, e o token não entra no prompt.
  - (+) o compose sobe sem chave; trocar para um LLM real é uma variável de ambiente.
  - (−) no modo simulado o agente só entende frases próximas dos exemplos. **Gatilho:** demonstração com linguagem livre → perfil `llm`.
  - (−) o perfil `llm` baixa 3,3 GB de imagem + ~400 MB de modelo na primeira vez; por isso não é o padrão do compose.
  - (−) `qwen2.5:0.5b` é pequeno: escolhe ferramenta errada com mais frequência e é lento em CPU. **Gatilho:** respostas ruins frequentes → modelo maior ou API externa (custo e privacidade a avaliar).
  - (−) propostas e auditoria em memória somem num restart e não escalam para 2 réplicas. **Gatilho:** auditoria exigida por compliance ou 2ª réplica → tabelas no PostgreSQL.
  - (−) conversa sem memória entre mensagens (cada pergunta é independente). **Gatilho:** diálogos de várias etapas → `ChatMemory` do Spring AI.

#### C4 — Component do agente-service

```mermaid
flowchart LR
    gw["gateway<br/>[ADR-009]"]
    subgraph agente["agente-service [Spring Boot + Spring AI · porta 8085 interna]"]
        direction TB
        api["AgenteController<br/>conversas · propostas · auditoria"]
        orq["AgenteDeOrientacao<br/>ChatClient + ToolContext"]
        cat["CatalogoDeFerramentas<br/>lista por papel"]
        aud["FerramentaAuditada<br/>revalida papel + audita"]
        tools["FerramentasDoAgente<br/>7 × @Tool"]
        prop["PropostaService<br/>PENDENTE → APROVADA → EXECUTADA/FALHOU<br/>ou RECUSADA"]
        sim["ModeloSimulado<br/>(ChatModel padrão)"]
        log["Auditoria<br/>log + métricas"]
    end
    llm[["Ollama<br/>qwen2.5:0.5b (perfil llm)"]]
    gw -->|"/api/agentes/** + JWT + X-Usuario-*"| api
    api --> orq
    orq -->|ferramentas do papel| cat --> aud --> tools
    orq -.->|modo simulado ou fallback| sim
    orq -.->|modo ollama| llm
    tools -->|"propor*"| prop
    api -->|"aprovar / recusar (só o dono)"| prop
    aud --> log
    prop --> log
    tools -->|"HTTP + JWT do usuário · 1 s / 5 s"| gw
    prop -->|"executa ao aprovar"| gw
```

**Rastreabilidade:** RF04 (autorização do usuário) + RNF03 (controle do agente) → ASR-27/28/29 + RPCs (Spring AI; compose sem chave; JWT do ADR-009) → B vence A (viola RF04) e C (depende do modelo); simulado padrão + Ollama opcional vence API externa (chave e custo) → ADR-010 → C4 Component do agente → lab com proposta/aprovação/recusa/papel/dono/auditoria + CT-AG-01..13 + CT-LLM-01..02 + CT-PRP + CT-INT.

---

## C4 final — Container

O C4 final da AF (contexto, contêiner e componentes do Core) está na [visão geral da AF](#avaliação-final-af--visão-geral-da-arquitetura), para não haver duas versões do mesmo diagrama. Os C4 intermediários de cada desafio e de cada requisito da AF continuam nas seções correspondentes, mostrando como a arquitetura chegou até aqui.

## Achados dos labs

| # | Achado | Onde | O que mudou por causa dele |
|---|---|---|---|
| 1 | No perfil `memoria` o ranking ficou vazio | D2 | Confirmou o acoplamento de schema do ADR-001; virou gatilho (projeção por eventos) em vez de defeito escondido |
| 2 | Com a IA lenta, **cada** requisição espera o timeout inteiro (0,81 s) | D3 | Alerta `IaDegradada` (> 5%) como gatilho para circuit breaker |
| 3 | O provedor externo simulado não lia corpo `chunked`, que é o formato que o `RestClient` envia | D4 | Teste de contrato no stub; lição: integração com terceiro precisa de teste dos dois lados |
| 4 | Testes do outbox instáveis: contextos Spring compartilhavam o mesmo H2 e o relay agendado de um contexto mexia nos dados de outro | D4 | `src/test/resources/config/application.properties`: H2 por contexto e relay agendado desligado nos testes |
| 5 | QoS 1 gerou reentrega real no lab (mesmo `eventoId`) | D5 | Idempotência no Core comprovada (`DUPLICADO`, sem efeito) |
| 6 | Modo síncrono de notificação: provedor fora → **500 e conclusão perdida** | D4 | Medida que sustenta a rejeição da alternativa A no ADR-004 |
| 7 | Depois de recriar o `agente-service` (deploy `--no-deps` do ADR-006), o gateway devolvia **500**: o Reactor Netty guardava o IP antigo do container no cache de DNS próprio | AF RF04 | `HttpClientConfig` no gateway limita o cache de DNS a 5 s; teste forçando IP novo (`.12 → .17`) respondeu 200 na hora |
| 8 | O retry padrão do Spring AI (10 tentativas, espera até 3 min) segurava a conversa com o Ollama fora | AF RF04 | `spring.ai.retry.max-attempts: 1`; a resiliência é o fallback para o simulado (CT-LLM-02) |
| 9 | Na primeira subida do perfil `llm`, o container do Ollama tentava baixar o modelo antes de o servidor responder e saía | AF RF04 | Entrypoint espera `ollama list` responder antes do `pull` |

## Como executar

Na raiz do repositório, `docker compose up --build` sobe a stack inteira: o `docker-compose.yml` da raiz inclui
o desta pasta e fixa o nome do projeto em `gamificacao-ead`, então subir pela raiz ou por aqui dá o mesmo projeto
(decisão do tech lead, issue #11). Os comandos abaixo rodam de dentro de `gamificacao-ead/`.

```bash
cd gamificacao-ead

# build completo com todos os gates (o mesmo do Jenkins)
./mvnw clean verify

# stack completa: Core, PostgreSQL, IA, provedor de notificação, Mosquitto, gateway, Prometheus e Grafana
docker compose up -d --build
#   Entrada       http://localhost:9000  (gateway, ADR-009; login colaborador/colaborador123 ou gestor/gestor123)
#   Core/Swagger  http://localhost:8080/swagger-ui.html  (acesso direto, sem token: so para os labs)
#   Prometheus    http://localhost:9090/alerts
#   Grafana       http://localhost:3000  (admin/admin) → dashboard "Arquitetura B1"
docker compose --profile ci up -d jenkins   # Jenkins em http://localhost:8081 (ver ci/README.md)

# labs (cada um imprime o resultado; no Windows use o Git Bash)
python labs/desafio-01/analisar_dependencias.py src/main/java
bash labs/desafio-02/executar-lab.sh
bash labs/desafio-03/executar-lab.sh
bash labs/desafio-04/executar-lab.sh            # e: EVENTOS_ENTREGA=sincrona docker compose up -d app && bash labs/desafio-04/executar-lab.sh sincrono
bash labs/desafio-05/executar-lab.sh
bash labs/desafio-06/executar-lab.sh
bash labs/af-rnf01/executar-lab.sh              # AF RF02/RNF01: ML lento/parado + carga de 300 usuários (k6)
bash labs/af-rnf02/executar-lab.sh              # AF RF05/RNF02: ml-service parado/religado + fila do RabbitMQ
bash labs/af-rnf03/executar-lab.sh              # AF RNF03: 401/403 pelo gateway, mascaramento e logs sem dados pessoais

# testes do gateway
cd servicos/gateway && ./mvnw verify && cd ../..
bash labs/af-rf04/executar-lab.sh               # AF RF04: propostas, aprovação/recusa, ferramentas por papel e auditoria
cd servicos/agente-service && ./mvnw verify && cd ../..

# agente com LLM local (opcional; baixa ~400 MB na primeira vez)
AGENTE_LLM=ollama docker compose --profile llm up -d

# testes dos serviços Python
cd servicos/ia-service && pip install -r requirements-dev.txt && pytest
cd ../ml-service && pip install -r requirements-dev.txt && pytest
```

## Síntese final: o que vai para a PoC da Avaliação Final

| Decisão | Vai para a PoC? | Como |
|---|---|---|
| ADR-001 Monólito modular | **Sim** | Base do Core; `ArquiteturaModularTest` continua sendo o guardião das fronteiras |
| ADR-002 Hexagonal no módulo que muda | **Sim** | Novas regras (badges, recompensas) entram em `gamificacao.domain` com teste de contrato das portas |
| ADR-003 IA como serviço com degradação | **Sim** | Plugar um LLM real em `rag.gerar_resposta` e medir; circuit breaker se o alerta `IaDegradada` disparar |
| ADR-004 Outbox sem broker | **Sim** | Acrescentar `SKIP LOCKED` para várias instâncias e expurgo de `ENTREGUE`; RabbitMQ só no 2º consumidor externo |
| ADR-005 MQTT + gateway | **Sim** | Produção: TLS 8883 + credencial por dispositivo + ACL por tópico |
| ADR-006 Pipelines por componente + alertas ligados a ADRs | **Sim** | Acrescentar contract testing (Pact) entre Core ↔ ia-service ↔ gateway |

**Pendências conscientes (gatilhos monitorados):** projeção própria do ranking (ADR-001), circuit breaker (ADR-003), broker interno (ADR-004).
