from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, Field
from sqlmodel import Session, col, func, select

from ..catalog import STUDIO_HUBS, channel_out, episode_out, media_out
from ..db import get_session
from ..models import Episode, LiveChannel, MediaItem, WatchProgress, utcnow
from ..security import Principal, current_principal, require_user
from .channels import favorite_ids

router = APIRouter(tags=["home"])

#: Assistido até >= 95% sai de "Continuar assistindo".
FINISHED_RATIO = 0.95


def continue_watching(session: Session, principal: Principal, limit: int = 12) -> list[dict]:
    if principal.user is None:
        return []
    rows = session.exec(
        select(WatchProgress).where(WatchProgress.user_id == principal.user_id).order_by(col(WatchProgress.updated_at).desc())
    ).all()
    out = []
    for p in rows:
        if p.duration_s and p.position_s / p.duration_s >= FINISHED_RATIO:
            continue
        m = session.get(MediaItem, p.media_id)
        if m is None:
            continue
        ep = session.get(Episode, p.episode_id) if p.episode_id else None
        out.append(media_out(m, progress={
            "episode": episode_out(ep) if ep else None,
            "position_s": p.position_s,
            "duration_s": p.duration_s,
            "ratio": round(p.position_s / p.duration_s, 4) if p.duration_s else 0,
            "updated_at": p.updated_at.isoformat(),
        }))
        if len(out) >= limit:
            break
    return out


@router.get("/home")
def home(session: Annotated[Session, Depends(get_session)], principal: Annotated[Principal, Depends(current_principal)]) -> dict:
    now = datetime.now(timezone.utc)
    hub_counts = dict(session.exec(select(MediaItem.studio_hub, func.count()).group_by(MediaItem.studio_hub)).all())
    trending = session.exec(
        select(MediaItem).where(MediaItem.is_trending == True).order_by(MediaItem.trending_rank)  # noqa: E712
    ).all()
    live = session.exec(
        select(LiveChannel).where(col(LiveChannel.popularity_rank).is_not(None)).order_by(LiveChannel.popularity_rank)
    ).all()
    favs = set(favorite_ids(session, principal))
    movies = session.exec(
        select(MediaItem).where(MediaItem.type == "movie").order_by(col(MediaItem.year).desc(), col(MediaItem.created_at).desc()).limit(20)
    ).all()
    series = session.exec(
        select(MediaItem).where(MediaItem.type == "series").order_by(col(MediaItem.rating).desc()).limit(20)
    ).all()
    return {
        "hero_trending": [media_out(m) for m in trending],
        "studio_hubs": [{**h, "count": hub_counts.get(h["id"], 0)} for h in STUDIO_HUBS],
        "continue_watching": continue_watching(session, principal),
        "live_now": [channel_out(c, now, c.id in favs) for c in live],
        "recent_movies": [media_out(m) for m in movies],
        "featured_series": [media_out(m) for m in series],
    }


class ProgressIn(BaseModel):
    media_id: str
    episode_id: Optional[str] = None
    position_s: int = Field(ge=0)
    duration_s: int = Field(gt=0)


@router.put("/progress", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def save_progress(body: ProgressIn, session: Annotated[Session, Depends(get_session)],
                  principal: Annotated[Principal, Depends(require_user)]) -> None:
    """Salva a posição do player (alimenta "Continuar assistindo")."""
    if session.get(MediaItem, body.media_id) is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Título não encontrado.")
    if body.episode_id:
        ep = session.get(Episode, body.episode_id)
        if ep is None or ep.media_id != body.media_id:
            raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Episódio não encontrado nesta série.")
    row = session.exec(
        select(WatchProgress).where(WatchProgress.user_id == principal.user_id, WatchProgress.media_id == body.media_id)
    ).first()
    if row is None:
        row = WatchProgress(user_id=principal.user_id, media_id=body.media_id, position_s=0, duration_s=1)
    row.episode_id = body.episode_id
    row.position_s = min(body.position_s, body.duration_s)
    row.duration_s = body.duration_s
    row.updated_at = utcnow()
    session.add(row)
    session.commit()
