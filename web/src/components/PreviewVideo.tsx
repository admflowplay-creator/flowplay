import { useEffect, useRef, useState } from 'react'
import { PREVIEW_START_S } from '../data/catalog'

interface Props {
  url?: string
  /** Só carrega (e só mantém o hls.js vivo) enquanto ativo. Inativo = instância destruída. */
  active: boolean
  muted?: boolean
  /** Atraso antes de começar a carregar (ex.: 1,5 s no hero). */
  delayMs?: number
  startAt?: number
  className?: string
  onPlayingChange?: (playing: boolean) => void
}

/**
 * Prévia em vídeo sem controles. Fica transparente até o primeiro quadro, então a arte
 * que estiver por baixo continua aparecendo durante o carregamento: nunca tela preta.
 */
export function PreviewVideo({ url, active, muted = true, delayMs = 0, startAt = PREVIEW_START_S, className = '', onPlayingChange }: Props) {
  const ref = useRef<HTMLVideoElement>(null)
  const [visible, setVisible] = useState(false)
  const cb = useRef(onPlayingChange)
  cb.current = onPlayingChange

  useEffect(() => {
    const video = ref.current
    if (!video || !url || !active) return
    let hls: { destroy(): void } | null = null
    let cancelled = false
    const onPlaying = () => {
      setVisible(true)
      cb.current?.(true)
    }
    video.addEventListener('playing', onPlaying)
    const timer = setTimeout(() => {
      const start = () => video.play().catch(() => {})
      if (video.canPlayType('application/vnd.apple.mpegurl')) {
        video.src = url
        video.addEventListener('loadedmetadata', () => (video.currentTime = startAt), { once: true })
        start()
      } else {
        import('hls.js').then(({ default: Hls }) => {
          if (cancelled || !Hls.isSupported()) return
          const h = new Hls({ capLevelToPlayerSize: true, startPosition: startAt, maxBufferLength: 12 })
          h.loadSource(url)
          h.attachMedia(video)
          h.on(Hls.Events.MANIFEST_PARSED, start)
          hls = h
        })
      }
    }, delayMs)
    return () => {
      cancelled = true
      clearTimeout(timer)
      video.removeEventListener('playing', onPlaying)
      hls?.destroy()
      video.pause()
      video.removeAttribute('src')
      video.load()
      setVisible(false)
      cb.current?.(false)
    }
  }, [url, active, delayMs, startAt])

  useEffect(() => {
    if (ref.current) ref.current.muted = muted
  }, [muted])

  return (
    <video
      ref={ref}
      className={`preview-video ${visible ? 'is-visible' : ''} ${className}`}
      muted={muted}
      playsInline
      loop
      aria-hidden="true"
      tabIndex={-1}
    />
  )
}
