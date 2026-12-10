package com.nexusflow.flowplay.core.ads

import com.nexusflow.flowplay.core.config.FlowDomains
import com.nexusflow.flowplay.core.model.PauseAd

/** Fonte das campanhas de pausa. Em produção: ad server próprio ou SSP (VAST/VMAP com extensão de pause ad). */
interface PauseAdRepository {
    suspend fun activeCampaigns(): List<PauseAd>
}

class FakePauseAdRepository(
    private val campaigns: List<PauseAd> = SamplePauseAds.all,
) : PauseAdRepository {
    override suspend fun activeCampaigns(): List<PauseAd> = campaigns
}

/**
 * Campanhas de EXEMPLO. Marcas de terceiros (ex.: Fanta) são placeholders de layout: para ir ao ar,
 * o criativo, o texto e o uso da marca precisam vir do anunciante, com autorização.
 */
object SamplePauseAds {

    private const val PARTNER_LINK = FlowDomains.PARTNERS

    private fun qr(campaign: String) =
        "$PARTNER_LINK?utm_source=flowplay&utm_medium=pause_ad&utm_campaign=$campaign"

    val fantaZero = PauseAd(
        id = "fanta-zero-2026",
        brand = "Fanta Zero Açúcar",
        headline = "ZERO AÇÚCAR.\nIMPOSSÍVEL RESISTIR.",
        subhead = "O sabor laranja que você ama, sem açúcar. Pausa boa é pausa gelada.",
        imageUrl = null,
        qrCodeUrl = qr("fanta-zero-2026"),
        partnerLink = PARTNER_LINK,
        backgroundArgb = listOf(0xFFFFA200, 0xFFFF5500, 0xFF7A1400),
        accentArgb = 0xFF0B2A8F,
    )

    val flowPartners = PauseAd(
        id = "flow-parceiros",
        brand = "Flow Play Parceiros",
        headline = "SUA MARCA NA PAUSA\nMAIS VISTA DA CASA.",
        subhead = "Anúncios imersivos em tela cheia, só quando o espectador decide pausar.",
        imageUrl = null,
        qrCodeUrl = qr("flow-parceiros"),
        partnerLink = PARTNER_LINK,
        backgroundArgb = listOf(0xFFFF5500, 0xFFFF007A, 0xFF6800FF, 0xFF09090F),
        accentArgb = 0xFFFF007A,
    )

    val nexusFibra = PauseAd(
        id = "nexus-fibra",
        brand = "Nexus Fibra",
        headline = "1 GIGA DE FIBRA.\nZERO TRAVAMENTO.",
        subhead = "Internet para maratonar em 4K HDR em todas as telas da casa.",
        imageUrl = null,
        qrCodeUrl = qr("nexus-fibra"),
        partnerLink = PARTNER_LINK,
        backgroundArgb = listOf(0xFF6800FF, 0xFF2A0A6B, 0xFF09090F),
        accentArgb = 0xFFFF5500,
    )

    val all = listOf(fantaZero, flowPartners, nexusFibra)
}
