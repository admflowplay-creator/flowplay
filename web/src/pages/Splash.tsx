import { useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { FlowSymbol, Ribbons } from '../components/Brand'
import { sessionStore, startTabStore } from '../data/storage'
import './Splash.css'

const DURATION_MS = 2600

/** Splash: ondas Liquid Kinetic, símbolo, nome e slogan. Qualquer tecla ou clique pula. */
export function Splash() {
  const navigate = useNavigate()
  useEffect(() => {
    const go = () => navigate(sessionStore.get() ? startTabStore.get() : '/entrar', { replace: true })
    const t = setTimeout(go, DURATION_MS)
    window.addEventListener('keydown', go)
    window.addEventListener('pointerdown', go)
    return () => {
      clearTimeout(t)
      window.removeEventListener('keydown', go)
      window.removeEventListener('pointerdown', go)
    }
  }, [navigate])

  return (
    <div className="splash" role="status" aria-label="Carregando Flow Play">
      <Ribbons />
      <div className="splash-center">
        <FlowSymbol size={112} className="splash-symbol" />
        <h1 className="splash-name">FLOW PLAY</h1>
        <p className="splash-division">Uma Divisão Nexus Flow</p>
        <p className="splash-tagline">Sinta o fluxo do entretenimento.</p>
      </div>
      <div className="splash-bar" style={{ animationDuration: `${DURATION_MS}ms` }} />
    </div>
  )
}
