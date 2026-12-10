import type { VideoItem } from './types'

const MIN = 60_000

/** 8_040_000 -> "2h 14m" */
export function formatRuntime(ms: number): string {
  const h = Math.floor(ms / 3_600_000)
  const m = Math.floor(ms / MIN) % 60
  return h > 0 ? `${h}h ${m}m` : `${m}m`
}

/** "1h 12 min" / "32 min" */
export function formatHoursMinutes(ms: number): string {
  const h = Math.floor(ms / 3_600_000)
  const m = Math.floor(ms / MIN) % 60
  return h > 0 ? `${h}h ${m} min` : `${m} min`
}

/** 3_723_000 -> "1:02:03" ; 723_000 -> "12:03" */
export function formatTimecode(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000))
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = total % 60
  const pad = (n: number) => String(n).padStart(2, '0')
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${m}:${pad(s)}`
}

/** epoch -> "22:15" */
export const formatClock = (epochMs: number) =>
  new Date(epochMs).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })

/** "2026 • 4K UHD • HDR • Ficção Científica • 2h 14m • Classificação 14" */
export function metadataLine(v: VideoItem): string {
  const parts: string[] = []
  if (v.year) parts.push(String(v.year))
  if (v.rating) parts.push(`★ ${formatRating(v.rating)}`)
  parts.push(...(v.qualityBadges ?? []))
  if (v.genre) parts.push(v.genre)
  parts.push(...lengthLabel(v))
  if (v.ageRating) parts.push(`Classificação ${v.ageRating}`)
  return parts.join(' • ')
}

export const formatRating = (r: number) => r.toFixed(1).replace('.', ',')

/** "2 temporadas" para séries; "2h 14m" para filmes e episódios. */
export function lengthLabel(v: VideoItem): string[] {
  if (v.seasons?.length) return [`${v.seasons.length} ${v.seasons.length === 1 ? 'temporada' : 'temporadas'}`]
  return v.durationMs > 0 ? [formatRuntime(v.durationMs)] : []
}

/** Rótulo de tipo usado nos cards. */
export const kindLabel = (v: VideoItem) =>
  v.type === 'series' ? 'Série' : v.type === 'documentary' ? 'Documentário' : v.type === 'episode' ? 'Episódio' : 'Filme'

/** Linha secundária dos cards "Continuar Assistindo". */
export function continueWatchingLine(v: VideoItem): string {
  const f = v.durationMs > 0 ? v.progressMs / v.durationMs : 0
  return f < 0.5
    ? `${formatHoursMinutes(v.progressMs)} de ${formatHoursMinutes(v.durationMs)}`
    : `${formatHoursMinutes(Math.max(0, v.durationMs - v.progressMs))} restantes`
}

/** "TV GLOBO HD • 22:15 • Novela das Nove" */
export function liveHeaderLine(v: VideoItem): string {
  const parts = [v.title.toLocaleUpperCase('pt-BR')]
  if (v.currentProgram) parts.push(formatClock(v.currentProgram.startMs), v.currentProgram.title)
  return parts.join(' • ')
}
