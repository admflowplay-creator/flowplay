import {
  Building2,
  Clapperboard,
  Eye,
  Megaphone,
  MonitorSmartphone,
  MousePointerClick,
  Percent,
  QrCode,
  RefreshCw,
  SatelliteDish,
  Smartphone,
  Tv,
  Users,
  type LucideIcon,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import { adminApi, PLATFORM_LABELS, type Stats } from '../api'
import { Badge, Empty, fmtInt, fmtPct, SectionHead, Spinner, useAdminData } from '../ui'

const PLATFORM_ICONS: Record<string, LucideIcon> = {
  web: MonitorSmartphone,
  android_tv: Tv,
  android_mobile: Smartphone,
}

export function Overview() {
  const { data, error, loading, reload } = useAdminData(() => adminApi<Stats>('/stats'), [])

  return (
    <section className="adm-section">
      <SectionHead
        title="Visão Geral"
        text="Assinantes, parceiros, catálogo e desempenho dos Pause Ads em tempo real."
        actions={
          <button className="adm-btn ghost" onClick={reload} disabled={loading}>
            <RefreshCw size={16} className={loading ? 'adm-spin' : ''} /> Atualizar
          </button>
        }
      />
      {!data && loading && <Spinner />}
      {!data && error && <Empty icon={<RefreshCw />} title="Não foi possível carregar as métricas" text={error} />}
      {data && <Dashboard s={data} />}
    </section>
  )
}

function Kpi({ icon: Icon, label, value, detail, tone }: { icon: LucideIcon; label: string; value: string; detail?: string; tone?: 'hot' }) {
  return (
    <div className={`adm-kpi glass ${tone ?? ''}`}>
      <span className="adm-kpi-icon">
        <Icon size={20} />
      </span>
      <span className="adm-kpi-label">{label}</span>
      <strong className="adm-kpi-value">{value}</strong>
      {detail && <span className="adm-kpi-detail">{detail}</span>}
    </div>
  )
}

function Dashboard({ s }: { s: Stats }) {
  const ranking = s.ads.ranking
  const maxScans = Math.max(1, ...ranking.map((r) => r.scans))
  const maxImp = Math.max(1, ...s.ads.by_platform.map((p) => p.impressions))

  return (
    <>
      <div className="adm-kpis">
        <Kpi
          icon={Users}
          label="Usuários ativos"
          value={fmtInt(s.users.active)}
          detail={`${fmtInt(s.users.inactive)} inativos • ${fmtInt(s.users.total)} no total`}
          tone="hot"
        />
        <Kpi icon={Building2} label="Revendedores ativos" value={fmtInt(s.resellers.active)} detail={`${fmtInt(s.resellers.total)} cadastrados`} />
        <Kpi icon={Clapperboard} label="Filmes" value={fmtInt(s.catalog.movies)} />
        <Kpi icon={Clapperboard} label="Séries" value={fmtInt(s.catalog.series)} detail={`${fmtInt(s.catalog.episodes)} episódios`} />
        <Kpi icon={SatelliteDish} label="Canais ao vivo" value={fmtInt(s.catalog.channels)} />
        <Kpi icon={Eye} label="Impressões de Pause Ads" value={fmtInt(s.ads.impressions)} detail={`${s.ads.active_campaigns} de ${s.ads.campaigns} campanhas ativas`} />
        <Kpi icon={QrCode} label="Escaneamentos de QR" value={fmtInt(s.ads.scans)} detail={`${fmtInt(s.ads.clicks)} cliques diretos`} />
        <Kpi icon={Percent} label="CTR (scans ÷ impressões)" value={fmtPct(s.ads.ctr)} tone="hot" />
      </div>

      <div className="adm-grid-2">
        <div className="adm-panel glass">
          <header className="adm-panel-head">
            <h2>
              <Megaphone size={18} /> Performance dos Pause Ads
            </h2>
            <Link to="/admin/anuncios" className="adm-link">
              Gerenciar campanhas →
            </Link>
          </header>
          {ranking.length === 0 ? (
            <Empty icon={<Megaphone />} title="Nenhuma campanha cadastrada" />
          ) : (
            <table className="adm-rank">
              <thead>
                <tr>
                  <th scope="col">#</th>
                  <th scope="col">Campanha</th>
                  <th scope="col" className="bar-col">
                    Escaneamentos
                  </th>
                  <th scope="col" className="num">
                    Impressões
                  </th>
                  <th scope="col" className="num">
                    CTR
                  </th>
                </tr>
              </thead>
              <tbody>
                {ranking.map((r, i) => (
                  <tr key={r.id} title={`${r.brand}: ${fmtInt(r.scans)} scans, ${fmtInt(r.impressions)} impressões, CTR ${fmtPct(r.ctr)}`}>
                    <td className="rank">{i + 1}</td>
                    <td>
                      <span className="adm-rank-name">{r.brand}</span>
                      {!r.active && <Badge tone="off">Inativa</Badge>}
                    </td>
                    <td className="bar-col">
                      <div className="adm-bar-cell">
                        <span className="adm-bar">
                          <span style={{ width: `${(r.scans / maxScans) * 100}%` }} />
                        </span>
                        <span className="adm-bar-value">{fmtInt(r.scans)}</span>
                      </div>
                    </td>
                    <td className="num">{fmtInt(r.impressions)}</td>
                    <td className="num">{fmtPct(r.ctr)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <div className="adm-panel glass">
          <header className="adm-panel-head">
            <h2>
              <MousePointerClick size={18} /> Por plataforma
            </h2>
          </header>
          <ul className="adm-platforms">
            {s.ads.by_platform.map((p) => {
              const Icon = PLATFORM_ICONS[p.platform] ?? MonitorSmartphone
              return (
                <li key={p.platform} title={`${PLATFORM_LABELS[p.platform] ?? p.platform}: ${fmtInt(p.impressions)} impressões, ${fmtInt(p.scans)} scans`}>
                  <span className="adm-platform-icon">
                    <Icon size={20} />
                  </span>
                  <div className="adm-platform-body">
                    <div className="adm-platform-top">
                      <strong>{PLATFORM_LABELS[p.platform] ?? p.platform}</strong>
                      <span>{fmtInt(p.impressions)} impressões</span>
                    </div>
                    <span className="adm-bar">
                      <span style={{ width: `${(p.impressions / maxImp) * 100}%` }} />
                    </span>
                    <div className="adm-platform-meta">
                      <span>
                        <QrCode size={13} /> {fmtInt(p.scans)} scans
                      </span>
                      <span>CTR {fmtPct(p.ctr)}</span>
                    </div>
                  </div>
                </li>
              )
            })}
          </ul>
        </div>
      </div>
    </>
  )
}
