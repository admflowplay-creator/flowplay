import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useChannels } from '../api/hooks'
import { channelGroups, featuredChannel, findById } from '../data/catalog'
import type { VideoItem } from '../data/types'
import { ChannelCard } from '../components/Cards'
import { GroupPills } from '../components/GroupPills'
import { LivePlayer } from '../components/LivePlayer'
import { useNow, useStorageVersion } from '../hooks/hooks'
import './Home.css'

/**
 * Aba "Canais" (Ao Vivo / TV Guide): player ativo no topo, pílulas de categoria e a grade "Agora na TV".
 * Dados de GET /api/v1/channels?category=… (horários e progresso do servidor; recarrega a cada minuto),
 * com fallback local. Clicar num canal troca a transmissão do player (?canal=id).
 */
export function Channels() {
  useStorageVersion()
  const now = useNow()
  const [params, setParams] = useSearchParams()
  const initial = findById(params.get('canal') ?? '')
  const [watching, setWatching] = useState<VideoItem>(initial?.type === 'live' ? initial : featuredChannel)
  // Abre na categoria do canal escolhido; senão, em Favoritos (ou Canais Abertos, se vazio).
  const [selected, setSelected] = useState(() => {
    const local = channelGroups()
    return (
      (initial && local.find((g) => g.id !== 'favoritos' && g.channels.some((c) => c.id === initial.id))?.id) ??
      (local[0].channels.length ? local[0].id : 'abertos')
    )
  })
  const { data } = useChannels(selected)
  const group = data.groups.find((g) => g.id === selected) ?? data.groups[0]
  const channels = data.channels

  // Busca ou Home com a aba já aberta: ?canal=<id> troca o canal do player.
  const wanted = params.get('canal')
  useEffect(() => {
    const ch = wanted ? findById(wanted) : undefined
    if (ch?.type === 'live') setWatching((w) => (w.id === ch.id ? w : ch))
  }, [wanted])

  // Grade atualizada (novo programa, progresso do servidor) também atualiza o canal do player.
  useEffect(() => {
    const fresh = channels.find((c) => c.id === watching.id)
    if (fresh && fresh.currentProgram?.startMs !== watching.currentProgram?.startMs) setWatching(fresh)
  }, [channels, watching])

  const watch = (ch: VideoItem) => {
    setWatching(ch)
    setParams({ canal: ch.id }, { replace: true })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <>
      <LivePlayer channel={watching} now={now} />

      <div className="live-pills">
        <GroupPills groups={data.groups} selected={group.id} onSelect={setSelected} />
      </div>

      <section id="grade" className="channel-grid-section anchor" aria-labelledby="grade-title">
        <h2 id="grade-title" className="rail-title">
          <span className="rail-live-dot" aria-hidden="true" />
          Agora na TV • {group.name}
          <span className="rail-count">
            {channels.length} {channels.length === 1 ? 'canal' : 'canais'}
          </span>
        </h2>
        {channels.length === 0 ? (
          <p className="empty-note">Nenhum canal favorito ainda. Passe o mouse num canal e toque na ★ para adicionar.</p>
        ) : (
          <div className="channel-grid">
            {channels.map((v) => (
              <ChannelCard key={v.id} item={v} now={now} watching={v.id === watching.id} onSelect={watch} />
            ))}
          </div>
        )}
      </section>
    </>
  )
}
