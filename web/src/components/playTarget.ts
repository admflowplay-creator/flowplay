import { progressStore } from '../data/storage'
import type { VideoItem } from '../data/types'

/**
 * Id que o botão "Assistir" abre. Filme: o próprio título.
 * Série: o último episódio começado (e não terminado) ou o T1:E1.
 */
export function playTarget(item: VideoItem): string {
  const eps = item.seasons?.flatMap((s) => s.episodes)
  if (!eps?.length) return item.id
  const started = progressStore
    .all()
    .filter((p) => eps.some((e) => e.id === p.itemId) && p.positionMs < p.durationMs * 0.95)
    .sort((a, b) => (b.updatedAtMs ?? 0) - (a.updatedAtMs ?? 0))[0]
  return started?.itemId ?? eps[0].id
}
