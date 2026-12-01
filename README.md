# Devops-Facens

Projeto da disciplina DevOps & QA (Facens): **Gamificação para Engajamento de Educação Continuada**.

| Entrega | Onde |
|---|---|
| AC1 (ATDD: User Story → BDD → TDD → Jacoco) | [`gamificacao-ead/README.md`](gamificacao-ead/README.md) |
| **B1 (Architecture Lab, 6 desafios)** | [`gamificacao-ead/docs/arquitetura/README.md`](gamificacao-ead/docs/arquitetura/README.md) |
| **AF (RF02/RNF01, RF05/RNF02, RNF03, RF04)** | [**Visão geral da AF**](gamificacao-ead/docs/arquitetura/README.md#avaliação-final-af--visão-geral-da-arquitetura): C4 (contexto, contêiner e componentes), RNF04/RNF05, evidências, limitações e a parte de cada integrante |

**Equipe:** Kaique Vecchia Alves (235446) · Micael Teodoro de Almeida (234941) · Nathalia Atamanchuk Baleeiro (235215)

## Como rodar

Na raiz do repositório, um único comando sobe front-end e back-end:

```bash
docker compose up --build
```

| O quê | Onde |
|---|---|
| **Aplicação (front + API, pelo gateway)** | http://localhost:9000 · usuários `colaborador` / `colaborador123` e `gestor` / `gestor123` |
| Prometheus / Grafana | http://localhost:9090 · http://localhost:3000 (`admin` / `admin`) |
| RabbitMQ | http://localhost:15672 (`guest` / `guest`) |

O agente de IA (aba **Assistente**) sobe no modo simulado, sem chave nem download. Para usar um LLM local
(baixa ~3,7 GB na primeira vez): `AGENTE_LLM=ollama docker compose --profile llm up --build`.

> **Onde fica o compose (decisão do tech lead, issue #11):** a definição completa continua em
> [`gamificacao-ead/docker-compose.yml`](gamificacao-ead/docker-compose.yml), junto do código, dos labs e dos
> Jenkinsfiles. O [`docker-compose.yml`](docker-compose.yml) da raiz só a inclui (`include:`) e fixa o nome do
> projeto (`name: gamificacao-ead`). Assim o comando funciona na raiz, como a AF exige, e rodar de dentro de
> `gamificacao-ead/` continua dando o **mesmo projeto** (mesmos containers, volumes e rede): os labs e os
> pipelines (`COMPOSE_PROJECT_NAME=gamificacao-ead`) não mudam. Exige Docker Compose 2.20 ou mais novo.
