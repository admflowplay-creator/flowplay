"""Persistência no Cloud Firestore com cache local (write-through).

Sem credencial do Firebase, nada aqui é ativado e o SQLite é o banco de verdade.

Com credencial (FIREBASE_CREDENTIALS_JSON ou FIREBASE_CREDENTIALS_PATH), o Firestore é a fonte da verdade:

- Na inicialização, um SQLite local (o cache) é recriado e preenchido com uma leitura completa das
  coleções. Se `resellers` estiver vazia, o seed roda e é gravado no Firestore.
- Toda leitura da API (catálogo, busca, Home, canais, login...) usa o cache: não gasta leituras do Firestore.
- Todo `session.commit()` grava antes, no Firestore, os documentos criados, alterados ou removidos
  naquela transação. Se o Firestore recusar, o commit falha e o cache é revertido.
- `ad_events` só cresce, então não é carregada inteira: no boot, contagens agregadas (count()) por
  campanha e por plataforma viram a base das métricas, e os eventos novos somam por cima.

Rode uma única instância da API (o padrão do Render Free): o cache é por processo.
"""
from __future__ import annotations

import base64
import itertools
import json
import logging
import time as _time
from collections import Counter
from collections.abc import Callable, Iterable
from datetime import datetime, time, timezone
from typing import Any, Optional

from sqlalchemy import Time, event, insert, inspect
from sqlalchemy.engine import Engine
from sqlalchemy.orm import Session as OrmSession
from sqlmodel import Session

from .config import settings
from .models import AdEvent, Episode, FavoriteChannel, LiveChannel, MediaItem, PauseAd, Reseller, User, WatchProgress

log = logging.getLogger("flowplay.store")

#: Modelo -> coleção no Firestore. A ordem respeita as chaves estrangeiras na carga.
COLLECTIONS: dict[type, str] = {
    Reseller: "resellers",
    User: "users",
    MediaItem: "media_items",
    Episode: "episodes",
    LiveChannel: "live_channels",
    FavoriteChannel: "favorite_channels",
    WatchProgress: "progress",
    PauseAd: "pause_ads",
    AdEvent: "ad_events",
}
#: Coleções que não são carregadas no cache (só escrita + contagens agregadas).
WRITE_ONLY = {AdEvent}
METRIC_EVENTS = ("impression", "scan", "click")
PLATFORMS = ("web", "android_tv", "android_mobile")
BATCH_LIMIT = 450  # o Firestore aceita até 500 operações por lote

_client: Any = None
_baseline_by_ad: Counter = Counter()
_baseline_by_platform: Counter = Counter()
#: Eventos com id menor que este foram gravados antes desta inicialização (estão na base agregada).
_boot_event_id = 0
_event_seq = itertools.count()


def _event_id() -> int:
    """Id de ad_event único entre reinícios: o cache não guarda os eventos antigos, então a sequência
    do SQLite recomeçaria em 1 e sobrescreveria documentos no Firestore. Milissegundos * 1000 + contador."""
    return int(_time.time() * 1000) * 1000 + next(_event_seq) % 1000


def _default_factory() -> Any:
    import firebase_admin
    from firebase_admin import credentials, firestore

    raw = settings.firebase_credentials_json
    if raw:
        if not raw.lstrip().startswith("{"):
            raw = base64.b64decode(raw).decode("utf-8")
        cred = credentials.Certificate(json.loads(raw))
    else:
        cred = credentials.Certificate(settings.firebase_credentials_path)
    app = firebase_admin.get_app() if firebase_admin._apps else firebase_admin.initialize_app(cred)
    return firestore.client(app)


#: Trocável nos testes por um Firestore falso em memória.
client_factory: Callable[[], Any] = _default_factory


def enabled() -> bool:
    return _client is not None


def backend_name() -> str:
    return "firestore" if enabled() else "sqlite"


# ---------------------------------------------------------------- conversão


def _doc_id(obj: Any) -> str:
    return "__".join(str(v) for v in inspect(type(obj)).primary_key_from_instance(obj))


def _encode(v: Any) -> Any:
    if isinstance(v, datetime):
        return v if v.tzinfo else v.replace(tzinfo=timezone.utc)
    if isinstance(v, time):
        return v.isoformat()
    return v


def _to_doc(obj: Any) -> dict:
    return {a.key: _encode(getattr(obj, a.key)) for a in inspect(type(obj)).column_attrs}


def _from_doc(model: type, data: dict) -> dict:
    row = {}
    for col in model.__table__.columns:  # type: ignore[attr-defined]
        v = data.get(col.name)
        if isinstance(col.type, Time) and isinstance(v, str):
            v = time.fromisoformat(v)
        elif isinstance(v, datetime):
            # DatetimeWithNanoseconds do Firestore -> datetime comum em UTC
            v = datetime.fromtimestamp(v.timestamp(), tz=timezone.utc)
        row[col.name] = v
    return row


# ---------------------------------------------------------------- escrita (eventos da sessão)


def _tracked(obj: Any) -> Optional[str]:
    return COLLECTIONS.get(type(obj))


@event.listens_for(AdEvent, "before_insert")
def _assign_event_id(_mapper: Any, _conn: Any, target: AdEvent) -> None:
    if enabled() and target.id is None:
        target.id = _event_id()


@event.listens_for(OrmSession, "after_flush")
def _collect(session: OrmSession, _ctx: Any) -> None:
    if not enabled() or session.info.get("fs_skip"):
        return
    pending: dict = session.info.setdefault("fs_pending", {})
    for obj in session.new:
        if name := _tracked(obj):
            pending[(name, _doc_id(obj))] = obj
    for obj in session.dirty:
        if (name := _tracked(obj)) and session.is_modified(obj, include_collections=False):
            pending[(name, _doc_id(obj))] = obj
    for obj in session.deleted:
        if name := _tracked(obj):
            pending[(name, _doc_id(obj))] = None


@event.listens_for(OrmSession, "before_commit")
def _push(session: OrmSession) -> None:
    if not enabled() or session.info.get("fs_skip"):
        return
    session.flush()
    pending = session.info.pop("fs_pending", None)
    if pending:
        write(pending)


@event.listens_for(OrmSession, "after_rollback")
def _discard(session: OrmSession) -> None:
    session.info.pop("fs_pending", None)


def write(pending: dict) -> None:
    """Grava {(coleção, id): objeto | None (= remover)} em lotes."""
    items = list(pending.items())
    for start in range(0, len(items), BATCH_LIMIT):
        batch = _client.batch()
        for (name, doc_id), obj in items[start : start + BATCH_LIMIT]:
            ref = _client.collection(name).document(doc_id)
            if obj is None:
                batch.delete(ref)
            else:
                batch.set(ref, _to_doc(obj))
        batch.commit()
    log.debug("Firestore: %d documento(s) gravado(s)", len(items))


# ---------------------------------------------------------------- inicialização


def init() -> bool:
    """Conecta ao Firestore se houver credencial. Retorna True quando o Firestore está ativo."""
    global _client
    if not settings.use_firestore:
        _client = None
        return False
    _client = client_factory()
    return True


def _is_empty(name: str) -> bool:
    return not list(_client.collection(name).limit(1).stream())


def _load(engine: Engine) -> dict[str, int]:
    loaded: dict[str, int] = {}
    with engine.begin() as conn:
        for model, name in COLLECTIONS.items():
            if model in WRITE_ONLY:
                continue
            rows, total = [], 0
            for snap in _client.collection(name).stream():
                rows.append(_from_doc(model, snap.to_dict() or {}))
                if len(rows) >= 1000:
                    conn.execute(insert(model.__table__), rows)  # type: ignore[attr-defined]
                    total, rows = total + len(rows), []
            if rows:
                conn.execute(insert(model.__table__), rows)  # type: ignore[attr-defined]
                total += len(rows)
            loaded[name] = total
    return loaded


def _count(name: str, **equals: Any) -> int:
    from google.cloud.firestore_v1.base_query import FieldFilter

    query = _client.collection(name)
    for field, value in equals.items():
        query = query.where(filter=FieldFilter(field, "==", value))
    result = query.count(alias="n").get()
    return int(result[0][0].value) if result and result[0] else 0


def _load_platform_baseline() -> None:
    _baseline_by_platform.clear()
    for platform in PLATFORMS:
        for ev in METRIC_EVENTS:
            if n := _count("ad_events", platform=platform, event_type=ev):
                _baseline_by_platform[(platform, ev)] = n


def _load_event_baseline(ad_ids: Iterable[str]) -> None:
    _baseline_by_ad.clear()
    for ad in ad_ids:
        for ev in METRIC_EVENTS:
            if n := _count("ad_events", ad_id=ad, event_type=ev):
                _baseline_by_ad[(ad, ev)] = n
    _load_platform_baseline()


def bootstrap(engine: Engine, seed: Callable[[Session], Any]) -> None:
    """Recria o cache local a partir do Firestore (ou faz o seed, se o Firestore estiver vazio)."""
    from .db import init_db

    global _boot_event_id
    init_db(reset=True)
    _boot_event_id = _event_id()
    if _is_empty("resellers"):
        log.warning("Firestore vazio: gravando o seed inicial.")
        with Session(engine) as session:
            seed(session)
    else:
        loaded = _load(engine)
        log.info("Cache carregado do Firestore: %s", ", ".join(f"{k}={v}" for k, v in loaded.items()))
    with Session(engine) as session:
        from sqlmodel import select

        _load_event_baseline(session.exec(select(PauseAd.id)).all())


# ---------------------------------------------------------------- métricas e limpezas fora do cache


def event_baseline() -> tuple[Counter, Counter]:
    """Eventos de Pause Ad gravados antes desta inicialização: ((ad, tipo) -> n, (plataforma, tipo) -> n)."""
    return _baseline_by_ad, _baseline_by_platform


def _where(name: str, field: str, value: Any) -> Any:
    from google.cloud.firestore_v1.base_query import FieldFilter

    return _client.collection(name).where(filter=FieldFilter(field, "==", value))


def _apply(refs: list, op: Callable[[Any, Any], None]) -> None:
    for start in range(0, len(refs), BATCH_LIMIT):
        batch = _client.batch()
        for ref in refs[start : start + BATCH_LIMIT]:
            op(batch, ref)
        batch.commit()


def forget_ad_events(ad_id: str) -> None:
    """Campanha removida: apaga do Firestore também os eventos antigos (que não estão no cache)
    e os tira da base agregada."""
    if not enabled():
        return
    refs = []
    for snap in _where("ad_events", "ad_id", ad_id).stream():
        refs.append(snap.reference)
        doc = snap.to_dict() or {}
        if (doc.get("id") or 0) < _boot_event_id and doc.get("event_type") in METRIC_EVENTS:
            _baseline_by_platform[(doc.get("platform"), doc["event_type"])] -= 1
    _apply(refs, lambda b, ref: b.delete(ref))
    for key in [k for k in _baseline_by_ad if k[0] == ad_id]:
        del _baseline_by_ad[key]
    for key in [k for k, n in _baseline_by_platform.items() if n <= 0]:
        del _baseline_by_platform[key]


def detach_user_events(user_id: int) -> None:
    """Usuário removido: os eventos antigos dele no Firestore ficam anônimos (user_id nulo)."""
    if not enabled():
        return
    refs = [snap.reference for snap in _where("ad_events", "user_id", user_id).select([]).stream()]
    _apply(refs, lambda b, ref: b.update(ref, {"user_id": None}))
