import { ChevronLeft, ChevronRight, Play, Plus, RotateCcw, Volume2, VolumeX } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { providerOf } from '../data/catalog'
import { formatHoursMinutes, formatRating, lengthLabel } from '../data/format'
import { progressStore } from '../data/storage'
import type { VideoItem } from '../data/types'
import { Artwork } from './Artwork'
import { PreviewVideo } from './PreviewVideo'
import { playTarget } from './playTarget'
import './HeroCarousel.css'

const SLIDE_MS = 15_000
const PREVIEW_DELAY_MS = 1_500

interface Props {
  slides: VideoItem[]
  /** Pausa externa da rotação (ex.: modal de detalhes aberto). */
  paused?: boolean
  onDetails: (item: VideoItem, opener: HTMLElement) => void
}

/**
 * Hero em carrossel: crossfade a cada 15 s, pílulas com a barra de progresso do slide,
 * setas ‹ › e ←/→ (D-pad) quando o foco está no hero. A rotação pausa com o mouse em cima,
 * com o modal aberto, com o som ligado, com a aba oculta ou com o hero fora da tela.
 */
export function HeroCarousel({ slides, paused = false, onDetails }: Props) {
  const rootRef = useRef<HTMLElement>(null)
  const [index, setIndex] = useState(0)
  const [hover, setHover] = useState(false)
  const [focusWithin, setFocusWithin] = useState(false)
  const [muted, setMuted] = useState(true)
  const [previewOn, setPreviewOn] = useState(false)
  const [onScreen, setOnScreen] = useState(true)
  const [tabVisible, setTabVisible] = useState(!document.hidden)
  const slide = slides[index]
  const touchX = useRef<number | null>(null)

  const go = useCallback((dir: number) => setIndex((i) => (i + dir + slides.length) % slides.length), [slides.length])
  /** Botão do hero que tinha o foco quando ←/→ trocou o destaque (o conteúdo é recriado a cada slide). */
  const refocus = useRef<number | null>(null)
  useEffect(() => {
    if (refocus.current == null) return
    rootRef.current?.querySelectorAll<HTMLElement>('.hero-actions a, .hero-actions button')[refocus.current]?.focus({ preventScroll: true })
    refocus.current = null
  }, [index])

  useEffect(() => {
    const io = new IntersectionObserver(([e]) => setOnScreen(e.isIntersecting), { threshold: 0.35 })
    io.observe(rootRef.current!)
    const onVis = () => setTabVisible(!document.hidden)
    document.addEventListener('visibilitychange', onVis)
    return () => {
      io.disconnect()
      document.removeEventListener('visibilitychange', onVis)
    }
  }, [])

  const rotationPaused = paused || hover || focusWithin || !muted || !onScreen || !tabVisible
  // A prévia só roda com o hero visível e sem modal por cima.
  const previewActive = onScreen && tabVisible && !paused

  const saved = progressStore.get(slide.id)
  const provider = providerOf(slide)

  return (
    <section
      ref={rootRef}
      id="inicio"
      className="hero hero-carousel"
      aria-roledescription="carrossel"
      aria-label="Em alta, mais bem avaliados e recentes"
      onTouchStart={(e) => (touchX.current = e.touches[0].clientX)}
      onTouchEnd={(e) => {
        // Deslizar para os lados troca o destaque no celular.
        if (touchX.current == null) return
        const dx = e.changedTouches[0].clientX - touchX.current
        touchX.current = null
        if (Math.abs(dx) > 50) go(dx < 0 ? 1 : -1)
      }}
      onMouseEnter={() => setHover(true)}
      onMouseLeave={() => setHover(false)}
      // Só o foco de teclado/D-pad pausa a rotação (clique com mouse não deixa o hero "preso").
      onFocus={(e) => setFocusWithin((e.target as HTMLElement).matches(':focus-visible'))}
      onBlur={(e) => !e.currentTarget.contains(e.relatedTarget as Node) && setFocusWithin(false)}
      onKeyDown={(e) => {
        const t = e.target as HTMLElement
        if (t.tagName === 'INPUT' || (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight')) return
        const dir = e.key === 'ArrowRight' ? 1 : -1
        // Nos botões do hero, ←/→ andam entre eles; nas pontas, trocam o destaque mantendo o foco no mesmo botão.
        const actions = t.closest('.hero-actions')
        const btns = actions ? [...actions.querySelectorAll<HTMLElement>('a, button')] : []
        const i = btns.indexOf(t)
        e.preventDefault()
        if (btns[i + dir]) {
          btns[i + dir].focus()
          return
        }
        if (i >= 0) refocus.current = Math.min(i, 1)
        go(dir)
      }}
    >
      {/* Camadas de arte: crossfade por opacidade; só o slide ativo carrega a prévia. */}
      <div className="hc-stage" aria-hidden="true">
        {slides.map((s, i) => (
          <div key={s.id} className={`hc-layer ${i === index ? 'is-active' : ''}`}>
            <Artwork seed={s.id} url={s.backdropUrl} className="hero-art" focus="70% 50%" eager={i === 0} />
            {i === index && (
              <PreviewVideo
                url={s.previewUrl}
                active={previewActive}
                muted={muted}
                delayMs={PREVIEW_DELAY_MS}
                className="hc-preview"
                onPlayingChange={setPreviewOn}
              />
            )}
          </div>
        ))}
      </div>

      <div className="hero-content" key={slide.id} aria-live={rotationPaused ? 'polite' : 'off'}>
        {slide.badge && <span className={`hc-badge ${badgeTone(slide.badge)}`}>{slide.badge}</span>}
        <h1 id="hero-title" className="display hero-title">
          {slide.title}
        </h1>
        <p className="hero-meta">
          {heroMeta(slide).map((m, i) => (
            <span key={i} className={m.startsWith('★') ? 'hc-rating' : undefined}>
              {m}
            </span>
          ))}
          {provider && <span className="hc-provider">em {provider.name}</span>}
        </p>
        <p className="hero-desc">{slide.description}</p>
        <div className="hero-actions">
          <Link to={`/assistir/${playTarget(slide)}`} className="btn btn-primary" data-nav-entry>
            <Play size={20} fill="currentColor" />
            {saved ? `Continuar (${formatHoursMinutes(saved.positionMs)})` : 'Assistir'}
          </Link>
          <button type="button" className="btn btn-glass gborder" onClick={(e) => onDetails(slide, e.currentTarget)}>
            <Plus size={20} /> Detalhes
          </button>
          {saved && (
            <Link to={`/assistir/${slide.id}?inicio=1`} className="btn btn-glass gborder">
              <RotateCcw size={18} /> Do início
            </Link>
          )}
        </div>
      </div>

      <button className="hc-arrow left" onClick={() => go(-1)} aria-label="Destaque anterior" tabIndex={-1}>
        <ChevronLeft size={34} />
      </button>
      <button className="hc-arrow right" onClick={() => go(1)} aria-label="Próximo destaque" tabIndex={-1}>
        <ChevronRight size={34} />
      </button>

      <div className="hc-pills" role="group" aria-label="Escolher destaque">
        {slides.map((s, i) => (
          <button
            key={s.id}
            className={`hc-pill ${i === index ? 'is-active' : ''}`}
            onClick={() => setIndex(i)}
            aria-label={`${i + 1} de ${slides.length}: ${s.title}`}
            aria-current={i === index}
          >
            {i === index && (
              // A própria animação da barra é o relógio do slide: pausou a barra, pausou a rotação.
              <span
                key={`${s.id}-${index}`}
                className="hc-pill-fill"
                style={{ animationDuration: `${SLIDE_MS}ms`, animationPlayState: rotationPaused ? 'paused' : 'running' }}
                onAnimationEnd={() => go(1)}
              />
            )}
          </button>
        ))}
      </div>

      {slide.previewUrl && (
        <button
          className={`hc-sound ${previewOn ? 'is-ready' : ''}`}
          onClick={() => setMuted((m) => !m)}
          aria-label={muted ? 'Ativar som da prévia' : 'Silenciar prévia'}
          aria-pressed={!muted}
        >
          {muted ? <VolumeX size={20} /> : <Volume2 size={20} />}
        </button>
      )}
    </section>
  )
}

function heroMeta(v: VideoItem): string[] {
  const parts: string[] = []
  if (v.year) parts.push(String(v.year))
  if (v.rating) parts.push(`★ ${formatRating(v.rating)}`)
  if (v.qualityBadges?.length) parts.push(v.qualityBadges.join(' '))
  parts.push(...lengthLabel(v))
  if (v.ageRating) parts.push(`${v.ageRating}+`)
  return parts
}

const badgeTone = (b: string) => (b.includes('EM ALTA') ? 'hot' : b.includes('★') ? 'top' : 'new')
