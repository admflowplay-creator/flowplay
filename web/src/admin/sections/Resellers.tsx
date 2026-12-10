import { Building2, Link2, Loader2, Pencil, Plus, Users } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { adminApi, type AdminReseller, type Page } from '../api'
import { Badge, Empty, Field, fmtInt, Modal, SectionHead, Spinner, Switch, useAdminData, useToast } from '../ui'

function slugify(text: string) {
  return text
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
}

export function ResellersSection() {
  const toast = useToast()
  const { data, setData, error, loading } = useAdminData(() => adminApi<Page<AdminReseller>>('/resellers'), [])
  const [editing, setEditing] = useState<AdminReseller | 'new' | null>(null)
  const [pending, setPending] = useState<number | null>(null)

  function replace(r: AdminReseller) {
    setData((d) => d && { ...d, items: d.items.map((x) => (x.id === r.id ? r : x)) })
  }

  async function toggle(r: AdminReseller, active: boolean) {
    setPending(r.id)
    try {
      replace(await adminApi<AdminReseller>(`/resellers/${r.id}`, { method: 'PATCH', body: { active } }))
      toast.ok(active ? `${r.name} reativado.` : `${r.name} desativado: os clientes dele não conseguem entrar.`)
    } catch (e) {
      toast.error(e)
    } finally {
      setPending(null)
    }
  }

  const items = data?.items ?? []
  const totalClients = items.reduce((n, r) => n + r.users, 0)

  return (
    <section className="adm-section">
      <SectionHead
        title="Revendedores"
        text={data ? `${items.filter((r) => r.active).length} parceiros ativos • ${fmtInt(totalClients)} clientes vinculados` : 'Parceiros white label e seus clientes.'}
        actions={
          <button className="adm-btn primary" onClick={() => setEditing('new')}>
            <Plus size={17} /> Novo Revendedor
          </button>
        }
      />
      {!data && loading && <Spinner />}
      {!data && error && <Empty icon={<Building2 />} title="Não foi possível carregar os revendedores" text={error} />}
      {data && items.length === 0 && <Empty icon={<Building2 />} title="Nenhum revendedor cadastrado" />}

      <div className="adm-cards">
        {items.map((r) => (
          <article key={r.id} className={`adm-card glass ${r.active ? '' : 'inactive'}`}>
            <header>
              <span className="adm-card-icon">
                <Building2 size={20} />
              </span>
              <div className="adm-card-title">
                <h3>{r.name}</h3>
                <span className="adm-mono">
                  <Link2 size={12} /> {r.slug}
                </span>
              </div>
              <Badge tone={r.active ? 'ok' : 'off'}>{r.active ? 'Ativo' : 'Inativo'}</Badge>
            </header>
            <Link to={`/admin/usuarios?revendedor=${r.id}`} className="adm-card-stat" title="Ver clientes">
              <strong>{fmtInt(r.users)}</strong>
              <span>
                <Users size={14} /> {r.users === 1 ? 'cliente' : 'clientes'}
              </span>
            </Link>
            <footer>
              <span className="adm-switch-row">
                {pending === r.id ? <Loader2 size={16} className="adm-spin" /> : null}
                <Switch checked={r.active} label={r.active ? `Desativar ${r.name}` : `Ativar ${r.name}`} disabled={pending === r.id} onChange={(v) => toggle(r, v)} />
                {r.active ? 'Ativo' : 'Inativo'}
              </span>
              <button className="adm-btn ghost small" onClick={() => setEditing(r)}>
                <Pencil size={14} /> Editar
              </button>
            </footer>
          </article>
        ))}
      </div>

      {editing && (
        <ResellerModal
          reseller={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={(r, created) => {
            setEditing(null)
            if (created) setData((d) => d && { total: d.total + 1, items: [...d.items, r].sort((a, b) => a.name.localeCompare(b.name)) })
            else replace(r)
            toast.ok(created ? `Revendedor ${r.name} cadastrado.` : `Revendedor ${r.name} atualizado.`)
          }}
        />
      )}
    </section>
  )
}

function ResellerModal({
  reseller,
  onClose,
  onSaved,
}: {
  reseller: AdminReseller | null
  onClose: () => void
  onSaved: (r: AdminReseller, created: boolean) => void
}) {
  const toast = useToast()
  const [name, setName] = useState(reseller?.name ?? '')
  const [slug, setSlug] = useState(reseller?.slug ?? '')
  const [slugTouched, setSlugTouched] = useState(!!reseller)
  const [active, setActive] = useState(reseller?.active ?? true)
  const [busy, setBusy] = useState(false)
  const effectiveSlug = slugTouched ? slug : slugify(name)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    const body = { name, slug: effectiveSlug, active }
    try {
      const saved = reseller
        ? await adminApi<AdminReseller>(`/resellers/${reseller.id}`, { method: 'PATCH', body })
        : await adminApi<AdminReseller>('/resellers', { method: 'POST', body })
      onSaved(saved, !reseller)
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={reseller ? 'Editar revendedor' : 'Novo revendedor'}
      subtitle="O slug identifica o parceiro nos apps white label (login como convidado e campanhas)."
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-reseller-form" className="adm-btn primary" disabled={busy}>
            {busy && <Loader2 size={16} className="adm-spin" />}
            {reseller ? 'Salvar alterações' : 'Cadastrar'}
          </button>
        </>
      }
    >
      <form id="adm-reseller-form" className="adm-form single" onSubmit={submit}>
        <Field label="Nome do parceiro">
          <input required maxLength={120} value={name} onChange={(e) => setName(e.target.value)} placeholder="Ex.: Sul Fibra Telecom" />
        </Field>
        <Field label="Slug" hint="Letras minúsculas, números e hífens.">
          <input
            required
            pattern="[a-z0-9]+(-[a-z0-9]+)*"
            value={effectiveSlug}
            onChange={(e) => {
              setSlugTouched(true)
              setSlug(e.target.value.toLowerCase())
            }}
            className="adm-mono"
          />
        </Field>
        <div className="adm-switch-row">
          <Switch checked={active} onChange={setActive} label="Revendedor ativo" />
          {active ? 'Ativo: clientes conseguem entrar' : 'Inativo: login bloqueado para os clientes'}
        </div>
      </form>
    </Modal>
  )
}
