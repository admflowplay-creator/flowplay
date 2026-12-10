import { Link } from 'react-router-dom'
import { FlowSymbol } from '../components/Brand'
import credits from '../data/media-credits.json'
import './Credits.css'

interface Credit {
  file: string
  author: string
  license: string
  source: string
  note?: string
}

/**
 * Créditos das imagens de demonstração (Wikimedia Commons). Licenças CC BY / CC BY-SA exigem
 * atribuição; domínio público e CC0 não exigem, mas ficam listados. Sai junto com os placeholders.
 */
export function Credits() {
  const entries = Object.entries(credits as Record<string, Credit>).sort(([a], [b]) => a.localeCompare(b))
  return (
    <div className="credits">
      <header className="credits-head">
        <Link to="/inicio" aria-label="Voltar ao início">
          <FlowSymbol size={32} />
        </Link>
        <div>
          <h1>Créditos das imagens</h1>
          <p>Imagens de demonstração vindas do Wikimedia Commons, usadas conforme cada licença. Algumas foram recortadas e redimensionadas.</p>
        </div>
      </header>
      <ul className="credits-list">
        {entries.map(([key, c]) => (
          <li key={key}>
            <img src={`/media/${key}.jpg`} alt="" loading="lazy" />
            <div>
              <a href={c.source} target="_blank" rel="noopener noreferrer">
                {c.file}
              </a>
              <span>
                {c.author || 'Autor não informado'} • {c.license}
                {c.note ? ` • ${c.note}` : ''}
              </span>
            </div>
          </li>
        ))}
      </ul>
      <p className="credits-foot">
        Vídeo ao vivo de demonstração: <i>Tears of Steel</i> (c) Blender Foundation, mango.blender.org, CC BY 3.0.
      </p>
    </div>
  )
}
