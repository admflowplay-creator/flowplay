/**
 * Domínio único do Flow Play. Todo link público (site, parceiros, QR Codes) deriva de BASE.
 * Para trocar a extensão (ex.: .com), mude só BASE. Espelho de FlowDomains.kt (:core).
 */
export const BASE = 'flowplay.com.br'

export const SITE = `https://${BASE}`

/** Programa de revendedores e anunciantes (destino do QR do Pause Ad). */
export const PARTNERS = `${SITE}/parceiros`

/** Subdomínio derivado, ex.: subdomain('api') = 'https://api.flowplay.com.br'. */
export const subdomain = (name: string) => `https://${name}.${BASE}`

/** URL legível, sem o esquema: 'flowplay.com.br/parceiros'. */
export const display = (url: string) => url.replace(/^https?:\/\//, '')
