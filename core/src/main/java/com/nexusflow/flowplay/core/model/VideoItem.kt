package com.nexusflow.flowplay.core.model

enum class ContentType { MOVIE, EPISODE, SERIES, DOCUMENTARY, LIVE_CHANNEL }

enum class ContentSource { STREAMING, BROADCAST }

/** Um programa da grade (EPG). Horários em epoch millis. */
data class EpgProgram(
    val title: String,
    val subtitle: String? = null,
    val startMs: Long,
    val endMs: Long,
) {
    fun progressAt(nowMs: Long): Float =
        if (endMs <= startMs) 0f
        else ((nowMs - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)
}

/**
 * Modelo único para filmes, episódios, séries e canais ao vivo.
 * Campos de canal (EPG, número, sinal) ficam nulos para VOD e vice-versa.
 */
data class VideoItem(
    val id: String,
    val title: String,
    val type: ContentType,
    val source: ContentSource,
    val streamUrl: String,
    val subtitle: String? = null,
    val description: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val logoUrl: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val durationMs: Long = 0L,
    val progressMs: Long = 0L,
    val ageRating: String? = null,
    val qualityBadges: List<String> = emptyList(),
    // --- Modo Claquete (catálogo) ---
    /** Plataforma de origem (hubs "Originais"): id de [StreamingProvider]. */
    val providerId: String? = null,
    /** Selo contextual do carrossel: "🔥 EM ALTA #1", "★ 9.4 • MAIS BEM AVALIADO", "RECÉM-ADICIONADO". */
    val badge: String? = null,
    /** Nota de 0 a 10 (demonstração). */
    val rating: Float? = null,
    /** 2-3 gêneros curtos para cards e detalhes. */
    val tags: List<String> = emptyList(),
    /** Prévia muda (hero e card focado). Nula = sem prévia, só a arte. */
    val previewUrl: String? = null,
    /** Séries: temporadas com episódios. Vazio para filmes. */
    val seasons: List<Season> = emptyList(),
    // --- Ao vivo ---
    val channelNumber: Int? = null,
    val isFreeSignal: Boolean = false,
    val currentProgram: EpgProgram? = null,
    val nextProgram: EpgProgram? = null,
) {
    val isLive: Boolean get() = type == ContentType.LIVE_CHANNEL

    val hasProgress: Boolean get() = progressMs > 0 && durationMs > 0

    val progressFraction: Float
        get() = if (durationMs <= 0) 0f else (progressMs.toFloat() / durationMs).coerceIn(0f, 1f)

    val remainingMs: Long get() = (durationMs - progressMs).coerceAtLeast(0L)

    val isSeries: Boolean get() = type == ContentType.SERIES
}

/** Uma temporada de série. */
data class Season(val number: Int, val episodes: List<Episode>)

/** Episódio de série; vira um [VideoItem] tocável com [toVideoItem]. */
data class Episode(
    val id: String,
    val seriesId: String,
    val seriesTitle: String,
    val season: Int,
    val number: Int,
    val title: String,
    val synopsis: String,
    val durationMs: Long,
    val thumbnailUrl: String?,
    val streamUrl: String,
) {
    fun toVideoItem(series: VideoItem): VideoItem = VideoItem(
        id = id,
        title = series.title,
        subtitle = "T$season:E$number • $title",
        type = ContentType.EPISODE,
        source = series.source,
        streamUrl = streamUrl,
        description = synopsis,
        backdropUrl = thumbnailUrl ?: series.backdropUrl,
        posterUrl = series.posterUrl,
        durationMs = durationMs,
        ageRating = series.ageRating,
        providerId = series.providerId,
    )
}

/** Plataforma/produtora exibida nos hubs (wordmark tipográfico; logos oficiais exigem licença). */
data class StreamingProvider(val id: String, val name: String)
