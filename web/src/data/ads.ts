import { fetchPauseAd, sendAdEvent, type ApiAdEvent } from '../api/services'
import { display, PARTNERS } from '../config/domains'
import { adEventStore } from './storage'
import type { AdEventType, PauseAd } from './types'

const PARTNER_LINK = PARTNERS
const qr = (campaign: string) => `${PARTNER_LINK}?utm_source=flowplay&utm_medium=pause_ad&utm_campaign=${campaign}`

function ad(p: Omit<PauseAd, 'partnerCta' | 'partnerDisplayUrl' | 'disclosureLabel' | 'partnerLink'>): PauseAd {
  return {
    partnerLink: PARTNER_LINK,
    partnerCta: 'Seja um Revendedor ou Anuncie',
    partnerDisplayUrl: display(PARTNER_LINK),
    disclosureLabel: 'Publicidade',
    ...p,
  }
}

/**
 * Campanhas de EXEMPLO. Marcas de terceiros (ex.: Fanta) são placeholders de layout: para ir ao ar,
 * o criativo, o texto e o uso da marca precisam vir do anunciante, com autorização.
 */
export const SAMPLE_PAUSE_ADS: PauseAd[] = [
  ad({
    id: 'fanta-zero-2026',
    brand: 'Fanta Zero Açúcar',
    headline: 'ZERO AÇÚCAR.\nIMPOSSÍVEL RESISTIR.',
    subhead: 'O sabor laranja que você ama, sem açúcar. Pausa boa é pausa gelada.',
    qrCodeUrl: qr('fanta-zero-2026'),
    background: ['#FFA200', '#FF5500', '#7A1400'],
    accent: '#0B2A8F',
  }),
  ad({
    id: 'flow-parceiros',
    brand: 'Flow Play Parceiros',
    headline: 'SUA MARCA NA PAUSA\nMAIS VISTA DA CASA.',
    subhead: 'Anúncios imersivos em tela cheia, só quando o espectador decide pausar.',
    qrCodeUrl: qr('flow-parceiros'),
    background: ['#FF5500', '#FF007A', '#6800FF', '#09090F'],
    accent: '#FF007A',
  }),
  ad({
    id: 'nexus-fibra',
    brand: 'Nexus Fibra',
    headline: '1 GIGA DE FIBRA.\nZERO TRAVAMENTO.',
    subhead: 'Internet para maratonar em 4K HDR em todas as telas da casa.',
    qrCodeUrl: qr('nexus-fibra'),
    background: ['#6800FF', '#2A0A6B', '#09090F'],
    accent: '#FF5500',
  }),
  ad({
    id: 'flow-premium-4k',
    brand: 'Flow Play Premium',
    headline: 'CINEMA EM 4K HDR.\nNA SUA SALA.',
    subhead: 'Assine o Premium e assista em até 4 telas ao mesmo tempo, sem intervalos.',
    qrCodeUrl: qr('flow-premium-4k'),
    background: ['#FF007A', '#6800FF', '#09090F'],
    accent: '#FF5500',
  }),
  ad({
    id: 'nexus-revenda',
    brand: 'Nexus Flow Revenda',
    headline: 'REVENDA FLOW PLAY.\nRENDA RECORRENTE.',
    subhead: 'Leve filmes, séries e TV ao vivo para os seus clientes com a sua marca.',
    qrCodeUrl: qr('nexus-revenda'),
    background: ['#FF5500', '#B8003F', '#09090F'],
    accent: '#6800FF',
  }),
]

const HOUR_MS = 3_600_000

/** Eventos locais -> eventos da API (POST /ads/events). */
const API_EVENTS: Record<AdEventType, ApiAdEvent> = {
  impression: 'impression',
  close: 'close',
  resume_from_player: 'resume',
  partner_click: 'click',
}

/** Link aberto ao clicar no parceiro: campanhas da API vão direto ao destino (o QR passa pelo contador de escaneamentos). */
export const adClickUrl = (ad: PauseAd) => (ad.source === 'api' ? ad.partnerLink : ad.qrCodeUrl)
const LAST_KEY = 'flowplay.v1.lastPauseAd'

/**
 * Gerenciador da Tela de Pausa (mesma regra do PauseAdManager do :core):
 * - cada pausa sorteia, de forma uniforme, uma campanha DIFERENTE da última exibida
 *   (a última fica no sessionStorage, então nem recarregar a página repete o criativo);
 * - frequency cap por campanha (impressões/hora);
 * - todas no limite = pausa comum, sem anúncio (null).
 */
export class PauseAdManager {
  constructor(
    private readonly campaigns: PauseAd[] = SAMPLE_PAUSE_ADS,
    private readonly maxImpressionsPerHour = 6,
    private readonly random: () => number = Math.random,
  ) {}

  /** Chamado a cada pausa do usuário. Já registra a impressão da campanha escolhida. */
  nextAd(contentId?: string): PauseAd | null {
    const hourAgo = Date.now() - HOUR_MS
    const eligible = this.campaigns.filter((c) => adEventStore.impressionsSince(c.id, hourAgo) < this.maxImpressionsPerHour)
    if (eligible.length === 0) return null
    const last = this.lastId()
    const pool = eligible.length > 1 ? eligible.filter((c) => c.id !== last) : eligible
    const pick = pool[Math.floor(this.random() * pool.length)]
    this.setLast(pick.id)
    this.track(pick, 'impression', contentId)
    return pick
  }

  /**
   * Chamado a cada pausa do usuário: pede a campanha ao ad server (GET /ads/pause?exclude_id=<última>)
   * e registra a impressão (POST /ads/events). Com a API fora do ar, usa as campanhas locais.
   * O limite por hora continua valendo no navegador: campanha no limite = pausa comum (null).
   */
  async request(contentId?: string): Promise<PauseAd | null> {
    let ad: PauseAd | null
    try {
      ad = await fetchPauseAd(this.lastId())
    } catch {
      return this.nextAd(contentId)
    }
    if (!ad) return this.nextAd(contentId)
    if (adEventStore.impressionsSince(ad.id, Date.now() - HOUR_MS) >= this.maxImpressionsPerHour) return null
    this.setLast(ad.id)
    this.track(ad, 'impression', contentId)
    return ad
  }

  track(ad: PauseAd, type: AdEventType, contentId?: string) {
    adEventStore.insert({ adId: ad.id, type, contentId, timestampMs: Date.now() })
    if (ad.source === 'api') sendAdEvent(ad.id, API_EVENTS[type])
  }

  private lastId(): string | null {
    try {
      return sessionStorage.getItem(LAST_KEY)
    } catch {
      return null
    }
  }

  private setLast(id: string) {
    try {
      sessionStorage.setItem(LAST_KEY, id)
    } catch {
      // sem sessionStorage: segue só com o sorteio
    }
  }
}

/** Uma instância por aba: a rotação continua entre pausas de títulos diferentes. */
export const pauseAdManager = new PauseAdManager()
