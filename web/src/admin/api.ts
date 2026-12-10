import { API_URL, ApiError, OfflineError } from '../api/client'
import type { ApiAd } from '../api/adapters'

// ------------------------------------------------------------------ chave de administrador

const KEY = 'flowplay-admin-token'
const EVENT = 'flowplay-admin-token'

/** Chave do painel (ADMIN_TOKEN). Fica só nesta aba: sessionStorage some ao fechar o navegador. */
export const adminToken = {
  get: () => sessionStorage.getItem(KEY),
  set: (token: string) => {
    sessionStorage.setItem(KEY, token)
    window.dispatchEvent(new Event(EVENT))
  },
  clear: () => {
    sessionStorage.removeItem(KEY)
    window.dispatchEvent(new Event(EVENT))
  },
  subscribe: (cb: () => void) => {
    window.addEventListener(EVENT, cb)
    return () => window.removeEventListener(EVENT, cb)
  },
}

// ------------------------------------------------------------------ requisições

interface Options {
  method?: 'GET' | 'POST' | 'PATCH' | 'DELETE'
  body?: unknown
  form?: FormData
  query?: Record<string, string | number | boolean | undefined | null>
  /** Chave a testar (tela de bloqueio); padrão: a salva na sessão. */
  token?: string
  timeoutMs?: number
}

/** Chamada às rotas /admin com X-Admin-Token. 401 apaga a chave e volta à tela de bloqueio. */
export async function adminApi<T>(path: string, opts: Options = {}): Promise<T> {
  const { method = 'GET', body, form, query, token = adminToken.get() ?? '', timeoutMs = 15_000 } = opts
  const qs = query
    ? new URLSearchParams(
        Object.entries(query)
          .filter(([, v]) => v !== undefined && v !== null && v !== '')
          .map(([k, v]) => [k, String(v)]),
      ).toString()
    : ''
  const headers: Record<string, string> = { 'X-Admin-Token': token }
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let res: Response
  try {
    res = await fetch(`${API_URL}/admin${path}${qs ? `?${qs}` : ''}`, {
      method,
      headers,
      body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
      signal: AbortSignal.timeout(timeoutMs),
    })
  } catch {
    throw new OfflineError()
  }
  if (!res.ok) {
    let detail = `Erro ${res.status}`
    try {
      const data = await res.json()
      if (typeof data?.detail === 'string') detail = data.detail
      // Erros de validação do FastAPI: lista de {loc, msg}.
      else if (Array.isArray(data?.detail) && data.detail[0]?.msg) {
        const d = data.detail[0]
        const field = Array.isArray(d.loc) ? d.loc[d.loc.length - 1] : ''
        detail = `${field ? `${field}: ` : ''}${String(d.msg).replace(/^Value error, /, '')}`
      }
    } catch {
      // corpo sem JSON
    }
    if (res.status === 401 && !opts.token) adminToken.clear()
    throw new ApiError(res.status, detail)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

export function errorMessage(e: unknown): string {
  if (e instanceof OfflineError) return 'Servidor indisponível. Verifique se a API está rodando.'
  if (e instanceof Error) return e.message
  return 'Algo deu errado.'
}

// ------------------------------------------------------------------ tipos

export interface AdRank {
  id: string
  brand: string
  active: boolean
  impressions: number
  scans: number
  clicks: number
  ctr: number
}

export interface PlatformStat {
  platform: string
  impressions: number
  scans: number
  clicks: number
  ctr: number
}

export interface Stats {
  users: { total: number; active: number; inactive: number }
  resellers: { total: number; active: number }
  catalog: { movies: number; series: number; episodes: number; channels: number }
  ads: {
    campaigns: number
    active_campaigns: number
    impressions: number
    scans: number
    clicks: number
    ctr: number
    top_campaigns: AdRank[]
    ranking: AdRank[]
    by_platform: PlatformStat[]
  }
}

export type PlanStatus = 'ativo' | 'suspenso' | 'cancelado'

export interface AdminUser {
  id: number
  name: string
  email: string
  reseller_id: number
  reseller_name: string | null
  plan_name: string | null
  plan_status: PlanStatus
  effective_status: PlanStatus | 'expirado'
  expires_at: string | null
}

export interface AdminReseller {
  id: number
  name: string
  slug: string
  active: boolean
  users: number
}

export interface AdminAd extends ApiAd {
  active: boolean
  reseller_id: number | null
  reseller_name: string | null
  background_raw: string | null
  metrics: { impressions: number; scans: number; clicks: number; ctr: number }
}

export interface AdminMedia {
  id: string
  type: 'movie' | 'series'
  type_label: string
  title: string
  synopsis: string | null
  year: number | null
  studio_hub: string | null
  studio_hub_name: string | null
  genres: string[]
  badge: string | null
  poster_url: string | null
  backdrop_url: string | null
  is_trending: boolean
  trending_rank: number | null
  source: string
  episodes: number
}

export interface AdminChannel {
  id: string
  channel_number: number
  channel_label: string
  name: string
  category: string
  category_name: string
  logo_url: string | null
  thumbnail_url: string | null
  source: string
  popularity_rank: number | null
  program_start: string
  program_end: string
  current_program: { title: string; progress: number }
  next_program: { title: string } | null
}

export interface ImportReport {
  ok: boolean
  movies_created: number
  movies_updated: number
  series_created: number
  episodes_created: number
  episodes_updated: number
  channels_created: number
  channels_updated: number
  skipped: number
  warnings: string[]
}

export interface Page<T> {
  total: number
  items: T[]
}

export const HUBS = [
  { id: 'netflix', name: 'Netflix' },
  { id: 'prime', name: 'Prime Video' },
  { id: 'max', name: 'Max' },
  { id: 'disney', name: 'Disney+' },
  { id: 'appletv', name: 'Apple TV+' },
  { id: 'globoplay', name: 'Globoplay' },
]

export const CHANNEL_CATEGORIES = [
  { id: 'abertos', name: 'Canais Abertos' },
  { id: 'esportes', name: 'Esportes' },
  { id: 'filmes', name: 'Filmes' },
  { id: 'series', name: 'Séries & Variedades' },
  { id: 'noticias', name: 'Notícias' },
  { id: 'docs', name: 'Documentários' },
]

export const PLATFORM_LABELS: Record<string, string> = {
  web: 'Web',
  android_tv: 'TV',
  android_mobile: 'Mobile',
  unknown: 'Outros',
}
