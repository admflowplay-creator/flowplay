import { CalendarPlus, KeyRound, Loader2, Pause, Pencil, Play, Plus, Search, Trash2, UserPlus, Users, Wand2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { adminApi, type AdminReseller, type AdminUser, type Page, type PlanStatus } from '../api'
import {
  Badge,
  daysUntil,
  Empty,
  Field,
  fmtDate,
  plural,
  Modal,
  SectionHead,
  Spinner,
  useAdminData,
  useConfirm,
  useToast,
  type BadgeTone,
} from '../ui'

const STATUS: Record<AdminUser['effective_status'], { label: string; tone: BadgeTone }> = {
  ativo: { label: 'Ativo', tone: 'ok' },
  expirado: { label: 'Expirado', tone: 'warn' },
  suspenso: { label: 'Suspenso', tone: 'danger' },
  cancelado: { label: 'Cancelado', tone: 'off' },
}

const PLANS = ['Flow Play Premium', 'Flow Play Padrão', 'Flow Play Básico']

export function UsersSection() {
  const toast = useToast()
  const { confirm, element: confirmModal } = useConfirm()
  const [q, setQ] = useState('')
  const [params] = useSearchParams()
  const [reseller, setReseller] = useState(params.get('revendedor') ?? '')
  const [status, setStatus] = useState('')
  const [editing, setEditing] = useState<AdminUser | 'new' | null>(null)
  const [resetting, setResetting] = useState<AdminUser | null>(null)
  const [pending, setPending] = useState<string | null>(null)

  const resellers = useAdminData(() => adminApi<Page<AdminReseller>>('/resellers'), [])
  const users = useAdminData(
    () => adminApi<Page<AdminUser>>('/users', { query: { q, reseller_id: reseller, plan_status: status, limit: 500 } }),
    [q, reseller, status],
    q ? 250 : 0,
  )

  function replace(u: AdminUser) {
    users.setData((d) => d && { ...d, items: d.items.map((x) => (x.id === u.id ? u : x)) })
  }

  async function quick(u: AdminUser, key: string, body: object, done: (u: AdminUser) => string) {
    setPending(`${u.id}:${key}`)
    try {
      const updated = await adminApi<AdminUser>(`/users/${u.id}`, { method: 'PATCH', body })
      replace(updated)
      toast.ok(done(updated))
    } catch (e) {
      toast.error(e)
    } finally {
      setPending(null)
    }
  }

  const isBusy = (u: AdminUser, key: string) => pending === `${u.id}:${key}`
  const items = users.data?.items ?? []

  return (
    <section className="adm-section">
      <SectionHead
        title="Usuários"
        text="Assinantes de todos os revendedores: validade, status do plano e acesso."
        actions={
          <button className="adm-btn primary" onClick={() => setEditing('new')}>
            <UserPlus size={17} /> Novo Usuário
          </button>
        }
      />

      <div className="adm-toolbar">
        <label className="adm-search">
          <Search size={17} aria-hidden="true" />
          <input type="search" placeholder="Buscar por nome ou e-mail" aria-label="Buscar usuários" value={q} onChange={(e) => setQ(e.target.value)} />
          {users.loading && users.data && <Loader2 size={15} className="adm-spin" />}
        </label>
        <select className="adm-select" aria-label="Filtrar por revendedor" value={reseller} onChange={(e) => setReseller(e.target.value)}>
          <option value="">Todos os revendedores</option>
          {resellers.data?.items.map((r) => (
            <option key={r.id} value={r.id}>
              {r.name}
            </option>
          ))}
        </select>
        <select className="adm-select" aria-label="Filtrar por status" value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">Todos os status</option>
          <option value="ativo">Ativos</option>
          <option value="expirado">Expirados</option>
          <option value="suspenso">Suspensos</option>
          <option value="cancelado">Cancelados</option>
        </select>
        {users.data && <span className="adm-count">{plural(users.data.total, 'usuário', 'usuários')}</span>}
      </div>

      {!users.data && users.loading && <Spinner />}
      {!users.data && users.error && <Empty icon={<Users />} title="Não foi possível carregar os usuários" text={users.error} />}
      {users.data && items.length === 0 && (
        <Empty icon={<Users />} title="Nenhum usuário encontrado" text={q || reseller || status ? 'Ajuste a busca ou os filtros.' : 'Cadastre o primeiro assinante.'} />
      )}

      {items.length > 0 && (
        <div className="adm-table-wrap glass">
          <table className="adm-table">
            <thead>
              <tr>
                <th scope="col">Usuário</th>
                <th scope="col">Revendedor</th>
                <th scope="col">Plano</th>
                <th scope="col">Status</th>
                <th scope="col">Validade</th>
                <th scope="col" className="actions">
                  Ações
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((u) => {
                const st = STATUS[u.effective_status]
                const days = daysUntil(u.expires_at)
                const active = u.plan_status === 'ativo'
                return (
                  <tr key={u.id}>
                    <td data-label="Usuário">
                      <div className="adm-user">
                        <span className="adm-avatar">{u.name.trim()[0]?.toUpperCase() ?? '?'}</span>
                        <span>
                          <strong>{u.name}</strong>
                          <small>{u.email}</small>
                        </span>
                      </div>
                    </td>
                    <td data-label="Revendedor">{u.reseller_name ?? '—'}</td>
                    <td data-label="Plano">{u.plan_name ?? '—'}</td>
                    <td data-label="Status">
                      <Badge tone={st.tone}>{st.label}</Badge>
                    </td>
                    <td data-label="Validade">
                      <span className="adm-date">
                        {fmtDate(u.expires_at)}
                        {days !== null && (
                          <small className={days < 0 ? 'late' : days <= 7 ? 'soon' : ''}>
                            {days < 0 ? `venceu há ${-days} d` : days === 0 ? 'vence hoje' : `em ${days} d`}
                          </small>
                        )}
                      </span>
                    </td>
                    <td className="actions">
                      <div className="adm-row-actions">
                        <button
                          className="adm-chip"
                          disabled={isBusy(u, 'renew')}
                          onClick={() => quick(u, 'renew', { renew_days: 30 }, (x) => `${x.name}: validade até ${fmtDate(x.expires_at)}.`)}
                        >
                          {isBusy(u, 'renew') ? <Loader2 size={14} className="adm-spin" /> : <CalendarPlus size={14} />} +30 dias
                        </button>
                        <button
                          className={`adm-chip ${active ? 'warn' : 'ok'}`}
                          disabled={isBusy(u, 'status')}
                          onClick={() =>
                            quick(u, 'status', { plan_status: active ? 'suspenso' : 'ativo' }, (x) =>
                              x.plan_status === 'ativo' ? `Assinatura de ${x.name} ativada.` : `Assinatura de ${x.name} suspensa.`,
                            )
                          }
                        >
                          {isBusy(u, 'status') ? <Loader2 size={14} className="adm-spin" /> : active ? <Pause size={14} /> : <Play size={14} />}
                          {active ? 'Suspender' : 'Ativar'}
                        </button>
                        <button className="adm-chip" onClick={() => setResetting(u)}>
                          <KeyRound size={14} /> Redefinir Senha
                        </button>
                        <button className="adm-icon-btn" aria-label={`Editar ${u.name}`} title="Editar" onClick={() => setEditing(u)}>
                          <Pencil size={16} />
                        </button>
                        <button
                          className="adm-icon-btn danger"
                          aria-label={`Excluir ${u.name}`}
                          title="Excluir"
                          onClick={() =>
                            confirm({
                              title: 'Excluir usuário?',
                              message: (
                                <p>
                                  <strong>{u.name}</strong> ({u.email}) perde o acesso imediatamente. O histórico de reprodução e os favoritos
                                  também serão apagados. Esta ação não pode ser desfeita.
                                </p>
                              ),
                              action: async () => {
                                await adminApi(`/users/${u.id}`, { method: 'DELETE' })
                                users.setData((d) => d && { total: d.total - 1, items: d.items.filter((x) => x.id !== u.id) })
                                resellers.reload()
                                toast.ok(`Usuário ${u.name} excluído.`)
                              },
                            })
                          }
                        >
                          <Trash2 size={16} />
                        </button>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <UserModal
          user={editing === 'new' ? null : editing}
          resellers={resellers.data?.items ?? []}
          onClose={() => setEditing(null)}
          onSaved={(u, created) => {
            setEditing(null)
            if (created) {
              users.reload()
              resellers.reload()
            } else replace(u)
            toast.ok(created ? `Usuário ${u.name} criado.` : `Dados de ${u.name} salvos.`)
          }}
        />
      )}
      {resetting && (
        <ResetPasswordModal
          user={resetting}
          onClose={() => setResetting(null)}
          onDone={() => {
            toast.ok(`Senha de ${resetting.name} redefinida.`)
            setResetting(null)
          }}
        />
      )}
      {confirmModal}
    </section>
  )
}

// ------------------------------------------------------------------ modais

function toDateInput(iso: string | null) {
  return iso ? iso.slice(0, 10) : ''
}

function generatePassword() {
  const chars = 'abcdefghjkmnpqrstuvwxyz23456789'
  const bytes = crypto.getRandomValues(new Uint8Array(10))
  return Array.from(bytes, (b) => chars[b % chars.length]).join('')
}

function UserModal({
  user,
  resellers,
  onClose,
  onSaved,
}: {
  user: AdminUser | null
  resellers: AdminReseller[]
  onClose: () => void
  onSaved: (u: AdminUser, created: boolean) => void
}) {
  const toast = useToast()
  const defaultExpiry = new Date(Date.now() + 30 * 86_400_000).toISOString()
  const [form, setForm] = useState({
    name: user?.name ?? '',
    email: user?.email ?? '',
    password: '',
    reseller_id: String(user?.reseller_id ?? resellers.find((r) => r.active)?.id ?? ''),
    plan_name: user?.plan_name ?? PLANS[0],
    plan_status: (user?.plan_status ?? 'ativo') as PlanStatus,
    expires_at: toDateInput(user?.expires_at ?? defaultExpiry),
  })
  const [busy, setBusy] = useState(false)
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }))

  function addDays(days: number) {
    const now = new Date()
    const current = form.expires_at ? new Date(`${form.expires_at}T23:59:00`) : now
    const base = current > now ? current : now
    setForm((f) => ({ ...f, expires_at: new Date(base.getTime() + days * 86_400_000).toISOString().slice(0, 10) }))
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    const body = {
      name: form.name,
      email: form.email,
      reseller_id: Number(form.reseller_id),
      plan_name: form.plan_name,
      plan_status: form.plan_status,
      expires_at: form.expires_at ? `${form.expires_at}T23:59:00-03:00` : null,
      ...(user ? {} : { password: form.password }),
    }
    try {
      const saved = user
        ? await adminApi<AdminUser>(`/users/${user.id}`, { method: 'PATCH', body })
        : await adminApi<AdminUser>('/users', { method: 'POST', body })
      onSaved(saved, !user)
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={user ? 'Editar usuário' : 'Novo Usuário'}
      subtitle={user ? user.email : 'A senha é guardada com hash PBKDF2; envie-a ao cliente por um canal seguro.'}
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-user-form" className="adm-btn primary" disabled={busy}>
            {busy ? <Loader2 size={16} className="adm-spin" /> : user ? <Pencil size={16} /> : <Plus size={16} />}
            {user ? 'Salvar alterações' : 'Criar usuário'}
          </button>
        </>
      }
    >
      <form id="adm-user-form" className="adm-form" onSubmit={submit}>
        <Field label="Nome completo">
          <input required maxLength={120} value={form.name} onChange={set('name')} />
        </Field>
        <Field label="E-mail">
          <input required type="email" value={form.email} onChange={set('email')} />
        </Field>
        {!user && (
          <Field label="Senha inicial" hint="Mínimo de 6 caracteres.">
            <div className="adm-input-row">
              <input required minLength={6} maxLength={128} value={form.password} onChange={set('password')} autoComplete="new-password" />
              <button type="button" className="adm-btn ghost" onClick={() => setForm((f) => ({ ...f, password: generatePassword() }))}>
                <Wand2 size={15} /> Gerar
              </button>
            </div>
          </Field>
        )}
        <Field label="Revendedor">
          <select required value={form.reseller_id} onChange={set('reseller_id')}>
            <option value="" disabled>
              Selecione…
            </option>
            {resellers.map((r) => (
              <option key={r.id} value={r.id}>
                {r.name}
                {r.active ? '' : ' (inativo)'}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Plano">
          <input list="adm-plans" value={form.plan_name} onChange={set('plan_name')} maxLength={80} />
          <datalist id="adm-plans">
            {PLANS.map((p) => (
              <option key={p} value={p} />
            ))}
          </datalist>
        </Field>
        <Field label="Status da assinatura">
          <select value={form.plan_status} onChange={set('plan_status')}>
            <option value="ativo">Ativo</option>
            <option value="suspenso">Suspenso</option>
            <option value="cancelado">Cancelado</option>
          </select>
        </Field>
        <Field label="Válido até" full>
          <div className="adm-input-row">
            <input type="date" value={form.expires_at} onChange={set('expires_at')} />
            {[30, 90, 365].map((d) => (
              <button key={d} type="button" className="adm-chip" onClick={() => addDays(d)}>
                +{d} dias
              </button>
            ))}
          </div>
        </Field>
      </form>
    </Modal>
  )
}

function ResetPasswordModal({ user, onClose, onDone }: { user: AdminUser; onClose: () => void; onDone: () => void }) {
  const toast = useToast()
  const [password, setPassword] = useState(generatePassword)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      await adminApi(`/users/${user.id}`, { method: 'PATCH', body: { password } })
      onDone()
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Redefinir senha"
      subtitle={`${user.name} • ${user.email}`}
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-reset-form" className="adm-btn primary" disabled={busy || password.length < 6}>
            {busy ? <Loader2 size={16} className="adm-spin" /> : <KeyRound size={16} />} Redefinir senha
          </button>
        </>
      }
    >
      <form id="adm-reset-form" className="adm-form single" onSubmit={submit}>
        <Field label="Nova senha" hint="Copie e envie ao cliente antes de confirmar: ela não poderá ser vista depois.">
          <div className="adm-input-row">
            <input required minLength={6} maxLength={128} value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
            <button type="button" className="adm-btn ghost" onClick={() => setPassword(generatePassword())}>
              <Wand2 size={15} /> Gerar
            </button>
          </div>
        </Field>
      </form>
    </Modal>
  )
}
