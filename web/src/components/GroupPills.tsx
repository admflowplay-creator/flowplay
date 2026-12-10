import { Clapperboard, Landmark, Microscope, Star, Ticket, Trophy, Tv, type LucideIcon } from 'lucide-react'
import { groupLabel, type ChannelGroup, type GroupIcon } from '../data/types'
import './GroupPills.css'

const ICONS: Record<GroupIcon, LucideIcon> = {
  favorites: Star,
  clapper: Clapperboard,
  ticket: Ticket,
  sports: Trophy,
  openTv: Tv,
  news: Landmark,
  documentary: Microscope,
}

/** Pílulas de grupos: selecionada = vidro + borda Kinetic + ponto indicador. */
export function GroupPills({ groups, selected, onSelect }: { groups: ChannelGroup[]; selected: string; onSelect: (id: string) => void }) {
  return (
    <div className="group-pills" role="tablist" aria-label="Grupos de canais">
      {groups.map((g) => {
        const Icon = ICONS[g.icon]
        const on = g.id === selected
        return (
          <button
            key={g.id}
            role="tab"
            aria-selected={on}
            className={`group-pill ${on ? 'on' : ''}`}
            onClick={() => onSelect(g.id)}
          >
            <Icon size={17} />
            <span>{groupLabel(g)}</span>
            {on && <span className="group-pill-dot" aria-hidden="true" />}
          </button>
        )
      })}
    </div>
  )
}
