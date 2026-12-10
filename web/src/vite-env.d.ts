/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Base da API do Flow Play. Padrão: http://localhost:8000/api/v1 */
  readonly VITE_API_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
