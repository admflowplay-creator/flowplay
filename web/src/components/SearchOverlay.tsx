import { Search, X } from 'lucide-react'
import { useEffect, useMemo, useRef, useState } from 'react'
import { remember, toChannel, toMedia, type ApiCatalog, type ApiChannels } from '../api/adapters'
import { api } from '../api/client'
import { useNavigate } from 'react-router-dom'
import { channelGroups, claqueteTitles, providerOf } from '../data/catalog'
import { formatClock, kindLabel } from '../data/format'
import { programProgress, type VideoItem } from '../data/types'
import { findNext } from '../hooks/useSpatialNav'
import { Artwork } from './Artwork'
import { useOpenDetails } from './detailsContext'
import './SearchOverlay.css'

const norm = (s: string) => s.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase()

/** Sugestões de busca (gêneros e categorias de canais). */
const SUGGESTIONS = ['Ficção científica', 'Drama', 'Esportes', 'Notícias', 'Documentários', 'Max', 'Netflix', 'Globo']

interface Indexed {
  item: VideoItem
  /** Texto normalizado: nome + gênero/tags + plataforma (títulos) ou categoria + programa (canais). */
  haystack: string
  category?: string
}

interface Results {
  titles: VideoItem[]
  channels: { item: VideoItem; category?: string }[]
}

/**
 * Busca em tempo real (lupa da barra superior): GET /catalog?q= e GET /channels?q= (debounce de 300 ms),
 * com o índice local como fallback se a API não responder. Filmes e séries por nome, gênero ou plataforma,
 * e canais ao vivo por nome, categoria ou programa atual. ↓ sai do campo para os resultados,
 * as setas andam entre eles (D-pad) e ↑ na primeira fileira volta ao campo. Esc fecha.
 */
export function SearchOverlay({ onClose }: { onClose: () => void }) {
  const [q, setQ] = useState('')
  const inputRef = useRef<HTMLInputElement>(null)
  const bodyRef = useRef<HTMLDivElement>(null)
  const openDetails = useOpenDetails()
  const navigate = useNavigate()
  const now = Date.now()

  const index = useMemo(() => {
    const titles: Indexed[] = claqueteTitles.map((v) => ({
      item: v,
      haystack: norm([v.title, v.genre, ...(v.tags ?? []), providerOf(v)?.name, kindLabel(v)].filter(Boolean).join(' ')),
    }))
    const seen = new Set<string>()
    const channels: Indexed[] = []
    for (const g of channelGroups()) {
      if (g.id === 'favoritos') continue
      for (const c of g.channels) {
        if (seen.has(c.id)) continue
        seen.add(c.id)
        channels.push({
          item: c,
          category: g.name,
          haystack: norm([c.title, g.name, c.currentProgram?.title, c.currentProgram?.subtitle, 'ao vivo canal tv'].filter(Boolean).join(' ')),
        })
      }
    }
    return { titles, channels }
  }, [])

  const terms = norm(q.trim()).split(/\s+/).filter(Boolean)
  const termsKey = terms.join(' ')
  const [results, setResults] = useState<Results>({ titles: [], channels: [] })

  useEffect(() => {
    if (!termsKey) {
      setResults({ titles: [], channels: [] })
      return
    }
    const localResults = (): Results => {
      const matches = (x: Indexed) => termsKey.split(' ').every((t) => x.haystack.includes(t))
      return {
        titles: index.titles.filter(matches).slice(0, 18).map((x) => x.item),
        channels: index.channels.filter(matches).slice(0, 12).map((x) => ({ item: x.item, category: x.category })),
      }
    }
    const ctrl = new AbortController()
    const timer = setTimeout(() => {
      Promise.all([
        api<ApiCatalog>('/catalog', { query: { q: termsKey, limit: 18 }, signal: ctrl.signal }),
        api<ApiChannels>('/channels', { query: { q: termsKey }, signal: ctrl.signal }),
      ])
        .then(([cat, ch]) =>
          setResults({
            titles: remember(cat.items.map(toMedia)),
            channels: ch.channels.slice(0, 12).map((c) => ({ item: remember([toChannel(c)])[0], category: c.category_name })),
          }),
        )
        .catch(() => !ctrl.signal.aborted && setResults(localResults()))
    }, 300)
    return () => {
      clearTimeout(timer)
      ctrl.abort()
    }
  }, [termsKey, index])

  const { titles, channels } = results

  useEffect(() => {
    inputRef.current?.focus()
    const html = document.documentElement
    const prev = html.style.overflow
    html.style.overflow = 'hidden'
    return () => {
      html.style.overflow = prev
    }
  }, [])

  const openTitle = (v: VideoItem, el: HTMLElement) => {
    onClose()
    openDetails?.(v, el)
  }
  const openChannel = (v: VideoItem) => {
    onClose()
    navigate(`/canais?canal=${v.id}`)
  }

  const onKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Escape') {
      e.preventDefault()
      onClose()
      return
    }
    if (!['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) return
    const t = e.target as HTMLElement
    const body = bodyRef.current
    if (!body) return
    if (t === inputRef.current) {
      if (e.key !== 'ArrowDown') return
      const first = body.querySelector<HTMLElement>('.sr-tile, .sr-chip')
      if (first) {
        e.preventDefault()
        first.focus()
      }
      return
    }
    e.preventDefault()
    const next = findNext(t, e.key, body)
    if (next) {
      next.focus({ preventScroll: true })
      next.scrollIntoView({ block: 'nearest', inline: 'nearest' })
    } else if (e.key === 'ArrowUp') inputRef.current?.focus()
  }

  const empty = terms.length > 0 && titles.length === 0 && channels.length === 0

  return (
    <div className="so-scrim" onMouseDown={(e) => e.target === e.currentTarget && onClose()} onKeyDown={onKeyDown}>
      <div className="so-panel" role="dialog" aria-modal="true" aria-label="Buscar">
        <div className="so-field">
          <Search size={24} aria-hidden="true" />
          <input
            ref={inputRef}
            type="search"
            placeholder="Filmes, séries, canais, gêneros ou categorias"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label="Buscar"
            aria-controls="so-results"
          />
          {q && (
            <button className="so-clear" onClick={() => (setQ(''), inputRef.current?.focus())} aria-label="Limpar busca">
              Limpar
            </button>
          )}
          <button className="icon-btn" onClick={onClose} aria-label="Fechar busca">
            <X size={22} />
          </button>
        </div>

        <div className="so-body" id="so-results" ref={bodyRef} aria-live="polite">
          {!terms.length && (
            <section>
              <h2 className="so-head">Buscas populares</h2>
              <div className="so-chips">
                {SUGGESTIONS.map((s) => (
                  <button key={s} className="sr-chip" onClick={() => (setQ(s), inputRef.current?.focus())}>
                    {s}
                  </button>
                ))}
              </div>
            </section>
          )}

          {empty && <p className="so-empty">Nada encontrado para “{q.trim()}”. Tente outro nome, gênero ou categoria.</p>}

          {titles.length > 0 && (
            <section>
              <h2 className="so-head">
                Filmes &amp; Séries <span>{titles.length}</span>
              </h2>
              <div className="so-grid so-grid-titles">
                {titles.map((v) => (
                  <button key={v.id} className="sr-tile sr-title" onClick={(e) => openTitle(v, e.currentTarget)}>
                    <Artwork seed={v.id} url={v.posterUrl ?? v.backdropUrl} className="sr-art" />
                    <span className="sr-name">{v.title}</span>
                    <span className="sr-sub">
                      {[kindLabel(v), v.genre, providerOf(v)?.name].filter(Boolean).join(' • ')}
                    </span>
                  </button>
                ))}
              </div>
            </section>
          )}

          {channels.length > 0 && (
            <section>
              <h2 className="so-head">
                <span className="rail-live-dot" aria-hidden="true" />
                Canais ao vivo <span>{channels.length}</span>
              </h2>
              <div className="so-grid so-grid-channels">
                {channels.map(({ item: c, category }) => {
                  const p = c.currentProgram
                  return (
                    <button key={c.id} className="sr-tile sr-channel" onClick={() => openChannel(c)}>
                      <Artwork seed={c.id} url={c.backdropUrl} className="sr-art">
                        <span className="live-badge compact sr-live">Ao vivo</span>
                        {p && (
                          <span className="progress kinetic sr-progress">
                            <span style={{ width: `${programProgress(p, now) * 100}%` }} />
                          </span>
                        )}
                      </Artwork>
                      <span className="sr-name">
                        {c.title} <small>{String(c.channelNumber ?? '').padStart(3, '0')}</small>
                      </span>
                      <span className="sr-sub">
                        {p ? `${p.title} • até ${formatClock(p.endMs)}` : category}
                        {category ? ` • ${category}` : ''}
                      </span>
                    </button>
                  )
                })}
              </div>
            </section>
          )}
        </div>
      </div>
    </div>
  )
}
