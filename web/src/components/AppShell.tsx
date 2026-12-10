import { useCallback, useEffect, useState } from 'react'
import { Link, Outlet, useLocation, useOutletContext } from 'react-router-dom'
import type { VideoItem } from '../data/types'
import { useStorageVersion } from '../hooks/hooks'
import { CONTENT_ID, useSpatialNav } from '../hooks/useSpatialNav'
import { DetailsContext } from './detailsContext'
import { useTitleDetails } from '../api/hooks'
import { ApiStatusNotice } from './ApiStatusNotice'
import { DetailsDialog } from './DetailsDialog'
import { TopBar } from './TopBar'

export interface ShellContext {
  /** Modal de detalhes aberto (o hero pausa a rotação). */
  detailsOpen: boolean
}

export const useShell = () => useOutletContext<ShellContext>()

/**
 * Estrutura comum das abas (Início, Filmes, Séries, Canais, Minha Lista):
 * barra superior com o Dock, conteúdo da aba, rodapé e o modal de detalhes compartilhado.
 */
export function AppShell() {
  useStorageVersion()
  useSpatialNav()
  const { pathname } = useLocation()
  const [details, setDetails] = useState<{ item: VideoItem; opener?: HTMLElement | null } | null>(null)
  const openDetails = useCallback((item: VideoItem, opener?: HTMLElement | null) => setDetails({ item, opener }), [])
  const closeDetails = useCallback(() => setDetails(null), [])

  // Troca de aba: começa do topo. Chaves obrigatórias: scrollTo pode devolver uma Promise.
  useEffect(() => {
    window.scrollTo({ top: 0 })
  }, [pathname])

  return (
    <DetailsContext.Provider value={openDetails}>
      <div className="home">
        <TopBar />
        <main id={CONTENT_ID} key={pathname} className="home-main">
          <Outlet context={{ detailsOpen: !!details } satisfies ShellContext} />
        </main>
        <footer className="home-footer">
          <span>© {new Date().getFullYear()} Flow Play • Uma divisão Nexus Flow</span>
          <span className="home-footer-links">
            <Link to="/creditos">Créditos das imagens</Link>
            <Link to="/parceiros">Seja um Revendedor ou Anuncie</Link>
          </span>
        </footer>
      </div>
      {details && <DetailsFromApi key={details.item.id} item={details.item} returnFocus={details.opener} onClose={closeDetails} />}
      <ApiStatusNotice />
    </DetailsContext.Provider>
  )
}

/** Modal de detalhes com temporadas e episódios completos de GET /catalog/{id}. */
function DetailsFromApi(props: { item: VideoItem; returnFocus?: HTMLElement | null; onClose: () => void }) {
  const item = useTitleDetails(props.item)
  return <DetailsDialog {...props} item={item} />
}
