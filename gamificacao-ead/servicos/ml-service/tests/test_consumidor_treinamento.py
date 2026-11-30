import json

import pytest

from app import consumidor_treinamento, modelo


class CanalFalso:
    """Dublê do canal pika: so grava o que foi publicado/confirmado, sem broker real."""

    def __init__(self):
        self.publicadas = []
        self.acks = []
        self.nacks = []

    def basic_publish(self, exchange, routing_key, body, properties=None):
        assert exchange == consumidor_treinamento.EXCHANGE
        assert routing_key == consumidor_treinamento.ROTA_STATUS
        self.publicadas.append(json.loads(body))

    def basic_ack(self, delivery_tag):
        self.acks.append(delivery_tag)

    def basic_nack(self, delivery_tag, requeue=False):
        self.nacks.append((delivery_tag, requeue))


class MetodoFalso:
    delivery_tag = 1


def mensagem_solicitada(treinamento_id=5, modelo_nome="classificador-competencia"):
    return json.dumps({"treinamentoId": treinamento_id, "modelo": modelo_nome,
                        "solicitadoEm": "2026-01-01T10:00:00Z"}).encode()


def test_caminho_feliz_publica_em_treinamento_e_depois_concluido():
    canal = CanalFalso()

    consumidor_treinamento.on_message(canal, MetodoFalso(), None, mensagem_solicitada())

    assert [p["status"] for p in canal.publicadas] == ["EM_TREINAMENTO", "CONCLUIDO"]
    concluido = canal.publicadas[1]
    assert concluido["treinamentoId"] == 5
    assert concluido["modeloVersao"] is not None
    assert concluido["acuracia"] is not None
    assert canal.acks == [1]
    assert canal.nacks == []


def test_falha_no_treino_publica_falhou_e_ainda_assim_confirma(monkeypatch):
    def treinar_com_erro(amostras=None):
        raise RuntimeError("dataset vazio")

    monkeypatch.setattr(modelo, "treinar", treinar_com_erro)
    canal = CanalFalso()

    consumidor_treinamento.on_message(canal, MetodoFalso(), None, mensagem_solicitada())

    assert [p["status"] for p in canal.publicadas] == ["EM_TREINAMENTO", "FALHOU"]
    assert "dataset vazio" in canal.publicadas[1]["mensagem"]
    assert canal.acks == [1]  # status final (FALHOU) foi publicado: mensagem tratada, confirma
    assert canal.nacks == []


def test_mensagem_invalida_nao_confirma_e_vai_para_a_dlq():
    canal = CanalFalso()

    consumidor_treinamento.on_message(canal, MetodoFalso(), None, b"isto-nao-e-json")

    assert canal.publicadas == []
    assert canal.acks == []
    assert canal.nacks == [(1, False)]


def test_topologia_declara_exchange_filas_e_dlq_com_os_mesmos_nomes_do_core():
    chamadas = {"exchanges": [], "queues": [], "binds": []}

    class CanalDeTopologia:
        def exchange_declare(self, exchange, exchange_type, durable):
            chamadas["exchanges"].append((exchange, exchange_type, durable))

        def queue_declare(self, queue, durable, arguments=None):
            chamadas["queues"].append((queue, durable, arguments))

        def queue_bind(self, queue, exchange, routing_key):
            chamadas["binds"].append((queue, exchange, routing_key))

    consumidor_treinamento.declarar_topologia(CanalDeTopologia())

    assert ("ml.treinamento", "direct", True) in chamadas["exchanges"]
    nomes_fila = [q[0] for q in chamadas["queues"]]
    assert "ml.treinamento.solicitado" in nomes_fila
    assert "ml.treinamento.status" in nomes_fila
    assert "ml.treinamento.solicitado.dlq" in nomes_fila
    solicitado = next(q for q in chamadas["queues"] if q[0] == "ml.treinamento.solicitado")
    assert solicitado[2]["x-dead-letter-routing-key"] == "ml.treinamento.solicitado.dlq"
    assert ("ml.treinamento.solicitado", "ml.treinamento", "solicitado") in chamadas["binds"]
    assert ("ml.treinamento.status", "ml.treinamento", "status") in chamadas["binds"]
