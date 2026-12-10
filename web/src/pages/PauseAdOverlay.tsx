import { Pause, Play, X } from 'lucide-react'
import { QRCodeSVG } from 'qrcode.react'
import { useEffect, useRef } from 'react'
import { formatTimecode } from '../data/format'
import { isLive, type PauseAd, type VideoItem } from '../data/types'
import './PauseAdOverlay.css'

interface Props {
  ad: PauseAd
  item: VideoItem
  positionMs: number
  onClose: () => void
  onResume: () => void
  onPartnerClick: () => void
  /** Pré-visualização (painel admin): não rouba o foco, não é modal e não responde a cliques. */
  preview?: boolean
}

/**
 * Tela de Pausa: campanha em tela cheia, "✕ Fechar anúncio" no topo direito,
 * mini-player no canto inferior esquerdo (o próprio <video> encolhe até lá, via CSS)
 * e, no canto inferior direito, o selo "Publicidade" + pílula do parceiro com QR Code.
 */
export function PauseAdOverlay({ ad, item, positionMs, onClose, onResume, onPartnerClick, preview }: Props) {
  const closeRef = useRef<HTMLButtonElement>(null)
  const live = isLive(item)
  const caption = live
    ? `${item.currentProgram?.subtitle ?? item.currentProgram?.title ?? ''} • ${item.title}`
    : `${item.title} • ${formatTimecode(positionMs)}`

  // Foco inicial no ✕, como na TV.
  useEffect(() => {
    if (!preview) closeRef.current?.focus({ preventScroll: true })
  }, [ad.id, preview])

  return (
    <>
      <div
        className="pad-bg"
        style={{ background: `linear-gradient(135deg, ${ad.background.join(', ')})` }}
        aria-hidden="true"
      >
        {ad.imageUrl ? (
          <img src={ad.imageUrl} alt="" className="pad-creative" />
        ) : (
          <>
            <span className="pad-blob a" style={{ background: ad.accent }} />
            <span className="pad-blob b" />
            <span className="pad-brand-mark">{ad.brand}</span>
          </>
        )}
        <span className="pad-vignette" />
      </div>

      <div
        className="pad-layer"
        {...(preview ? { inert: true, 'aria-hidden': true } : { role: 'dialog', 'aria-modal': true, 'aria-label': `Publicidade: ${ad.brand}` })}
      >
        <button ref={closeRef} className="pad-close" onClick={onClose}>
          <X size={22} /> Fechar anúncio
        </button>

        <div className="pad-copy">
          <span className="pad-brand" style={{ background: ad.accent }}>
            {ad.brand}
          </span>
          <h2 className="display pad-headline">
            {ad.headline.split('\n').map((l, i) => (
              <span key={i}>{l}</span>
            ))}
          </h2>
          <p className="pad-subhead">{ad.subhead}</p>
        </div>

        {/* Moldura do mini-player: fica por cima do <video> encolhido. */}
        <div className="pad-mini">
          <div className="pad-mini-top">
            <Pause size={16} fill="currentColor" aria-label="Pausado" />
            {live ? <span className="live-badge compact">Ao vivo</span> : <span className="pad-mini-time">{formatTimecode(positionMs)}</span>}
          </div>
          <button className="pad-mini-play" onClick={onResume} aria-label={`Continuar assistindo ${item.title}`}>
            <Play size={28} fill="currentColor" />
          </button>
        </div>
        <p className="pad-mini-caption">{caption}</p>

        <div className="pad-partner-wrap">
          <span className="pad-disclosure">{ad.disclosureLabel}</span>
          <button className="pad-partner" onClick={onPartnerClick} aria-label={`${ad.partnerCta}: abrir ${ad.partnerDisplayUrl}`}>
            <span className="pad-partner-text">
              <strong>{ad.partnerCta}</strong>
              <span className="pad-partner-url">{ad.partnerDisplayUrl}</span>
              <span className="pad-partner-hint">
                <span className="when-pointer">Aponte a câmera do celular ou clique</span>
                <span className="when-touch">Toque para abrir</span>
              </span>
            </span>
            <span className="pad-qr">
              <QRCodeSVG value={ad.qrCodeUrl} size={256} level="M" bgColor="#ffffff" fgColor="#09090F" />
            </span>
          </button>
        </div>
      </div>
    </>
  )
}
