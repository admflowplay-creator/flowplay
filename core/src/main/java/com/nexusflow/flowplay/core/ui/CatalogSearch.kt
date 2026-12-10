package com.nexusflow.flowplay.core.ui

import com.nexusflow.flowplay.core.model.VideoItem
import java.text.Normalizer

/** Resultado da busca, agrupado como na tela: "Filmes & Séries" e "Canais ao vivo". */
data class SearchResults(
    val titles: List<VideoItem> = emptyList(),
    val channels: List<VideoItem> = emptyList(),
) {
    val isEmpty: Boolean get() = titles.isEmpty() && channels.isEmpty()
}

private val DIACRITICS = "\\p{Mn}+".toRegex()

/** "Séries & Variedades" → "series & variedades" (sem acento, minúsculo). */
fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase().trim()

/**
 * Busca em tempo real sobre títulos VOD (filmes + séries) e canais ao vivo.
 * Casa nome, gênero/tags, plataforma e, para canais, programa atual e categoria (nome do grupo).
 * Todas as palavras digitadas precisam aparecer (em qualquer campo).
 */
fun FlowUiState.search(query: String): SearchResults {
    val words = normalizeForSearch(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return SearchResults()

    fun matches(haystack: List<String?>): Boolean {
        val text = normalizeForSearch(haystack.filterNotNull().joinToString(" "))
        return words.all { it in text }
    }

    val titles = (movies + series).distinctBy { it.id }.filter { v ->
        matches(listOf(v.title, v.genre, providerName(v), if (v.isSeries) "serie" else "filme") + v.tags)
    }

    val groupsByChannel = channelGroups
        .flatMap { g -> g.channels.map { it.id to g.name } }
        .groupBy({ it.first }, { it.second })
    val channels = (channelGroups.flatMap { it.channels } + mostWatched).distinctBy { it.id }.filter { ch ->
        matches(
            listOf(ch.title, ch.currentProgram?.title, ch.currentProgram?.subtitle, "canal ${ch.channelNumber ?: ""}") +
                groupsByChannel[ch.id].orEmpty(),
        )
    }
    return SearchResults(titles, channels)
}
