// Espelho dos modelos do módulo :core (Kotlin). Mantenha os dois em sincronia.

export type ContentType = 'movie' | 'episode' | 'series' | 'documentary' | 'live'
export type ContentSource = 'streaming' | 'broadcast'

/** Um programa da grade (EPG). Horários em epoch millis. */
export interface EpgProgram {
  title: string
  subtitle?: string
  startMs: number
  endMs: number
}

/** Plataformas parceiras (hubs da Home). */
export type ProviderId = 'netflix' | 'prime' | 'max' | 'disney' | 'appletv' | 'globoplay'

export interface Provider {
  id: ProviderId
  name: string
}

export interface Episode {
  /** Id tocável em /assistir/:id (ex.: "rauls-t1e3"). */
  id: string
  season: number
  number: number
  title: string
  synopsis: string
  durationMs: number
  thumbUrl?: string
}

export interface Season {
  number: number
  episodes: Episode[]
}

/** Modelo único para filmes, episódios, séries e canais ao vivo. */
export interface VideoItem {
  id: string
  title: string
  type: ContentType
  source: ContentSource
  streamUrl: string
  subtitle?: string
  description?: string
  posterUrl?: string
  backdropUrl?: string
  year?: number
  genre?: string
  durationMs: number
  progressMs: number
  ageRating?: string
  qualityBadges?: string[]
  // Catálogo (filmes e séries)
  provider?: ProviderId
  /** Selo contextual do carrossel: "🔥 EM ALTA #1", "★ 9.4 • MAIS BEM AVALIADO", "RECÉM-ADICIONADO". */
  badge?: string
  /** Nota de 0 a 10. */
  rating?: number
  tags?: string[]
  cast?: string[]
  seasons?: Season[]
  /** Prévia em vídeo (HLS), tocada sem som no hero e no card expandido. */
  previewUrl?: string
  // Ao vivo
  channelNumber?: number
  isFreeSignal?: boolean
  currentProgram?: EpgProgram
  nextProgram?: EpgProgram
}

export type GroupIcon = 'favorites' | 'clapper' | 'ticket' | 'sports' | 'openTv' | 'news' | 'documentary'

/** Agrupamento de canais exibido como "pílula" na aba Canais. */
export interface ChannelGroup {
  id: string
  name: string
  icon: GroupIcon
  channels: VideoItem[]
}

/** Campanha da Tela de Pausa (Pause Ad imersivo). */
export interface PauseAd {
  id: string
  brand: string
  headline: string
  subhead: string
  imageUrl?: string
  qrCodeUrl: string
  partnerLink: string
  partnerCta: string
  partnerDisplayUrl: string
  /** Degradê de fundo, do canto superior esquerdo ao inferior direito. */
  background: string[]
  accent: string
  /** Selo obrigatório em publicidade (CONAR). */
  disclosureLabel: string
  /** "api" = campanha do ad server (eventos vão para a API); ausente = campanha local de demonstração. */
  source?: 'api'
}

export type AdEventType = 'impression' | 'close' | 'resume_from_player' | 'partner_click'

export const isLive = (v: VideoItem) => v.type === 'live'
export const hasProgress = (v: VideoItem) => v.progressMs > 0 && v.durationMs > 0
export const progressFraction = (v: VideoItem) =>
  v.durationMs <= 0 ? 0 : Math.min(1, Math.max(0, v.progressMs / v.durationMs))
export const groupLabel = (g: ChannelGroup) => g.name
export const programProgress = (p: EpgProgram, nowMs: number) =>
  p.endMs <= p.startMs ? 0 : Math.min(1, Math.max(0, (nowMs - p.startMs) / (p.endMs - p.startMs)))
