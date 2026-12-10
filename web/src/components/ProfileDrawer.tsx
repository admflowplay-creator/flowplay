import { ChevronRight, Handshake, LogIn, LogOut, Popcorn, SatelliteDish, X } from 'lucide-react'
import { useEffect, useRef } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { providers } from '../data/catalog'
import { avatarInitial, sessionStore, startTabStore, type StartTab } from '../data/storage'
import { useStorageVersion } from '../hooks/hooks'
import { findNext } from '../hooks/useSpatialNav'
import './ProfileDrawer.css'

/** Assinatura de demonstração, usada quando a sessão é local (API fora do ar no login). */
const DEMO_SUBSCRIPTION = {
  plan: 'Flow Play Premium',
  status: 'ativo',
  expiresAt: '2027-01-10',
  reseller: 'Nexus Flow Oficial',
}

const fmtDate = (iso: string) => new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric' })

const START_TABS: { value: StartTab; label: string; icon: typeof Popcorn }[] = [
  { value: '/inicio', label: 'Início', icon: Popcorn },
  { value: '/canais', label: 'Canais', icon: SatelliteDish },
]

/**
 * Painel de Perfil e Conta (avatar da barra superior): drawer de vidro à direita
 * (folha inferior no celular) com a conta ativa, a assinatura, a aba inicial do app,
 * o atalho de Parceiros & Revenda e "Sair da conta". Setas/D-pad andam entre as opções.
 */
export function ProfileDrawer({ onClose }: { onClose: () => void }) {
  useStorageVersion()
  const session = sessionStore.get()
  const startTab = startTabStore.get()
  const navigate = useNavigate()
  const panelRef = useRef<HTMLDivElement>(null)
  const guest = !session || session.guest
  // Plano, status, validade e revendedor vêm da API (login e GET /auth/me); sessão local usa a demonstração.
  const sub = {
    plan: session?.planName ?? (session?.token ? 'Sem plano' : DEMO_SUBSCRIPTION.plan),
    status: session?.planStatus ?? DEMO_SUBSCRIPTION.status,
    expiresAt: session?.token ? session.expiresAt : DEMO_SUBSCRIPTION.expiresAt,
    reseller: session?.resellerName ?? DEMO_SUBSCRIPTION.reseller,
  }
  const active = sub.status === 'ativo'

  useEffect(() => {
    panelRef.current?.querySelector<HTMLElement>('.pd-close')?.focus()
    const html = document.documentElement
    const prev = html.style.overflow
    html.style.overflow = 'hidden'
    return () => {
      html.style.overflow = prev
    }
  }, [])

  const onKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Escape') {
      e.preventDefault()
      onClose()
      return
    }
    if (!['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key) || !panelRef.current) return
    const next = findNext(e.target as HTMLElement, e.key, panelRef.current)
    if (next) {
      e.preventDefault()
      next.focus()
    }
  }

  const signOut = () => {
    sessionStore.set(null)
    onClose()
    navigate('/entrar', { replace: true })
  }

  return (
    <div className="pd-scrim" onMouseDown={(e) => e.target === e.currentTarget && onClose()} onKeyDown={onKeyDown}>
      <div ref={panelRef} className="pd-panel" role="dialog" aria-modal="true" aria-labelledby="pd-name">
        <button className="icon-btn pd-close" onClick={onClose} aria-label="Fechar perfil">
          <X size={22} />
        </button>

        <header className="pd-account">
          <span className="pd-avatar" aria-hidden="true">
            {avatarInitial(session)}
          </span>
          <div className="pd-who">
            <strong id="pd-name">{guest ? 'Convidado' : session!.name}</strong>
            <span>{guest ? 'Acesso de convidado' : session!.email}</span>
          </div>
        </header>

        <section className="pd-card pd-sub" aria-label="Assinatura">
          {guest ? (
            <>
              <p className="pd-eyebrow">Assinatura</p>
              <p className="pd-plan">Modo convidado</p>
              <p className="pd-detail">Entre com sua conta para salvar sua lista e seu progresso em todos os aparelhos.</p>
              <button className="btn btn-primary btn-sm pd-signin" onClick={signOut}>
                <LogIn size={18} /> Entrar na conta
              </button>
            </>
          ) : (
            <>
              <p className="pd-eyebrow">Assinatura</p>
              <p className="pd-plan">
                {sub.plan}
                <span className={`pd-status ${active ? '' : 'off'}`}>
                  <i aria-hidden="true" /> {sub.status.charAt(0).toUpperCase() + sub.status.slice(1)}
                </span>
              </p>
              {sub.expiresAt && <p className="pd-detail">Válido até {fmtDate(sub.expiresAt)}</p>}
              <p className="pd-detail">Provedor: {sub.reseller}</p>
              {session?.offline && <p className="pd-detail pd-offline">Sessão local: o servidor estava indisponível ao entrar.</p>}
              <div className="pd-providers" aria-label="Plataformas incluídas">
                {providers.map((p) => (
                  <span key={p.id}>{p.name}</span>
                ))}
              </div>
            </>
          )}
        </section>

        <section className="pd-card" aria-labelledby="pd-start">
          <p className="pd-eyebrow" id="pd-start">
            Ao abrir o app, começar em
          </p>
          <div className="pd-segment" role="radiogroup" aria-labelledby="pd-start">
            {START_TABS.map((t) => {
              const Icon = t.icon
              const on = startTab === t.value
              return (
                <button
                  key={t.value}
                  role="radio"
                  aria-checked={on}
                  className={`pd-seg ${on ? 'on' : ''}`}
                  onClick={() => startTabStore.set(t.value)}
                >
                  <Icon size={18} /> {t.label}
                </button>
              )
            })}
          </div>
        </section>

        <div className="pd-footer">
          <Link to="/parceiros" className="pd-link" onClick={onClose}>
            <Handshake size={18} /> Programa de Parceiros &amp; Revenda
            <ChevronRight size={16} className="pd-link-arrow" />
          </Link>
          <button className="pd-signout" onClick={signOut}>
            <LogOut size={18} /> Sair da conta
          </button>
        </div>
      </div>
    </div>
  )
}
