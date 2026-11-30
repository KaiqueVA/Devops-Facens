"""RF05/RNF02 - consumidor RabbitMQ do treino de modelos (ADR-008).

Fluxo: pega a solicitacao em `ml.treinamento.solicitado`, publica EM_TREINAMENTO,
chama `modelo.treinar()` e publica o status final (CONCLUIDO com versao+acuracia, ou
FALHOU com a mensagem do erro) antes de confirmar a mensagem (ack manual). So uma
mensagem que nem chega a ter um status final publicado (ex.: JSON invalido, falha ao
publicar) e rejeitada sem reenfileirar (nack) e cai na DLQ `ml.treinamento.solicitado.dlq`.

A topologia (exchange, filas, DLQ, bindings) e declarada aqui com os MESMOS argumentos
usados pelo Core (RabbitTreinamentoConfig), senao o RabbitMQ rejeita a redeclaracao.
"""
import json
import logging
import os
import threading
import time

import pika

from app import modelo

LOG = logging.getLogger("consumidor_treinamento")

EXCHANGE = "ml.treinamento"
FILA_SOLICITADO = "ml.treinamento.solicitado"
FILA_STATUS = "ml.treinamento.status"
DLQ_SOLICITADO = "ml.treinamento.solicitado.dlq"
ROTA_SOLICITADO = "solicitado"
ROTA_STATUS = "status"


def _url() -> str:
    return os.getenv("RABBITMQ_URL", "amqp://guest:guest@localhost:5672/")


def declarar_topologia(channel) -> None:
    channel.exchange_declare(exchange=EXCHANGE, exchange_type="direct", durable=True)
    channel.queue_declare(queue=DLQ_SOLICITADO, durable=True)
    channel.queue_declare(queue=FILA_SOLICITADO, durable=True, arguments={
        "x-dead-letter-exchange": "",
        "x-dead-letter-routing-key": DLQ_SOLICITADO,
    })
    channel.queue_declare(queue=FILA_STATUS, durable=True)
    channel.queue_bind(queue=FILA_SOLICITADO, exchange=EXCHANGE, routing_key=ROTA_SOLICITADO)
    channel.queue_bind(queue=FILA_STATUS, exchange=EXCHANGE, routing_key=ROTA_STATUS)


def publicar_status(channel, treinamento_id, status: str, modelo_versao: str = None,
                     acuracia: float = None, mensagem: str = None) -> None:
    corpo = {
        "treinamentoId": treinamento_id,
        "status": status,
        "modeloVersao": modelo_versao,
        "acuracia": acuracia,
        "mensagem": mensagem,
    }
    channel.basic_publish(
        exchange=EXCHANGE, routing_key=ROTA_STATUS, body=json.dumps(corpo),
        properties=pika.BasicProperties(content_type="application/json", delivery_mode=2))


def processar(channel, mensagem: dict) -> None:
    """Chama modelo.treinar() e publica o status final. So lanca se nao conseguir
    nem publicar um status final (ai o chamador manda a mensagem para a DLQ)."""
    treinamento_id = mensagem["treinamentoId"]
    publicar_status(channel, treinamento_id, "EM_TREINAMENTO")
    try:
        resultado = modelo.treinar()
    except Exception as e:  # falha do TREINO (negocio): status final = FALHOU, mensagem tratada
        LOG.warning("Treino do modelo %s falhou para o treinamento %s: %s",
                    mensagem.get("modelo"), treinamento_id, e)
        publicar_status(channel, treinamento_id, "FALHOU", mensagem=str(e))
        return
    publicar_status(channel, treinamento_id, "CONCLUIDO", modelo_versao=resultado["versao"],
                     acuracia=resultado["acuracia"])


def on_message(channel, method, _properties, body) -> None:
    try:
        mensagem = json.loads(body)
        processar(channel, mensagem)
        channel.basic_ack(delivery_tag=method.delivery_tag)
    except Exception:
        LOG.exception("Falha ao processar solicitacao de treino; mensagem vai para a DLQ")
        channel.basic_nack(delivery_tag=method.delivery_tag, requeue=False)


def _consumir_para_sempre() -> None:
    while True:
        try:
            conexao = pika.BlockingConnection(pika.URLParameters(_url()))
            canal = conexao.channel()
            declarar_topologia(canal)
            canal.basic_qos(prefetch_count=1)
            canal.basic_consume(queue=FILA_SOLICITADO, on_message_callback=on_message)
            LOG.info("Consumidor de treino conectado, aguardando em %s", FILA_SOLICITADO)
            canal.start_consuming()
        except Exception as e:
            LOG.warning("RabbitMQ indisponivel para o consumidor de treino (%s); tentando de novo em 5s", e)
            time.sleep(5)


def iniciar() -> threading.Thread:
    """Chamado no startup do FastAPI (RNF02): roda numa thread separada, daemon, para
    nao travar o app se o broker estiver fora - ela so fica tentando reconectar."""
    thread = threading.Thread(target=_consumir_para_sempre, name="consumidor-treino", daemon=True)
    thread.start()
    return thread
