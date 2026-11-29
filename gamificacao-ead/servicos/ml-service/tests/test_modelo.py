import json

from app import modelo
from app.modelo import Avaliacao


def test_inicializar_com_volume_vazio_treina_v1_com_boa_acuracia():
    meta = modelo.inicializar()
    assert meta["versao"] == "v1"
    assert meta["acuracia"] >= 0.8
    assert (modelo._diretorio() / "classificador-v1.joblib").exists()


def test_inicializar_reaproveita_versao_salva_sem_retreinar():
    modelo.inicializar()
    modelo._atual = None  # simula restart do container com o mesmo volume
    assert modelo.inicializar()["versao"] == "v1"
    assert len(list(modelo._diretorio().glob("*.joblib"))) == 1


def test_treinar_gera_nova_versao_e_passa_a_usar():
    modelo.inicializar()
    meta = modelo.treinar(amostras=800)
    assert meta["versao"] == "v2"
    assert set(meta) == {"versao", "acuracia", "treinadoEm", "amostras"}
    r = modelo.classificar([Avaliacao("java", 5, 10)], 2)
    assert r["modeloVersao"] == "v2"


def test_classificacao_ordena_niveis_pelo_desempenho():
    modelo.inicializar()
    fraco = modelo.classificar([Avaliacao("java", 1, 10), Avaliacao("sql", 2, 10)], 0)
    medio = modelo.classificar([Avaliacao("java", 6, 10), Avaliacao("sql", 6, 10)], 5)
    forte = modelo.classificar([Avaliacao("java", 10, 10), Avaliacao("sql", 9, 10)], 15)
    assert (fraco["nivel"], medio["nivel"], forte["nivel"]) == ("INICIANTE", "INTERMEDIARIO", "AVANCADO")
    assert 0 < forte["confianca"] <= 1


def test_versao_publicada_por_outro_processo_e_recarregada_sem_restart():
    modelo.inicializar()
    antigo = modelo._atual
    modelo.treinar(amostras=800)          # outro processo publica a v2 ...
    modelo._atual = antigo                # ... mas este ainda tem a v1 em memoria
    meta = json.loads(modelo._arquivo_meta().read_text())
    assert meta["versao"] == "v2"
    import os, time
    os.utime(modelo._arquivo_meta(), (time.time() + 5, time.time() + 5))  # garante mtime diferente
    assert modelo.classificar([Avaliacao("java", 5, 10)], 1)["modeloVersao"] == "v2"


def test_features_tem_formato_fixo():
    f = modelo.features([Avaliacao("a", 5, 10), Avaliacao("b", 10, 10)], 30)
    assert f == [0.75, 0.5, 1.0, 2.0, 1.0]
