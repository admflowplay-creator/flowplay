import { Bookmark, Clapperboard, Popcorn, SatelliteDish, Tv, type LucideIcon } from 'lucide-react'
import { useLayoutEffect, useRef, useState } from 'react'
import { NavLink, useLocation, useNavigate } from 'react-router-dom'
import { focusContent } from '../hooks/useSpatialNav'
import './Dock.css'

export interface Tab {
  path: string
  label: string
  icon: LucideIcon
}

/** As cinco abas do app, na ordem do Dock (web, TV e mobile). */
export const TABS: Tab[] = [
  { path: '/inicio', label: 'Início', icon: Popcorn },
  { path: '/filmes', label: 'Filmes', icon: Clapperboard },
  { path: '/series', label: 'Séries', icon: Tv },
  { path: '/canais', label: 'Canais', icon: SatelliteDish },
  { path: '/minha-lista', label: 'Minha Lista', icon: Bookmark },
]

/**
 * Dock central flutuante de vidro (estilo Apple TV): a aba ativa ganha a pílula Sunset→Magenta,
 * que desliza entre os itens. ←/→ trocam de aba (o foco segue a seleção, como no tvOS);
 * ↓ entra no conteúdo. No celular o mesmo Dock vira a barra inferior.
 */
export function Dock() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const navRef = useRef<HTMLElement>(null)
  const itemRefs = useRef<(HTMLAnchorElement | null)[]>([])
  const active = Math.max(0, TABS.findIndex((t) => pathname.startsWith(t.path)))
  const [pill, setPill] = useState<{ x: number; w: number } | null>(null)

  // Mede a aba ativa para posicionar a pílula (também ao redimensionar: labels somem em telas estreitas).
  useLayoutEffect(() => {
    const measure = () => {
      const el = itemRefs.current[active]
      if (el) setPill({ x: el.offsetLeft, w: el.offsetWidth })
    }
    measure()
    const ro = new ResizeObserver(measure)
    if (navRef.current) ro.observe(navRef.current)
    return () => ro.disconnect()
  }, [active])

  const onKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
      e.preventDefault()
      const i = TABS.findIndex((_, idx) => itemRefs.current[idx] === document.activeElement)
      const next = Math.min(TABS.length - 1, Math.max(0, (i < 0 ? active : i) + (e.key === 'ArrowRight' ? 1 : -1)))
      itemRefs.current[next]?.focus()
      if (next !== active) navigate(TABS[next].path, { replace: true })
    } else if (e.key === 'ArrowDown') {
      e.preventDefault()
      focusContent()
    }
  }

  return (
    <nav ref={navRef} className="dock" aria-label="Navegação principal" onKeyDown={onKeyDown}>
      {pill && (
        <span className="dock-pill" aria-hidden="true" style={{ width: pill.w, transform: `translateX(${pill.x}px)` }} />
      )}
      {TABS.map((t, i) => {
        const Icon = t.icon
        return (
          <NavLink
            key={t.path}
            to={t.path}
            ref={(el) => {
              itemRefs.current[i] = el
            }}
            // Foco "itinerante": Tab entra só na aba ativa; as setas andam entre elas.
            tabIndex={i === active ? 0 : -1}
            className={`dock-item ${i === active ? 'is-active' : ''}`}
            title={t.label}
          >
            <Icon size={19} strokeWidth={2.2} aria-hidden="true" />
            <span className="dock-label">{t.label}</span>
          </NavLink>
        )
      })}
    </nav>
  )
}
