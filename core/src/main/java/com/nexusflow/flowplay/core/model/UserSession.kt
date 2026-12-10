package com.nexusflow.flowplay.core.model

/** Usuário logado (ou convidado). */
data class UserSession(
    val name: String,
    val email: String?,
    val guest: Boolean,
) {
    /** Nome exibido: o informado, senão a parte local do e-mail, senão "Convidado". */
    val displayName: String
        get() = when {
            guest -> "Convidado"
            name.isNotBlank() -> name.trim()
            !email.isNullOrBlank() -> email.substringBefore('@')
            else -> "Convidado"
        }

    /** Letra do avatar: inicial do nome (ou do e-mail); "C" para convidado. */
    val initial: String
        get() = if (guest) "C" else displayName.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "C"

    /** Assinatura (dados de demonstração). */
    val subscription: Subscription
        get() = if (guest) {
            Subscription(
                active = false,
                title = "Sem assinatura",
                status = "Acesso de convidado",
                planLine = "Assine o Flow Play Premium para ver tudo em 4K",
                providersLine = "Catálogo de demonstração liberado",
            )
        } else {
            Subscription(
                active = true,
                title = "Flow Play Premium",
                status = "ativo",
                planLine = "Plano Anual 4K HDR • 4 telas • renova em 10/01/2027",
                providersLine = "Inclui Max, Apple TV+, Globoplay e 120+ canais ao vivo",
            )
        }

    companion object {
        val Guest = UserSession(name = "", email = null, guest = true)
    }
}

data class Subscription(
    val active: Boolean,
    val title: String,
    val status: String,
    val planLine: String,
    val providersLine: String,
)

/** Aba em que o app abre (Perfil → "Abrir o app em"). */
enum class StartTab(val label: String) { HOME("Início"), CHANNELS("Canais") }
