// "Room simulado" da web: localStorage com chaves versionadas.
// Em produção, progresso e favoritos vêm da API do perfil; eventos de anúncio vão em lote ao ad server.
import type { AdEventType } from './types'

const PREFIX = 'flowplay.v1.'

function read<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(PREFIX + key)
    return raw ? (JSON.parse(raw) as T) : fallback
  } catch {
    return fallback
  }
}

function write(key: string, value: unknown) {
  try {
    localStorage.setItem(PREFIX + key, JSON.stringify(value))
  } catch {
    // Modo privado / cota cheia: segue sem persistir.
  }
  window.dispatchEvent(new CustomEvent('flowplay-storage', { detail: key }))
}

// ---------------- Progresso de reprodução
export interface WatchProgress {
  itemId: string
  positionMs: number
  durationMs: number
  updatedAtMs: number
}

export const progressStore = {
  all: (): WatchProgress[] =>
    read<WatchProgress[]>('progress', []).sort((a, b) => b.updatedAtMs - a.updatedAtMs),
  get: (id: string) => progressStore.all().find((p) => p.itemId === id),
  save(p: Omit<WatchProgress, 'updatedAtMs'>) {
    const rest = progressStore.all().filter((x) => x.itemId !== p.itemId)
    write('progress', [{ ...p, updatedAtMs: Date.now() }, ...rest].slice(0, 50))
  },
}

// ---------------- Canais favoritos
export const DEFAULT_FAVORITES = ['globo', 'globonews', 'sportv', 'tc-premium']

export const favoritesStore = {
  ids: (): string[] => read<string[]>('favorites', DEFAULT_FAVORITES),
  toggle(id: string) {
    const ids = favoritesStore.ids()
    write('favorites', ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id])
  },
  /** Substitui a lista (sincronização com os favoritos da conta na API). */
  replace(ids: string[]) {
    const cur = favoritesStore.ids()
    if (cur.length === ids.length && cur.every((x, i) => x === ids[i])) return
    write('favorites', ids)
  },
}

// ---------------- Minha Lista
export const DEFAULT_MY_LIST = ['duna2', 'ruptura', 'succession', 'br2049', 'oppenheimer', 'interestelar-lista']

export const myListStore = {
  ids: (): string[] => read<string[]>('myList', DEFAULT_MY_LIST),
  has: (id: string) => myListStore.ids().includes(id),
  toggle(id: string) {
    const ids = myListStore.ids()
    write('myList', ids.includes(id) ? ids.filter((x) => x !== id) : [id, ...ids])
  },
}

// ---------------- Eventos de anúncio
export interface AdEvent {
  adId: string
  type: AdEventType
  contentId?: string
  timestampMs: number
}

export const adEventStore = {
  all: (): AdEvent[] => read<AdEvent[]>('adEvents', []),
  insert(e: AdEvent) {
    // Mantém só as últimas 24h: o suficiente para o frequency cap e para o envio em lote.
    const dayAgo = Date.now() - 86_400_000
    write('adEvents', [...adEventStore.all().filter((x) => x.timestampMs > dayAgo), e])
  },
  impressionsSince: (adId: string, sinceMs: number) =>
    adEventStore.all().filter((e) => e.adId === adId && e.type === 'impression' && e.timestampMs >= sinceMs).length,
}

// ---------------- Sessão e preferências
export interface Session {
  name: string
  email?: string
  guest: boolean
  /** JWT da API (ausente na sessão local de demonstração, quando a API estava fora do ar). */
  token?: string
  /** Dados da conta vindos da API. */
  initial?: string
  planName?: string | null
  planStatus?: string
  planLabel?: string
  resellerName?: string
  expiresAt?: string | null
  /** true = sessão criada só no navegador (API offline no login). */
  offline?: boolean
}

export const sessionStore = {
  get: () => read<Session | null>('session', null),
  set: (s: Session | null) => write('session', s),
}

/** Inicial do avatar: "C" no modo Convidado; senão a primeira letra do nome (ou do e-mail). */
export function avatarInitial(s: Session | null): string {
  if (!s || s.guest) return 'C'
  if (s.initial) return s.initial
  const src = (s.name?.trim() || s.email?.trim() || 'C').normalize('NFD').replace(/\p{Diacritic}/gu, '')
  return src.charAt(0).toUpperCase()
}

// ---------------- Aba inicial ao abrir o app
export type StartTab = '/inicio' | '/canais'
export const startTabStore = {
  get: (): StartTab => (read<string>('startTab', '/inicio') === '/canais' ? '/canais' : '/inicio'),
  set: (t: StartTab) => write('startTab', t),
}

