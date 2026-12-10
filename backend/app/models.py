"""Tabelas do Flow Play (SQLModel / SQLite).

Ids de catálogo, canais e anúncios são textos estáveis (ex.: "duna2", "ruptura-t1e3", "globo"),
os mesmos usados pelos apps Web, Android TV e Android Mobile.
"""

from datetime import datetime, time, timezone
from typing import Optional

from sqlalchemy import JSON, Column
from sqlmodel import Field, SQLModel


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class Reseller(SQLModel, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    name: str
    slug: str = Field(index=True, unique=True)
    active: bool = True


class User(SQLModel, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    reseller_id: int = Field(foreign_key="reseller.id", index=True)
    name: str
    email: str = Field(index=True, unique=True)
    password_hash: str
    plan_name: Optional[str] = None
    #: "ativo", "suspenso" ou "cancelado". "expirado" é calculado a partir de expires_at.
    plan_status: str = "ativo"
    expires_at: Optional[datetime] = None


class MediaItem(SQLModel, table=True):
    id: str = Field(primary_key=True)
    #: "movie" ou "series"
    type: str = Field(index=True)
    title: str
    synopsis: Optional[str] = None
    year: Optional[int] = Field(default=None, index=True)
    rating: Optional[float] = None
    #: Ex.: "4K HDR"
    quality: Optional[str] = None
    #: Ex.: "2h 14m" (filme) ou "2 temporadas" (série)
    duration_or_seasons: Optional[str] = None
    duration_min: Optional[int] = None
    #: Id do hub de estúdio: netflix, prime, max, disney, appletv, globoplay
    studio_hub: Optional[str] = Field(default=None, index=True)
    genres: list[str] = Field(default_factory=list, sa_column=Column(JSON))
    cast: list[str] = Field(default_factory=list, sa_column=Column(JSON))
    age_rating: Optional[str] = None
    badge: Optional[str] = None
    backdrop_url: Optional[str] = None
    poster_url: Optional[str] = None
    preview_url: Optional[str] = None
    stream_url: Optional[str] = None
    is_trending: bool = Field(default=False, index=True)
    #: Ordem no carrossel "Em alta" (menor primeiro).
    trending_rank: Optional[int] = None
    #: Texto normalizado (título, gêneros, hub, tipo) para a busca sem acentos.
    search_text: str = ""
    #: "seed" ou "m3u"
    source: str = "seed"
    created_at: datetime = Field(default_factory=utcnow)


class Episode(SQLModel, table=True):
    id: str = Field(primary_key=True)
    media_id: str = Field(foreign_key="mediaitem.id", index=True)
    season_number: int
    episode_number: int
    title: str
    duration_min: int
    synopsis: Optional[str] = None
    thumbnail_url: Optional[str] = None
    stream_url: Optional[str] = None


class LiveChannel(SQLModel, table=True):
    id: str = Field(primary_key=True)
    channel_number: int = Field(index=True)
    name: str
    #: Uma das categorias da aba Canais (ver catalog.CHANNEL_CATEGORIES).
    category: str = Field(index=True)
    logo_url: Optional[str] = None
    #: Foto/thumbnail da transmissão (usada até o vídeo começar).
    thumbnail_url: Optional[str] = None
    stream_url: str
    current_program: str
    #: Horário diário do programa atual (hora local, ver settings.timezone).
    program_start: time
    program_end: time
    next_program: Optional[str] = None
    is_free_signal: bool = False
    #: Ordem em "Canais ao vivo • Agora na TV" da Home (nulo = fora da fileira).
    popularity_rank: Optional[int] = None
    search_text: str = ""
    source: str = "seed"


class FavoriteChannel(SQLModel, table=True):
    user_id: int = Field(foreign_key="user.id", primary_key=True)
    channel_id: str = Field(foreign_key="livechannel.id", primary_key=True)


class WatchProgress(SQLModel, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    user_id: int = Field(foreign_key="user.id", index=True)
    media_id: str = Field(foreign_key="mediaitem.id")
    episode_id: Optional[str] = Field(default=None, foreign_key="episode.id")
    position_s: int
    duration_s: int
    updated_at: datetime = Field(default_factory=utcnow, index=True)


class PauseAd(SQLModel, table=True):
    id: str = Field(primary_key=True)
    #: Nulo = campanha da rede (vale para todos os revendedores).
    reseller_id: Optional[int] = Field(default=None, foreign_key="reseller.id", index=True)
    brand: str
    headline: str
    subhead: Optional[str] = None
    creative_url: Optional[str] = None
    cta_text: str = "Seja um Revendedor ou Anuncie"
    target_url: str
    #: Degradê de fundo quando não há criativo (cores separadas por vírgula).
    background: Optional[str] = None
    accent: Optional[str] = None
    active: bool = True


class AdEvent(SQLModel, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    ad_id: str = Field(foreign_key="pausead.id", index=True)
    #: impression, scan, click, close, resume
    event_type: str = Field(index=True)
    #: web, android_tv, android_mobile
    platform: str
    user_id: Optional[int] = Field(default=None, foreign_key="user.id")
    created_at: datetime = Field(default_factory=utcnow)
