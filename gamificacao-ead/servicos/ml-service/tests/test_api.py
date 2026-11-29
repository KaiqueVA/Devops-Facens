import time

from fastapi.testclient import TestClient

from app import main

PEDIDO = {"colaboradorId": 12,
          "avaliacoes": [{"competencia": "java", "acertos": 7, "total": 10},
                         {"competencia": "sql", "acertos": 4, "total": 10}],
          "cursosConcluidos": 3}


def cliente():
    return TestClient(main.app)  # usado com "with" para rodar o lifespan (inicializa o modelo)


def test_health_informa_versao_do_modelo():
    with cliente() as c:
        r = c.get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "UP", "modeloVersao": "v1"}


def test_classificacao_segue_o_contrato():
    with cliente() as c:
        r = c.post("/classificacoes", json=PEDIDO)
    assert r.status_code == 200
    corpo = r.json()
    assert set(corpo) == {"colaboradorId", "nivel", "confianca", "modeloVersao"}
    assert corpo["colaboradorId"] == 12
    assert corpo["nivel"] in {"INICIANTE", "INTERMEDIARIO", "AVANCADO"}
    assert corpo["modeloVersao"] == "v1"


def test_modelo_atual():
    with cliente() as c:
        r = c.get("/modelos/atual")
    assert r.json()["versao"] == "v1"
    assert r.json()["acuracia"] > 0.8


def test_validacao_do_contrato():
    with cliente() as c:
        sem_avaliacao = c.post("/classificacoes", json={"colaboradorId": 1, "avaliacoes": []})
        acerto_maior = c.post("/classificacoes", json={"colaboradorId": 1, "avaliacoes": [
            {"competencia": "java", "acertos": 11, "total": 10}]})
        total_zero = c.post("/classificacoes", json={"colaboradorId": 1, "avaliacoes": [
            {"competencia": "java", "acertos": 0, "total": 0}]})
    assert (sem_avaliacao.status_code, acerto_maior.status_code, total_zero.status_code) == (422, 422, 422)


def test_inferencia_rapida_para_o_rnf01():
    with cliente() as c:
        c.post("/classificacoes", json=PEDIDO)  # aquece
        inicio = time.perf_counter()
        for _ in range(50):
            c.post("/classificacoes", json=PEDIDO)
        media = (time.perf_counter() - inicio) / 50
    assert media < 0.1, f"inferencia media de {media:.3f}s compromete o orcamento de 2 s"


def test_latencia_de_lab_e_metricas():
    with cliente() as c:
        c.put("/lab/latencia?ms=200")
        inicio = time.perf_counter()
        c.post("/classificacoes", json=PEDIDO)
        lento = time.perf_counter() - inicio
        c.put("/lab/latencia?ms=0")
        metricas = c.get("/metrics/").text
    assert lento >= 0.2
    assert "ml_classificacoes_total" in metricas
    assert 'ml_modelo_info{versao="v1"} 1.0' in metricas
