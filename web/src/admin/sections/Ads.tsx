import { Eye, Loader2, Megaphone, MousePointerClick, Pencil, Plus, QrCode, Trash2 } from 'lucide-react'
import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { API_URL } from '../../api/client'
import { movies } from '../../data/catalog'
import type { PauseAd, VideoItem } from '../../data/types'
import { PauseAdOverlay } from '../../pages/PauseAdOverlay'
import '../../pages/PauseAdOverlay.css'
import { adminApi, type AdminAd, type AdminReseller, type Page } from '../api'
import { Badge, Empty, Field, fmtInt, fmtPct, plural, Modal, SectionHead, Spinner, Switch, useAdminData, useConfirm, useToast } from '../ui'

const DEFAULT_BG = ['#FF5500', '#FF007A', '#6800FF']
const DEFAULT_ACCENT = '#FF007A'

const splitBg = (raw: string | null | undefined) =>
  (raw ?? '')
    .split(',')
    .map((c) => c.trim())
    .filter(Boolean)

export function AdsSection() {
  const toast = useToast()
  const { confirm, element: confirmModal } = useConfirm()
  const ads = useAdminData(() => adminApi<Page<AdminAd>>('/ads'), [])
  const resellers = useAdminData(() => adminApi<Page<AdminReseller>>('/resellers'), [])
  const [editing, setEditing] = useState<AdminAd | 'new' | null>(null)
  const [pending, setPending] = useState<string | null>(null)

  function replace(a: AdminAd) {
    ads.setData((d) => d && { ...d, items: d.items.map((x) => (x.id === a.id ? a : x)) })
  }

  async function toggle(a: AdminAd, active: boolean) {
    setPending(a.id)
    replace({ ...a, active })
    try {
      replace(await adminApi<AdminAd>(`/ads/${a.id}`, { method: 'PATCH', body: { active } }))
      toast.ok(active ? `Campanha ${a.brand} ativada.` : `Campanha ${a.brand} pausada.`)
    } catch (e) {
      replace(a)
      toast.error(e)
    } finally {
      setPending(null)
    }
  }

  const items = ads.data?.items ?? []
  const totals = items.reduce(
    (t, a) => ({ imp: t.imp + a.metrics.impressions, scans: t.scans + a.metrics.scans }),
    { imp: 0, scans: 0 },
  )

  return (
    <section className="adm-section">
      <SectionHead
        title="Pause Ads & Afiliados"
        text={
          ads.data
            ? `${items.filter((a) => a.active).length} de ${items.length} campanhas no ar • ${plural(totals.imp, 'impressão', 'impressões')} • ${plural(totals.scans, 'scan', 'scans')}`
            : 'Campanhas exibidas na tela de pausa, com QR Code rastreado.'
        }
        actions={
          <button className="adm-btn primary" onClick={() => setEditing('new')}>
            <Plus size={17} /> Nova Campanha
          </button>
        }
      />
      {!ads.data && ads.loading && <Spinner />}
      {!ads.data && ads.error && <Empty icon={<Megaphone />} title="Não foi possível carregar as campanhas" text={ads.error} />}
      {ads.data && items.length === 0 && <Empty icon={<Megaphone />} title="Nenhuma campanha" text="Crie a primeira campanha de Pause Ad." />}

      <div className="adm-ads">
        {items.map((a) => {
          const bg = splitBg(a.background_raw)
          return (
            <article key={a.id} className={`adm-ad glass ${a.active ? '' : 'inactive'}`}>
              <div
                className="adm-ad-thumb"
                style={{ background: a.creative_url ? `center/cover url("${a.creative_url}")` : `linear-gradient(135deg, ${(bg.length ? bg : DEFAULT_BG).join(', ')})` }}
                aria-hidden="true"
              >
                {!a.creative_url && <span>{a.brand}</span>}
              </div>
              <div className="adm-ad-body">
                <div className="adm-ad-title">
                  <h3>{a.brand}</h3>
                  <Badge tone={a.active ? 'ok' : 'off'}>{a.active ? 'Ativa' : 'Inativa'}</Badge>
                  <Badge tone="info">{a.reseller_name ?? 'Toda a rede'}</Badge>
                </div>
                <p className="adm-ad-headline">{a.headline.replace(/\n/g, ' ')}</p>
                <a className="adm-ad-link" href={a.target_url} target="_blank" rel="noreferrer">
                  {a.display_url}
                </a>
              </div>
              <dl className="adm-ad-metrics">
                <div>
                  <dt>
                    <Eye size={13} /> Impressões
                  </dt>
                  <dd>{fmtInt(a.metrics.impressions)}</dd>
                </div>
                <div>
                  <dt>
                    <QrCode size={13} /> Scans
                  </dt>
                  <dd>{fmtInt(a.metrics.scans)}</dd>
                </div>
                <div>
                  <dt>
                    <MousePointerClick size={13} /> CTR
                  </dt>
                  <dd>{fmtPct(a.metrics.ctr)}</dd>
                </div>
              </dl>
              <div className="adm-ad-actions">
                <span className="adm-switch-row">
                  <Switch checked={a.active} disabled={pending === a.id} label={a.active ? `Pausar ${a.brand}` : `Ativar ${a.brand}`} onChange={(v) => toggle(a, v)} />
                  {a.active ? 'No ar' : 'Pausada'}
                </span>
                <button className="adm-icon-btn" aria-label={`Editar ${a.brand}`} title="Editar" onClick={() => setEditing(a)}>
                  <Pencil size={16} />
                </button>
                <button
                  className="adm-icon-btn danger"
                  aria-label={`Excluir ${a.brand}`}
                  title="Excluir"
                  onClick={() =>
                    confirm({
                      title: 'Excluir campanha?',
                      message: (
                        <p>
                          A campanha <strong>{a.brand}</strong> sai do ar e as métricas dela ({fmtInt(a.metrics.impressions)} impressões,{' '}
                          {fmtInt(a.metrics.scans)} scans) serão apagadas. QR Codes já exibidos deixam de funcionar.
                        </p>
                      ),
                      action: async () => {
                        await adminApi(`/ads/${a.id}`, { method: 'DELETE' })
                        ads.setData((d) => d && { total: d.total - 1, items: d.items.filter((x) => x.id !== a.id) })
                        toast.ok(`Campanha ${a.brand} excluída.`)
                      },
                    })
                  }
                >
                  <Trash2 size={16} />
                </button>
              </div>
            </article>
          )
        })}
      </div>

      {editing && (
        <AdModal
          ad={editing === 'new' ? null : editing}
          resellers={resellers.data?.items ?? []}
          onClose={() => setEditing(null)}
          onSaved={(a, created) => {
            setEditing(null)
            if (created) ads.reload()
            else replace(a)
            toast.ok(created ? `Campanha ${a.brand} criada.` : `Campanha ${a.brand} salva.`)
          }}
        />
      )}
      {confirmModal}
    </section>
  )
}

// ------------------------------------------------------------------ criação / edição

interface AdForm {
  brand: string
  headline: string
  subhead: string
  creative_url: string
  cta_text: string
  target_url: string
  reseller_id: string
  active: boolean
  accent: string
  bg: string[]
}

function AdModal({
  ad,
  resellers,
  onClose,
  onSaved,
}: {
  ad: AdminAd | null
  resellers: AdminReseller[]
  onClose: () => void
  onSaved: (a: AdminAd, created: boolean) => void
}) {
  const toast = useToast()
  const [form, setForm] = useState<AdForm>(() => {
    const bg = splitBg(ad?.background_raw)
    return {
      brand: ad?.brand ?? '',
      headline: ad?.headline ?? '',
      subhead: ad?.subhead ?? '',
      creative_url: ad?.creative_url ?? '',
      cta_text: ad?.cta_text ?? 'Seja um Revendedor ou Anuncie',
      target_url: ad?.target_url.replace(/[?&]utm_source=flowplay.*$/, '') ?? 'https://',
      reseller_id: ad?.reseller_id ? String(ad.reseller_id) : '',
      active: ad?.active ?? true,
      accent: ad?.accent ?? DEFAULT_ACCENT,
      bg: [0, 1, 2].map((i) => bg[i] ?? DEFAULT_BG[i]),
    }
  })
  const [busy, setBusy] = useState(false)
  const set = (k: keyof AdForm) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }))

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    const body = {
      brand: form.brand,
      headline: form.headline,
      subhead: form.subhead || null,
      creative_url: form.creative_url || null,
      cta_text: form.cta_text,
      target_url: form.target_url,
      reseller_id: form.reseller_id ? Number(form.reseller_id) : null,
      active: form.active,
      accent: form.accent,
      background: [...form.bg, '#09090F'].join(','),
    }
    try {
      const saved = ad
        ? await adminApi<AdminAd>(`/ads/${ad.id}`, { method: 'PATCH', body })
        : await adminApi<AdminAd>('/ads', { method: 'POST', body })
      onSaved(saved, !ad)
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      wide
      title={ad ? `Editar campanha • ${ad.brand}` : 'Nova campanha'}
      subtitle="O QR Code aponta para o link rastreado da API: cada leitura conta um scan e redireciona com UTM."
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-ad-form" className="adm-btn primary" disabled={busy}>
            {busy && <Loader2 size={16} className="adm-spin" />}
            {ad ? 'Salvar campanha' : 'Criar campanha'}
          </button>
        </>
      }
    >
      <div className="adm-ad-editor">
        <form id="adm-ad-form" className="adm-form" onSubmit={submit}>
          <Field label="Marca / anunciante">
            <input required maxLength={80} value={form.brand} onChange={set('brand')} placeholder="Ex.: Nexus Fibra" />
          </Field>
          <Field label="Revendedor">
            <select value={form.reseller_id} onChange={set('reseller_id')}>
              <option value="">Toda a rede</option>
              {resellers.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Título" hint="Use Enter para quebrar a linha na tela de pausa." full>
            <textarea required rows={2} maxLength={120} value={form.headline} onChange={set('headline')} />
          </Field>
          <Field label="Subtítulo" full>
            <input maxLength={240} value={form.subhead} onChange={set('subhead')} />
          </Field>
          <Field label="Texto do botão (CTA)">
            <input required maxLength={60} value={form.cta_text} onChange={set('cta_text')} />
          </Field>
          <Field label="Link de destino">
            <input required type="url" value={form.target_url} onChange={set('target_url')} placeholder="https://" />
          </Field>
          <Field label="Imagem do criativo (opcional)" hint="URL de imagem 16:9. Sem ela, usa o degradê abaixo." full>
            <input type="url" value={form.creative_url} onChange={set('creative_url')} placeholder="https://…/criativo.jpg" />
          </Field>
          <div className="adm-field full">
            <span className="adm-field-label">Cores</span>
            <div className="adm-colors">
              {form.bg.map((c, i) => (
                <label key={i} className="adm-color">
                  <input
                    type="color"
                    value={c}
                    aria-label={`Cor ${i + 1} do degradê`}
                    onChange={(e) => setForm((f) => ({ ...f, bg: f.bg.map((x, j) => (j === i ? e.target.value : x)) }))}
                  />
                  <span>Fundo {i + 1}</span>
                </label>
              ))}
              <label className="adm-color">
                <input type="color" value={form.accent} aria-label="Cor de destaque da marca" onChange={set('accent')} />
                <span>Destaque</span>
              </label>
            </div>
          </div>
          <div className="adm-switch-row full">
            <Switch checked={form.active} onChange={(active) => setForm((f) => ({ ...f, active }))} label="Campanha ativa" />
            {form.active ? 'Ativa: entra no rodízio da tela de pausa' : 'Inativa: não é exibida'}
          </div>
        </form>
        <AdPreview form={form} ad={ad} />
      </div>
    </Modal>
  )
}

// ------------------------------------------------------------------ preview ao vivo

const STAGE_W = 1600
const STAGE_H = 900
const sampleItem: VideoItem = movies.find((m) => m.id === 'duna2') ?? movies[0]

function AdPreview({ form, ad }: { form: AdForm; ad: AdminAd | null }) {
  const wrap = useRef<HTMLDivElement>(null)
  const [scale, setScale] = useState(0.4)

  useEffect(() => {
    const el = wrap.current
    if (!el) return
    const ro = new ResizeObserver(([e]) => setScale(e.contentRect.width / STAGE_W))
    ro.observe(el)
    return () => ro.disconnect()
  }, [])

  const preview: PauseAd = useMemo(() => {
    const origin = API_URL.replace(/\/api\/v1$/, '')
    const display = form.target_url.replace(/^https?:\/\//i, '').split('?')[0] || 'seusite.com.br'
    return {
      id: ad?.id ?? 'preview',
      brand: form.brand || 'Sua marca',
      headline: form.headline || 'Título da campanha',
      subhead: form.subhead,
      imageUrl: form.creative_url || undefined,
      qrCodeUrl: ad?.qr_code_url ?? `${origin}/api/v1/ads/r/nova-campanha`,
      partnerLink: form.target_url,
      partnerCta: form.cta_text || 'Saiba mais',
      partnerDisplayUrl: display,
      background: [...form.bg, '#09090F'],
      accent: form.accent,
      disclosureLabel: 'Publicidade',
    }
  }, [form, ad])

  return (
    <div className="adm-preview">
      <div className="adm-preview-label">
        <Eye size={14} /> Preview ao vivo • tela de pausa
      </div>
      <div ref={wrap} className="adm-preview-frame" style={{ height: STAGE_H * scale }}>
        <div className="adm-preview-stage" style={{ width: STAGE_W, height: STAGE_H, transform: `scale(${scale})` }}>
          {sampleItem.backdropUrl && <img className="adm-preview-mini" src={sampleItem.backdropUrl} alt="" />}
          <PauseAdOverlay ad={preview} item={sampleItem} positionMs={47 * 60_000 + 12_000} preview onClose={() => {}} onResume={() => {}} onPartnerClick={() => {}} />
        </div>
      </div>
      <p className="adm-preview-note">
        <QrCode size={13} /> {ad ? 'QR real da campanha' : 'O QR definitivo é gerado ao salvar'} • leitura conta como scan
      </p>
    </div>
  )
}
