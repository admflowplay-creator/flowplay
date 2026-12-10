"""Regras de catálogo compartilhadas: hubs, categorias, busca, grade ao vivo e serialização."""
from __future__ import annotations

import math
from datetime import datetime, timedelta
from typing import Any, Optional
from zoneinfo import ZoneInfo

from .config import settings
from .models import Episode, LiveChannel, MediaItem, PauseAd
from .text import normalize, search_index

#: Hubs de estúdios/originais (os nomes são tipográficos: logotipos oficiais exigem licença).
STUDIO_HUBS: list[dict[str, str]] = [
    {"id": "netflix", "name": "Netflix"},
    {"id": "prime", "name": "Prime Video"},
    {"id": "max", "name": "Max"},
    {"id": "disney", "name": "Disney+"},
    {"id": "appletv", "name": "Apple TV+"},
    {"id": "globoplay", "name": "Globoplay"},
]
HUB_NAMES = {h["id"]: h["name"] for h in STUDIO_HUBS}

#: Categorias da aba Canais, na ordem das pílulas. "favoritos" é montada por usuário.
CHANNEL_CATEGORIES: list[dict[str, str]] = [
    {"id": "favoritos", "name": "Favoritos", "icon": "star"},
    {"id": "abertos", "name": "Canais Abertos", "icon": "tv"},
    {"id": "esportes", "name": "Esportes", "icon": "sports"},
    {"id": "filmes", "name": "Filmes", "icon": "clapper"},
    {"id": "series", "name": "Séries & Variedades", "icon": "ticket"},
    {"id": "noticias", "name": "Notícias", "icon": "news"},
    {"id": "docs", "name": "Documentários", "icon": "documentary"},
]
CATEGORY_IDS = {c["id"] for c in CHANNEL_CATEGORIES}
CATEGORY_NAMES = {c["id"]: c["name"] for c in CHANNEL_CATEGORIES}

TYPE_LABELS = {"movie": "Filme", "series": "Série"}


def tz() -> ZoneInfo:
    return ZoneInfo(settings.timezone)


def media_url(path: Optional[str]) -> Optional[str]:
    """Caminhos relativos ("/media/x.jpg") ganham o prefixo MEDIA_BASE_URL, se configurado."""
    if path and path.startswith("/") and settings.media_base_url:
        return settings.media_base_url + path
    return path


def category_id(value: Optional[str]) -> Optional[str]:
    """Aceita o id ("esportes") ou o nome ("Esportes", "series & variedades")."""
    if not value:
        return None
    key = normalize(value)
    for c in CHANNEL_CATEGORIES:
        if key in (c["id"], normalize(c["name"])):
            return c["id"]
    return None


# ------------------------------------------------------------------ busca


def media_search_text(m: MediaItem) -> str:
    parts = [m.title, TYPE_LABELS.get(m.type, ""), HUB_NAMES.get(m.studio_hub or "", ""), *(m.genres or []), *(m.cast or [])]
    return search_index(*parts)


def channel_search_text(c: LiveChannel) -> str:
    parts = [c.name, CATEGORY_NAMES.get(c.category, c.category), c.current_program, c.next_program, "ao vivo canal tv"]
    return search_index(*parts)


# ------------------------------------------------------------------ grade ao vivo


def live_window(channel: LiveChannel, now: datetime) -> tuple[datetime, datetime]:
    """
    Janela do programa atual em horário local.

    A grade guarda só o horário diário (ex.: 20:30–21:30). Dentro dessa faixa o horário é o real.
    Fora dela, a demonstração repete o bloco em ciclo (como um canal em loop), para que todo canal
    tenha sempre um programa "no ar" com início, fim e progresso coerentes.
    """
    local_now = now.astimezone(tz())
    start = datetime.combine(local_now.date(), channel.program_start, tzinfo=tz())
    end = datetime.combine(local_now.date(), channel.program_end, tzinfo=tz())
    if end <= start:
        end += timedelta(days=1)
    length = end - start
    cycles = math.floor((local_now - start) / length)
    start += cycles * length
    return start, start + length


def channel_out(channel: LiveChannel, now: datetime, favorite: bool = False) -> dict[str, Any]:
    start, end = live_window(channel, now)
    total = (end - start).total_seconds()
    elapsed = (now - start).total_seconds()
    return {
        "id": channel.id,
        "channel_number": channel.channel_number,
        "channel_label": f"Canal {channel.channel_number:03d}",
        "name": channel.name,
        "category": channel.category,
        "category_name": CATEGORY_NAMES.get(channel.category, channel.category),
        "logo_url": media_url(channel.logo_url),
        "thumbnail_url": media_url(channel.thumbnail_url),
        "stream_url": channel.stream_url,
        "is_live": True,
        "is_free_signal": channel.is_free_signal,
        "is_favorite": favorite,
        "current_program": {
            "title": channel.current_program,
            "start": start.isoformat(),
            "end": end.isoformat(),
            "start_label": start.strftime("%H:%M"),
            "end_label": end.strftime("%H:%M"),
            "progress": round(min(1.0, max(0.0, elapsed / total)), 4) if total else 0.0,
            "elapsed_min": int(elapsed // 60),
            "remaining_min": max(0, math.ceil((total - elapsed) / 60)),
        },
        "next_program": (
            {"title": channel.next_program, "start": end.isoformat(), "start_label": end.strftime("%H:%M")}
            if channel.next_program
            else None
        ),
    }


# ------------------------------------------------------------------ serialização


def media_out(m: MediaItem, progress: Optional[dict[str, Any]] = None) -> dict[str, Any]:
    out = {
        "id": m.id,
        "type": m.type,
        "type_label": TYPE_LABELS.get(m.type, m.type),
        "title": m.title,
        "synopsis": m.synopsis,
        "year": m.year,
        "rating": m.rating,
        "quality": m.quality,
        "duration_or_seasons": m.duration_or_seasons,
        "duration_min": m.duration_min,
        "studio_hub": m.studio_hub,
        "studio_hub_name": HUB_NAMES.get(m.studio_hub or ""),
        "genres": m.genres or [],
        "cast": m.cast or [],
        "age_rating": m.age_rating,
        "badge": m.badge,
        "backdrop_url": media_url(m.backdrop_url),
        "poster_url": media_url(m.poster_url),
        "preview_url": m.preview_url,
        "stream_url": m.stream_url,
        "is_trending": m.is_trending,
    }
    if progress is not None:
        out["progress"] = progress
    return out


def episode_out(e: Episode) -> dict[str, Any]:
    return {
        "id": e.id,
        "media_id": e.media_id,
        "season_number": e.season_number,
        "episode_number": e.episode_number,
        "label": f"T{e.season_number}:E{e.episode_number}",
        "title": e.title,
        "duration_min": e.duration_min,
        "synopsis": e.synopsis,
        "thumbnail_url": media_url(e.thumbnail_url),
        "stream_url": e.stream_url,
    }


def ad_destination(ad: PauseAd, platform: Optional[str] = None) -> str:
    """Destino final da campanha, com UTM (sem duplicar parâmetros que já existam)."""
    if "utm_campaign=" in ad.target_url:
        return ad.target_url
    sep = "&" if "?" in ad.target_url else "?"
    tracking = f"utm_source=flowplay&utm_medium=pause_ad&utm_campaign={ad.id}"
    if platform:
        tracking += f"&utm_content={platform}"
    return f"{ad.target_url}{sep}{tracking}"


def ad_out(ad: PauseAd, platform: Optional[str] = None) -> dict[str, Any]:
    """
    Campanha pronta para o Pause Ad. O cliente codifica `qr_code_url` no QR: é um link curto desta API
    que registra o escaneamento (evento "scan") e redireciona para `target_url`.
    """
    qr = f"{settings.public_api_url}/api/v1/ads/r/{ad.id}" + (f"?p={platform}" if platform else "")
    return {
        "id": ad.id,
        "brand": ad.brand,
        "headline": ad.headline,
        "subhead": ad.subhead,
        "creative_url": media_url(ad.creative_url),
        "cta_text": ad.cta_text,
        "target_url": ad_destination(ad, platform),
        "qr_code_url": qr,
        "display_url": ad.target_url.split("://", 1)[-1].split("?", 1)[0],
        "disclosure_label": "Publicidade",
        "background": [c.strip() for c in (ad.background or "").split(",") if c.strip()],
        "accent": ad.accent,
    }
