package com.nexusflow.flowplay.core.model

/**
 * Campanha exibida na Tela de Pausa (Pause Ad imersivo full-screen).
 *
 * Os 7 campos do contrato (id, marca, headline, subhead, imagem, QR e link do parceiro) vêm do
 * ad server. Os demais são de apresentação, usados quando o criativo ainda não carregou
 * ou quando a campanha não tem imagem (o fundo é desenhado com o degradê da marca).
 */
data class PauseAd(
    val id: String,
    /** Marca anunciante (ex.: "Fanta Zero Açúcar"). */
    val brand: String,
    /** Linha principal do criativo, em caixa alta ("ZERO AÇÚCAR. IMPOSSÍVEL RESISTIR."). */
    val headline: String,
    val subhead: String,
    /** Criativo full-screen (16:9, mín. 1920x1080). Nulo = só o degradê da marca. */
    val imageUrl: String?,
    /** Conteúdo codificado no QR Code (geralmente o link do parceiro com UTM). */
    val qrCodeUrl: String,
    /** Link do programa de parceiros/anunciantes (aberto direto no celular). */
    val partnerLink: String,
    // ---- Apresentação ----
    /** Texto da pílula inferior direita. */
    val partnerCta: String = "Seja um Revendedor ou Anuncie",
    /** URL legível exibida ao lado do QR (sem https://). */
    val partnerDisplayUrl: String = partnerLink.removePrefix("https://").removePrefix("http://"),
    /** Degradê de fundo da campanha (ARGB), do canto superior esquerdo ao inferior direito. */
    val backgroundArgb: List<Long> = listOf(0xFF6800FF, 0xFF09090F),
    /** Cor de destaque da campanha (selos, sublinhados). */
    val accentArgb: Long = 0xFFFF007A,
    /** Selo jurídico obrigatório em publicidade (CONAR): sempre "Publicidade". */
    val disclosureLabel: String = "Publicidade",
)

/** Eventos de entrega de anúncio, persistidos localmente e enviados ao ad server em lote. */
enum class AdEventType { IMPRESSION, CLOSE, RESUME_FROM_PLAYER, PARTNER_CLICK }
