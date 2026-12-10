from __future__ import annotations

from collections.abc import Iterator

from sqlmodel import Session, SQLModel, create_engine

from .config import settings

_connect_args = {"check_same_thread": False} if settings.engine_url.startswith("sqlite") else {}
engine = create_engine(settings.engine_url, connect_args=_connect_args)


def init_db(reset: bool = False) -> None:
    """Cria as tabelas. reset=True recria do zero (usado pelo cache local do Firestore)."""
    from . import models  # noqa: F401  (registra as tabelas)

    if reset:
        SQLModel.metadata.drop_all(engine)
    SQLModel.metadata.create_all(engine)
    # O importador M3U procura por stream_url a cada entrada: sem índice, listas grandes ficam quadráticas.
    with engine.begin() as conn:
        conn.exec_driver_sql("CREATE INDEX IF NOT EXISTS ix_mediaitem_stream_url ON mediaitem (stream_url)")
        conn.exec_driver_sql("CREATE INDEX IF NOT EXISTS ix_livechannel_stream_url ON livechannel (stream_url)")


def get_session() -> Iterator[Session]:
    with Session(engine) as session:
        yield session
