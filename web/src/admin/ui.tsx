import { AlertTriangle, CheckCircle2, Loader2, X, XCircle } from 'lucide-react'
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useId,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { createPortal } from 'react-dom'
import { errorMessage } from './api'

// ================================================================== toasts

type ToastKind = 'ok' | 'error'
interface Toast {
  id: number
  kind: ToastKind
  text: string
}

interface ToastApi {
  ok: (text: string) => void
  error: (e: unknown) => void
}

const ToastCtx = createContext<ToastApi>({ ok: () => {}, error: () => {} })
export const useToast = () => useContext(ToastCtx)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const seq = useRef(0)

  const push = useCallback((kind: ToastKind, text: string) => {
    const id = ++seq.current
    setToasts((t) => [...t.slice(-3), { id, kind, text }])
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), kind === 'error' ? 6000 : 3500)
  }, [])

  const api = useRef<ToastApi>({
    ok: (text) => push('ok', text),
    error: (e) => push('error', typeof e === 'string' ? e : errorMessage(e)),
  }).current

  return (
    <ToastCtx.Provider value={api}>
      {children}
      <div className="adm-toasts" role="status" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className={`adm-toast ${t.kind}`}>
            {t.kind === 'ok' ? <CheckCircle2 size={18} /> : <XCircle size={18} />}
            <span>{t.text}</span>
            <button aria-label="Fechar aviso" onClick={() => setToasts((all) => all.filter((x) => x.id !== t.id))}>
              <X size={14} />
            </button>
          </div>
        ))}
      </div>
    </ToastCtx.Provider>
  )
}

// ================================================================== modal

interface ModalProps {
  title: string
  subtitle?: string
  onClose: () => void
  children: ReactNode
  footer?: ReactNode
  wide?: boolean
  /** Impede fechar (ex.: enquanto salva). */
  busy?: boolean
}

export function Modal({ title, subtitle, onClose, children, footer, wide, busy }: ModalProps) {
  const titleId = useId()
  const ref = useRef<HTMLDivElement>(null)
  const restore = useRef<Element | null>(null)
  const closeRef = useRef(onClose)
  closeRef.current = busy ? () => {} : onClose

  useEffect(() => {
    restore.current = document.activeElement
    const first = ref.current?.querySelector<HTMLElement>('[data-autofocus], input:not([type=hidden]), select, textarea, button')
    first?.focus()
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') closeRef.current()
      if (e.key === 'Tab' && ref.current) {
        // Mantém o Tab dentro do modal.
        const items = [...ref.current.querySelectorAll<HTMLElement>('a[href], button:not([disabled]), input:not([disabled]), select, textarea')]
        if (!items.length) return
        const [a, b] = [items[0], items[items.length - 1]]
        if (e.shiftKey && document.activeElement === a) {
          e.preventDefault()
          b.focus()
        } else if (!e.shiftKey && document.activeElement === b) {
          e.preventDefault()
          a.focus()
        }
      }
    }
    document.addEventListener('keydown', onKey)
    document.body.classList.add('adm-modal-open')
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.classList.remove('adm-modal-open')
      ;(restore.current as HTMLElement | null)?.focus?.()
    }
  }, [])

  return createPortal(
    <div className="adm-modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && closeRef.current()}>
      <div ref={ref} className={`adm-modal ${wide ? 'wide' : ''}`} role="dialog" aria-modal="true" aria-labelledby={titleId}>
        <header className="adm-modal-head">
          <div>
            <h2 id={titleId}>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button className="adm-icon-btn" onClick={() => closeRef.current()} aria-label="Fechar" disabled={busy}>
            <X size={18} />
          </button>
        </header>
        <div className="adm-modal-body">{children}</div>
        {footer && <footer className="adm-modal-foot">{footer}</footer>}
      </div>
    </div>,
    document.body,
  )
}

// ================================================================== confirmação

interface ConfirmState {
  title: string
  message: ReactNode
  confirmLabel?: string
  action: () => Promise<unknown>
}

/** Modal "Tem certeza?" para exclusões: `confirm({title, message, action})`. */
export function useConfirm() {
  const [state, setState] = useState<ConfirmState | null>(null)
  const [busy, setBusy] = useState(false)
  const toast = useToast()

  const element = state && (
    <Modal
      title={state.title}
      onClose={() => setState(null)}
      busy={busy}
      footer={
        <>
          <button className="adm-btn ghost" onClick={() => setState(null)} disabled={busy}>
            Cancelar
          </button>
          <button
            className="adm-btn danger"
            data-autofocus
            disabled={busy}
            onClick={async () => {
              setBusy(true)
              try {
                await state.action()
                setState(null)
              } catch (e) {
                toast.error(e)
              } finally {
                setBusy(false)
              }
            }}
          >
            {busy && <Loader2 size={16} className="adm-spin" />}
            {state.confirmLabel ?? 'Excluir'}
          </button>
        </>
      }
    >
      <div className="adm-confirm">
        <span className="adm-confirm-icon">
          <AlertTriangle size={22} />
        </span>
        <div>{state.message}</div>
      </div>
    </Modal>
  )
  return { confirm: setState, element }
}

// ================================================================== pequenos componentes

export function Switch({
  checked,
  onChange,
  label,
  disabled,
}: {
  checked: boolean
  onChange: (v: boolean) => void
  label: string
  disabled?: boolean
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      title={label}
      className={`adm-switch ${checked ? 'on' : ''}`}
      disabled={disabled}
      onClick={() => onChange(!checked)}
    >
      <span />
    </button>
  )
}

export type BadgeTone = 'ok' | 'warn' | 'off' | 'danger' | 'info' | 'hot'

export function Badge({ tone, children }: { tone: BadgeTone; children: ReactNode }) {
  return <span className={`adm-badge ${tone}`}>{children}</span>
}

export function Spinner({ label = 'Carregando…' }: { label?: string }) {
  return (
    <div className="adm-loading" aria-busy="true">
      <Loader2 size={22} className="adm-spin" />
      <span>{label}</span>
    </div>
  )
}

export function Empty({ icon, title, text }: { icon: ReactNode; title: string; text?: string }) {
  return (
    <div className="adm-empty">
      <span className="adm-empty-icon">{icon}</span>
      <strong>{title}</strong>
      {text && <p>{text}</p>}
    </div>
  )
}

export function Field({ label, hint, children, full }: { label: string; hint?: string; children: ReactNode; full?: boolean }) {
  return (
    <label className={`adm-field ${full ? 'full' : ''}`}>
      <span className="adm-field-label">{label}</span>
      {children}
      {hint && <span className="adm-field-hint">{hint}</span>}
    </label>
  )
}

export function SectionHead({ title, text, actions }: { title: string; text?: string; actions?: ReactNode }) {
  return (
    <header className="adm-section-head">
      <div>
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {actions && <div className="adm-section-actions">{actions}</div>}
    </header>
  )
}

// ================================================================== dados

/**
 * Carrega da API e recarrega quando `deps` mudam (com debounce opcional para buscas).
 * `reload()` refaz a chamada sem mostrar o spinner de novo; `setData` permite atualização otimista.
 */
export function useAdminData<T>(load: () => Promise<T>, deps: unknown[], debounceMs = 0) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const loadRef = useRef(load)
  loadRef.current = load
  const seq = useRef(0)

  const run = useCallback(async () => {
    const mine = ++seq.current
    setLoading(true)
    try {
      const d = await loadRef.current()
      if (mine === seq.current) {
        setData(d)
        setError(null)
      }
    } catch (e) {
      if (mine === seq.current) setError(errorMessage(e))
    } finally {
      if (mine === seq.current) setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (!debounceMs) {
      run()
      return
    }
    const t = setTimeout(run, debounceMs)
    return () => clearTimeout(t)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)

  return { data, setData, error, loading, reload: run }
}

export const fmtInt = (n: number) => n.toLocaleString('pt-BR')
/** "1 usuário" / "3 usuários". */
export const plural = (n: number, one: string, many: string) => `${fmtInt(n)} ${n === 1 ? one : many}`
export const fmtPct = (n: number) => `${n.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`

export function fmtDate(iso: string | null) {
  if (!iso) return '—'
  return new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: 'short', year: 'numeric' })
}

/** Dias até a data (negativo = já passou). */
export function daysUntil(iso: string | null) {
  if (!iso) return null
  return Math.ceil((new Date(iso).getTime() - Date.now()) / 86_400_000)
}
