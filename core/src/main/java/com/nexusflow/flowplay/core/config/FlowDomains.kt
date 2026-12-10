package com.nexusflow.flowplay.core.config

/**
 * Domínio único do Flow Play. Todo link público (site, parceiros, QR Codes) deriva de [BASE].
 * Para trocar a extensão (ex.: .com), mude só [BASE]. Espelhado em web/src/config/domains.ts.
 */
object FlowDomains {
    const val BASE = "flowplay.com.br"

    const val SITE = "https://$BASE"

    /** Programa de revendedores e anunciantes (destino do QR do Pause Ad). */
    const val PARTNERS = "$SITE/parceiros"

    /** Subdomínio derivado, ex.: subdomain("api") = "https://api.flowplay.com.br". */
    fun subdomain(name: String): String = "https://$name.$BASE"

    /** URL legível, sem o esquema: "flowplay.com.br/parceiros". */
    fun display(url: String): String = url.removePrefix("https://").removePrefix("http://")
}
