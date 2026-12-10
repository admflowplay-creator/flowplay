import {
  AlertTriangle,
  CheckCircle2,
  Clapperboard,
  FileUp,
  Flame,
  Link2,
  Loader2,
  Pencil,
  SatelliteDish,
  Search,
  Trash2,
  Tv,
  UploadCloud,
} from 'lucide-react'
import { useRef, useState, type DragEvent, type FormEvent } from 'react'
import {
  adminApi,
  CHANNEL_CATEGORIES,
  HUBS,
  type AdminChannel,
  type AdminMedia,
  type ImportReport,
  type Page,
} from '../api'
import { Badge, Empty, Field, fmtInt, plural, Modal, SectionHead, Spinner, Switch, useAdminData, useConfirm, useToast } from '../ui'

type Tab = 'movie' | 'series' | 'channels'

const TABS: { id: Tab; label: string; icon: typeof Tv }[] = [
  { id: 'movie', label: 'Filmes', icon: Clapperboard },
  { id: 'series', label: 'Séries', icon: Tv },
  { id: 'channels', label: 'Canais ao Vivo', icon: SatelliteDish },
]

export function CatalogSection() {
  const [tab, setTab] = useState<Tab>('movie')
  const [version, setVersion] = useState(0)

  return (
    <section className="adm-section">
      <SectionHead title="Catálogo & Importador M3U" text="Importe listas M3U e gerencie filmes, séries e canais ao vivo." />
      <Importer onImported={() => setVersion((v) => v + 1)} />

      <div className="adm-tabs" role="tablist" aria-label="Tipo de conteúdo">
        {TABS.map(({ id, label, icon: Icon }) => (
          <button
            key={id}
            role="tab"
            id={`adm-tab-${id}`}
            aria-selected={tab === id}
            aria-controls="adm-tabpanel"
            className={`adm-tab ${tab === id ? 'active' : ''}`}
            onClick={() => setTab(id)}
          >
            <Icon size={16} /> {label}
          </button>
        ))}
      </div>
      <div id="adm-tabpanel" role="tabpanel" aria-labelledby={`adm-tab-${tab}`}>
        {tab === 'channels' ? <ChannelsTable key={`c${version}`} /> : <MediaTable key={`${tab}${version}`} type={tab} />}
      </div>
    </section>
  )
}

// ================================================================== importador

function Importer({ onImported }: { onImported: () => void }) {
  const toast = useToast()
  const input = useRef<HTMLInputElement>(null)
  const [drag, setDrag] = useState(false)
  const [url, setUrl] = useState('')
  const [busy, setBusy] = useState<string | null>(null)
  const [report, setReport] = useState<{ source: string; data: ImportReport } | null>(null)

  async function send(form: FormData, source: string) {
    setBusy(source)
    setReport(null)
    try {
      const data = await adminApi<ImportReport>('/import-m3u', { method: 'POST', form, timeoutMs: 90_000 })
      setReport({ source, data })
      const created = data.movies_created + data.series_created + data.channels_created + data.episodes_created
      toast.ok(`Importação concluída: ${plural(created, 'item novo', 'itens novos')}.`)
      onImported()
    } catch (e) {
      toast.error(e)
    } finally {
      setBusy(null)
    }
  }

  function sendFile(file: File | undefined) {
    if (!file) return
    if (!/\.m3u8?$/i.test(file.name)) {
      toast.error('Envie um arquivo .m3u ou .m3u8.')
      return
    }
    const form = new FormData()
    form.append('file', file)
    send(form, file.name)
  }

  function sendUrl(e: FormEvent) {
    e.preventDefault()
    const form = new FormData()
    form.append('url', url.trim())
    send(form, url.trim())
  }

  function onDrop(e: DragEvent) {
    e.preventDefault()
    setDrag(false)
    sendFile(e.dataTransfer.files[0])
  }

  return (
    <div className="adm-import glass">
      <div
        className={`adm-drop ${drag ? 'drag' : ''} ${busy ? 'busy' : ''}`}
        onDragOver={(e) => {
          e.preventDefault()
          setDrag(true)
        }}
        onDragLeave={() => setDrag(false)}
        onDrop={onDrop}
      >
        {busy && busy !== url.trim() ? <Loader2 size={30} className="adm-spin" /> : <UploadCloud size={30} />}
        <strong>{busy && busy !== url.trim() ? `Importando ${busy}…` : 'Arraste um arquivo .m3u aqui'}</strong>
        <span>ou</span>
        <button type="button" className="adm-btn ghost small" onClick={() => input.current?.click()} disabled={!!busy}>
          <FileUp size={15} /> Escolher arquivo
        </button>
        <input
          ref={input}
          type="file"
          accept=".m3u,.m3u8,audio/x-mpegurl,application/vnd.apple.mpegurl"
          hidden
          onChange={(e) => {
            sendFile(e.target.files?.[0])
            e.target.value = ''
          }}
        />
      </div>

      <div className="adm-import-side">
        <form className="adm-import-url" onSubmit={sendUrl}>
          <Field label="Ou importe de uma URL" hint="Filmes: grupo com “Filmes”/“VOD” ou /movie/ na URL. Episódios: S01E02, T1 E2 ou 1x02 no título. O resto vira canal ao vivo.">
            <div className="adm-input-row">
              <span className="adm-input-icon">
                <Link2 size={16} />
                <input type="url" required placeholder="https://provedor.com/lista.m3u" value={url} onChange={(e) => setUrl(e.target.value)} />
              </span>
              <button className="adm-btn primary" disabled={!!busy || !url.trim()}>
                {busy === url.trim() && busy ? <Loader2 size={16} className="adm-spin" /> : <UploadCloud size={16} />} Importar
              </button>
            </div>
          </Field>
        </form>

        {report && <ImportResult source={report.source} r={report.data} />}
      </div>
    </div>
  )
}

function ImportResult({ source, r }: { source: string; r: ImportReport }) {
  const cells = [
    { label: 'Canais', created: r.channels_created, updated: r.channels_updated },
    { label: 'Filmes', created: r.movies_created, updated: r.movies_updated },
    { label: 'Séries', created: r.series_created, updated: 0 },
    { label: 'Episódios', created: r.episodes_created, updated: r.episodes_updated },
  ]
  return (
    <div className="adm-report" role="status">
      <p className="adm-report-head">
        <CheckCircle2 size={17} /> Importado: <span className="adm-mono">{source}</span>
      </p>
      <div className="adm-report-grid">
        {cells.map((c) => (
          <div key={c.label}>
            <strong>+{fmtInt(c.created)}</strong>
            <span>{c.label}</span>
            {c.updated > 0 && <small>{fmtInt(c.updated)} atualizados</small>}
          </div>
        ))}
      </div>
      {(r.skipped > 0 || r.warnings.length > 0) && (
        <details className="adm-report-warn">
          <summary>
            <AlertTriangle size={14} /> {r.skipped} ignorados • {r.warnings.length} avisos
          </summary>
          <ul>
            {r.warnings.slice(0, 50).map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        </details>
      )}
    </div>
  )
}

// ================================================================== filmes e séries

function MediaTable({ type }: { type: 'movie' | 'series' }) {
  const toast = useToast()
  const { confirm, element: confirmModal } = useConfirm()
  const [q, setQ] = useState('')
  const [hub, setHub] = useState('')
  const [onlyTrending, setOnlyTrending] = useState(false)
  const [editing, setEditing] = useState<AdminMedia | null>(null)
  const [pending, setPending] = useState<string | null>(null)
  const list = useAdminData(
    () => adminApi<Page<AdminMedia>>('/catalog', { query: { type, q, hub, trending: onlyTrending || undefined } }),
    [type, q, hub, onlyTrending],
    q ? 250 : 0,
  )

  function replace(m: AdminMedia) {
    list.setData((d) => d && { ...d, items: d.items.map((x) => (x.id === m.id ? m : x)) })
  }

  async function toggleTrending(m: AdminMedia, on: boolean) {
    setPending(m.id)
    replace({ ...m, is_trending: on })
    try {
      const saved = await adminApi<AdminMedia>(`/catalog/${m.id}`, { method: 'PATCH', body: { is_trending: on } })
      replace(saved)
      toast.ok(on ? `${m.title} entrou em “Em Alta” (posição ${saved.trending_rank}).` : `${m.title} saiu de “Em Alta”.`)
    } catch (e) {
      replace(m)
      toast.error(e)
    } finally {
      setPending(null)
    }
  }

  const items = list.data?.items ?? []
  const label = type === 'movie' ? 'filmes' : 'séries'

  return (
    <>
      <div className="adm-toolbar">
        <label className="adm-search">
          <Search size={17} aria-hidden="true" />
          <input type="search" placeholder={`Buscar ${label} por título ou gênero`} aria-label={`Buscar ${label}`} value={q} onChange={(e) => setQ(e.target.value)} />
          {list.loading && list.data && <Loader2 size={15} className="adm-spin" />}
        </label>
        <select className="adm-select" aria-label="Filtrar por hub" value={hub} onChange={(e) => setHub(e.target.value)}>
          <option value="">Todos os hubs</option>
          {HUBS.map((h) => (
            <option key={h.id} value={h.id}>
              {h.name}
            </option>
          ))}
        </select>
        <span className="adm-switch-row">
          <Switch checked={onlyTrending} onChange={setOnlyTrending} label="Só Em Alta" /> Só “Em Alta”
        </span>
        {list.data && <span className="adm-count">{plural(list.data.total, type === 'movie' ? 'filme' : 'série', label)}</span>}
      </div>

      {!list.data && list.loading && <Spinner />}
      {!list.data && list.error && <Empty icon={<Clapperboard />} title={`Não foi possível carregar os ${label}`} text={list.error} />}
      {list.data && items.length === 0 && <Empty icon={<Clapperboard />} title={`Nenhum título encontrado`} text="Ajuste a busca ou importe uma lista M3U." />}

      {items.length > 0 && (
        <div className="adm-table-wrap glass">
          <table className="adm-table">
            <thead>
              <tr>
                <th scope="col">Título</th>
                <th scope="col">Hub</th>
                <th scope="col">Gêneros</th>
                <th scope="col">{type === 'series' ? 'Episódios' : 'Ano'}</th>
                <th scope="col">Em Alta</th>
                <th scope="col" className="actions">
                  Ações
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((m) => (
                <tr key={m.id}>
                  <td data-label="Título">
                    <div className="adm-media">
                      {m.poster_url || m.backdrop_url ? (
                        <img src={m.poster_url ?? m.backdrop_url ?? ''} alt="" loading="lazy" />
                      ) : (
                        <span className="adm-media-ph">
                          <Clapperboard size={16} />
                        </span>
                      )}
                      <span>
                        <strong>{m.title}</strong>
                        <small>
                          {m.id}
                          {m.source === 'm3u' && <Badge tone="info">M3U</Badge>}
                        </small>
                      </span>
                    </div>
                  </td>
                  <td data-label="Hub">{m.studio_hub_name ?? '—'}</td>
                  <td data-label="Gêneros" className="adm-muted">
                    {m.genres.join(', ') || '—'}
                  </td>
                  <td data-label={type === 'series' ? 'Episódios' : 'Ano'}>{type === 'series' ? fmtInt(m.episodes) : (m.year ?? '—')}</td>
                  <td data-label="Em Alta">
                    <span className="adm-switch-row">
                      <Switch
                        checked={m.is_trending}
                        disabled={pending === m.id}
                        label={m.is_trending ? `Tirar ${m.title} de Em Alta` : `Destacar ${m.title} em Em Alta`}
                        onChange={(v) => toggleTrending(m, v)}
                      />
                      {m.is_trending && (
                        <Badge tone="hot">
                          <Flame size={12} /> #{m.trending_rank}
                        </Badge>
                      )}
                    </span>
                  </td>
                  <td className="actions">
                    <div className="adm-row-actions">
                      <button className="adm-icon-btn" aria-label={`Editar ${m.title}`} title="Editar" onClick={() => setEditing(m)}>
                        <Pencil size={16} />
                      </button>
                      <button
                        className="adm-icon-btn danger"
                        aria-label={`Remover ${m.title}`}
                        title="Remover"
                        onClick={() =>
                          confirm({
                            title: `Remover ${type === 'movie' ? 'filme' : 'série'}?`,
                            message: (
                              <p>
                                <strong>{m.title}</strong> sai do catálogo de todos os apps
                                {type === 'series' ? `, junto com ${fmtInt(m.episodes)} episódios` : ''}. O progresso de quem estava assistindo também é
                                apagado.
                              </p>
                            ),
                            confirmLabel: 'Remover',
                            action: async () => {
                              await adminApi(`/catalog/${m.id}`, { method: 'DELETE' })
                              list.setData((d) => d && { total: d.total - 1, items: d.items.filter((x) => x.id !== m.id) })
                              toast.ok(`${m.title} removido do catálogo.`)
                            },
                          })
                        }
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <MediaModal
          media={editing}
          onClose={() => setEditing(null)}
          onSaved={(m) => {
            setEditing(null)
            replace(m)
            toast.ok(`${m.title} salvo.`)
          }}
        />
      )}
      {confirmModal}
    </>
  )
}

function MediaModal({ media, onClose, onSaved }: { media: AdminMedia; onClose: () => void; onSaved: (m: AdminMedia) => void }) {
  const toast = useToast()
  const [form, setForm] = useState({
    title: media.title,
    studio_hub: media.studio_hub ?? '',
    genres: media.genres.join(', '),
    year: media.year ? String(media.year) : '',
    badge: media.badge ?? '',
    synopsis: media.synopsis ?? '',
  })
  const [busy, setBusy] = useState(false)
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }))

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      const saved = await adminApi<AdminMedia>(`/catalog/${media.id}`, {
        method: 'PATCH',
        body: {
          title: form.title,
          studio_hub: form.studio_hub || null,
          genres: form.genres
            .split(',')
            .map((g) => g.trim())
            .filter(Boolean),
          year: form.year ? Number(form.year) : null,
          badge: form.badge || null,
          synopsis: form.synopsis || null,
        },
      })
      onSaved(saved)
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`Editar ${media.type === 'movie' ? 'filme' : 'série'}`}
      subtitle={media.id}
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-media-form" className="adm-btn primary" disabled={busy}>
            {busy && <Loader2 size={16} className="adm-spin" />} Salvar
          </button>
        </>
      }
    >
      <form id="adm-media-form" className="adm-form" onSubmit={submit}>
        <Field label="Título" full>
          <input required maxLength={200} value={form.title} onChange={set('title')} />
        </Field>
        <Field label="Hub de estúdio">
          <select value={form.studio_hub} onChange={set('studio_hub')}>
            <option value="">Sem hub</option>
            {HUBS.map((h) => (
              <option key={h.id} value={h.id}>
                {h.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Ano">
          <input type="number" min={1888} max={2100} value={form.year} onChange={set('year')} />
        </Field>
        <Field label="Gêneros / categorias" hint="Separados por vírgula." full>
          <input value={form.genres} onChange={set('genres')} placeholder="Ficção científica, Drama" />
        </Field>
        <Field label="Selo do carrossel" hint="Ex.: RECÉM-ADICIONADO" full>
          <input maxLength={60} value={form.badge} onChange={set('badge')} />
        </Field>
        <Field label="Sinopse" full>
          <textarea rows={3} value={form.synopsis} onChange={set('synopsis')} />
        </Field>
      </form>
    </Modal>
  )
}

// ================================================================== canais

function ChannelsTable() {
  const toast = useToast()
  const { confirm, element: confirmModal } = useConfirm()
  const [q, setQ] = useState('')
  const [category, setCategory] = useState('')
  const [editing, setEditing] = useState<AdminChannel | null>(null)
  const list = useAdminData(() => adminApi<Page<AdminChannel>>('/channels', { query: { q, category } }), [q, category], q ? 250 : 0)
  const items = list.data?.items ?? []

  return (
    <>
      <div className="adm-toolbar">
        <label className="adm-search">
          <Search size={17} aria-hidden="true" />
          <input type="search" placeholder="Buscar canal ou programa" aria-label="Buscar canais" value={q} onChange={(e) => setQ(e.target.value)} />
          {list.loading && list.data && <Loader2 size={15} className="adm-spin" />}
        </label>
        <select className="adm-select" aria-label="Filtrar por categoria" value={category} onChange={(e) => setCategory(e.target.value)}>
          <option value="">Todas as categorias</option>
          {CHANNEL_CATEGORIES.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
        {list.data && <span className="adm-count">{plural(list.data.total, 'canal', 'canais')}</span>}
      </div>

      {!list.data && list.loading && <Spinner />}
      {!list.data && list.error && <Empty icon={<SatelliteDish />} title="Não foi possível carregar os canais" text={list.error} />}
      {list.data && items.length === 0 && <Empty icon={<SatelliteDish />} title="Nenhum canal encontrado" />}

      {items.length > 0 && (
        <div className="adm-table-wrap glass">
          <table className="adm-table">
            <thead>
              <tr>
                <th scope="col">Canal</th>
                <th scope="col">Categoria</th>
                <th scope="col">No ar agora</th>
                <th scope="col">Home</th>
                <th scope="col" className="actions">
                  Ações
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((c) => (
                <tr key={c.id}>
                  <td data-label="Canal">
                    <div className="adm-media">
                      <span className="adm-chno">{String(c.channel_number).padStart(3, '0')}</span>
                      <span>
                        <strong>{c.name}</strong>
                        <small>
                          {c.id}
                          {c.source === 'm3u' && <Badge tone="info">M3U</Badge>}
                        </small>
                      </span>
                    </div>
                  </td>
                  <td data-label="Categoria">
                    <Badge tone="info">{c.category_name}</Badge>
                  </td>
                  <td data-label="No ar agora">
                    <span className="adm-program">
                      <strong>{c.current_program.title}</strong>
                      <small>
                        {c.program_start}–{c.program_end}
                        {c.next_program ? ` • depois: ${c.next_program.title}` : ''}
                      </small>
                    </span>
                  </td>
                  <td data-label="Home">{c.popularity_rank ? <Badge tone="hot">#{c.popularity_rank} Agora na TV</Badge> : <span className="adm-muted">—</span>}</td>
                  <td className="actions">
                    <div className="adm-row-actions">
                      <button className="adm-icon-btn" aria-label={`Editar ${c.name}`} title="Editar" onClick={() => setEditing(c)}>
                        <Pencil size={16} />
                      </button>
                      <button
                        className="adm-icon-btn danger"
                        aria-label={`Remover ${c.name}`}
                        title="Remover"
                        onClick={() =>
                          confirm({
                            title: 'Remover canal?',
                            message: (
                              <p>
                                <strong>{c.name}</strong> ({c.channel_label}) sai da grade de todos os apps e dos favoritos dos assinantes. Uma nova importação M3U
                                pode recriá-lo.
                              </p>
                            ),
                            confirmLabel: 'Remover',
                            action: async () => {
                              await adminApi(`/channels/${c.id}`, { method: 'DELETE' })
                              list.setData((d) => d && { total: d.total - 1, items: d.items.filter((x) => x.id !== c.id) })
                              toast.ok(`Canal ${c.name} removido.`)
                            },
                          })
                        }
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <ChannelModal
          channel={editing}
          onClose={() => setEditing(null)}
          onSaved={(c) => {
            setEditing(null)
            list.reload()
            toast.ok(`Canal ${c.name} salvo.`)
          }}
        />
      )}
      {confirmModal}
    </>
  )
}

function ChannelModal({ channel, onClose, onSaved }: { channel: AdminChannel; onClose: () => void; onSaved: (c: AdminChannel) => void }) {
  const toast = useToast()
  const [form, setForm] = useState({
    name: channel.name,
    channel_number: String(channel.channel_number),
    category: channel.category,
    current_program: channel.current_program.title,
    next_program: channel.next_program?.title ?? '',
    program_start: channel.program_start,
    program_end: channel.program_end,
    popularity_rank: channel.popularity_rank ? String(channel.popularity_rank) : '',
  })
  const [busy, setBusy] = useState(false)
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }))

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      const saved = await adminApi<AdminChannel>(`/channels/${channel.id}`, {
        method: 'PATCH',
        body: {
          name: form.name,
          channel_number: Number(form.channel_number),
          category: form.category,
          current_program: form.current_program,
          next_program: form.next_program || null,
          program_start: form.program_start,
          program_end: form.program_end,
          popularity_rank: form.popularity_rank ? Number(form.popularity_rank) : null,
        },
      })
      onSaved(saved)
    } catch (err) {
      toast.error(err)
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Editar canal"
      subtitle={`${channel.channel_label} • ${channel.id}`}
      onClose={onClose}
      busy={busy}
      footer={
        <>
          <button type="button" className="adm-btn ghost" onClick={onClose} disabled={busy}>
            Cancelar
          </button>
          <button type="submit" form="adm-channel-form" className="adm-btn primary" disabled={busy}>
            {busy && <Loader2 size={16} className="adm-spin" />} Salvar
          </button>
        </>
      }
    >
      <form id="adm-channel-form" className="adm-form" onSubmit={submit}>
        <Field label="Nome do canal">
          <input required maxLength={120} value={form.name} onChange={set('name')} />
        </Field>
        <Field label="Número">
          <input required type="number" min={1} max={9999} value={form.channel_number} onChange={set('channel_number')} />
        </Field>
        <Field label="Categoria">
          <select value={form.category} onChange={set('category')}>
            {CHANNEL_CATEGORIES.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Posição em “Agora na TV”" hint="Vazio = fora da fileira da Home.">
          <input type="number" min={1} value={form.popularity_rank} onChange={set('popularity_rank')} />
        </Field>
        <Field label="Programa atual" full>
          <input required maxLength={200} value={form.current_program} onChange={set('current_program')} />
        </Field>
        <Field label="Início (diário)">
          <input required type="time" value={form.program_start} onChange={set('program_start')} />
        </Field>
        <Field label="Fim">
          <input required type="time" value={form.program_end} onChange={set('program_end')} />
        </Field>
        <Field label="Próximo programa" full>
          <input maxLength={200} value={form.next_program} onChange={set('next_program')} />
        </Field>
      </form>
    </Modal>
  )
}
