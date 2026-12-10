import { lazy, Suspense, useEffect, type ReactNode } from 'react'
import { validateSession } from './api/services'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { sessionStore } from './data/storage'
import { useStorageVersion } from './hooks/hooks'
import { AppShell } from './components/AppShell'
import { Channels } from './pages/Channels'
import { Home } from './pages/Home'
import { MoviesPage, MyListPage, SeriesPage } from './pages/Catalog'
import { Login } from './pages/Login'
import { Splash } from './pages/Splash'

// Player (hls.js) e página de parceiros só carregam quando alguém abre essas rotas.
const Watch = lazy(() => import('./pages/Watch').then((m) => ({ default: m.Watch })))
const Partners = lazy(() => import('./pages/Partners').then((m) => ({ default: m.Partners })))
const AdminApp = lazy(() => import('./admin/AdminApp').then((m) => ({ default: m.AdminApp })))
const Credits = lazy(() => import('./pages/Credits').then((m) => ({ default: m.Credits })))

/** Rotas que exigem sessão: sem ela, vai para /entrar e volta depois. */
function RequireSession({ children }: { children: ReactNode }) {
  useStorageVersion()
  const location = useLocation()
  if (!sessionStore.get()) return <Navigate to="/entrar" replace state={{ from: location.pathname + location.search }} />
  return children
}

export function App() {
  // Sessão salva: confere o token na API (GET /auth/me) uma vez ao abrir o app.
  useEffect(() => {
    validateSession()
  }, [])
  return (
    <BrowserRouter>
      <Suspense fallback={<div className="route-loading" aria-busy="true" />}>
      <Routes>
        <Route path="/" element={<Splash />} />
        <Route path="/entrar" element={<Login />} />
        <Route path="/parceiros" element={<Partners />} />
        <Route path="/creditos" element={<Credits />} />
        <Route path="/admin/*" element={<AdminApp />} />
        <Route element={<RequireSession><AppShell /></RequireSession>}>
          <Route path="/inicio" element={<Home />} />
          <Route path="/filmes" element={<MoviesPage />} />
          <Route path="/series" element={<SeriesPage />} />
          <Route path="/canais" element={<Channels />} />
          <Route path="/minha-lista" element={<MyListPage />} />
        </Route>
        <Route path="/assistir/:id" element={<RequireSession><Watch /></RequireSession>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      </Suspense>
    </BrowserRouter>
  )
}
