import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// IPv4 explícito: o Node pode resolver "localhost" só para ::1 (IPv6), e navegadores
// atrás de proxy corporativo mandam "localhost" para 127.0.0.1 -> conexão recusada.
const host = '127.0.0.1'

export default defineConfig({
  plugins: [react()],
  server: {
    host,
    port: 5173,
    open: true,
    // Pastas sincronizadas (OneDrive) nem sempre disparam eventos de arquivo:
    // polling garante que o HMR veja toda alteração.
    watch: { usePolling: true, interval: 300 },
  },
  preview: { host, port: 4173 },
  // O chunk do player passa de 500 kB por causa do hls.js (carregado só na rota /assistir).
  build: { chunkSizeWarningLimit: 700 },
})
