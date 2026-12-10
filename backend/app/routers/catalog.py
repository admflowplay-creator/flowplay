from __future__ import annotations

from typing import Annotated, Literal, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlmodel import Session, col, select

from ..catalog import HUB_NAMES, episode_out, media_out
from ..db import get_session
from ..models import Episode, MediaItem
from ..text import search_terms

router = APIRouter(tags=["catalog"])


@router.get("/catalog")
def list_catalog(
    session: Annotated[Session, Depends(get_session)],
    type: Optional[Literal["movie", "series"]] = None,
    hub: Optional[str] = Query(None, description="netflix, prime, max, disney, appletv ou globoplay"),
    q: Optional[str] = Query(None, description="Busca sem acentos: título, gênero, elenco ou plataforma"),
    limit: int = Query(50, ge=1, le=200),
    offset: int = Query(0, ge=0),
) -> dict:
    if hub and hub not in HUB_NAMES:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail=f"Hub desconhecido: {hub}.")
    stmt = select(MediaItem)
    if type:
        stmt = stmt.where(MediaItem.type == type)
    if hub:
        stmt = stmt.where(MediaItem.studio_hub == hub)
    for term in search_terms(q):
        stmt = stmt.where(col(MediaItem.search_text).contains(term))
    items = session.exec(stmt.order_by(col(MediaItem.year).desc(), MediaItem.title)).all()
    page = items[offset : offset + limit]
    return {"total": len(items), "limit": limit, "offset": offset, "items": [media_out(m) for m in page]}


@router.get("/catalog/{media_id}")
def get_title(media_id: str, session: Annotated[Session, Depends(get_session)]) -> dict:
    m = session.get(MediaItem, media_id)
    if m is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Título não encontrado.")
    out = media_out(m)
    if m.type == "series":
        eps = session.exec(
            select(Episode).where(Episode.media_id == m.id).order_by(Episode.season_number, Episode.episode_number)
        ).all()
        seasons: dict[int, list] = {}
        for e in eps:
            seasons.setdefault(e.season_number, []).append(episode_out(e))
        out["seasons"] = [{"number": n, "episodes": seasons[n]} for n in sorted(seasons)]
    return out
