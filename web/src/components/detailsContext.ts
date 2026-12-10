import { createContext, useContext, useSyncExternalStore } from 'react'
import type { VideoItem } from '../data/types'

/** Abre o modal de detalhes na própria Home (sem trocar de rota). `opener` recebe o foco de volta. */
export type OpenDetails = (item: VideoItem, opener?: HTMLElement | null) => void

export const DetailsContext = createContext<OpenDetails | null>(null)

export const useOpenDetails = () => useContext(DetailsContext)

const HOVER_QUERY = '(hover: hover) and (pointer: fine)'

/** true em mouse/trackpad; false em telas de toque (lá o toque abre direto o modal). */
export function useCanHover() {
  return useSyncExternalStore(
    (cb) => {
      const mq = window.matchMedia(HOVER_QUERY)
      mq.addEventListener('change', cb)
      return () => mq.removeEventListener('change', cb)
    },
    () => window.matchMedia(HOVER_QUERY).matches,
  )
}
