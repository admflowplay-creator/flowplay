import { X } from 'lucide-react'
import type { Provider, ProviderId } from '../data/types'
import './ProviderHubs.css'

interface Props {
  providers: Provider[]
  selected: ProviderId | null
  onSelect: (id: ProviderId | null) => void
}

/**
 * Hubs de plataformas parceiras (estilo "marcas" logo abaixo do hero).
 * Os nomes são tipográficos: logotipos oficiais só com licença de cada empresa.
 */
export function ProviderHubs({ providers, selected, onSelect }: Props) {
  return (
    <section className="hubs" aria-label="Plataformas">
      <div className="hubs-track" role="group" aria-label="Filtrar por plataforma">
        {providers.map((p) => (
          <button
            key={p.id}
            type="button"
            className={`hub hub-${p.id} ${selected === p.id ? 'is-selected' : ''}`}
            aria-pressed={selected === p.id}
            onClick={() => onSelect(selected === p.id ? null : p.id)}
          >
            <span className="hub-wave" aria-hidden="true" />
            <span className="hub-name">{p.name}</span>
          </button>
        ))}
      </div>
    </section>
  )
}

/** Chip "✕ Limpar filtro" + contagem, mostrado acima dos trilhos filtrados. */
export function FilterChip({ provider, count, onClear }: { provider: Provider; count: number; onClear: () => void }) {
  return (
    <div className="filter-bar" role="status">
      <span className="filter-label">
        Títulos em <b>{provider.name}</b> • {count} {count === 1 ? 'título' : 'títulos'}
      </span>
      <button type="button" className="filter-chip" onClick={onClear}>
        <X size={16} /> Limpar filtro
      </button>
    </div>
  )
}
