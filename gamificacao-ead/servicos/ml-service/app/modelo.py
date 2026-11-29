"""RF02 - Classificador de nivel de competencia (ADR-007).

Modelo de ML de verdade (scikit-learn, RandomForest) treinado sobre um historico
sintetico de avaliacoes de colaboradores. Cada treino gera uma NOVA VERSAO
(v1, v2, ...) salva em disco (volume `ml_modelos`), com metadados em `atual.json`.

Ciclo de vida:
  - inicializar(): carrega a versao atual do disco; se nao houver nenhuma, treina a v1.
  - classificar(): usa a versao em memoria; se outro processo publicou uma versao nova
    (outro worker/replica ou o treino assincrono do RF05), recarrega sem reiniciar.
  - treinar(): treina a proxima versao, salva e passa a usa-la. E a funcao que o
    consumidor RabbitMQ do RF05 (Nathalia) chama.
"""
from __future__ import annotations

import json
import os
import threading
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path

import joblib
import numpy as np
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import accuracy_score
from sklearn.model_selection import train_test_split

NIVEIS = ("INICIANTE", "INTERMEDIARIO", "AVANCADO")
CURSOS_TETO = 15  # acima disso, mais cursos nao mudam o nivel

_lock = threading.Lock()


@dataclass(frozen=True)
class Avaliacao:
    competencia: str
    acertos: int
    total: int


@dataclass
class _Carregado:
    versao: str
    acuracia: float
    treinado_em: str
    amostras: int
    estimador: RandomForestClassifier
    mtime: float


_atual: _Carregado | None = None


def _diretorio() -> Path:
    d = Path(os.getenv("MODELOS_DIR", "modelos"))
    d.mkdir(parents=True, exist_ok=True)
    return d


def _arquivo_meta() -> Path:
    return _diretorio() / "atual.json"


# ---------------------------------------------------------------- features

def features(avaliacoes: list[Avaliacao], cursos_concluidos: int) -> list[float]:
    """Transforma o pedido em 5 numeros. A mesma funcao e usada no treino e na inferencia."""
    taxas = [a.acertos / a.total for a in avaliacoes]
    acertos = sum(a.acertos for a in avaliacoes)
    total = sum(a.total for a in avaliacoes)
    return [
        acertos / total,                                  # taxa media ponderada
        min(taxas),                                       # pior competencia
        max(taxas),                                       # melhor competencia
        float(len(avaliacoes)),                           # amplitude avaliada
        min(cursos_concluidos, CURSOS_TETO) / CURSOS_TETO,  # experiencia
    ]


def _historico_sintetico(amostras: int, semente: int) -> tuple[np.ndarray, np.ndarray]:
    """Gera colaboradores com uma habilidade latente e rotula pelo criterio da area de RH:
    70% desempenho nas avaliacoes + 30% experiencia (cursos), com ruido de avaliador."""
    rng = np.random.default_rng(semente)
    x, y = [], []
    for _ in range(amostras):
        habilidade = rng.uniform(0, 1)
        n = int(rng.integers(1, 6))
        avaliacoes = []
        for i in range(n):
            total = int(rng.choice([5, 10, 20]))
            taxa = float(np.clip(habilidade + rng.normal(0, 0.12), 0, 1))
            avaliacoes.append(Avaliacao(f"c{i}", int(round(taxa * total)), total))
        cursos = int(rng.poisson(1 + 12 * habilidade))
        f = features(avaliacoes, cursos)
        nota = 0.7 * f[0] + 0.3 * f[4] + rng.normal(0, 0.04)
        rotulo = 0 if nota < 0.45 else (1 if nota < 0.72 else 2)
        x.append(f)
        y.append(rotulo)
    return np.array(x), np.array(y)


# ---------------------------------------------------------------- ciclo de vida

def _proxima_versao() -> int:
    numeros = [int(p.stem.split("-v")[1]) for p in _diretorio().glob("classificador-v*.joblib")]
    return max(numeros, default=0) + 1


def treinar(amostras: int | None = None) -> dict:
    """Treina a proxima versao, persiste e ativa. Retorna {versao, acuracia, treinadoEm, amostras}."""
    global _atual
    with _lock:
        numero = _proxima_versao()
        # cada retreino "recebe" mais historico, como aconteceria em producao
        n = amostras or (2000 + 500 * (numero - 1))
        x, y = _historico_sintetico(n, semente=numero)
        x_tr, x_te, y_tr, y_te = train_test_split(x, y, test_size=0.2, random_state=numero, stratify=y)
        estimador = RandomForestClassifier(n_estimators=50, max_depth=8, random_state=numero, n_jobs=1)
        estimador.fit(x_tr, y_tr)
        acuracia = round(float(accuracy_score(y_te, estimador.predict(x_te))), 4)

        versao = f"v{numero}"
        treinado_em = datetime.now(timezone.utc).isoformat(timespec="seconds")
        joblib.dump(estimador, _diretorio() / f"classificador-{versao}.joblib")
        meta = {"versao": versao, "acuracia": acuracia, "treinadoEm": treinado_em, "amostras": n}
        tmp = _arquivo_meta().with_suffix(".tmp")
        tmp.write_text(json.dumps(meta), encoding="utf-8")
        os.replace(tmp, _arquivo_meta())  # troca atomica: leitores nunca veem meta pela metade

        _atual = _Carregado(versao, acuracia, treinado_em, n, estimador, _arquivo_meta().stat().st_mtime)
        return dict(meta)


def _carregar_do_disco() -> None:
    global _atual
    meta_path = _arquivo_meta()
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    estimador = joblib.load(_diretorio() / f"classificador-{meta['versao']}.joblib")
    _atual = _Carregado(meta["versao"], meta["acuracia"], meta["treinadoEm"], meta.get("amostras", 0),
                        estimador, meta_path.stat().st_mtime)


def inicializar() -> dict:
    """Chamado no startup: usa a versao salva ou treina a v1 se o volume estiver vazio."""
    with _lock:
        if _arquivo_meta().exists():
            _carregar_do_disco()
            return info()
    return treinar()


def _garantir_atualizado() -> _Carregado:
    """Se outro processo publicou uma versao nova (mtime do atual.json mudou), recarrega."""
    meta_path = _arquivo_meta()
    if _atual is None or (meta_path.exists() and meta_path.stat().st_mtime != _atual.mtime):
        with _lock:
            if _atual is None or meta_path.stat().st_mtime != _atual.mtime:
                _carregar_do_disco()
    return _atual


def info() -> dict:
    m = _atual
    if m is None:
        return {"versao": None, "acuracia": None, "treinadoEm": None, "amostras": 0}
    return {"versao": m.versao, "acuracia": m.acuracia, "treinadoEm": m.treinado_em, "amostras": m.amostras}


def classificar(avaliacoes: list[Avaliacao], cursos_concluidos: int) -> dict:
    m = _garantir_atualizado()
    probabilidades = m.estimador.predict_proba([features(avaliacoes, cursos_concluidos)])[0]
    indice = int(np.argmax(probabilidades))
    classe = int(m.estimador.classes_[indice])
    return {"nivel": NIVEIS[classe], "confianca": round(float(probabilidades[indice]), 3), "modeloVersao": m.versao}
