import { useCallback, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useHome } from '../api/hooks'
import { findById, myList } from '../data/catalog'
import type { ProviderId, VideoItem } from '../data/types'
import { useShell } from '../components/AppShell'
import { ChannelCard, ContinueCard, PosterCard } from '../components/Cards'
import { useOpenDetails } from '../components/detailsContext'
import { HeroCarousel } from '../components/HeroCarousel'
import { FilterChip, ProviderHubs } from '../components/ProviderHubs'
import { Rail } from '../components/Rail'
import { useNow } from '../hooks/hooks'
import './Home.css'

/** Plataforma do título (episódios herdam a da série). */
const providerFor = (v: VideoItem) => v.provider ?? findById(v.id.replace(/-t\d+e\d+$/, ''))?.provider

/**
 * Aba "Início": a experiência unificada (filmes, séries e TV ao vivo numa só página).
 * Hero "Em Alta" → hubs de plataformas → Continuar Assistindo → Canais ao vivo →
 * Filmes Recentes → Séries em Destaque → Minha Lista.
 */
export function Home() {
  const { detailsOpen } = useShell()
  const openDetails = useOpenDetails()!
  const navigate = useNavigate()
  const now = useNow()
  const [provider, setProvider] = useState<ProviderId | null>(null)
  // GET /api/v1/home (com fallback para o catálogo local).
  const { data: home } = useHome()
  const providers = home.hubs

  // Filtro por plataforma: vale para os trilhos de títulos (os canais ao vivo somem enquanto ele estiver ativo).
  const match = useCallback((v: VideoItem) => !provider || providerFor(v) === provider, [provider])
  const cw = home.continueWatching.filter(match)
  const filteredMovies = home.recentMovies.filter(match)
  const filteredSeries = home.featuredSeries.filter(match)
  const list = myList().filter(match)
  const selected = providers.find((p) => p.id === provider)
  const total = useMemo(() => new Set([...filteredMovies, ...filteredSeries].map((v) => v.id)).size, [filteredMovies, filteredSeries])

  const chooseProvider = (id: ProviderId | null) => {
    setProvider(id)
    if (id) requestAnimationFrame(() => document.getElementById('hubs-anchor')?.scrollIntoView({ behavior: 'smooth', block: 'start' }))
  }

  return (
    <>
      <HeroCarousel slides={home.hero} paused={detailsOpen} onDetails={openDetails} />

      <div id="hubs-anchor" className="anchor">
        <ProviderHubs providers={providers} selected={provider} onSelect={chooseProvider} />
        {selected && <FilterChip provider={selected} count={total} onClear={() => setProvider(null)} />}
      </div>

      {cw.length > 0 && (
        <div id="continuar" className="anchor rail-first">
          <Rail title="Continuar Assistindo" id="continuar-title">
            {cw.map((v) => (
              <ContinueCard key={v.id} item={v} />
            ))}
          </Rail>
        </div>
      )}

      {!provider && (
        <div id="ao-vivo" className="anchor">
          <Rail
            id="ao-vivo-title"
            title={
              <>
                <span className="rail-live-dot" aria-hidden="true" />
                Canais ao vivo • Agora na TV
              </>
            }
          >
            {home.liveNow.map((ch) => (
              <ChannelCard key={ch.id} item={ch} now={now} onSelect={() => navigate(`/canais?canal=${ch.id}`)} />
            ))}
          </Rail>
        </div>
      )}

      {filteredMovies.length > 0 && (
        <div id="filmes-recentes" className="anchor">
          <Rail title="Filmes Recentes" id="filmes-title">
            {filteredMovies.map((v) => (
              <PosterCard key={v.id} item={v} />
            ))}
          </Rail>
        </div>
      )}

      {filteredSeries.length > 0 && (
        <div id="series-destaque" className="anchor">
          <Rail title="Séries em Destaque" id="series-title">
            {filteredSeries.map((v) => (
              <PosterCard key={v.id} item={v} />
            ))}
          </Rail>
        </div>
      )}

      <div id="minha-lista" className="anchor">
        <Rail title="Minha Lista" id="minha-lista-title">
          {list.map((v) => (
            <PosterCard key={v.id} item={v} />
          ))}
        </Rail>
        {list.length === 0 && (
          <p className="empty-note rail-empty">
            {provider ? `Nada de ${selected?.name} na sua lista ainda.` : 'Sua lista está vazia. Use o + de um título para salvar e ver depois.'}
          </p>
        )}
      </div>
    </>
  )
}
