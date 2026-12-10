import { Check, Maximize, Minimize, Pause, Play, SkipBack, Volume2, VolumeX } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { adClickUrl, pauseAdManager } from '../data/ads'
import { DEMO_SUBTITLES } from '../data/catalog'
import { formatClock } from '../data/format'
import { programProgress, type PauseAd, type VideoItem } from '../data/types'
import { PauseAdOverlay } from '../pages/PauseAdOverlay'
import { Artwork } from './Artwork'
import './LivePlayer.css'

const channelNo = (n?: number) => (n == null ? '' : `Canal ${String(n).padStart(3, '0')}`)

/**
 * Player ao vivo do topo da aba Canais (~45% da tela): a transmissão do canal selecionado
 * (foto do canal enquanto carrega), selo AO VIVO, programa atual com horário e progresso,
 * "A seguir" e as ações Tela Cheia, Áudio / Legendas e Assistir do início.
 * Pausar abre o Pause Ad imersivo: o container ocupa a tela toda e o próprio <video>
 * encolhe para o mini-player (sem remontar o vídeo nem o hls.js).
 */
export function LivePlayer({ channel, now }: { channel: VideoItem; now: number }) {
  const rootRef = useRef<HTMLElement>(null)
  const videoRef = useRef<HTMLVideoElement>(null)
  const [playing, setPlaying] = useState(false)
  const [ready, setReady] = useState(false)
  const [muted, setMuted] = useState(true)
  const [captions, setCaptions] = useState(false)
  const [fullscreen, setFullscreen] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  const [ad, setAd] = useState<PauseAd | null>(null)
  const p = channel.currentProgram!
  const next = channel.nextProgram

  // Carrega o stream do canal (hls.js só é baixado quando este player aparece).
  useEffect(() => {
    const video = videoRef.current!
    let hls: { destroy(): void } | null = null
    let cancelled = false
    setReady(false)
    setAd(null)
    // Stream de demonstração é VOD: entra "no meio" (pula a abertura) conforme o programa avança.
    const elapsedS = Math.max(0, (Date.now() - (channel.currentProgram?.startMs ?? Date.now())) / 1000)
    const offset = 90 + (elapsedS % 540)
    const start = () => video.play().catch(() => setPlaying(false))
    if (video.canPlayType('application/vnd.apple.mpegurl')) {
      video.src = channel.streamUrl
      video.addEventListener('loadedmetadata', () => { video.currentTime = offset }, { once: true })
      start()
    } else {
      import('hls.js').then(({ default: Hls }) => {
        if (cancelled || !Hls.isSupported()) return
        const h = new Hls({ capLevelToPlayerSize: true, startPosition: offset })
        h.loadSource(channel.streamUrl)
        h.attachMedia(video)
        h.on(Hls.Events.MANIFEST_PARSED, start)
        hls = h
      })
    }
    return () => {
      cancelled = true
      hls?.destroy()
      video.removeAttribute('src')
    }
  }, [channel.id, channel.streamUrl])

  // Fora da tela, a prévia pausa (economiza banda); ao voltar, retoma se estava tocando.
  useEffect(() => {
    const root = rootRef.current!
    const video = videoRef.current!
    let wasPlaying = false
    const io = new IntersectionObserver(([e]) => {
      if (!e.isIntersecting && !video.paused) {
        wasPlaying = true
        video.pause()
      } else if (e.isIntersecting && wasPlaying) {
        wasPlaying = false
        video.play().catch(() => {})
      }
    }, { threshold: 0.2 })
    io.observe(root)
    return () => io.disconnect()
  }, [])

  useEffect(() => {
    const v = videoRef.current!
    const sync = () => {
      setPlaying(!v.paused)
      setMuted(v.muted || v.volume === 0)
    }
    const onPlaying = () => setReady(true)
    const evs = ['play', 'pause', 'volumechange'] as const
    evs.forEach((e) => v.addEventListener(e, sync))
    v.addEventListener('playing', onPlaying)
    const onFs = () => setFullscreen(document.fullscreenElement === rootRef.current)
    document.addEventListener('fullscreenchange', onFs)
    return () => {
      evs.forEach((e) => v.removeEventListener(e, sync))
      v.removeEventListener('playing', onPlaying)
      document.removeEventListener('fullscreenchange', onFs)
    }
  }, [])

  useEffect(() => {
    const track = videoRef.current?.textTracks[0]
    if (track) track.mode = captions ? 'showing' : 'hidden'
  }, [captions, channel.id])

  const v = () => videoRef.current!

  /** Pausa do usuário: entra o Pause Ad (respeitando o limite por hora do PauseAdManager). */
  const userPause = useCallback(() => {
    videoRef.current?.pause()
    setMenuOpen(false)
    pauseAdManager.request(channel.id).then((next) => {
      if (next && videoRef.current?.paused) setAd(next)
    })
  }, [channel.id])

  const resume = useCallback(() => {
    if (ad) pauseAdManager.track(ad, 'resume_from_player', channel.id)
    setAd(null)
    videoRef.current?.play().catch(() => {})
  }, [ad, channel.id])

  const closeAd = useCallback(() => {
    if (ad) pauseAdManager.track(ad, 'close', channel.id)
    setAd(null)
  }, [ad, channel.id])

  const togglePlay = () => (v().paused ? resume() : userPause())
  const setSound = (on: boolean) => {
    v().muted = !on
    if (on && v().volume === 0) v().volume = 0.8
  }
  const toggleFullscreen = (e: React.MouseEvent<HTMLButtonElement>) => {
    e.currentTarget.blur()
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    else rootRef.current?.requestFullscreen?.().catch(() => {})
  }

  // Pause Ad aberto: trava a rolagem da página e Esc fecha o anúncio.
  useEffect(() => {
    if (!ad) return
    const html = document.documentElement
    const prev = html.style.overflow
    html.style.overflow = 'hidden'
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault()
        closeAd()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => {
      html.style.overflow = prev
      document.removeEventListener('keydown', onKey)
    }
  }, [ad, closeAd])

  return (
    <section
      ref={rootRef}
      id="agora"
      className={`live-player anchor ${ready ? 'is-ready' : ''} ${ad ? 'ad-open' : ''}`}
      aria-labelledby="live-title"
    >
      <Artwork key={`poster-${channel.id}`} seed={channel.id} url={channel.backdropUrl} className="lp-poster" eager />
      <video ref={videoRef} className="lp-video" muted playsInline loop crossOrigin="anonymous" aria-hidden="true">
        <track kind="subtitles" srcLang="pt-BR" label="Português (demonstração)" src={DEMO_SUBTITLES} />
      </video>
      <div className="lp-scrim" aria-hidden="true" />

      <div className="lp-info" key={`info-${channel.id}`} inert={ad ? true : undefined}>
        <p className="live-header-line">
          <span className="live-badge">Ao vivo</span>
          <span>
            {channel.title.toLocaleUpperCase('pt-BR')} • {channelNo(channel.channelNumber)}
          </span>
        </p>
        <h1 id="live-title" className="display live-title">
          {p.title} • Ao Vivo
        </h1>
        <div className="live-timeline">
          <span>
            {formatClock(p.startMs)} – {formatClock(p.endMs)}
          </span>
          <div className="progress kinetic">
            <span style={{ width: `${programProgress(p, now) * 100}%` }} />
          </div>
        </div>
        {next && next.title !== 'A seguir' && (
          <p className="live-next">
            A seguir: <strong>{next.title}</strong> – {formatClock(next.startMs)}
          </p>
        )}
        <div className="lp-actions">
          <button type="button" className="lp-round" onClick={togglePlay} aria-label={playing ? 'Pausar' : 'Reproduzir'} data-nav-entry>
            {playing ? <Pause size={20} fill="currentColor" /> : <Play size={20} fill="currentColor" />}
          </button>
          <button type="button" className="btn btn-glass gborder btn-sm" onClick={toggleFullscreen}>
            {fullscreen ? <Minimize size={18} /> : <Maximize size={18} />}
            {fullscreen ? 'Sair da tela cheia' : 'Tela Cheia'}
          </button>
          <div className="lp-av-wrap">
            <button
              type="button"
              className={`btn btn-glass gborder btn-sm ${menuOpen ? 'is-on' : ''}`}
              aria-haspopup="menu"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((o) => !o)}
            >
              {muted ? <VolumeX size={18} /> : <Volume2 size={18} />} Áudio / Legendas
            </button>
            {menuOpen && (
              <LiveAvMenu muted={muted} captions={captions} onSound={setSound} onCaptions={setCaptions} onClose={() => setMenuOpen(false)} />
            )}
          </div>
          <Link to={`/assistir/${channel.id}?inicio=1`} className="btn btn-glass gborder btn-sm">
            <SkipBack size={18} fill="currentColor" /> Assistir do início
          </Link>
        </div>
      </div>

      {ad && (
        <PauseAdOverlay
          key={ad.id}
          ad={ad}
          item={channel}
          positionMs={0}
          onClose={closeAd}
          onResume={resume}
          onPartnerClick={() => {
            pauseAdManager.track(ad, 'partner_click', channel.id)
            window.open(adClickUrl(ad), '_blank', 'noopener')
          }}
        />
      )}
    </section>
  )
}

/** Menu de Áudio / Legendas do player ao vivo (o stream de demonstração tem uma faixa de áudio). */
function LiveAvMenu({
  muted,
  captions,
  onSound,
  onCaptions,
  onClose,
}: {
  muted: boolean
  captions: boolean
  onSound: (on: boolean) => void
  onCaptions: (on: boolean) => void
  onClose: () => void
}) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    ref.current?.querySelector<HTMLButtonElement>('[aria-checked="true"]')?.focus()
    const onDown = (e: PointerEvent) => {
      if (!ref.current?.parentElement?.contains(e.target as Node)) onClose()
    }
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    document.addEventListener('pointerdown', onDown)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [onClose])

  const item = (label: string, checked: boolean, onSelect: () => void) => (
    <button key={label} type="button" role="menuitemradio" aria-checked={checked} className="lp-av-item" onClick={onSelect}>
      <Check size={16} className="lp-av-check" />
      {label}
    </button>
  )

  return (
    <div className="lp-av-menu" role="menu" aria-label="Áudio e legendas" ref={ref}>
      <div className="lp-av-col">
        <p className="lp-av-head">Áudio</p>
        {item('Português (original)', !muted, () => onSound(true))}
        {item('Sem som', muted, () => onSound(false))}
      </div>
      <div className="lp-av-col">
        <p className="lp-av-head">Legendas</p>
        {item('Desligadas', !captions, () => onCaptions(false))}
        {item('Português', captions, () => onCaptions(true))}
      </div>
    </div>
  )
}
