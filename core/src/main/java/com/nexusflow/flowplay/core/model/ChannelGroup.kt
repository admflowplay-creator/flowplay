package com.nexusflow.flowplay.core.model

enum class GroupIcon { FAVORITES, CLAPPER, TICKET, SPORTS, OPEN_TV, NEWS, DOCUMENTARY }

/** Agrupamento de canais exibido como "pílula" no Modo TV (ex.: HBO (8)). */
data class ChannelGroup(
    val id: String,
    val name: String,
    val icon: GroupIcon,
    val channels: List<VideoItem>,
) {
    val count: Int get() = channels.size

    /** "Favoritos" não mostra contagem, os demais sim: "HBO (8)". */
    val label: String get() = if (icon == GroupIcon.FAVORITES) name else "$name ($count)"
}
