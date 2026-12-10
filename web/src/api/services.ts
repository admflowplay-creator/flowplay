// Operações da API usadas pelas telas. Toda função tem fallback ou falha silenciosa para o app nunca travar.
import { findById } from '../data/catalog'
import { favoritesStore, sessionStore, type Session } from '../data/storage'
import type { PauseAd, VideoItem } from '../data/types'
import {
  remember,
  toAd,
  toChannel,
  toMedia,
  type ApiAd,
  type ApiChannels,
  type ApiLogin,
  type ApiMedia,
  type ApiUser,
} from './adapters'
import { api, ApiError, fireAndForget, hasAccount, OfflineError } from './client'

// ------------------------------------------------------------------ sessão

export function sessionFromApi(token: string, u: ApiUser): Session {
  return {
    token,
    name: u.name,
    email: u.email ?? undefined,
    guest: u.guest,
    initial: u.initial,
    planName: u.plan_name,
    planStatus: u.plan_status,
    planLabel: u.plan_label,
    resellerName: u.reseller_name,
    expiresAt: u.expires_at,
  }
}

/** Login real. Lança ApiError (401: credenciais) ou OfflineError (API fora do ar). */
export async function login(body: { email: string; password: string } | { guest: true }): Promise<Session> {
  const res = await api<ApiLogin>('/auth/login', { method: 'POST', body, auth: false })
  const session = sessionFromApi(res.access_token, res.user)
  sessionStore.set(session)
  return session
}

function tokenExpired(token: string): boolean {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.exp === 'number' && payload.exp * 1000 < Date.now()
  } catch {
    return true
  }
}

/**
 * Ao abrir o app com sessão salva: conta real → GET /auth/me (atualiza plano e nome);
 * convidado → confere a validade do token. Token recusado = volta ao login. API offline = segue.
 */
export async function validateSession(): Promise<void> {
  const s = sessionStore.get()
  if (!s?.token) return
  if (s.guest) {
    if (tokenExpired(s.token)) sessionStore.set(null)
    return
  }
  try {
    const u = await api<ApiUser>('/auth/me')
    sessionStore.set({ ...sessionFromApi(s.token, u) })
  } catch (e) {
    if (e instanceof ApiError && (e.status === 401 || e.status === 403)) sessionStore.set(null)
  }
}

// ------------------------------------------------------------------ detalhes / resolução por id

/** Título completo (temporadas e episódios) de GET /catalog/{id}. */
export async function fetchTitle(id: string, signal?: AbortSignal): Promise<VideoItem> {
  const m = await api<ApiMedia>(`/catalog/${encodeURIComponent(id)}`, { signal })
  const item = toMedia(m)
  remember([item])
  return item
}

/**
 * Acha um item por id para o player: primeiro o que já está em memória; senão pergunta à API
 * (título, episódio de série importada ou canal novo).
 */
export async function resolveItem(id: string): Promise<VideoItem | undefined> {
  const known = findById(id)
  if (known) return known
  try {
    const ep = id.match(/^(.+)-t\d+e\d+$/)
    if (ep) {
      await fetchTitle(ep[1])
      return findById(id)
    }
    try {
      return await fetchTitle(id)
    } catch (e) {
      if (!(e instanceof ApiError && e.status === 404)) throw e
    }
    const res = await api<ApiChannels>('/channels')
    remember(res.channels.map(toChannel))
    return findById(id)
  } catch {
    return undefined
  }
}

// ------------------------------------------------------------------ progresso

/** Envia a posição do player para a conta (só usuários logados; convidado/local guarda só no navegador). */
export function syncProgress(item: VideoItem, positionMs: number, durationMs: number, keepalive = false) {
  if (!hasAccount() || item.type === 'live' || durationMs <= 0) return
  const episode = item.type === 'episode' ? item.id : null
  const mediaId = episode ? item.id.replace(/-t\d+e\d+$/, '') : item.id
  if (episode && mediaId === item.id) return // episódio avulso de demonstração, fora do catálogo da API
  fireAndForget('/progress', {
    method: 'PUT',
    keepalive,
    body: {
      media_id: mediaId,
      episode_id: episode,
      position_s: Math.round(positionMs / 1000),
      duration_s: Math.max(1, Math.round(durationMs / 1000)),
    },
  })
}

// ------------------------------------------------------------------ favoritos

/** Alterna o favorito: na hora no navegador e, com conta, também na API (desfaz se a API recusar). */
export function toggleFavorite(channelId: string) {
  const wasFav = favoritesStore.ids().includes(channelId)
  favoritesStore.toggle(channelId)
  if (!hasAccount()) return
  api(`/channels/${encodeURIComponent(channelId)}/favorite`, { method: wasFav ? 'DELETE' : 'PUT' })
    .then(() => window.dispatchEvent(new Event('flowplay-favorites')))
    .catch((e) => {
      if (e instanceof ApiError) favoritesStore.toggle(channelId)
    })
}

// ------------------------------------------------------------------ Pause Ads

/** Campanha da API (diferente da anterior); null em erro de API. OfflineError sobe para o fallback local. */
export async function fetchPauseAd(excludeId: string | null): Promise<PauseAd | null> {
  try {
    const a = await api<ApiAd>('/ads/pause', { query: { exclude_id: excludeId, platform: 'web' } })
    return toAd(a)
  } catch (e) {
    if (e instanceof OfflineError) throw e
    return null
  }
}

export type ApiAdEvent = 'impression' | 'scan' | 'click' | 'close' | 'resume'

export function sendAdEvent(adId: string, eventType: ApiAdEvent) {
  fireAndForget('/ads/events', { method: 'POST', body: { ad_id: adId, event_type: eventType, platform: 'web' } })
}
