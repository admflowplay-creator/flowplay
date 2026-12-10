import Hls from 'hls.js'
import { ArrowLeft, Check, Maximize, Minimize, Pause, Play, RotateCcw, RotateCw, Subtitles, Volume2, VolumeX } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { resolveItem, syncProgress } from '../api/services'
import { adClickUrl, pauseAdManager } from '../data/ads'
import { DEMO_SUBTITLES, findById } from '../data/catalog'
import { formatTimecode, liveHeaderLine } from '../data/format'
import { progressStore } from '../data/storage'
import { isLive, type PauseAd, type VideoItem } from '../data/types'
import { Artwork } from '../components/Artwork'
import { Watermark } from '../components/Brand'
import { PauseAdOverlay } from './PauseAdOverlay'
import './Watch.css'

export function Watch() {
  const { id = '' } = useParams()
  const [item, setItem] = useState<VideoItem | null | undefined>(() => findById(id))
  // Título que não está em memória (ex.: importado por M3U, link direto): pergunta à API.
  useEffect(() => {
    let alive = true
    const known = findById(id)
    if (known) setItem(known)
    else {
      setItem(undefined)
      resolveItem(id).then((v) => alive && setItem(v ?? null))
    }
    return () => {
      alive = false
    }
  }, [id])
  if (item === undefined) return <div className="route-loading" aria-busy="true" />
  if (!item) {
    return (
      <div className="watch-missing">
        <h1>Conteúdo não encontrado</h1>
        <Link to="/inicio" className="btn btn-primary">
          Voltar ao início
        </Link>
      </div>
    )
  }
  return <Player key={item.id} item={item} />
}

function Player({ item }: { item: VideoItem }) {
  const live = isLive(item)
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const fromStart = params.get('inicio') === '1'

  const stageRef = useRef<HTMLDivElement>(null)
  const videoRef = useRef<HTMLVideoElement>(null)
  const hlsRef = useRef<Hls | null>(null)
  const lastPointer = useRef<string>('mouse')
  const [playing, setPlaying] = useState(false)
  const [time, setTime] = useState(0)
  const [duration, setDuration] = useState(0)
  const [muted, setMuted] = useState(false)
  const [volume, setVolume] = useState(1)
  const [fullscreen, setFullscreen] = useState(false)
  const [controlsVisible, setControlsVisible] = useState(true)
  const [needsGesture, setNeedsGesture] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [ad, setAd] = useState<PauseAd | null>(null)
  const [reload, setReload] = useState(0)
  // Backdrop por cima do vídeo até o primeiro quadro (nunca tela preta) e indicador de buffer.
  const [started, setStarted] = useState(false)
  const [buffering, setBuffering] = useState(true)
  const [activity, setActivity] = useState(0)
  const [menuOpen, setMenuOpen] = useState(false)
  const [tracks, setTracks] = useState<{ audio: string[]; audioIdx: number; subs: string[]; subIdx: number }>({
    audio: [],
    audioIdx: 0,
    subs: [],
    subIdx: -1,
  })

  // ------------------------------------------------------------ faixas de áudio e legenda
  const subtitleTracks = () =>
    Array.from(videoRef.current?.textTracks ?? []).filter((t) => t.kind === 'subtitles' || t.kind === 'captions')

  const refreshTracks = useCallback(() => {
    const hls = hlsRef.current
    const subs = subtitleTracks()
    setTracks({
      audio: hls?.audioTracks.length ? hls.audioTracks.map((t, i) => t.name || t.lang || `Faixa ${i + 1}`) : ['Original'],
      audioIdx: hls && hls.audioTracks.length ? Math.max(0, hls.audioTrack) : 0,
      subs: subs.map((t) => t.label || t.language || 'Legenda'),
      subIdx: subs.findIndex((t) => t.mode === 'showing'),
    })
  }, [])

  const selectAudio = (i: number) => {
    const hls = hlsRef.current
    if (hls && hls.audioTracks.length) hls.audioTrack = i
    refreshTracks()
  }

  const selectSubtitle = (i: number) => {
    subtitleTracks().forEach((t, idx) => (t.mode = idx === i ? 'showing' : 'disabled'))
    refreshTracks()
  }

  // ------------------------------------------------------------ carregamento (HLS / MP4)
  useEffect(() => {
    const video = videoRef.current!
    setError(null)
    setStarted(false)
    setBuffering(true)
    const saved = progressStore.get(item.id)
    const start = fromStart || live ? 0 : (saved?.positionMs ?? item.progressMs) / 1000

    const onMeta = () => {
      // Posições de exemplo maiores que o stream de teste começam do zero.
      if (start > 0 && start < video.duration - 5) video.currentTime = start
      video.play().catch(() => setNeedsGesture(true))
    }
    video.addEventListener('loadedmetadata', onMeta, { once: true })

    let hls: Hls | null = null
    const url = item.streamUrl
    if (url.includes('.m3u8') && Hls.isSupported()) {
      hls = new Hls({ enableWorker: true })
      hls.on(Hls.Events.ERROR, (_, data) => {
        if (data.fatal) setError('Não foi possível carregar o vídeo. Verifique a conexão e tente de novo.')
      })
      hls.on(Hls.Events.AUDIO_TRACKS_UPDATED, () => refreshTracks())
      hls.on(Hls.Events.AUDIO_TRACK_SWITCHED, () => refreshTracks())
      hls.loadSource(url)
      hls.attachMedia(video)
    } else {
      video.src = url // Safari toca HLS nativo; MP4 em qualquer navegador.
    }
    hlsRef.current = hls
    return () => {
      video.removeEventListener('loadedmetadata', onMeta)
      hls?.destroy()
      hlsRef.current = null
    }
  }, [item, fromStart, live, reload, refreshTracks])

  // ------------------------------------------------------------ progresso (VOD)
  /** Salva no navegador e, com conta, na API (PUT /progress). `keepalive` = saindo da página. */
  const saveProgress = useCallback(
    (toApi = true, keepalive = false) => {
      const v = videoRef.current
      if (!v || live || !isFinite(v.duration) || v.currentTime < 1) return
      const positionMs = Math.round(v.currentTime * 1000)
      const durationMs = Math.round(v.duration * 1000)
      progressStore.save({ itemId: item.id, positionMs, durationMs })
      if (toApi) syncProgress(item, positionMs, durationMs, keepalive)
    },
    [item, live],
  )

  // Local a cada 5 s; na conta (API) a cada 15 s.
  useEffect(() => {
    if (!playing) return
    let ticks = 0
    const id = setInterval(() => saveProgress(++ticks % 3 === 0), 5000)
    return () => clearInterval(id)
  }, [playing, saveProgress])

  // Fechar a aba / recarregar também envia a posição.
  useEffect(() => {
    const onHide = () => document.visibilityState === 'hidden' && saveProgress(true, true)
    document.addEventListener('visibilitychange', onHide)
    return () => document.removeEventListener('visibilitychange', onHide)
  }, [saveProgress])

  useEffect(() => () => saveProgress(true, true), [saveProgress])

  // ------------------------------------------------------------ ações
  const play = useCallback(() => {
    videoRef.current?.play().then(() => setNeedsGesture(false)).catch(() => setNeedsGesture(true))
  }, [])

  /** Pausa do usuário: é aqui (e só aqui) que entra o Pause Ad. */
  const userPause = useCallback(() => {
    const v = videoRef.current
    if (!v) return
    v.pause()
    saveProgress()
    // Campanha do ad server; se o usuário já retomou antes da resposta, não mostra.
    pauseAdManager.request(item.id).then((next) => {
      if (next && videoRef.current?.paused) setAd(next)
    })
  }, [item.id, saveProgress])

  const togglePlay = useCallback(() => {
    const v = videoRef.current
    if (!v) return
    if (v.paused || v.ended) play()
    else userPause()
  }, [play, userPause])

  const seekBy = useCallback(
    (s: number) => {
      const v = videoRef.current
      if (!v || live) return
      v.currentTime = Math.max(0, Math.min(v.duration || 0, v.currentTime + s))
    },
    [live],
  )

  // Tela cheia no container externo: o <video> e o hls.js continuam os mesmos (sem tela preta).
  const toggleFullscreen = useCallback(() => {
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    else stageRef.current?.requestFullscreen?.().catch(() => {})
  }, [])

  /** Volta para a tela anterior; se o player foi aberto direto pelo link, vai para o início. */
  const goBack = useCallback(() => {
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    if ((window.history.state?.idx ?? 0) > 0) navigate(-1)
    else navigate('/inicio', { replace: true })
  }, [navigate])

  /** Qualquer atividade (mouse, toque, tecla) mostra o HUD e reinicia a contagem de 3 s. */
  const lastPoke = useRef(0)
  const poke = useCallback(() => {
    setControlsVisible(true)
    const now = Date.now()
    if (now - lastPoke.current > 200) {
      lastPoke.current = now
      setActivity((a) => a + 1)
    }
  }, [])

  const closeAd = useCallback(() => {
    if (!ad) return
    pauseAdManager.track(ad, 'close', item.id)
    setAd(null)
    setControlsVisible(true)
  }, [ad, item.id])

  const resumeFromAd = useCallback(() => {
    if (!ad) return
    pauseAdManager.track(ad, 'resume_from_player', item.id)
    setAd(null)
    play()
  }, [ad, item.id, play])

  const partnerClick = useCallback(() => {
    if (!ad) return
    pauseAdManager.track(ad, 'partner_click', item.id)
    window.open(adClickUrl(ad), '_blank', 'noopener')
  }, [ad, item.id])

  // ------------------------------------------------------------ eventos do <video>
  useEffect(() => {
    const v = videoRef.current!
    const sync = () => {
      setPlaying(!v.paused && !v.ended)
      setTime(v.currentTime)
      setDuration(isFinite(v.duration) ? v.duration : 0)
      setMuted(v.muted)
      setVolume(v.volume)
    }
    const evs = ['play', 'pause', 'timeupdate', 'durationchange', 'volumechange', 'ended', 'loadedmetadata'] as const
    evs.forEach((e) => v.addEventListener(e, sync))
    // Se o vídeo voltar a tocar por outro caminho (tecla de mídia, fone Bluetooth), o anúncio sai.
    const onPlay = () => setAd(null)
    v.addEventListener('play', onPlay)
    // O estado só troca o ícone do botão; nada é remontado ao entrar ou sair da tela cheia.
    const onFs = () => setFullscreen(document.fullscreenElement === stageRef.current)
    document.addEventListener('fullscreenchange', onFs)
    const onPlaying = () => {
      setStarted(true)
      setBuffering(false)
    }
    const onWaiting = () => setBuffering(true)
    const onCanPlay = () => setBuffering(false)
    v.addEventListener('playing', onPlaying)
    v.addEventListener('waiting', onWaiting)
    v.addEventListener('canplay', onCanPlay)
    const onTracks = () => refreshTracks()
    v.textTracks.addEventListener('addtrack', onTracks)
    v.textTracks.addEventListener('removetrack', onTracks)
    return () => {
      evs.forEach((e) => v.removeEventListener(e, sync))
      v.removeEventListener('play', onPlay)
      v.removeEventListener('playing', onPlaying)
      v.removeEventListener('waiting', onWaiting)
      v.removeEventListener('canplay', onCanPlay)
      v.textTracks.removeEventListener('addtrack', onTracks)
      v.textTracks.removeEventListener('removetrack', onTracks)
      document.removeEventListener('fullscreenchange', onFs)
    }
  }, [refreshTracks])

  // ------------------------------------------------------------ teclado
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (ad) {
        if (e.key === 'Escape') {
          e.preventDefault()
          closeAd()
        } else if (e.key === 'MediaPlayPause' || e.key === 'MediaPlay' || e.key.toLowerCase() === 'k') {
          e.preventDefault()
          resumeFromAd()
        }
        return // Tab/Enter/Espaço ficam com os botões do anúncio.
      }
      const target = e.target as HTMLElement
      const onButton = target.tagName === 'BUTTON' || target.tagName === 'A'
      if (e.key === 'Escape') {
        e.preventDefault()
        if (menuOpen) setMenuOpen(false)
        else goBack()
        return
      }
      switch (e.key) {
        case ' ':
          if (onButton) return // o próprio botão focado trata o Espaço
          e.preventDefault()
          togglePlay()
          break
        case 'k':
        case 'K':
        case 'MediaPlayPause':
          e.preventDefault()
          togglePlay()
          break
        case 'ArrowLeft':
          if (target.tagName === 'INPUT') return
          e.preventDefault()
          seekBy(-10)
          break
        case 'ArrowRight':
          if (target.tagName === 'INPUT') return
          e.preventDefault()
          seekBy(10)
          break
        case 'f':
        case 'F':
          e.preventDefault()
          toggleFullscreen()
          break
        case 'm':
        case 'M':
          if (videoRef.current) videoRef.current.muted = !videoRef.current.muted
          break
      }
      poke()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [ad, closeAd, resumeFromAd, togglePlay, seekBy, toggleFullscreen, goBack, menuOpen, poke])

  // ------------------------------------------------------------ auto-ocultar controles
  // Só reinicia com atividade do usuário (antes reiniciava a cada timeupdate e nunca ocultava).
  // Pausado ou com o menu de Áudio/Legendas aberto, o HUD fica visível.
  useEffect(() => {
    if (!playing || menuOpen) {
      setControlsVisible(true)
      return
    }
    const id = setTimeout(() => setControlsVisible(false), 3000)
    return () => clearTimeout(id)
  }, [playing, menuOpen, activity])

  const showControls = (controlsVisible || !playing || menuOpen) && !ad
  const progress = duration > 0 ? time / duration : 0

  return (
    <div
      ref={stageRef}
      className={`player-stage ${ad ? 'ad-open' : ''} ${showControls || ad ? '' : 'idle'}`}
      onPointerMove={(e) => {
        lastPointer.current = e.pointerType
        if (!ad && e.pointerType === 'mouse') poke()
      }}
      onPointerDown={(e) => {
        lastPointer.current = e.pointerType
      }}
    >
      <video
        ref={videoRef}
        className="player-video"
        playsInline
        crossOrigin="anonymous"
        onClick={() => {
          if (ad) return
          // No toque, o primeiro toque com o HUD oculto só mostra os controles.
          if (lastPointer.current !== 'mouse' && !showControls) {
            poke()
            return
          }
          togglePlay()
          poke()
        }}
        onDoubleClick={() => !ad && toggleFullscreen()}
        aria-label={item.title}
      >
        <track kind="subtitles" srcLang="pt-BR" label="Português (demonstração)" src={DEMO_SUBTITLES} />
      </video>

      {!ad && (
        <div className={`player-backdrop ${started ? 'hidden' : ''}`} aria-hidden="true">
          <Artwork seed={item.id} url={item.backdropUrl} className="player-backdrop-art" eager />
        </div>
      )}
      {!ad && !error && buffering && (playing || !started) && !needsGesture && (
        <div className="player-spinner" role="status" aria-label="Carregando" />
      )}

      {!ad && (
        <div className={`player-ui ${showControls ? 'visible' : ''}`}>
          <div className="player-top">
            <button className="icon-btn" onClick={goBack} aria-label="Voltar (Esc)">
              <ArrowLeft size={26} />
            </button>
            <div className="player-heading">
              {live ? (
                <p className="player-live-line">
                  <span className="live-badge compact">Ao vivo</span>
                  {liveHeaderLine(item)}
                </p>
              ) : (
                <p className="player-title">{item.subtitle ? `${item.subtitle} • ${item.title}` : item.title}</p>
              )}
            </div>
            <Watermark />
          </div>

          {!playing && !error && !(buffering && !started && !needsGesture) && (
            <button className="player-big-play" onClick={play} aria-label="Reproduzir">
              <Play size={40} fill="currentColor" />
            </button>
          )}

          <div className="player-bottom">
            {!live && (
              <input
                type="range"
                className="seekbar"
                min={0}
                max={duration || 0}
                step={1}
                value={time}
                style={{ ['--p' as string]: `${progress * 100}%` }}
                onChange={(e) => {
                  if (videoRef.current) videoRef.current.currentTime = Number(e.target.value)
                }}
                aria-label="Posição"
                aria-valuetext={`${formatTimecode(time * 1000)} de ${formatTimecode(duration * 1000)}`}
              />
            )}
            <div className="player-controls">
              <button className="icon-btn ctrl" onClick={togglePlay} aria-label={playing ? 'Pausar' : 'Reproduzir'} autoFocus>
                {playing ? <Pause size={26} fill="currentColor" /> : <Play size={26} fill="currentColor" />}
              </button>
              {!live && (
                <>
                  <button className="icon-btn ctrl" onClick={() => seekBy(-10)} aria-label="Voltar 10 segundos">
                    <RotateCcw size={22} />
                  </button>
                  <button className="icon-btn ctrl" onClick={() => seekBy(10)} aria-label="Avançar 10 segundos">
                    <RotateCw size={22} />
                  </button>
                </>
              )}
              <div className="volume">
                <button
                  className="icon-btn ctrl"
                  onClick={() => videoRef.current && (videoRef.current.muted = !videoRef.current.muted)}
                  aria-label={muted ? 'Ativar som' : 'Silenciar'}
                >
                  {muted || volume === 0 ? <VolumeX size={22} /> : <Volume2 size={22} />}
                </button>
                <input
                  type="range"
                  className="seekbar volume-bar"
                  min={0}
                  max={1}
                  step={0.05}
                  value={muted ? 0 : volume}
                  style={{ ['--p' as string]: `${(muted ? 0 : volume) * 100}%` }}
                  onChange={(e) => {
                    const v = videoRef.current
                    if (!v) return
                    v.volume = Number(e.target.value)
                    v.muted = v.volume === 0
                  }}
                  aria-label="Volume"
                />
              </div>
              <span className="player-time">
                {live ? 'Ao vivo' : `${formatTimecode(time * 1000)} / ${formatTimecode(duration * 1000)}`}
              </span>
              <div className="av-menu-wrap">
                <button
                  className={`icon-btn ctrl ${menuOpen ? 'on' : ''}`}
                  onClick={() => {
                    refreshTracks()
                    setMenuOpen((o) => !o)
                  }}
                  aria-label="Áudio e legendas"
                  aria-haspopup="menu"
                  aria-expanded={menuOpen}
                >
                  <Subtitles size={22} />
                </button>
                {menuOpen && (
                  <AudioSubsMenu
                    tracks={tracks}
                    onAudio={selectAudio}
                    onSubtitle={selectSubtitle}
                    onClose={() => setMenuOpen(false)}
                  />
                )}
              </div>
              <button
                className="icon-btn ctrl"
                onClick={(e) => {
                  // Sem anel de foco "preso" depois do clique.
                  e.currentTarget.blur()
                  toggleFullscreen()
                }}
                aria-label={fullscreen ? 'Sair da tela cheia' : 'Tela cheia'}
                title={fullscreen ? 'Sair da tela cheia (F)' : 'Tela cheia (F)'}
              >
                {fullscreen ? <Minimize size={22} /> : <Maximize size={22} />}
              </button>
            </div>
          </div>
        </div>
      )}

      {needsGesture && !playing && !ad && !error && <div className="player-hint">Clique em ▶ para começar</div>}

      {error && (
        <div className="player-error" role="alert">
          <p>{error}</p>
          <button className="btn btn-primary btn-sm" onClick={() => setReload((r) => r + 1)}>
            Tentar de novo
          </button>
        </div>
      )}

      {ad && (
        <PauseAdOverlay
          key={ad.id}
          ad={ad}
          item={item}
          positionMs={time * 1000}
          onClose={closeAd}
          onResume={resumeFromAd}
          onPartnerClick={partnerClick}
        />
      )}
    </div>
  )
}

/** Menu discreto de Áudio/Legendas, aberto acima do botão ao lado da tela cheia. */
function AudioSubsMenu({
  tracks,
  onAudio,
  onSubtitle,
  onClose,
}: {
  tracks: { audio: string[]; audioIdx: number; subs: string[]; subIdx: number }
  onAudio: (i: number) => void
  onSubtitle: (i: number) => void
  onClose: () => void
}) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    ref.current?.querySelector<HTMLButtonElement>('[aria-checked="true"]')?.focus()
    const onDown = (e: PointerEvent) => {
      const wrap = ref.current?.parentElement
      if (wrap && !wrap.contains(e.target as Node)) onClose()
    }
    document.addEventListener('pointerdown', onDown)
    return () => document.removeEventListener('pointerdown', onDown)
  }, [onClose])

  const item = (label: string, checked: boolean, onSelect: () => void) => (
    <button key={label} role="menuitemradio" aria-checked={checked} className="av-item" onClick={onSelect}>
      <Check size={16} className="av-check" />
      {label}
    </button>
  )

  return (
    <div className="av-menu" role="menu" aria-label="Áudio e legendas" ref={ref}>
      <div className="av-col">
        <p className="av-head">Áudio</p>
        {tracks.audio.map((a, i) => item(a, i === tracks.audioIdx, () => onAudio(i)))}
      </div>
      <div className="av-col">
        <p className="av-head">Legendas</p>
        {item('Desligadas', tracks.subIdx < 0, () => onSubtitle(-1))}
        {tracks.subs.map((t, i) => item(t, i === tracks.subIdx, () => onSubtitle(i)))}
      </div>
    </div>
  )
}
