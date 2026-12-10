// Hooks de dados: começam com os dados locais (tela nunca vazia) e trocam pelos da API quando ela responde.
// API fora do ar = continuam os locais; quando ela volta (status "online"), recarregam sozinhos.
import { useCallback, useEffect, useRef, useState } from 'react'
import {
  channelGroups,
  continueWatching,
  findById,
  heroSlides,
  mostWatched,
  movies,
  providers,
  series,
} from '../data/catalog'
import { favoritesStore, sessionStore } from '../data/storage'
import type { ChannelGroup, Provider, ProviderId, VideoItem } from '../data/types'
import {
  categoryIcon,
  remember,
  toChannel,
  toContinue,
  toMedia,
  type ApiCatalog,
  type ApiChannels,
  type ApiHome,
} from './adapters'
import { api, hasAccount, OfflineError, useApiStatus } from './client'
import { fetchTitle } from './services'

export type DataSource = 'local' | 'api'

/**
 * Requisições iguais em andamento (ou de até 2 s atrás) são compartilhadas: duas telas pedindo o mesmo
 * dado, ou o StrictMode montando duas vezes, geram uma única chamada à API.
 */
const shared = new Map<string, { at: number; promise: Promise<unknown> }>()
const SHARE_MS = 2000

function sharedFetch<T>(key: string, run: () => Promise<T>): Promise<T> {
  const hit = shared.get(key)
  if (hit && Date.now() - hit.at < SHARE_MS) return hit.promise as Promise<T>
  const promise = run()
  shared.set(key, { at: Date.now(), promise })
  promise.catch(() => shared.delete(key))
  return promise
}

/** Busca genérica com fallback: `local()` na hora, `remote()` por cima. */
function useApiData<T>(key: string, local: () => T, remote: (signal: AbortSignal) => Promise<T>, refreshMs?: number) {
  const status = useApiStatus()
  const [state, setState] = useState<{ key: string; data: T; source: DataSource }>(() => ({ key, data: local(), source: 'local' }))
  const [tick, setTick] = useState(0)
  const localRef = useRef(local)
  localRef.current = local
  const remoteRef = useRef(remote)
  remoteRef.current = remote

  // Chave nova (filtro trocou): mostra o local dessa chave até a API responder.
  if (state.key !== key) setState({ key, data: localRef.current(), source: 'local' })

  useEffect(() => {
    if (status === 'offline') return
    let alive = true
    // Sem AbortSignal: a promessa é compartilhada; ao desmontar, só ignoramos a resposta.
    sharedFetch(`${key}#${tick}`, () => remoteRef.current(new AbortController().signal))
      .then((data) => alive && setState({ key, data, source: 'api' }))
      .catch((e) => {
        if (alive && !(e instanceof OfflineError)) console.warn(`[api] ${key}:`, e)
      })
    return () => {
      alive = false
    }
  }, [key, status, tick])

  useEffect(() => {
    if (!refreshMs) return
    const id = setInterval(() => setTick((t) => t + 1), refreshMs)
    return () => clearInterval(id)
  }, [refreshMs])

  const reload = useCallback(() => setTick((t) => t + 1), [])
  // Sem resposta da API, o local é recalculado a cada render (reflete favoritos, progresso e Minha Lista na hora).
  const fromApi = state.source === 'api' && state.key === key
  return { data: fromApi ? state.data : localRef.current(), source: fromApi ? state.source : ('local' as DataSource), reload }
}

// ------------------------------------------------------------------ Início

export interface HomeData {
  hero: VideoItem[]
  hubs: (Provider & { count?: number })[]
  continueWatching: VideoItem[]
  liveNow: VideoItem[]
  recentMovies: VideoItem[]
  featuredSeries: VideoItem[]
}

const localHome = (): HomeData => ({
  hero: heroSlides,
  hubs: providers,
  continueWatching: continueWatching(),
  liveNow: mostWatched,
  recentMovies: [...movies].sort((a, b) => (b.year ?? 0) - (a.year ?? 0)),
  featuredSeries: series,
})

/** GET /home. A sessão entra na chave: entrar/sair recarrega "Continuar assistindo". */
export function useHome() {
  const token = sessionStore.get()?.token ?? 'anon'
  return useApiData<HomeData>(`home:${token.slice(-12)}`, localHome, async (signal) => {
    const h = await api<ApiHome>('/home', { signal })
    return {
      hero: remember(h.hero_trending.map(toMedia)),
      hubs: h.studio_hubs,
      // Com conta, o progresso vem da API; sem conta, fica o do navegador.
      continueWatching: hasAccount() ? remember(h.continue_watching.map(toContinue)) : continueWatching(),
      liveNow: remember(h.live_now.map(toChannel)),
      recentMovies: remember(h.recent_movies.map(toMedia)),
      featuredSeries: remember(h.featured_series.map(toMedia)),
    }
  })
}

// ------------------------------------------------------------------ Filmes / Séries / Minha Lista

/** GET /catalog com tipo e hub. `type` vazio = filmes e séries. */
export function useCatalog(type: 'movie' | 'series' | null, hub: ProviderId | null) {
  const local = () => {
    const base = type === 'movie' ? movies : type === 'series' ? series : [...movies, ...series]
    return hub ? base.filter((v) => v.provider === hub) : base
  }
  return useApiData<VideoItem[]>(`catalog:${type ?? 'all'}:${hub ?? ''}`, local, async (signal) => {
    const res = await api<ApiCatalog>('/catalog', { query: { type, hub, limit: 200 }, signal })
    return remember(res.items.map(toMedia))
  })
}

// ------------------------------------------------------------------ Canais

export interface ChannelsData {
  groups: ChannelGroup[]
  channels: VideoItem[]
}

const localChannels = (category: string): ChannelsData => {
  const groups = channelGroups()
  return { groups, channels: groups.find((g) => g.id === category)?.channels ?? groups[1].channels }
}

/**
 * GET /channels?category=… com horários e progresso calculados no servidor (recarrega a cada minuto).
 * Com conta, os favoritos da API viram a fonte da estrela nos cards.
 */
export function useChannels(category: string) {
  const res = useApiData<ChannelsData>(
    `channels:${category}`,
    () => localChannels(category),
    async (signal) => {
      const [all, filtered] = await Promise.all([
        api<ApiChannels>('/channels', { signal }),
        category ? api<ApiChannels>('/channels', { query: { category }, signal }) : null,
      ])
      const allItems = remember(all.channels.map(toChannel))
      if (hasAccount()) favoritesStore.replace(all.channels.filter((c) => c.is_favorite).map((c) => c.id))
      const groups: ChannelGroup[] = all.categories.map((c) => ({
        id: c.id,
        name: c.name,
        icon: categoryIcon(c.icon),
        channels: c.id === 'favoritos'
          ? allItems.filter((v) => favoritesStore.ids().includes(v.id))
          : allItems.filter((v) => all.channels.find((x) => x.id === v.id)?.category === c.id),
      }))
      return { groups, channels: filtered ? filtered.channels.map(toChannel) : allItems }
    },
    60_000,
  )
  // Favoritou/desfavoritou na API: a categoria Favoritos recarrega.
  const { reload } = res
  useEffect(() => {
    if (category !== 'favoritos') return
    window.addEventListener('flowplay-favorites', reload)
    return () => window.removeEventListener('flowplay-favorites', reload)
  }, [category, reload])
  return res
}

// ------------------------------------------------------------------ Detalhes

/** Título completo (temporadas/episódios) de GET /catalog/{id}; enquanto carrega, o item que abriu o modal. */
export function useTitleDetails(item: VideoItem): VideoItem {
  const [full, setFull] = useState<VideoItem>(item)
  useEffect(() => {
    setFull(item)
    if (item.type !== 'movie' && item.type !== 'series') return
    const ctrl = new AbortController()
    fetchTitle(item.id, ctrl.signal)
      .then((v) => setFull({ ...item, ...v }))
      .catch(() => setFull(findById(item.id) ?? item))
    return () => ctrl.abort()
  }, [item])
  return full
}
