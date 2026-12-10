package com.nexusflow.flowplay.core.util

import com.nexusflow.flowplay.core.model.VideoItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/** 8_040_000 -> "2h 14m" */
fun formatRuntime(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** "1h 12 min" / "32 min" */
fun formatHoursMinutes(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    return if (h > 0) "${h}h ${m} min" else "$m min"
}

fun formatRemaining(ms: Long): String = "${formatHoursMinutes(ms)} restantes"

/** "1h 12 min de 2h 49 min" */
fun formatProgressOf(progressMs: Long, durationMs: Long): String =
    "${formatHoursMinutes(progressMs)} de ${formatHoursMinutes(durationMs)}"

/** 3_723_000 -> "1:02:03" ; 723_000 -> "12:03" */
fun formatTimecode(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** epoch -> "22:15" */
fun formatClock(epochMs: Long): String = SimpleDateFormat("HH:mm", PT_BR).format(Date(epochMs))

/** "2026 • 4K UHD • HDR • Ficção Científica • 2h 14m • Classificação 14" */
fun VideoItem.metadataLine(): String = buildList {
    year?.let { add(it.toString()) }
    addAll(qualityBadges)
    genre?.let { add(it) }
    if (durationMs > 0) add(formatRuntime(durationMs))
    ageRating?.let { add("Classificação $it") }
}.joinToString(" • ")

/** Linha secundária dos cards "Continuar Assistindo". */
fun VideoItem.continueWatchingLine(): String =
    if (progressFraction < 0.5f) formatProgressOf(progressMs, durationMs) else formatRemaining(remainingMs)

/** Cabeçalho do player ao vivo: "TV GLOBO HD • 22:15 • Novela das Nove: Um Novo Amanhã" */
fun VideoItem.liveHeaderLine(): String = buildList {
    add(title.uppercase(PT_BR))
    currentProgram?.let {
        add(formatClock(it.startMs))
        add(it.title)
    }
}.joinToString(" • ")

/** "1 temporada" / "2 temporadas" */
fun seasonsLabel(count: Int): String = if (count == 1) "1 temporada" else "$count temporadas"

/** Duração (filmes) ou nº de temporadas (séries). */
fun VideoItem.lengthLabel(): String? = when {
    isSeries && seasons.isNotEmpty() -> seasonsLabel(seasons.size)
    durationMs > 0 -> formatRuntime(durationMs)
    else -> null
}

/** Hero: "2026 • ★ 9.1 • 4K HDR • 2h 14m • 14" */
fun VideoItem.heroMetaLine(): String = buildList {
    year?.let { add(it.toString()) }
    rating?.let { add("★ %.1f".format(Locale.US, it)) }
    if (qualityBadges.isNotEmpty()) add(qualityBadges.joinToString(" "))
    lengthLabel()?.let { add(it) }
    ageRating?.let { add(it) }
}.joinToString(" • ")

/** Card expandido: "Série • 16 • 2 temporadas" */
fun VideoItem.compactMetaLine(): String = buildList {
    add(if (isSeries) "Série" else "Filme")
    ageRating?.let { add(it) }
    lengthLabel()?.let { add(it) }
}.joinToString(" • ")

/** "Canal 005" */
fun VideoItem.channelNumberLabel(): String? = channelNumber?.let { "Canal %03d".format(Locale.US, it) }

/** Player da aba Canais: "TV GLOBO HD • Canal 005" */
fun VideoItem.channelHeaderLine(): String = listOfNotNull(title.uppercase(PT_BR), channelNumberLabel()).joinToString(" • ")

/** "Jornal Nacional • Ao Vivo" */
fun VideoItem.liveProgramTitle(): String = "${currentProgram?.title ?: title} • Ao Vivo"

/** "20:30 – 21:30" */
fun VideoItem.liveTimeRange(): String? = currentProgram?.let { "${formatClock(it.startMs)} – ${formatClock(it.endMs)}" }

/** "A seguir: Novela das Nove – 21:30" */
fun VideoItem.upNextLine(): String? = nextProgram?.takeIf { it.title != "A seguir" }?.let { "A seguir: ${it.title} – ${formatClock(it.startMs)}" }
