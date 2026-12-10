"""Parser e importador de listas M3U/M3U8 (#EXTM3U + #EXTINF) para filmes, séries e canais ao vivo.

Classificação de cada entrada:
- série (episódio): título com SxxExx, "T1 E2" ou "1x02";
- filme: grupo com "filme/movie/vod/cinema/lançamento" ou URL com /movie/;
- senão, canal ao vivo. A categoria do canal vem do group-title, mapeada para as 7 categorias da aba Canais.
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field
from datetime import time
from collections.abc import Iterable, Iterator
from typing import Optional, Union

from sqlmodel import Session, select

from .catalog import category_id, channel_search_text, media_search_text
from .models import Episode, LiveChannel, MediaItem
from .text import normalize, slugify

_ATTR = re.compile(r'([\w-]+)="([^"]*)"')
_EPISODE = re.compile(r"^(?P<series>.*?)[\s._-]*(?:S(?P<s1>\d{1,2})\s*E(?P<e1>\d{1,3})|T(?P<s2>\d{1,2})\s*E(?P<e2>\d{1,3})|(?P<s3>\d{1,2})x(?P<e3>\d{2,3}))\b(?P<rest>.*)$", re.I)
_YEAR = re.compile(r"\((\d{4})\)\s*$")

MOVIE_HINTS = ("filme", "movie", "vod", "cinema", "lancamento")
CATEGORY_HINTS = [
    ("esportes", ("esporte", "sport", "futebol", "premiere", "espn", "combate")),
    ("noticias", ("noticia", "news", "jornal")),
    ("docs", ("document", "discovery", "history", "natgeo", "national geographic", "animal")),
    ("filmes", ("filme", "cine", "telecine", "movie")),
    ("series", ("serie", "variedade", "entretenimento", "hbo", "multishow")),
    ("abertos", ("aberto", "aberta", "globo", "sbt", "record", "band", "local", "regional")),
]


@dataclass
class Entry:
    title: str
    url: str
    attrs: dict[str, str] = field(default_factory=dict)

    @property
    def group(self) -> str:
        return self.attrs.get("group-title", "")


MAX_WARNINGS = 50


@dataclass
class ImportReport:
    movies_created: int = 0
    movies_updated: int = 0
    series_created: int = 0
    episodes_created: int = 0
    episodes_updated: int = 0
    channels_created: int = 0
    channels_updated: int = 0
    skipped: int = 0
    warnings: list[str] = field(default_factory=list)
    #: Total de avisos (a lista guarda só os primeiros MAX_WARNINGS).
    warnings_total: int = 0

    def warn(self, msg: str) -> None:
        self.warnings_total += 1
        if len(self.warnings) < MAX_WARNINGS:
            self.warnings.append(msg)


def iter_entries(lines: Iterable[str], report: ImportReport) -> Iterator[Entry]:
    """Lê a lista linha a linha (sem carregá-la inteira) e entrega cada #EXTINF + URL."""
    pending: Optional[tuple[str, dict[str, str]]] = None
    first = True
    for n, raw in enumerate(lines, start=1):
        line = raw.strip().lstrip("\ufeff")
        if first and line:
            first = False
            if not line.upper().startswith("#EXTM3U"):
                report.warn("Cabeçalho #EXTM3U ausente: lendo assim mesmo.")
        if not line or (line.startswith("#") and not line.upper().startswith("#EXTINF")):
            continue
        if line.upper().startswith("#EXTINF"):
            head, _, title = line.partition(",")
            attrs = {k.lower(): v.strip() for k, v in _ATTR.findall(head)}
            pending = (title.strip() or attrs.get("tvg-name", ""), attrs)
            continue
        if pending is None:
            report.warn(f"Linha {n}: URL sem #EXTINF, ignorada.")
            continue
        if not re.match(r"^(https?|rtmp|rtsp)://", line, re.I):
            report.warn(f"Linha {n}: URL inválida ignorada.")
            pending = None
            continue
        title, attrs = pending
        yield Entry(title=title or attrs.get("tvg-id", "Sem título"), url=line, attrs=attrs)
        pending = None
    if first:
        report.warn("Lista vazia.")


def parse(text: str) -> tuple[list[Entry], list[str]]:
    report = ImportReport()
    return list(iter_entries(text.splitlines(), report)), report.warnings


def classify(e: Entry) -> str:
    """Série só com temporada/episódio no título (um grupo "Séries & Variedades" de canais continua ao vivo)."""
    group = normalize(e.group)
    url = e.url.lower()
    if _EPISODE.match(e.title):
        return "series"
    if "/movie/" in url or any(h in group for h in MOVIE_HINTS):
        return "movie"
    return "live"


def map_category(group: str, name: str) -> str:
    direct = category_id(group)
    if direct and direct != "favoritos":
        return direct
    hay = normalize(f"{group} {name}")
    for cat, hints in CATEGORY_HINTS:
        if any(h in hay for h in hints):
            return cat
    return "abertos"


@dataclass
class _State:
    """O que precisa sobreviver entre lotes (só dados pequenos: nada de objetos do banco)."""
    next_number: int
    #: série -> temporadas já vistas (para "N temporadas" sem reler os episódios a cada entrada)
    seasons: dict[str, set[int]] = field(default_factory=dict)


def _ids_taken(session: Session, model, ids: set[str]) -> set[str]:
    return set(session.exec(select(model.id).where(model.id.in_(ids))).all()) if ids else set()


def _unique_id(session: Session, model, base: str, taken: set[str]) -> str:
    candidate, n = base, 2
    while candidate in taken or (candidate != base and session.get(model, candidate) is not None):
        candidate, n = f"{base}-{n}", n + 1
    taken.add(candidate)
    return candidate


def _split_episode(e: Entry) -> Optional[tuple[str, str, int, int, str]]:
    m = _EPISODE.match(e.title)
    if not m:
        return None
    series_title = re.sub(r"[\s._-]+$", "", m.group("series")).strip() or e.group or "Série"
    season = int(m.group("s1") or m.group("s2") or m.group("s3"))
    number = int(m.group("e1") or m.group("e2") or m.group("e3"))
    ep_title = re.sub(r"^[\s._:-]+", "", m.group("rest")).strip() or f"Episódio {number}"
    return f"m3u-{slugify(series_title)}", series_title, season, number, ep_title


def _import_batch(session: Session, entries: list[Entry], report: ImportReport, state: _State) -> None:
    """Um lote com poucas consultas (IN) e sem flush por entrada."""
    kinds = [(e, classify(e)) for e in entries]
    live_urls = {e.url for e, k in kinds if k == "live"}
    movie_urls = {e.url for e, k in kinds if k == "movie"}
    channels = {c.stream_url: c for c in session.exec(select(LiveChannel).where(LiveChannel.stream_url.in_(live_urls))).all()} if live_urls else {}
    movies = {m.stream_url: m for m in session.exec(select(MediaItem).where(MediaItem.stream_url.in_(movie_urls))).all()} if movie_urls else {}

    parsed = {id(e): _split_episode(e) for e, k in kinds if k == "series"}
    series_ids = {p[0] for p in parsed.values() if p}
    series = {m.id: m for m in session.exec(select(MediaItem).where(MediaItem.id.in_(series_ids))).all()} if series_ids else {}
    ep_ids = {f"{p[0]}-t{p[2]}e{p[3]}" for p in parsed.values() if p}
    episodes = {ep.id: ep for ep in session.exec(select(Episode).where(Episode.id.in_(ep_ids))).all()} if ep_ids else {}
    for sid in series_ids - state.seasons.keys():
        state.seasons[sid] = set(session.exec(select(Episode.season_number).where(Episode.media_id == sid).distinct()).all())

    new_channel_ids = {f"m3u-{slugify(e.attrs.get('tvg-id') or e.title)}" for e, k in kinds if k == "live" and e.url not in channels}
    taken_channels = _ids_taken(session, LiveChannel, new_channel_ids)
    new_movie_ids = {f"m3u-{slugify(_YEAR.sub('', e.title).strip())}" for e, k in kinds if k == "movie" and e.url not in movies}
    taken_media = _ids_taken(session, MediaItem, new_movie_ids) | series_ids
    touched_series: set[str] = set()

    for e, kind in kinds:
        logo = e.attrs.get("tvg-logo") or None
        if kind == "live":
            existing = channels.get(e.url)
            ch = existing or LiveChannel(
                id=_unique_id(session, LiveChannel, f"m3u-{slugify(e.attrs.get('tvg-id') or e.title)}", taken_channels),
                channel_number=0, name=e.title, category="abertos", stream_url=e.url,
                current_program="Programação ao vivo", program_start=time(0, 0), program_end=time(1, 0),
                next_program="A seguir na programação", source="m3u",
            )
            ch.name = e.title
            ch.category = map_category(e.group, e.title)
            ch.logo_url = logo or ch.logo_url
            chno = e.attrs.get("tvg-chno", "")
            if chno.isdigit():
                ch.channel_number = int(chno)
            elif not existing:
                ch.channel_number = state.next_number
                state.next_number += 1
            ch.search_text = channel_search_text(ch)
            session.add(ch)
            channels[e.url] = ch  # a mesma URL repetida na lista vira atualização
            report.channels_updated += bool(existing)
            report.channels_created += not existing
            continue

        if kind == "movie":
            existing = movies.get(e.url)
            title, year = e.title, None
            if m := _YEAR.search(title):
                year, title = int(m.group(1)), title[: m.start()].strip()
            item = existing or MediaItem(id=_unique_id(session, MediaItem, f"m3u-{slugify(title)}", taken_media), type="movie",
                                         title=title, stream_url=e.url, source="m3u")
            item.title, item.year = title, year or item.year
            item.poster_url = logo or item.poster_url
            genre = e.group.strip()
            item.genres = [genre] if genre and not any(h in normalize(genre) for h in MOVIE_HINTS) else item.genres or []
            item.search_text = media_search_text(item)
            session.add(item)
            movies[e.url] = item
            report.movies_updated += bool(existing)
            report.movies_created += not existing
            continue

        # Episódio de série
        p = parsed[id(e)]
        if p is None:
            report.skipped += 1
            report.warn(f"Sem temporada/episódio no título, ignorado: {e.title!r}")
            continue
        series_id, series_title, season, number, ep_title = p
        show = series.get(series_id)
        if show is None:
            show = series[series_id] = MediaItem(id=series_id, type="series", title=series_title, poster_url=logo, source="m3u")
            session.add(show)
            report.series_created += 1
        ep_id = f"{series_id}-t{season}e{number}"
        ep = episodes.get(ep_id)
        if ep is None:
            ep = episodes[ep_id] = Episode(id=ep_id, media_id=series_id, season_number=season, episode_number=number,
                                           title=ep_title, duration_min=0, stream_url=e.url, thumbnail_url=logo)
            session.add(ep)
            report.episodes_created += 1
        else:
            ep.title, ep.stream_url = ep_title, e.url
            report.episodes_updated += 1
        state.seasons[series_id].add(season)
        touched_series.add(series_id)

    for sid in touched_series:
        show, n = series[sid], len(state.seasons[sid])
        show.duration_or_seasons = f"{n} temporada{'s' if n > 1 else ''}"
        show.search_text = media_search_text(show)
        session.add(show)


def import_m3u(session: Session, source: Union[str, Iterable[str]], batch_size: int = 500) -> ImportReport:
    """Importa a lista em lotes: a cada `batch_size` entradas grava (commit) e libera os objetos da memória.

    `source` pode ser o texto inteiro ou, para listas grandes, um iterável de linhas (streaming).
    """
    lines = source.splitlines() if isinstance(source, str) else source
    report = ImportReport()
    last = session.exec(select(LiveChannel.channel_number).order_by(LiveChannel.channel_number.desc())).first()  # type: ignore[union-attr]
    state = _State(next_number=(last or 0) + 1)
    batch: list[Entry] = []
    with session.no_autoflush:
        for e in iter_entries(lines, report):
            batch.append(e)
            if len(batch) >= batch_size:
                _import_batch(session, batch, report, state)
                session.commit()
                session.expunge_all()
                batch = []
        if batch:
            _import_batch(session, batch, report, state)
    session.commit()
    return report
