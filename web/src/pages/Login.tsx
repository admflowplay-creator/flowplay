import { ArrowLeftRight, Eye, EyeOff, Film, Tv } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { ApiError, OfflineError } from '../api/client'
import { login } from '../api/services'
import { ApiStatusNotice } from '../components/ApiStatusNotice'
import { Ribbons, Wordmark } from '../components/Brand'
import { sessionStore, startTabStore } from '../data/storage'
import './Login.css'

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Entrada: POST /api/v1/auth/login (e-mail e senha, ou convidado). Guarda o token e os dados da conta.
 * Com a API fora do ar, mostra um aviso e entra com uma sessão local de demonstração (o app nunca trava).
 * A senha nunca é guardada no navegador.
 */
export function Login() {
  const navigate = useNavigate()
  const location = useLocation()
  const next = (location.state as { from?: string } | null)?.from ?? startTabStore.get()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [show, setShow] = useState(false)
  const [errors, setErrors] = useState<{ email?: string; password?: string }>({})
  const [loading, setLoading] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [offline, setOffline] = useState(false)

  /** API fora do ar: avisa e entra com a sessão local de demonstração. */
  const fallback = (session: Parameters<typeof sessionStore.set>[0]) => {
    setOffline(true)
    setTimeout(() => {
      sessionStore.set(session)
      navigate(next, { replace: true })
    }, 1400)
  }

  const signIn = (e: FormEvent) => {
    e.preventDefault()
    const errs: typeof errors = {}
    if (!EMAIL_RE.test(email.trim())) errs.email = 'Digite um e-mail válido.'
    if (password.length < 6) errs.password = 'A senha precisa ter pelo menos 6 caracteres.'
    setErrors(errs)
    if (Object.keys(errs).length) return
    setLoading(true)
    setFormError(null)
    login({ email: email.trim(), password })
      .then(() => navigate(next, { replace: true }))
      .catch((err) => {
        if (err instanceof OfflineError) {
          const name = email.split('@')[0].replace(/[._-]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase())
          fallback({ name, email: email.trim(), guest: false, offline: true })
          return
        }
        setLoading(false)
        if (err instanceof ApiError && err.status === 401) setErrors({ password: 'E-mail ou senha incorretos.' })
        else setFormError(err instanceof ApiError ? err.message : 'Não foi possível entrar agora. Tente de novo.')
      })
  }

  const guest = () => {
    setLoading(true)
    setFormError(null)
    login({ guest: true })
      .then(() => navigate(next, { replace: true }))
      .catch((err) => {
        if (err instanceof OfflineError) return fallback({ name: 'Convidado', guest: true, offline: true })
        setLoading(false)
        setFormError(err instanceof ApiError ? err.message : 'Não foi possível entrar agora. Tente de novo.')
      })
  }

  return (
    <div className="login">
      <Ribbons className="login-ribbons" />
      <aside className="login-brand">
        <Wordmark size={26} />
        <div className="login-brand-copy">
          <h1 className="display login-headline">
            Sinta o fluxo
            <br />
            <span className="gradient-text">do entretenimento.</span>
          </h1>
          <ul className="login-features">
            <li>
              <Film size={20} /> Filmes e séries em 4K HDR
            </li>
            <li>
              <Tv size={20} /> TV ao vivo com grade completa
            </li>
            <li>
              <ArrowLeftRight size={20} /> Filmes, séries e canais ao vivo num só lugar
            </li>
          </ul>
        </div>
      </aside>

      <main className="login-main">
        <form className="login-card gborder" onSubmit={signIn} noValidate>
          <div className="login-mobile-brand">
            <Wordmark size={22} />
          </div>
          <h2 className="login-title">Entrar</h2>
          <p className="login-sub">Use a conta Flow Play do seu provedor.</p>

          <label className="field">
            <span>E-mail</span>
            <input
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              aria-invalid={!!errors.email}
              aria-describedby={errors.email ? 'email-err' : undefined}
              placeholder="voce@exemplo.com"
              autoFocus
            />
            {errors.email && (
              <small id="email-err" className="field-error">
                {errors.email}
              </small>
            )}
          </label>

          <label className="field">
            <span>Senha</span>
            <span className="field-password">
              <input
                type={show ? 'text' : 'password'}
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                aria-invalid={!!errors.password}
                aria-describedby={errors.password ? 'pw-err' : undefined}
              />
              <button type="button" className="icon-btn" onClick={() => setShow((s) => !s)} aria-label={show ? 'Ocultar senha' : 'Mostrar senha'}>
                {show ? <EyeOff size={20} /> : <Eye size={20} />}
              </button>
            </span>
            {errors.password && (
              <small id="pw-err" className="field-error">
                {errors.password}
              </small>
            )}
          </label>

          {formError && (
            <p className="field-error" role="alert">
              {formError}
            </p>
          )}

          <button type="submit" className="btn btn-kinetic login-submit" disabled={loading}>
            {loading ? 'Entrando…' : 'Entrar'}
          </button>

          <div className="login-divider">
            <span>ou</span>
          </div>

          <button type="button" className="btn btn-glass gborder login-guest" onClick={guest} disabled={loading}>
            Continuar como convidado
          </button>

          {offline ? (
            <ApiStatusNotice inline />
          ) : (
            <p className="login-demo">Conta de teste: teste@flowplay.com.br • senha flowplay123</p>
          )}

          <p className="login-partner">
            É revendedor ou anunciante? <Link to="/parceiros">Conheça o programa de parceiros</Link>
          </p>
        </form>
      </main>
    </div>
  )
}
