import {
  ArrowLeft,
  Building2,
  Clapperboard,
  KeyRound,
  LayoutDashboard,
  Loader2,
  LogOut,
  Menu,
  Megaphone,
  ShieldCheck,
  Users,
  X,
} from 'lucide-react'
import { useEffect, useState, useSyncExternalStore, type FormEvent } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation } from 'react-router-dom'
import { ApiError } from '../api/client'
import { FlowSymbol, Ribbons } from '../components/Brand'
import { adminApi, adminToken, errorMessage } from './api'
import { AdsSection } from './sections/Ads'
import { CatalogSection } from './sections/Catalog'
import { Overview } from './sections/Overview'
import { ResellersSection } from './sections/Resellers'
import { UsersSection } from './sections/Users'
import { ToastProvider, useToast } from './ui'
import './admin.css'

const NAV = [
  { to: '/admin', end: true, label: 'Visão Geral', icon: LayoutDashboard },
  { to: '/admin/usuarios', label: 'Usuários', icon: Users },
  { to: '/admin/revendedores', label: 'Revendedores', icon: Building2 },
  { to: '/admin/anuncios', label: 'Pause Ads & Afiliados', icon: Megaphone },
  { to: '/admin/catalogo', label: 'Catálogo & M3U', icon: Clapperboard },
]

export function AdminApp() {
  const token = useSyncExternalStore(adminToken.subscribe, adminToken.get)
  useEffect(() => {
    const prev = document.title
    document.title = 'Flow Play • Admin'
    return () => {
      document.title = prev
    }
  }, [])
  return <ToastProvider>{token ? <AdminLayout /> : <LockScreen />}</ToastProvider>
}

// ------------------------------------------------------------------ bloqueio

function LockScreen() {
  const [key, setKey] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const value = key.trim()
    if (!value) return
    setBusy(true)
    setError(null)
    try {
      await adminApi('/stats', { token: value })
      adminToken.set(value)
    } catch (err) {
      setError(err instanceof ApiError && err.status === 401 ? 'Chave de administrador inválida.' : errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="adm-lock">
      <Ribbons className="adm-lock-ribbons" />
      <form className="adm-lock-card" onSubmit={submit}>
        <span className="adm-lock-icon">
          <FlowSymbol size={44} />
        </span>
        <p className="adm-eyebrow">Flow Play • Admin</p>
        <h1>Área administrativa</h1>
        <p className="adm-lock-text">Informe a Chave de Administrador (ADMIN_TOKEN) configurada no servidor.</p>
        <label className="adm-lock-input">
          <KeyRound size={18} aria-hidden="true" />
          <input
            type="password"
            autoFocus
            autoComplete="current-password"
            placeholder="Chave de administrador"
            aria-label="Chave de administrador"
            aria-invalid={!!error}
            aria-describedby={error ? 'adm-lock-error' : undefined}
            value={key}
            onChange={(e) => setKey(e.target.value)}
          />
        </label>
        {error && (
          <p id="adm-lock-error" className="adm-lock-error" role="alert">
            {error}
          </p>
        )}
        <button className="adm-btn primary block" disabled={busy || !key.trim()}>
          {busy ? <Loader2 size={18} className="adm-spin" /> : <ShieldCheck size={18} />}
          {busy ? 'Validando…' : 'Entrar no painel'}
        </button>
        <Link to="/" className="adm-lock-back">
          ← Voltar ao Flow Play
        </Link>
      </form>
    </div>
  )
}

// ------------------------------------------------------------------ layout

function AdminLayout() {
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()
  const toast = useToast()

  // Fecha o menu móvel ao trocar de seção.
  useEffect(() => setMenuOpen(false), [location.pathname])

  const current = NAV.find((n) => (n.end ? location.pathname === n.to : location.pathname.startsWith(n.to)))

  return (
    <div className={`adm ${menuOpen ? 'menu-open' : ''}`}>
      <header className="adm-mobilebar">
        <button className="adm-icon-btn" onClick={() => setMenuOpen((v) => !v)} aria-label={menuOpen ? 'Fechar menu' : 'Abrir menu'} aria-expanded={menuOpen} aria-controls="adm-sidebar">
          {menuOpen ? <X size={20} /> : <Menu size={20} />}
        </button>
        <span className="adm-logo small">
          <FlowSymbol size={22} /> FLOW PLAY <em>• ADMIN</em>
        </span>
        <span className="adm-mobilebar-title">{current?.label}</span>
      </header>

      <aside id="adm-sidebar" className="adm-sidebar">
        <div className="adm-logo">
          <FlowSymbol size={30} />
          <span>
            FLOW PLAY <em>• ADMIN</em>
          </span>
        </div>
        <nav aria-label="Seções do painel">
          {NAV.map(({ to, end, label, icon: Icon }) => (
            <NavLink key={to} to={to} end={end} className={({ isActive }) => `adm-nav ${isActive ? 'active' : ''}`}>
              <Icon size={19} />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="adm-sidebar-foot">
          <Link to="/" className="adm-nav subtle">
            <ArrowLeft size={18} />
            <span>Voltar ao Flow Play</span>
          </Link>
          <button className="adm-nav subtle danger" onClick={() => {
              adminToken.clear()
              toast.ok('Você saiu do painel administrativo.')
            }}>
            <LogOut size={18} />
            <span>Sair do Admin</span>
          </button>
        </div>
      </aside>
      <button className="adm-scrim" aria-hidden="true" tabIndex={-1} onClick={() => setMenuOpen(false)} />

      <main className="adm-main">
        <Routes>
          <Route index element={<Overview />} />
          <Route path="usuarios" element={<UsersSection />} />
          <Route path="revendedores" element={<ResellersSection />} />
          <Route path="anuncios" element={<AdsSection />} />
          <Route path="catalogo" element={<CatalogSection />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Routes>
      </main>
    </div>
  )
}
