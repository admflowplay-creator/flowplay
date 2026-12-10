import { Search } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { formatClock } from '../data/format'
import { avatarInitial, sessionStore } from '../data/storage'
import { useNow, useStorageVersion } from '../hooks/hooks'
import { Wordmark } from './Brand'
import { Dock } from './Dock'
import { ProfileDrawer } from './ProfileDrawer'
import { SearchOverlay } from './SearchOverlay'
import './TopBar.css'

/**
 * Barra superior unificada: logo à esquerda, Dock de vidro no centro
 * (Início • Filmes • Séries • Canais • Minha Lista) e busca, perfil e relógio à direita.
 */
export function TopBar() {
  useStorageVersion()
  const [scrolled, setScrolled] = useState(false)
  const [panel, setPanel] = useState<'search' | 'profile' | null>(null)
  const searchBtn = useRef<HTMLButtonElement>(null)
  const avatarBtn = useRef<HTMLButtonElement>(null)
  const session = sessionStore.get()

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  // Atalho "/" abre a busca (fora de campos de texto).
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const t = e.target as HTMLElement
      if (e.key === '/' && !panel && !/INPUT|TEXTAREA|SELECT/.test(t.tagName) && !document.querySelector('[aria-modal="true"]')) {
        e.preventDefault()
        setPanel('search')
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [panel])

  /** Fecha o painel e devolve o foco ao botão que o abriu (se ele ainda estiver na tela). */
  const close = (which: 'search' | 'profile') => () => {
    setPanel(null)
    requestAnimationFrame(() => (which === 'search' ? searchBtn : avatarBtn).current?.focus({ preventScroll: true }))
  }

  return (
    <header className={`topbar ${scrolled ? 'scrolled' : ''}`}>
      <Link to="/inicio" className="topbar-brand" aria-label="Flow Play, início">
        <Wordmark size={17} />
      </Link>
      <Dock />
      <div className="topbar-actions">
        <button ref={searchBtn} className="icon-btn" aria-label="Buscar (/)" aria-haspopup="dialog" onClick={() => setPanel('search')}>
          <Search size={22} />
        </button>
        <button
          ref={avatarBtn}
          className="avatar"
          aria-haspopup="dialog"
          aria-label={`Perfil e conta: ${session?.guest || !session ? 'Convidado' : session.name}`}
          onClick={() => setPanel('profile')}
        >
          {avatarInitial(session)}
        </button>
        <Clock />
      </div>
      {panel === 'search' && <SearchOverlay onClose={close('search')} />}
      {panel === 'profile' && <ProfileDrawer onClose={close('profile')} />}
    </header>
  )
}

function Clock() {
  const now = useNow(10_000)
  return (
    <time className="topbar-clock" dateTime={new Date(now).toISOString()} aria-label={`Agora são ${formatClock(now)}`}>
      {formatClock(now)}
    </time>
  )
}
