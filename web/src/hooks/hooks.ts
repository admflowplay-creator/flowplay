import { useEffect, useState, useSyncExternalStore } from 'react'

/** Relógio que atualiza a cada `intervalMs` (EPG, barras de programa). */
export function useNow(intervalMs = 30_000) {
  const [now, setNow] = useState(Date.now)
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), intervalMs)
    return () => clearInterval(id)
  }, [intervalMs])
  return now
}

/** Versão do armazenamento local: re-renderiza quando progresso/favoritos/sessão mudam. */
let storageVersion = 0
function subscribe(cb: () => void) {
  const handler = () => {
    storageVersion++
    cb()
  }
  window.addEventListener('flowplay-storage', handler)
  window.addEventListener('storage', handler)
  return () => {
    window.removeEventListener('flowplay-storage', handler)
    window.removeEventListener('storage', handler)
  }
}
export const useStorageVersion = () => useSyncExternalStore(subscribe, () => storageVersion)

export function useMediaQuery(query: string) {
  const [matches, setMatches] = useState(() => window.matchMedia(query).matches)
  useEffect(() => {
    const mq = window.matchMedia(query)
    const handler = () => setMatches(mq.matches)
    mq.addEventListener('change', handler)
    return () => mq.removeEventListener('change', handler)
  }, [query])
  return matches
}
