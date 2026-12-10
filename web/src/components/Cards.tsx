import { toggleFavorite } from '../api/services'
import { Check, ChevronDown, Play, Plus, Star } from 'lucide-react'
import { useEffect, useRef, useState, type Ref } from 'react'
import { createPortal } from 'react-dom'
import { Link } from 'react-router-dom'
import { continueWatchingLine, formatClock, formatRating, kindLabel, lengthLabel } from '../data/format'
import { favoritesStore, myListStore } from '../data/storage'
import { useStorageVersion } from '../hooks/hooks'
import { useCanHover, useOpenDetails } from './detailsContext'
import { playTarget } from './playTarget'
import { PreviewVideo } from './PreviewVideo'
import { progressFraction, programProgress, type VideoItem } from '../data/types'
import { Artwork } from './Artwork'
import './Cards.css'

/** Card 16:9 de "Continuar Assistindo": imagem + progresso + tempo restante. */
export function ContinueCard({ item }: { item: VideoItem }) {
  return (
    <Link to={`/assistir/${item.id}`} className="card card-wide" aria-label={`Continuar ${item.title}`}>
      <Artwork seed={item.id} url={item.backdropUrl ?? item.posterUrl} className="card-art has-scrim">
        <span className="card-play" aria-hidden="true">
          <Play size={22} fill="currentColor" />
        </span>
        <span className="card-art-title">{item.title}</span>
        <div className="progress card-progress">
          <span style={{ width: `${progressFraction(item) * 100}%` }} />
        </div>
      </Artwork>
      <div className="card-meta">
        <span className="card-title">{item.subtitle ? `${item.subtitle} • ${item.title}` : item.title}</span>
        <span className="card-sub">{continueWatchingLine(item)}</span>
      </div>
    </Link>
  )
}

/** Pôster 2:3 (Filmes, Séries, Minha Lista) com prévia expandida após 650 ms de hover/foco. */
export function PosterCard({ item }: { item: VideoItem }) {
  const kind = kindLabel(item)
  const openDetails = useOpenDetails()
  const canHover = useCanHover()
  const ref = useRef<HTMLAnchorElement>(null)
  const popRef = useRef<HTMLDivElement>(null)
  const openTimer = useRef<number>(0)
  const closeTimer = useRef<number>(0)
  const lastPointer = useRef('mouse')
  const [rect, setRect] = useState<DOMRect | null>(null)

  const schedule = () => {
    window.clearTimeout(closeTimer.current)
    window.clearTimeout(openTimer.current)
    openTimer.current = window.setTimeout(() => ref.current && setRect(ref.current.getBoundingClientRect()), EXPAND_DELAY_MS)
  }
  const cancel = (delay = 140) => {
    window.clearTimeout(openTimer.current)
    window.clearTimeout(closeTimer.current)
    closeTimer.current = window.setTimeout(() => setRect(null), delay)
  }
  const keep = () => window.clearTimeout(closeTimer.current)

  // Rolagem (página ou fileira) ou redimensionamento fecham a prévia: ela é posicionada pela tela.
  useEffect(() => {
    if (!rect) return
    const close = () => cancel(0)
    window.addEventListener('scroll', close, { capture: true, passive: true })
    window.addEventListener('resize', close)
    return () => {
      window.removeEventListener('scroll', close, { capture: true })
      window.removeEventListener('resize', close)
    }
  }, [rect])

  useEffect(() => () => {
    window.clearTimeout(openTimer.current)
    window.clearTimeout(closeTimer.current)
  }, [])

  const details = () => {
    cancel(0)
    openDetails?.(item, ref.current)
  }

  return (
    <>
      <Link
        ref={ref}
        to={`/assistir/${playTarget(item)}`}
        className={`card card-poster ${rect ? 'is-expanded' : ''}`}
        aria-label={`${kind}: ${item.title}`}
        onPointerDown={(e) => (lastPointer.current = e.pointerType)}
        onPointerEnter={(e) => canHover && e.pointerType === 'mouse' && schedule()}
        onPointerLeave={(e) => e.pointerType === 'mouse' && cancel()}
        onFocus={(e) => e.currentTarget.matches(':focus-visible') && schedule()}
        onBlur={(e) => !popRef.current?.contains(e.relatedTarget as Node) && cancel(0)}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown' && rect) {
            e.preventDefault()
            popRef.current?.querySelector<HTMLElement>('a,button')?.focus()
          }
        }}
        onClick={(e) => {
          // Toque: sem hover expansivo, abre direto o modal de detalhes.
          if (lastPointer.current === 'touch' && openDetails) {
            e.preventDefault()
            details()
          }
        }}
      >
        <Artwork seed={item.id} url={item.posterUrl ?? item.backdropUrl} className="card-art has-scrim">
          <span className="card-poster-title">{item.title}</span>
          <span className="pill-badge glass-badge card-corner">{kind}</span>
        </Artwork>
      </Link>
      {rect &&
        createPortal(
          <CardPop
            ref={popRef}
            item={item}
            rect={rect}
            onEnter={keep}
            onLeave={() => cancel()}
            onDetails={details}
            onBack={() => ref.current?.focus()}
            onBlurOut={() => cancel(0)}
          />,
          document.body,
        )}
    </>
  )
}

const EXPAND_DELAY_MS = 650
const EXPAND_SCALE = 1.15

interface PopProps {
  item: VideoItem
  rect: DOMRect
  onEnter: () => void
  onLeave: () => void
  onDetails: () => void
  onBack: () => void
  onBlurOut: () => void
  ref: Ref<HTMLDivElement>
}

/** Card expandido: mini-prévia sem som, ações rápidas e metadados compactos. */
function CardPop({ item, rect, onEnter, onLeave, onDetails, onBack, onBlurOut, ref }: PopProps) {
  useStorageVersion()
  const inList = myListStore.has(item.id)
  const width = Math.max(rect.width * EXPAND_SCALE, 260)
  const left = Math.min(Math.max(rect.left + rect.width / 2 - width / 2, 12), window.innerWidth - width - 12)
  const top = Math.max(rect.top - rect.height * ((EXPAND_SCALE - 1) / 2), 8)
  const meta = [kindLabel(item), item.ageRating && `${item.ageRating}+`, ...lengthLabel(item)].filter(Boolean)
  return (
    <div
      ref={ref}
      className="card-pop"
      style={{ left: left + window.scrollX, top: top + window.scrollY, width, ['--from' as string]: String(rect.width / width) }}
      onPointerEnter={onEnter}
      onPointerLeave={onLeave}
      onBlur={(e) => !e.currentTarget.contains(e.relatedTarget as Node) && onBlurOut()}
      onKeyDown={(e) => {
        if (e.key === 'Escape' || e.key === 'ArrowUp') {
          e.preventDefault()
          onBack()
        }
      }}
      role="group"
      aria-label={`Prévia: ${item.title}`}
    >
      <div className="card-pop-media">
        <Artwork seed={item.id} url={item.backdropUrl ?? item.posterUrl} className="card-pop-art" focus="50% 35%" eager />
        <PreviewVideo url={item.previewUrl} active delayMs={250} />
        <span className="card-pop-title">{item.title}</span>
      </div>
      <div className="card-pop-body">
        <div className="card-pop-actions">
          <Link to={`/assistir/${playTarget(item)}`} className="pop-btn pop-play" aria-label={`Assistir ${item.title}`}>
            <Play size={18} fill="currentColor" />
          </Link>
          <button
            type="button"
            className={`pop-btn ${inList ? 'is-on' : ''}`}
            onClick={() => myListStore.toggle(item.id)}
            aria-label={inList ? 'Remover de Minha Lista' : 'Adicionar a Minha Lista'}
            aria-pressed={inList}
            title={inList ? 'Remover de Minha Lista' : 'Adicionar a Minha Lista'}
          >
            {inList ? <Check size={18} /> : <Plus size={18} />}
          </button>
          <button type="button" className="pop-btn pop-more" onClick={onDetails} aria-label="Mais detalhes" title="Mais detalhes">
            <ChevronDown size={20} />
          </button>
        </div>
        <p className="card-pop-meta">
          {item.rating != null && <span className="pop-rating">★ {formatRating(item.rating)}</span>}
          {meta.map((m) => (
            <span key={m as string}>{m}</span>
          ))}
        </p>
        {item.tags && (
          <p className="card-pop-tags">
            {item.tags.slice(0, 3).map((t) => (
              <span key={t}>{t}</span>
            ))}
          </p>
        )}
      </div>
    </div>
  )
}

/** "Logo" tipográfico do canal. Troque pelas marcas oficiais quando houver licença dos canais. */
export function ChannelLogo({ item, size = 'm' }: { item: VideoItem; size?: 's' | 'm' }) {
  return (
    <span className={`channel-logo ${size}`} aria-hidden="true">
      <b>{item.title.replace(/\s+HD$/i, '')}</b>
      {item.channelNumber != null && <small>{String(item.channelNumber).padStart(3, '0')}</small>}
    </span>
  )
}

interface ChannelCardProps {
  item: VideoItem
  now: number
  /** Canal tocando no player do topo: ganha o selo "Você está assistindo". */
  watching?: boolean
  /** Se informado, o clique troca o canal do player do topo em vez de abrir o player cheio. */
  onSelect?: (item: VideoItem) => void
}

/** Card 16:9 de canal ao vivo: thumbnail da transmissão, logo, selo de status e barra da grade. */
export function ChannelCard({ item, now, watching, onSelect }: ChannelCardProps) {
  const p = item.currentProgram
  const fav = favoritesStore.ids().includes(item.id)
  const label = `${item.title}: ${p?.title ?? ''}, ${watching ? 'você está assistindo' : 'ao vivo'}`
  const body = (
    <>
      <Artwork seed={item.id} url={item.backdropUrl} className="card-art has-scrim">
        <span className="card-corner">
          {watching ? (
            <span className="watching-badge">
              <span className="eq" aria-hidden="true">
                <i />
                <i />
                <i />
              </span>
              Você está assistindo
            </span>
          ) : (
            <span className="live-badge compact">Ao vivo</span>
          )}
        </span>
        <span className="channel-logo-slot">
          <ChannelLogo item={item} />
        </span>
        {item.isFreeSignal && <span className="pill-badge free-badge">Sinal aberto</span>}
        {p && (
          <div className="progress kinetic card-progress">
            <span style={{ width: `${programProgress(p, now) * 100}%` }} />
          </div>
        )}
      </Artwork>
      <div className="card-meta">
        <span className="card-title">{p?.title ?? item.title}</span>
        {p && (
          <span className="card-sub">
            {formatClock(p.startMs)} – {formatClock(p.endMs)}
            {p.subtitle && p.subtitle !== item.title ? ` • ${p.subtitle}` : ''}
          </span>
        )}
      </div>
    </>
  )
  return (
    <div className={`card card-wide channel-card ${watching ? 'is-watching' : ''}`}>
      {onSelect ? (
        <button type="button" className="card-link" onClick={() => onSelect(item)} aria-label={label} aria-current={watching || undefined}>
          {body}
        </button>
      ) : (
        <Link to={`/assistir/${item.id}`} className="card-link" aria-label={label}>
          {body}
        </Link>
      )}
      <button
        className={`fav-btn ${fav ? 'on' : ''}`}
        data-nav-skip
        onClick={() => toggleFavorite(item.id)}
        aria-pressed={fav}
        aria-label={fav ? `Remover ${item.title} dos favoritos` : `Adicionar ${item.title} aos favoritos`}
        title={fav ? 'Remover dos favoritos' : 'Adicionar aos favoritos'}
      >
        <Star size={16} fill={fav ? 'currentColor' : 'none'} />
      </button>
    </div>
  )
}
