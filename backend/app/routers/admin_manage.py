"""Painel Administrativo: métricas, usuários, revendedores, Pause Ads, catálogo e canais (X-Admin-Token)."""
from __future__ import annotations

import re
from collections import Counter
from datetime import datetime, time, timedelta, timezone
from typing import Annotated, Literal, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from pydantic import AfterValidator, BaseModel, Field
from sqlmodel import Session, col, func, or_, select

from ..catalog import (
    CATEGORY_IDS,
    HUB_NAMES,
    ad_out,
    category_id,
    channel_out,
    channel_search_text,
    media_out,
    media_search_text,
)
from .. import store
from ..db import get_session
from ..models import (
    AdEvent,
    Episode,
    FavoriteChannel,
    LiveChannel,
    MediaItem,
    PauseAd,
    Reseller,
    User,
    WatchProgress,
)
from ..security import hash_password, require_admin
from ..text import search_terms, slugify
from .auth import plan_status

router = APIRouter(prefix="/admin", tags=["admin"], dependencies=[Depends(require_admin)])

DB = Annotated[Session, Depends(get_session)]
PlanStatus = Literal["ativo", "suspenso", "cancelado"]
PLATFORMS = ("web", "android_tv", "android_mobile")

_EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


def _email(v: str) -> str:
    v = v.strip().lower()
    if not _EMAIL_RE.match(v):
        raise ValueError("E-mail inválido.")
    return v


def _url(v: Optional[str]) -> Optional[str]:
    if v is None or not v.strip():
        return None
    v = v.strip()
    if not re.match(r"^https?://", v, re.I) and not v.startswith("/"):
        raise ValueError("Use uma URL http(s).")
    return v


EmailStr = Annotated[str, AfterValidator(_email)]
UrlStr = Annotated[Optional[str], AfterValidator(_url)]


def _404(what: str) -> HTTPException:
    return HTTPException(status.HTTP_404_NOT_FOUND, detail=f"{what} não encontrado.")


def _aware(dt: Optional[datetime]) -> Optional[datetime]:
    return dt.replace(tzinfo=timezone.utc) if dt and dt.tzinfo is None else dt


# ====================================================================== métricas


def _event_counts(session: Session) -> dict[tuple[str, str], int]:
    """(ad_id, event_type) -> total."""
    rows = session.exec(select(AdEvent.ad_id, AdEvent.event_type, func.count()).group_by(AdEvent.ad_id, AdEvent.event_type)).all()
    counts = Counter(store.event_baseline()[0])  # eventos antigos no Firestore (vazio no modo SQLite)
    for ad, ev, n in rows:
        counts[(ad, ev)] += n
    return dict(counts)


def _ctr(scans: int, impressions: int) -> float:
    return round(scans / impressions * 100, 2) if impressions else 0.0


@router.get("/stats")
def stats(session: DB) -> dict:
    users = session.exec(select(User)).all()
    active_users = sum(1 for u in users if plan_status(u) == "ativo")
    by_type = dict(session.exec(select(MediaItem.type, func.count()).group_by(MediaItem.type)).all())
    counts = _event_counts(session)
    impressions = sum(n for (_, ev), n in counts.items() if ev == "impression")
    scans = sum(n for (_, ev), n in counts.items() if ev == "scan")
    clicks = sum(n for (_, ev), n in counts.items() if ev == "click")

    platform_rows = session.exec(
        select(AdEvent.platform, AdEvent.event_type, func.count()).group_by(AdEvent.platform, AdEvent.event_type)
    ).all()
    platforms = {p: {"impressions": 0, "scans": 0, "clicks": 0} for p in PLATFORMS}
    for platform, ev, n in [*platform_rows, *((p, ev, n) for (p, ev), n in store.event_baseline()[1].items())]:
        bucket = platforms.setdefault(platform, {"impressions": 0, "scans": 0, "clicks": 0})
        key = {"impression": "impressions", "scan": "scans", "click": "clicks"}.get(ev)
        if key:
            bucket[key] += n

    ads = session.exec(select(PauseAd)).all()
    ranking = sorted(
        (
            {
                "id": a.id,
                "brand": a.brand,
                "active": a.active,
                "impressions": counts.get((a.id, "impression"), 0),
                "scans": counts.get((a.id, "scan"), 0),
                "clicks": counts.get((a.id, "click"), 0),
                "ctr": _ctr(counts.get((a.id, "scan"), 0), counts.get((a.id, "impression"), 0)),
            }
            for a in ads
        ),
        key=lambda r: (r["scans"], r["impressions"]),
        reverse=True,
    )
    return {
        "users": {"total": len(users), "active": active_users, "inactive": len(users) - active_users},
        "resellers": {
            "total": session.exec(select(func.count()).select_from(Reseller)).one(),
            "active": session.exec(select(func.count()).select_from(Reseller).where(Reseller.active == True)).one(),  # noqa: E712
        },
        "catalog": {
            "movies": by_type.get("movie", 0),
            "series": by_type.get("series", 0),
            "episodes": session.exec(select(func.count()).select_from(Episode)).one(),
            "channels": session.exec(select(func.count()).select_from(LiveChannel)).one(),
        },
        "ads": {
            "campaigns": len(ads),
            "active_campaigns": sum(1 for a in ads if a.active),
            "impressions": impressions,
            "scans": scans,
            "clicks": clicks,
            "ctr": _ctr(scans, impressions),
            "top_campaigns": ranking[:5],
            "ranking": ranking,
            "by_platform": [{"platform": p, **v, "ctr": _ctr(v["scans"], v["impressions"])} for p, v in platforms.items()],
        },
    }


# ====================================================================== usuários


def _user_out(u: User, resellers: dict[int, str]) -> dict:
    return {
        "id": u.id,
        "name": u.name,
        "email": u.email,
        "reseller_id": u.reseller_id,
        "reseller_name": resellers.get(u.reseller_id),
        "plan_name": u.plan_name,
        "plan_status": u.plan_status,
        "effective_status": plan_status(u),
        "expires_at": _aware(u.expires_at).isoformat() if u.expires_at else None,
    }


def _reseller_names(session: Session) -> dict[int, str]:
    return {r.id: r.name for r in session.exec(select(Reseller)).all()}


def _check_reseller(session: Session, reseller_id: int) -> None:
    if session.get(Reseller, reseller_id) is None:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Revendedor inexistente.")


def _check_email(session: Session, email: str, user_id: Optional[int] = None) -> str:
    email = email.strip().lower()
    other = session.exec(select(User).where(User.email == email)).first()
    if other and other.id != user_id:
        raise HTTPException(status.HTTP_409_CONFLICT, detail="Já existe um usuário com este e-mail.")
    return email


@router.get("/users")
def list_users(
    session: DB,
    q: Optional[str] = None,
    reseller_id: Optional[int] = None,
    plan_status_: Annotated[Optional[str], Query(alias="plan_status")] = None,
    limit: int = Query(100, ge=1, le=500),
    offset: int = Query(0, ge=0),
) -> dict:
    stmt = select(User)
    if reseller_id is not None:
        stmt = stmt.where(User.reseller_id == reseller_id)
    if q and q.strip():
        like = f"%{q.strip().lower()}%"
        stmt = stmt.where(or_(func.lower(User.name).like(like), func.lower(User.email).like(like)))
    users = session.exec(stmt.order_by(col(User.id).desc())).all()
    # "expirado" é calculado; os demais status são o valor gravado.
    if plan_status_:
        users = [u for u in users if plan_status(u) == plan_status_]
    names = _reseller_names(session)
    return {"total": len(users), "items": [_user_out(u, names) for u in users[offset : offset + limit]]}


class UserCreate(BaseModel):
    name: str = Field(min_length=1, max_length=120)
    email: EmailStr
    password: str = Field(min_length=6, max_length=128)
    reseller_id: int
    plan_name: Optional[str] = "Flow Play Premium"
    plan_status: PlanStatus = "ativo"
    expires_at: Optional[datetime] = None


@router.post("/users", status_code=status.HTTP_201_CREATED)
def create_user(body: UserCreate, session: DB) -> dict:
    _check_reseller(session, body.reseller_id)
    user = User(
        name=body.name.strip(),
        email=_check_email(session, body.email),
        password_hash=hash_password(body.password),
        reseller_id=body.reseller_id,
        plan_name=body.plan_name,
        plan_status=body.plan_status,
        expires_at=_aware(body.expires_at) or datetime.now(timezone.utc) + timedelta(days=30),
    )
    session.add(user)
    session.commit()
    session.refresh(user)
    return _user_out(user, _reseller_names(session))


class UserPatch(BaseModel):
    name: Optional[str] = Field(None, min_length=1, max_length=120)
    email: Optional[EmailStr] = None
    reseller_id: Optional[int] = None
    plan_name: Optional[str] = None
    plan_status: Optional[PlanStatus] = None
    expires_at: Optional[datetime] = None
    #: Renova a validade a partir de hoje ou do vencimento atual (o que for mais tarde).
    renew_days: Optional[Literal[30, 90, 365]] = None
    #: Redefine a senha.
    password: Optional[str] = Field(None, min_length=6, max_length=128)


@router.patch("/users/{user_id}")
def update_user(user_id: int, body: UserPatch, session: DB) -> dict:
    user = session.get(User, user_id)
    if user is None:
        raise _404("Usuário")
    data = body.model_dump(exclude_unset=True)
    if "email" in data:
        user.email = _check_email(session, data["email"], user.id)
    if "reseller_id" in data:
        _check_reseller(session, data["reseller_id"])
        user.reseller_id = data["reseller_id"]
    for f in ("name", "plan_name", "plan_status"):
        if f in data:
            setattr(user, f, data[f].strip() if isinstance(data[f], str) and f == "name" else data[f])
    if "expires_at" in data:
        user.expires_at = _aware(data["expires_at"])
    if body.renew_days:
        now = datetime.now(timezone.utc)
        base = max(now, _aware(user.expires_at) or now)
        user.expires_at = base + timedelta(days=body.renew_days)
        if user.plan_status != "cancelado":
            user.plan_status = "ativo"
    if body.password:
        user.password_hash = hash_password(body.password)
    session.add(user)
    session.commit()
    session.refresh(user)
    return _user_out(user, _reseller_names(session))


@router.delete("/users/{user_id}", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def delete_user(user_id: int, session: DB) -> None:
    user = session.get(User, user_id)
    if user is None:
        raise _404("Usuário")
    for row in session.exec(select(WatchProgress).where(WatchProgress.user_id == user_id)).all():
        session.delete(row)
    for row in session.exec(select(FavoriteChannel).where(FavoriteChannel.user_id == user_id)).all():
        session.delete(row)
    for ev in session.exec(select(AdEvent).where(AdEvent.user_id == user_id)).all():
        ev.user_id = None
        session.add(ev)
    session.delete(user)
    session.commit()
    store.detach_user_events(user_id)


# ====================================================================== revendedores

SLUG_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")


def _reseller_out(r: Reseller, counts: dict[int, int]) -> dict:
    return {"id": r.id, "name": r.name, "slug": r.slug, "active": r.active, "users": counts.get(r.id, 0)}


def _user_counts(session: Session) -> dict[int, int]:
    return dict(session.exec(select(User.reseller_id, func.count()).group_by(User.reseller_id)).all())


def _check_slug(session: Session, slug: str, reseller_id: Optional[int] = None) -> str:
    slug = slug.strip().lower()
    if not SLUG_RE.match(slug):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Slug inválido: use letras minúsculas, números e hífens.")
    other = session.exec(select(Reseller).where(Reseller.slug == slug)).first()
    if other and other.id != reseller_id:
        raise HTTPException(status.HTTP_409_CONFLICT, detail="Já existe um revendedor com este slug.")
    return slug


@router.get("/resellers")
def list_resellers(session: DB) -> dict:
    counts = _user_counts(session)
    items = session.exec(select(Reseller).order_by(Reseller.name)).all()
    return {"total": len(items), "items": [_reseller_out(r, counts) for r in items]}


class ResellerIn(BaseModel):
    name: str = Field(min_length=1, max_length=120)
    slug: Optional[str] = None
    active: bool = True


class ResellerPatch(BaseModel):
    name: Optional[str] = Field(None, min_length=1, max_length=120)
    slug: Optional[str] = None
    active: Optional[bool] = None


@router.post("/resellers", status_code=status.HTTP_201_CREATED)
def create_reseller(body: ResellerIn, session: DB) -> dict:
    r = Reseller(name=body.name.strip(), slug=_check_slug(session, body.slug or slugify(body.name)), active=body.active)
    session.add(r)
    session.commit()
    session.refresh(r)
    return _reseller_out(r, {})


@router.patch("/resellers/{reseller_id}")
def update_reseller(reseller_id: int, body: ResellerPatch, session: DB) -> dict:
    r = session.get(Reseller, reseller_id)
    if r is None:
        raise _404("Revendedor")
    data = body.model_dump(exclude_unset=True)
    if "name" in data:
        r.name = data["name"].strip()
    if "slug" in data and data["slug"]:
        r.slug = _check_slug(session, data["slug"], r.id)
    if "active" in data:
        r.active = data["active"]
    session.add(r)
    session.commit()
    session.refresh(r)
    return _reseller_out(r, _user_counts(session))


# ====================================================================== Pause Ads


def _admin_ad_out(a: PauseAd, counts: dict[tuple[str, str], int], resellers: dict[int, str]) -> dict:
    imp, scans, clicks = counts.get((a.id, "impression"), 0), counts.get((a.id, "scan"), 0), counts.get((a.id, "click"), 0)
    return {
        **ad_out(a),
        "target_url": a.target_url,
        "active": a.active,
        "reseller_id": a.reseller_id,
        "reseller_name": resellers.get(a.reseller_id) if a.reseller_id else None,
        "background_raw": a.background,
        "metrics": {"impressions": imp, "scans": scans, "clicks": clicks, "ctr": _ctr(scans, imp)},
    }


class AdIn(BaseModel):
    id: Optional[str] = Field(None, max_length=60)
    brand: str = Field(min_length=1, max_length=80)
    headline: str = Field(min_length=1, max_length=120)
    subhead: Optional[str] = Field(None, max_length=240)
    creative_url: UrlStr = None
    cta_text: str = Field("Seja um Revendedor ou Anuncie", min_length=1, max_length=60)
    target_url: Annotated[str, AfterValidator(_url)]
    reseller_id: Optional[int] = None
    background: Optional[str] = None
    accent: Optional[str] = None
    active: bool = True


class AdPatch(BaseModel):
    brand: Optional[str] = Field(None, min_length=1, max_length=80)
    headline: Optional[str] = Field(None, min_length=1, max_length=120)
    subhead: Optional[str] = Field(None, max_length=240)
    creative_url: UrlStr = None
    cta_text: Optional[str] = Field(None, min_length=1, max_length=60)
    target_url: UrlStr = None
    reseller_id: Optional[int] = None
    background: Optional[str] = None
    accent: Optional[str] = None
    active: Optional[bool] = None


@router.get("/ads")
def list_ads(session: DB) -> dict:
    counts = _event_counts(session)
    names = _reseller_names(session)
    ads = session.exec(select(PauseAd).order_by(col(PauseAd.active).desc(), PauseAd.brand)).all()
    return {"total": len(ads), "items": [_admin_ad_out(a, counts, names) for a in ads]}


@router.post("/ads", status_code=status.HTTP_201_CREATED)
def create_ad(body: AdIn, session: DB) -> dict:
    if not body.target_url:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="O link de destino é obrigatório.")
    if body.reseller_id is not None:
        _check_reseller(session, body.reseller_id)
    base = slugify(body.id or body.brand)
    ad_id, n = base, 2
    while session.get(PauseAd, ad_id) is not None:
        if body.id:
            raise HTTPException(status.HTTP_409_CONFLICT, detail="Já existe uma campanha com este id.")
        ad_id, n = f"{base}-{n}", n + 1
    data = body.model_dump(exclude={"id"})
    ad = PauseAd(id=ad_id, **data)
    session.add(ad)
    session.commit()
    session.refresh(ad)
    return _admin_ad_out(ad, {}, _reseller_names(session))


@router.patch("/ads/{ad_id}")
def update_ad(ad_id: str, body: AdPatch, session: DB) -> dict:
    ad = session.get(PauseAd, ad_id)
    if ad is None:
        raise _404("Campanha")
    data = body.model_dump(exclude_unset=True)
    if data.get("reseller_id") is not None:
        _check_reseller(session, data["reseller_id"])
    if "target_url" in data and not data["target_url"]:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="O link de destino é obrigatório.")
    for k, v in data.items():
        setattr(ad, k, v)
    session.add(ad)
    session.commit()
    session.refresh(ad)
    return _admin_ad_out(ad, _event_counts(session), _reseller_names(session))


@router.delete("/ads/{ad_id}", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def delete_ad(ad_id: str, session: DB) -> None:
    ad = session.get(PauseAd, ad_id)
    if ad is None:
        raise _404("Campanha")
    for ev in session.exec(select(AdEvent).where(AdEvent.ad_id == ad_id)).all():
        session.delete(ev)
    session.delete(ad)
    session.commit()
    store.forget_ad_events(ad_id)


# ====================================================================== catálogo


def _admin_media_out(m: MediaItem, episodes: dict[str, int]) -> dict:
    return {**media_out(m), "trending_rank": m.trending_rank, "source": m.source, "episodes": episodes.get(m.id, 0)}


def _episode_counts(session: Session) -> dict[str, int]:
    return dict(session.exec(select(Episode.media_id, func.count()).group_by(Episode.media_id)).all())


@router.get("/catalog")
def admin_catalog(
    session: DB,
    q: Optional[str] = None,
    type: Optional[Literal["movie", "series"]] = None,
    hub: Optional[str] = None,
    trending: Optional[bool] = None,
) -> dict:
    stmt = select(MediaItem)
    if type:
        stmt = stmt.where(MediaItem.type == type)
    if hub:
        stmt = stmt.where(MediaItem.studio_hub == hub)
    if trending is not None:
        stmt = stmt.where(MediaItem.is_trending == trending)
    for term in search_terms(q):
        stmt = stmt.where(col(MediaItem.search_text).contains(term))
    items = session.exec(stmt.order_by(col(MediaItem.is_trending).desc(), MediaItem.trending_rank, MediaItem.title)).all()
    eps = _episode_counts(session)
    return {"total": len(items), "items": [_admin_media_out(m, eps) for m in items]}


class MediaPatch(BaseModel):
    title: Optional[str] = Field(None, min_length=1, max_length=200)
    synopsis: Optional[str] = None
    studio_hub: Optional[str] = None
    genres: Optional[list[str]] = None
    year: Optional[int] = Field(None, ge=1888, le=2100)
    badge: Optional[str] = None
    is_trending: Optional[bool] = None
    trending_rank: Optional[int] = Field(None, ge=1)


@router.patch("/catalog/{media_id}")
def update_media(media_id: str, body: MediaPatch, session: DB) -> dict:
    m = session.get(MediaItem, media_id)
    if m is None:
        raise _404("Título")
    data = body.model_dump(exclude_unset=True)
    if data.get("studio_hub") and data["studio_hub"] not in HUB_NAMES:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail=f"Hub desconhecido: {data['studio_hub']}.")
    for k in ("title", "synopsis", "studio_hub", "genres", "year", "badge", "trending_rank"):
        if k in data:
            setattr(m, k, data[k] or (None if k != "genres" else []))
    if "is_trending" in data:
        m.is_trending = data["is_trending"]
        if m.is_trending and m.trending_rank is None:
            # Entra no fim do carrossel "Em Alta".
            last = session.exec(select(func.max(MediaItem.trending_rank))).one() or 0
            m.trending_rank = last + 1
        elif not m.is_trending:
            m.trending_rank = None
    m.search_text = media_search_text(m)
    session.add(m)
    session.commit()
    session.refresh(m)
    return _admin_media_out(m, _episode_counts(session))


@router.delete("/catalog/{media_id}", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def delete_media(media_id: str, session: DB) -> None:
    m = session.get(MediaItem, media_id)
    if m is None:
        raise _404("Título")
    for row in session.exec(select(WatchProgress).where(WatchProgress.media_id == media_id)).all():
        session.delete(row)
    for ep in session.exec(select(Episode).where(Episode.media_id == media_id)).all():
        session.delete(ep)
    session.flush()
    session.delete(m)
    session.commit()


# ====================================================================== canais


@router.get("/channels")
def admin_channels(session: DB, q: Optional[str] = None, category: Optional[str] = None) -> dict:
    stmt = select(LiveChannel)
    if category:
        cat = category_id(category)
        if cat is None or cat == "favoritos":
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail=f"Categoria desconhecida: {category}.")
        stmt = stmt.where(LiveChannel.category == cat)
    for term in search_terms(q):
        stmt = stmt.where(col(LiveChannel.search_text).contains(term))
    now = datetime.now(timezone.utc)
    items = session.exec(stmt.order_by(LiveChannel.channel_number)).all()
    return {
        "total": len(items),
        "items": [
            {
                **channel_out(c, now),
                "source": c.source,
                "popularity_rank": c.popularity_rank,
                "program_start": c.program_start.strftime("%H:%M"),
                "program_end": c.program_end.strftime("%H:%M"),
            }
            for c in items
        ],
    }


HHMM = Annotated[str, Field(pattern=r"^([01]\d|2[0-3]):[0-5]\d$")]


class ChannelPatch(BaseModel):
    name: Optional[str] = Field(None, min_length=1, max_length=120)
    category: Optional[str] = None
    channel_number: Optional[int] = Field(None, ge=1, le=9999)
    current_program: Optional[str] = Field(None, min_length=1, max_length=200)
    next_program: Optional[str] = None
    program_start: Optional[HHMM] = None
    program_end: Optional[HHMM] = None
    #: Posição em "Canais ao vivo • Agora na TV" da Home (null = fora da fileira).
    popularity_rank: Optional[int] = Field(None, ge=1)


@router.patch("/channels/{channel_id}")
def update_channel(channel_id: str, body: ChannelPatch, session: DB) -> dict:
    c = session.get(LiveChannel, channel_id)
    if c is None:
        raise _404("Canal")
    data = body.model_dump(exclude_unset=True)
    if "category" in data:
        cat = category_id(data["category"])
        if cat is None or cat not in CATEGORY_IDS or cat == "favoritos":
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Categoria inválida.")
        c.category = cat
    for k in ("name", "channel_number", "current_program", "next_program", "popularity_rank"):
        if k in data:
            setattr(c, k, data[k])
    for k in ("program_start", "program_end"):
        if data.get(k):
            h, mnt = data[k].split(":")
            setattr(c, k, time(int(h), int(mnt)))
    if c.program_start == c.program_end:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Início e fim do programa não podem ser iguais.")
    c.search_text = channel_search_text(c)
    session.add(c)
    session.commit()
    session.refresh(c)
    return {**channel_out(c, datetime.now(timezone.utc)), "source": c.source, "popularity_rank": c.popularity_rank,
            "program_start": c.program_start.strftime("%H:%M"), "program_end": c.program_end.strftime("%H:%M")}


@router.delete("/channels/{channel_id}", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
def delete_channel(channel_id: str, session: DB) -> None:
    c = session.get(LiveChannel, channel_id)
    if c is None:
        raise _404("Canal")
    for fav in session.exec(select(FavoriteChannel).where(FavoriteChannel.channel_id == channel_id)).all():
        session.delete(fav)
    session.delete(c)
    session.commit()
