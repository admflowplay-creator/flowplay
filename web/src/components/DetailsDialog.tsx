import { Check, ChevronDown, Play, Plus, Volume2, VolumeX, X } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { providerOf } from '../data/catalog'
import { formatHoursMinutes, formatRuntime, metadataLine } from '../data/format'
import { myListStore, progressStore } from '../data/storage'
import type { VideoItem } from '../data/types'
import { useStorageVersion } from '../hooks/hooks'
import { Artwork } from './Artwork'
import { playTarget } from './playTarget'
import { PreviewVideo } from './PreviewVideo'
import './DetailsDialog.css'

interface Props {
  item: VideoItem
  onClose: () => void
  /** Elemento que recebe o foco ao fechar (o card ou o botão que abriu). */
  returnFocus?: HTMLElement | null
}

/**
 * Modal de detalhes sobre a própria Home (sem trocar de rota). A rolagem da página fica
 * travada enquanto está aberto e volta exatamente ao mesmo ponto ao fechar (✕, clique fora ou Esc).
 * Séries ganham seletor de temporada e a lista de episódios, cada um tocável direto.
 */
export function DetailsDialog({ item, onClose, returnFocus }: Props) {
  useStorageVersion()
  const playRef = useRef<HTMLAnchorElement>(null)
  const titleId = useId()
  const [season, setSeason] = useState(item.seasons?.[0]?.number ?? 1)
  const [muted, setMuted] = useState(true)
  const inList = myListStore.has(item.id)
  const provider = providerOf(item)
  const episodes = item.seasons?.find((s) => s.number === season)?.episodes ?? []
  const target = playTarget(item)
  const targetLabel = target !== item.id ? episodeLabel(target) : null

  useEffect(() => {
    const opener = returnFocus ?? (document.activeElement as HTMLElement | null)
    playRef.current?.focus({ preventScroll: true })
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault()
        onClose()
      }
    }
    document.addEventListener('keydown', onKey)
    // Trava a rolagem sem perder a posição (compensa a barra de rolagem para não "pular").
    const scrollY = window.scrollY
    const gap = window.innerWidth - document.documentElement.clientWidth
    document.body.style.overflow = 'hidden'
    document.body.style.paddingRight = gap ? `${gap}px` : ''
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = ''
      document.body.style.paddingRight = ''
      window.scrollTo({ top: scrollY })
      opener?.focus({ preventScroll: true })
    }
  }, [onClose, returnFocus])

  return (
    <div className="details-scrim" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="details" role="dialog" aria-modal="true" aria-labelledby={titleId}>
        <div className="details-art">
          <Artwork seed={item.id} url={item.backdropUrl ?? item.posterUrl} className="details-art-img" focus="60% 40%" eager />
          <PreviewVideo url={item.previewUrl} active delayMs={900} muted={muted} />
          <div className="details-art-scrim" />
          <button className="icon-btn details-close" onClick={onClose} aria-label="Fechar detalhes">
            <X size={22} />
          </button>
          {item.previewUrl && (
            <button className="icon-btn details-sound" onClick={() => setMuted((m) => !m)} aria-label={muted ? 'Ativar som da prévia' : 'Silenciar prévia'}>
              {muted ? <VolumeX size={20} /> : <Volume2 size={20} />}
            </button>
          )}
        </div>

        <div className="details-body">
          {item.badge && <span className="details-badge">{item.badge}</span>}
          <h2 id={titleId} className="display details-title">
            {item.title}
          </h2>
          <div className="hero-actions details-actions">
            <Link ref={playRef} to={`/assistir/${target}`} className="btn btn-primary">
              <Play size={20} fill="currentColor" /> {targetLabel ? `Assistir ${targetLabel}` : 'Assistir'}
            </Link>
            <button
              type="button"
              className={`btn btn-glass gborder ${inList ? 'is-on' : ''}`}
              onClick={() => myListStore.toggle(item.id)}
              aria-pressed={inList}
            >
              {inList ? <Check size={20} /> : <Plus size={20} />} Minha Lista
            </button>
          </div>

          <div className="details-grid">
            <div>
              <p className="details-meta">{metadataLine(item)}</p>
              {item.description && <p className="details-desc">{item.description}</p>}
            </div>
            <dl className="details-facts">
              {item.cast?.length ? (
                <>
                  <dt>Elenco</dt>
                  <dd>{item.cast.join(', ')}</dd>
                </>
              ) : null}
              {item.tags?.length ? (
                <>
                  <dt>Gêneros</dt>
                  <dd>{item.tags.join(', ')}</dd>
                </>
              ) : null}
              {provider && (
                <>
                  <dt>Disponível em</dt>
                  <dd>{provider.name}</dd>
                </>
              )}
            </dl>
          </div>

          {item.seasons?.length ? (
            <section className="episodes" aria-label="Episódios">
              <div className="episodes-head">
                <h3>Episódios</h3>
                <label className="season-select">
                  <span className="sr-only">Temporada</span>
                  <select value={season} onChange={(e) => setSeason(Number(e.target.value))}>
                    {item.seasons.map((s) => (
                      <option key={s.number} value={s.number}>
                        Temporada {s.number}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={18} aria-hidden="true" />
                </label>
              </div>
              <ol className="episode-list">
                {episodes.map((e) => {
                  const p = progressStore.get(e.id)
                  return (
                    <li key={e.id}>
                      <Link to={`/assistir/${e.id}`} className="episode">
                        <span className="episode-num">{e.number}</span>
                        <span className="episode-thumb">
                          <Artwork seed={e.id} url={e.thumbUrl} className="episode-art" />
                          <span className="episode-play" aria-hidden="true">
                            <Play size={18} fill="currentColor" />
                          </span>
                          {p && (
                            <span className="progress episode-progress">
                              <span style={{ width: `${Math.min(1, p.positionMs / p.durationMs) * 100}%` }} />
                            </span>
                          )}
                        </span>
                        <span className="episode-text">
                          <span className="episode-title">
                            <b>{e.title}</b>
                            <small>{p ? `${formatHoursMinutes(p.positionMs)} de ${formatRuntime(e.durationMs)}` : formatRuntime(e.durationMs)}</small>
                          </span>
                          <span className="episode-syn">{e.synopsis}</span>
                        </span>
                      </Link>
                    </li>
                  )
                })}
              </ol>
            </section>
          ) : null}
        </div>
      </div>
    </div>
  )
}

/** "T1:E3" a partir do id do episódio ("rauls-t1e3"). */
function episodeLabel(id: string) {
  const m = /-t(\d+)e(\d+)$/.exec(id)
  return m ? `T${m[1]}:E${m[2]}` : null
}
