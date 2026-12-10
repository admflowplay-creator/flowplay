import { Bookmark, Clapperboard, Tv, type LucideIcon } from 'lucide-react'
import { useState } from 'react'
import { useCatalog } from '../api/hooks'
import { findById, providers } from '../data/catalog'
import { myListStore } from '../data/storage'
import type { ProviderId, VideoItem } from '../data/types'
import { PosterCard } from '../components/Cards'
import { FilterChip, ProviderHubs } from '../components/ProviderHubs'
import { useStorageVersion } from '../hooks/hooks'
import './Catalog.css'

interface Props {
  title: string
  icon: LucideIcon
  lead: string
  /** Tipo enviado a GET /catalog (null = filmes e séries). */
  type: 'movie' | 'series' | null
  /** Só os ids da Minha Lista, na ordem em que foram salvos. */
  onlyMyList?: boolean
  empty: string
}

/** Página de uma aba do Dock: título, filtro por plataforma (hub da API) e grade de pôsteres. */
function CatalogPage({ title, icon: Icon, lead, type, onlyMyList, empty }: Props) {
  useStorageVersion()
  const [provider, setProvider] = useState<ProviderId | null>(null)
  // Lista completa (hubs disponíveis e total) e lista filtrada pelo hub escolhido.
  const base = useCatalog(type, null).data
  const filtered = useCatalog(type, provider).data

  const pick = (list: VideoItem[]) => {
    if (!onlyMyList) return list
    const byId = new Map(list.map((v) => [v.id, v]))
    return myListStore.ids().map((id) => byId.get(id) ?? (provider ? undefined : findById(id))).filter((v): v is VideoItem => !!v)
  }
  const items = pick(base)
  const shown = provider ? pick(filtered) : items
  const selected = providers.find((p) => p.id === provider)
  const available = providers.filter((p) => items.some((v) => v.provider === p.id))

  return (
    <div className="catalog">
      <header className="catalog-head">
        <span className="catalog-icon" aria-hidden="true">
          <Icon size={26} />
        </span>
        <div>
          <h1 className="display catalog-title">{title}</h1>
          <p className="catalog-lead">
            {lead} • {items.length} {items.length === 1 ? 'título' : 'títulos'}
          </p>
        </div>
      </header>

      {available.length > 1 && (
        <>
          <ProviderHubs providers={available} selected={provider} onSelect={setProvider} />
          {selected && <FilterChip provider={selected} count={shown.length} onClear={() => setProvider(null)} />}
        </>
      )}

      {shown.length === 0 ? (
        <p className="empty-note catalog-empty">{empty}</p>
      ) : (
        <div className="poster-grid" role="list">
          {shown.map((v) => (
            <div role="listitem" key={v.id}>
              <PosterCard item={v} />
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

export function MoviesPage() {
  return <CatalogPage title="Filmes" icon={Clapperboard} lead="Lançamentos e clássicos das suas plataformas" type="movie" empty="Nenhum filme por aqui." />
}

export function SeriesPage() {
  return <CatalogPage title="Séries" icon={Tv} lead="Temporadas completas e episódios novos" type="series" empty="Nenhuma série por aqui." />
}

export function MyListPage() {
  return (
    <CatalogPage
      title="Minha Lista"
      icon={Bookmark}
      lead="Salvos para ver depois"
      type={null}
      onlyMyList
      empty="Sua lista está vazia. Use o + de um filme ou série para salvar aqui."
    />
  )
}
