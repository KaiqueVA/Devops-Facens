import pytest

from app import modelo


@pytest.fixture(autouse=True)
def diretorio_isolado(tmp_path, monkeypatch):
    """Cada teste usa um volume de modelos vazio e proprio."""
    monkeypatch.setenv("MODELOS_DIR", str(tmp_path / "modelos"))
    monkeypatch.setattr(modelo, "_atual", None)
    yield
