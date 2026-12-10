import { useSyncExternalStore } from 'react'
import { sessionStore } from '../data/storage'

/** Base da API (VITE_API_URL), ex.: http://localhost:8000/api/v1 */
export const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8000/api/v1').replace(/\/+$/, '')

const TIMEOUT_MS = 8000
const REPROBE_MS = 30_000

/** Erro HTTP da API (4xx/5xx), com a mensagem `detail` do FastAPI. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message)
  }
}

/** API inalcançável (servidor fora do ar, rede, timeout): o app cai nos dados locais. */
export class OfflineError extends Error {
  constructor() {
    super('Servidor indisponível')
  }
}

// ------------------------------------------------------------------ status online/offline

export type ApiStatus = 'unknown' | 'online' | 'offline'
let status: ApiStatus = 'unknown'
const listeners = new Set<() => void>()
let reprobe: ReturnType<typeof setInterval> | null = null

function setStatus(next: ApiStatus) {
  if (next === status) return
  status = next
  listeners.forEach((l) => l())
  // Offline: tenta de novo a cada 30 s; quando volta, os hooks recarregam sozinhos.
  if (next === 'offline' && !reprobe) {
    reprobe = setInterval(() => {
      fetch(`${API_URL}/catalog?limit=1`, { signal: AbortSignal.timeout(TIMEOUT_MS) })
        .then((r) => r.ok && setStatus('online'))
        .catch(() => {})
    }, REPROBE_MS)
  } else if (next === 'online' && reprobe) {
    clearInterval(reprobe)
    reprobe = null
  }
}

export const getApiStatus = () => status

export function useApiStatus(): ApiStatus {
  return useSyncExternalStore(
    (cb) => {
      listeners.add(cb)
      return () => listeners.delete(cb)
    },
    () => status,
  )
}

// ------------------------------------------------------------------ requisições

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  body?: unknown
  query?: Record<string, string | number | undefined | null>
  signal?: AbortSignal
  /** Anexa o token da sessão (padrão: sim). */
  auth?: boolean
  /** Mantém a requisição viva ao sair da página (progresso ao fechar o player). */
  keepalive?: boolean
}

/** Chamada à API com `Authorization: Bearer <token>` da sessão. Lança ApiError ou OfflineError. */
export async function api<T>(path: string, opts: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, query, signal, auth = true, keepalive } = opts
  const qs = query
    ? Object.entries(query)
        .filter(([, v]) => v !== undefined && v !== null && v !== '')
        .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
        .join('&')
    : ''
  const token = auth ? sessionStore.get()?.token : undefined
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  const timeout = AbortSignal.timeout(TIMEOUT_MS)
  let res: Response
  try {
    res = await fetch(`${API_URL}${path}${qs ? `?${qs}` : ''}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
      keepalive,
    })
  } catch (e) {
    // Cancelamento pedido pelo chamador (troca de tela) não é "offline".
    if (signal?.aborted) throw e
    setStatus('offline')
    throw new OfflineError()
  }
  setStatus('online')
  if (!res.ok) {
    let detail = `Erro ${res.status}`
    try {
      const data = await res.json()
      if (typeof data?.detail === 'string') detail = data.detail
    } catch {
      // corpo sem JSON
    }
    throw new ApiError(res.status, detail)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

/** Dispara sem esperar (eventos, progresso): erros são ignorados. */
export function fireAndForget(path: string, opts: RequestOptions) {
  api(path, opts).catch(() => {})
}

/** Sessão de conta real (não convidado, com token): pode salvar progresso e favoritos na API. */
export const hasAccount = () => {
  const s = sessionStore.get()
  return !!s?.token && !s.guest
}
