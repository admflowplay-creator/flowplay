import { CloudOff, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useApiStatus } from '../api/client'
import './ApiStatusNotice.css'

/**
 * Aviso discreto quando a API está fora do ar: o app segue com os dados locais de demonstração.
 * Some sozinho quando o servidor volta (o cliente testa de novo a cada 30 s).
 */
export function ApiStatusNotice({ inline }: { inline?: boolean }) {
  const status = useApiStatus()
  const [dismissed, setDismissed] = useState(false)
  useEffect(() => {
    if (status === 'online') setDismissed(false)
  }, [status])
  if (status !== 'offline' || dismissed) return null
  return (
    <div className={`api-notice ${inline ? 'inline' : ''}`} role="status">
      <CloudOff size={16} aria-hidden="true" />
      <span>Servidor indisponível • usando dados de demonstração</span>
      {!inline && (
        <button type="button" onClick={() => setDismissed(true)} aria-label="Fechar aviso">
          <X size={14} />
        </button>
      )}
    </div>
  )
}
