"""ml-service: classificacao de competencia por ML (RF02, ADR-007).

Endpoints:
  POST /classificacoes   classifica o nivel (INICIANTE | INTERMEDIARIO | AVANCADO)
  GET  /modelos/atual    versao, acuracia e data do modelo em uso
  GET  /health           liveness/readiness (usado pelo healthcheck do compose)
  GET  /metrics          Prometheus (ADR-006)
  PUT  /lab/latencia?ms=N  so para o lab: simula modelo lento sem reiniciar
"""
import asyncio
import os
import time
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from prometheus_client import Counter, Gauge, Histogram, make_asgi_app
from pydantic import BaseModel, Field, model_validator

from app import consumidor_treinamento, modelo

CLASSIFICACOES = Counter("ml_classificacoes_total", "Classificacoes feitas pelo ml-service", ["nivel"])
REQUISICOES = Counter("ml_requisicoes_total", "Requisicoes atendidas pelo ml-service", ["endpoint", "status"])
LATENCIA = Histogram("ml_latencia_segundos", "Latencia das requisicoes do ml-service", ["endpoint"],
                     buckets=(0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2, 5))
VERSAO = Gauge("ml_modelo_info", "Modelo em uso (valor 1 na versao ativa)", ["versao"])

estado = {"latencia_ms": int(os.getenv("ML_LATENCIA_MS", "0"))}


def _publicar_versao() -> None:
    VERSAO.clear()
    v = modelo.info()["versao"]
    if v:
        VERSAO.labels(v).set(1)


@asynccontextmanager
async def ciclo_de_vida(_: FastAPI):
    modelo.inicializar()
    _publicar_versao()
    consumidor_treinamento.iniciar()  # RF05/RNF02 (ADR-008): treino assincrono via RabbitMQ
    yield


app = FastAPI(title="ml-service", version="1.0.0", lifespan=ciclo_de_vida)
app.mount("/metrics", make_asgi_app())


class AvaliacaoIn(BaseModel):
    competencia: str = Field(min_length=1, max_length=50)
    acertos: int = Field(ge=0)
    total: int = Field(ge=1, le=1000)

    @model_validator(mode="after")
    def acertos_ate_total(self):
        if self.acertos > self.total:
            raise ValueError("acertos nao pode ser maior que total")
        return self


class PedidoClassificacao(BaseModel):
    colaboradorId: int = Field(ge=1)
    avaliacoes: list[AvaliacaoIn] = Field(min_length=1, max_length=20)
    cursosConcluidos: int = Field(default=0, ge=0)


@app.middleware("http")
async def medir(request: Request, call_next):
    if request.url.path.startswith("/metrics"):
        return await call_next(request)
    inicio = time.perf_counter()
    if estado["latencia_ms"] and request.url.path == "/classificacoes":
        await asyncio.sleep(estado["latencia_ms"] / 1000)  # simula modelo lento (o /health segue rapido)
    resposta = await call_next(request)
    LATENCIA.labels(request.url.path).observe(time.perf_counter() - inicio)
    REQUISICOES.labels(request.url.path, str(resposta.status_code)).inc()
    return resposta


@app.get("/health")
def health():
    return {"status": "UP", "modeloVersao": modelo.info()["versao"]}


@app.get("/modelos/atual")
def modelo_atual():
    return modelo.info()


@app.post("/classificacoes")
def classificar(pedido: PedidoClassificacao):
    avaliacoes = [modelo.Avaliacao(a.competencia, a.acertos, a.total) for a in pedido.avaliacoes]
    resultado = modelo.classificar(avaliacoes, pedido.cursosConcluidos)
    CLASSIFICACOES.labels(resultado["nivel"]).inc()
    _publicar_versao()
    return {"colaboradorId": pedido.colaboradorId, **resultado}


@app.put("/lab/latencia")
def definir_latencia(ms: int = 0):
    estado["latencia_ms"] = max(0, ms)
    return {"latencia_ms": estado["latencia_ms"]}
