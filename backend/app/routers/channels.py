from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlmodel import Session, col, select

from ..catalog import CHANNEL_CATEGORIES, category_id, channel_out
from ..db import get_session
from ..models import FavoriteChannel, LiveChannel
from ..seed import DEFAULT_FAVORITES
from ..security import Principal, current_principal, require_user
from ..text import search_terms

router = APIRouter(tags=["channels"])


def favorite_ids(session: Session, principal: Principal) -> list[str]:
    """Favoritos do usuário; convidados e anônimos veem a seleção padrão."""
    if principal.user is None:
        return list(DEFAULT_FAVORITES)
    return list(session.exec(select(FavoriteChannel.channel_id).where(FavoriteChannel.user_id == principal.user_id)).all())


@router.get("/channels")
def list_channels(
    session: Annotated[Session, Depends(get_session)],
    principal: Annotated[Principal, Depends(current_principal)],
    category: Optional[str] = Query(None, description="Id ou nome: favoritos, abertos, esportes, filmes, series, noticias, docs"),
    q: Optional[str] = Query(None, description="Busca sem acentos: nome, categoria ou programa"),
) -> dict:
    now = datetime.now(timezone.utc)
    favs = favorite_ids(session, principal)
    cat = category_id(category)
    if category and cat is None:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail=f"Categoria desconhecida: {category}.")

    stmt = select(LiveChannel)
    if cat == "favoritos":
        stmt = stmt.where(col(LiveChannel.id).in_(favs))
    elif cat:
        stmt = stmt.where(LiveChannel.category == cat)
    for term in search_terms(q):
        stmt = stmt.where(col(LiveChannel.search_text).contains(term))
    channels = session.exec(stmt.order_by(LiveChannel.channel_number)).all()

    counts = {c["id"]: 0 for c in CHANNEL_CATEGORIES}
    for ch_cat in session.exec(select(LiveChannel.category)).all():
        if ch_cat in counts:
            counts[ch_cat] += 1
    counts["favoritos"] = len(favs)
    fav_set = set(favs)
    return {
        "server_time": now.isoformat(),
        "categories": [{**c, "count": counts[c["id"]]} for c in CHANNEL_CATEGORIES],
        "category": cat,
        "channels": [channel_out(ch, now, ch.id in fav_set) for ch in channels],
    }


@router.put("/channels/{channel_id}/favorite", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def add_favorite(channel_id: str, session: Annotated[Session, Depends(get_session)],
                 principal: Annotated[Principal, Depends(require_user)]) -> None:
    if session.get(LiveChannel, channel_id) is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Canal não encontrado.")
    if session.get(FavoriteChannel, (principal.user_id, channel_id)) is None:
        session.add(FavoriteChannel(user_id=principal.user_id, channel_id=channel_id))
        session.commit()


@router.delete("/channels/{channel_id}/favorite", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def remove_favorite(channel_id: str, session: Annotated[Session, Depends(get_session)],
                    principal: Annotated[Principal, Depends(require_user)]) -> None:
    fav = session.get(FavoriteChannel, (principal.user_id, channel_id))
    if fav is not None:
        session.delete(fav)
        session.commit()
