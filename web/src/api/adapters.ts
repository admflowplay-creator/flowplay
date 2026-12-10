// Converte o JSON da API (snake_case) para os modelos do web (VideoItem, PauseAd...).
import { findById, registerItems, SampleStreams } from '../data/catalog'
import type { EpgProgram, GroupIcon, PauseAd, ProviderId, Season, VideoItem } from '../data/types'

// ------------------------------------------------------------------ formatos da API

export interface ApiUser {
  name: string
  email: string | null
  initial: string
  guest: boolean
  plan_name: string | null
  plan_status: string
  plan_label: string
  expires_at: string | null
  reseller_name: string
}

export interface ApiLogin {
  access_token: string
  user: ApiUser
}

export interface ApiEpisode {
  id: string
  media_id: string
  season_number: number
  episode_number: number
  title: string
  duration_min: number
  synopsis: string | null
  thumbnail_url: string | null
  stream_url: string | null
}

export interface ApiMedia {
  id: string
  type: 'movie' | 'series'
  title: string
  synopsis: string | null
  year: number | null
  rating: number | null
  quality: string | null
  duration_or_seasons: string | null
  duration_min: number | null
  studio_hub: ProviderId | null
  studio_hub_name: string | null
  genres: string[]
  cast: string[]
  age_rating: string | null
  badge: string | null
  backdrop_url: string | null
  poster_url: string | null
  preview_url: string | null
  stream_url: string | null
  seasons?: { number: number; episodes: ApiEpisode[] }[]
  progress?: { episode: ApiEpisode | null; position_s: number; duration_s: number; updated_at: string }
}

export interface ApiChannel {
  id: string
  channel_number: number
  name: string
  category: string
  category_name: string
  logo_url: string | null
  thumbnail_url: string | null
  stream_url: string
  is_free_signal: boolean
  is_favorite: boolean
  current_program: { title: string; start: string; end: string; progress: number }
  next_program: { title: string; start: string } | null
}

export interface ApiCategory {
  id: string
  name: string
  icon: string
  count: number
}

export interface ApiChannels {
  server_time: string
  categories: ApiCategory[]
  category: string | null
  channels: ApiChannel[]
}

export interface ApiHub {
  id: ProviderId
  name: string
  count: number
}

export interface ApiHome {
  hero_trending: ApiMedia[]
  studio_hubs: ApiHub[]
  continue_watching: ApiMedia[]
  live_now: ApiChannel[]
  recent_movies: ApiMedia[]
  featured_series: ApiMedia[]
}

export interface ApiCatalog {
  total: number
  items: ApiMedia[]
}

export interface ApiAd {
  id: string
  brand: string
  headline: string
  subhead: string | null
  creative_url: string | null
  cta_text: string
  target_url: string
  qr_code_url: string
  display_url: string
  disclosure_label: string
  background: string[]
  accent: string | null
}

// ------------------------------------------------------------------ conversões

const MIN = 60_000
const orUndef = <T,>(v: T | null | undefined) => (v ?? undefined) as T | undefined

/** Remove campos indefinidos para não apagar dados locais no merge. */
function defined<T extends object>(o: T): Partial<T> {
  return Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined)) as Partial<T>
}

export function toSeasons(api: NonNullable<ApiMedia['seasons']>): Season[] {
  return api.map((s) => ({
    number: s.number,
    episodes: s.episodes.map((e) => ({
      id: e.id,
      season: e.season_number,
      number: e.episode_number,
      title: e.title,
      synopsis: e.synopsis ?? '',
      durationMs: e.duration_min * MIN,
      thumbUrl: orUndef(e.thumbnail_url),
    })),
  }))
}

/** Filme/série da API. Mescla com o item local de mesmo id (mantém temporadas já conhecidas). */
export function toMedia(m: ApiMedia): VideoItem {
  const local = findById(m.id)
  const fromApi = defined<VideoItem>({
    id: m.id,
    title: m.title,
    type: m.type === 'series' ? 'series' : 'movie',
    source: 'streaming',
    streamUrl: m.stream_url ?? local?.streamUrl ?? SampleStreams.VOD_HLS,
    description: orUndef(m.synopsis),
    posterUrl: orUndef(m.poster_url),
    backdropUrl: orUndef(m.backdrop_url),
    year: orUndef(m.year),
    genre: m.genres[0],
    tags: m.genres.length ? m.genres : undefined,
    cast: m.cast.length ? m.cast : undefined,
    durationMs: m.duration_min ? m.duration_min * MIN : (local?.durationMs ?? 0),
    progressMs: 0,
    ageRating: orUndef(m.age_rating),
    qualityBadges: m.quality ? m.quality.split(/\s+/) : undefined,
    provider: orUndef(m.studio_hub),
    badge: orUndef(m.badge),
    rating: orUndef(m.rating),
    previewUrl: orUndef(m.preview_url),
    seasons: m.seasons ? toSeasons(m.seasons) : undefined,
  })
  return { ...(local ?? {}), ...fromApi } as VideoItem
}

/** Item de "Continuar assistindo": o episódio (séries) ou o próprio filme, com a posição salva na conta. */
export function toContinue(m: ApiMedia): VideoItem {
  const base = toMedia(m)
  const p = m.progress
  if (!p) return base
  if (p.episode) {
    const e = p.episode
    return {
      ...base,
      id: e.id,
      type: 'episode',
      subtitle: `T${e.season_number}:E${e.episode_number} • ${e.title}`,
      description: e.synopsis ?? base.description,
      backdropUrl: e.thumbnail_url ?? base.backdropUrl,
      streamUrl: e.stream_url ?? base.streamUrl,
      seasons: undefined,
      durationMs: p.duration_s * 1000,
      progressMs: p.position_s * 1000,
    }
  }
  return { ...base, durationMs: p.duration_s * 1000, progressMs: p.position_s * 1000 }
}

/** Episódios de uma série como itens tocáveis em /assistir/:id. */
export function episodeItems(series: VideoItem): VideoItem[] {
  return (series.seasons ?? []).flatMap((s) =>
    s.episodes.map((e) => ({
      id: e.id,
      title: series.title,
      subtitle: `T${e.season}:E${e.number} • ${e.title}`,
      type: 'episode' as const,
      source: 'streaming' as const,
      streamUrl: findById(e.id)?.streamUrl ?? series.streamUrl,
      durationMs: e.durationMs,
      progressMs: 0,
      backdropUrl: e.thumbUrl,
      posterUrl: series.posterUrl,
      description: e.synopsis,
      ageRating: series.ageRating,
      provider: series.provider,
    })),
  )
}

export function toChannel(c: ApiChannel): VideoItem {
  const p = c.current_program
  const current: EpgProgram = { title: p.title, startMs: Date.parse(p.start), endMs: Date.parse(p.end) }
  const next: EpgProgram | undefined = c.next_program
    ? { title: c.next_program.title, startMs: Date.parse(c.next_program.start), endMs: Date.parse(c.next_program.start) + 60 * MIN }
    : undefined
  return {
    id: c.id,
    title: c.name,
    type: 'live',
    source: 'broadcast',
    streamUrl: c.stream_url,
    backdropUrl: c.thumbnail_url ?? findById(c.id)?.backdropUrl,
    durationMs: 0,
    progressMs: 0,
    channelNumber: c.channel_number,
    isFreeSignal: c.is_free_signal,
    currentProgram: current,
    nextProgram: next,
  }
}

const CATEGORY_ICONS: Record<string, GroupIcon> = {
  star: 'favorites',
  tv: 'openTv',
  sports: 'sports',
  clapper: 'clapper',
  ticket: 'ticket',
  news: 'news',
  documentary: 'documentary',
}
export const categoryIcon = (icon: string): GroupIcon => CATEGORY_ICONS[icon] ?? 'openTv'

export function toAd(a: ApiAd): PauseAd {
  return {
    id: a.id,
    brand: a.brand,
    headline: a.headline,
    subhead: a.subhead ?? '',
    imageUrl: orUndef(a.creative_url),
    qrCodeUrl: a.qr_code_url,
    partnerLink: a.target_url,
    partnerCta: a.cta_text,
    partnerDisplayUrl: a.display_url,
    background: a.background.length ? a.background : ['#FF5500', '#FF007A', '#6800FF', '#09090F'],
    accent: a.accent ?? '#FF007A',
    disclosureLabel: a.disclosure_label,
    source: 'api',
  }
}

/** Registra os itens vindos da API (e os episódios das séries) para o player e a Minha Lista acharem por id. */
export function remember(items: VideoItem[]) {
  registerItems(items)
  for (const v of items) if (v.type === 'series' && v.seasons?.length) registerItems(episodeItems(v))
  return items
}
