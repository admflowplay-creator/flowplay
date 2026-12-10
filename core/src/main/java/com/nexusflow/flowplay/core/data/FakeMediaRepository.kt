package com.nexusflow.flowplay.core.data

import com.nexusflow.flowplay.core.model.ChannelGroup
import com.nexusflow.flowplay.core.model.ContentSource
import com.nexusflow.flowplay.core.model.ContentType
import com.nexusflow.flowplay.core.model.EpgProgram
import com.nexusflow.flowplay.core.model.Episode
import com.nexusflow.flowplay.core.model.GroupIcon
import com.nexusflow.flowplay.core.model.Season
import com.nexusflow.flowplay.core.model.StreamingProvider
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.data.local.FavoriteChannelEntity
import com.nexusflow.flowplay.core.data.local.FlowLocalDatabase
import com.nexusflow.flowplay.core.data.local.WatchProgressEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Streams públicos de teste. Troque pelas URLs reais dos seus canais/VOD. */
object SampleStreams {
    const val VOD_HLS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    const val VOD_MP4 = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4"

    /** Prévias mudas (Tears of Steel e Big Buck Bunny, Blender Foundation, CC BY 3.0). */
    const val PREVIEW_A = "https://test-streams.mux.dev/tos_ismc/main.m3u8"
    const val PREVIEW_B = VOD_HLS

    /** As prévias começam depois da abertura dos vídeos de teste. */
    const val PREVIEW_START_MS = 120_000L

    /** Placeholder para canais "ao vivo" na demo (é um HLS VOD). */
    const val LIVE_PLACEHOLDER =
        "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8"
}

/**
 * Catálogo simulado + dados locais (progresso e favoritos) vindos do [FlowLocalDatabase].
 */
class FakeMediaRepository(private val db: FlowLocalDatabase) : MediaRepository {

    private val catalog = SampleCatalog.build()

    private val myListIds = MutableStateFlow(catalog.myList.map { it.id })

    override fun heroSlides(): Flow<List<VideoItem>> = flowOf(catalog.heroSlides)

    override fun providers(): Flow<List<StreamingProvider>> = flowOf(SampleCatalog.providers)

    override fun movies(): Flow<List<VideoItem>> = flowOf(catalog.movies)

    override fun series(): Flow<List<VideoItem>> = flowOf(catalog.series)

    /**
     * Itens fixos de exemplo + tudo que o usuário começou a ver, com a posição salva localmente
     * por cima. O mais recente vem primeiro; itens assistidos até o fim (>= 95%) saem da fileira.
     */
    override fun continueWatching(): Flow<List<VideoItem>> =
        db.watchProgressDao().observeAll().map { saved ->
            val savedItems = saved.mapNotNull { p ->
                catalog.all[p.itemId]?.let { base ->
                    base.copy(progressMs = p.positionMs, durationMs = if (p.durationMs > 0) p.durationMs else base.durationMs)
                }
            }
            val savedIds = savedItems.map { it.id }.toSet()
            (savedItems + catalog.continueWatching.filterNot { it.id in savedIds })
                .filter { !it.hasProgress || it.progressFraction < 0.95f }
        }

    override fun myList(): Flow<List<VideoItem>> = myListIds.map { ids -> ids.mapNotNull { catalog.all[it] } }

    override suspend fun setInMyList(itemId: String, inList: Boolean) {
        myListIds.update { ids -> if (inList) listOf(itemId) + (ids - itemId) else ids - itemId }
    }

    /** O grupo "Favoritos" é montado a partir da tabela local favorite_channels. */
    override fun channelGroups(): Flow<List<ChannelGroup>> =
        db.favoriteChannelDao().observeIds().map { ids ->
            val favorites = ids.mapNotNull { catalog.all[it] }
            catalog.groups.map { g -> if (g.icon == GroupIcon.FAVORITES) g.copy(channels = favorites) else g }
        }

    override fun mostWatchedChannels(): Flow<List<VideoItem>> = flowOf(catalog.mostWatched)

    override suspend fun findById(id: String): VideoItem? = catalog.all[id]

    override suspend fun saveProgress(item: VideoItem, positionMs: Long, durationMs: Long) {
        if (item.isLive || positionMs <= 0) return
        db.watchProgressDao().upsert(
            WatchProgressEntity(item.id, positionMs, durationMs, updatedAtMs = System.currentTimeMillis()),
        )
    }

    override suspend fun setFavorite(channelId: String, favorite: Boolean) {
        val dao = db.favoriteChannelDao()
        if (favorite) dao.add(FavoriteChannelEntity(channelId, System.currentTimeMillis())) else dao.remove(channelId)
    }

    companion object {
        /** Favoritos iniciais do perfil de demonstração. */
        val DEFAULT_FAVORITES = listOf("globo", "globonews", "sportv", "tc-premium")
    }
}

private class Catalog(
    val heroSlides: List<VideoItem>,
    val movies: List<VideoItem>,
    val series: List<VideoItem>,
    val continueWatching: List<VideoItem>,
    val myList: List<VideoItem>,
    val groups: List<ChannelGroup>,
    val mostWatched: List<VideoItem>,
) {
    val all: Map<String, VideoItem> = buildMap {
        (heroSlides + movies + series + continueWatching + myList + mostWatched + groups.flatMap { it.channels })
            .forEach { putIfAbsent(it.id, it) }
        // Episódios também são encontráveis por id (retomar um episódio salvo).
        series.forEach { s -> s.seasons.flatMap { it.episodes }.forEach { e -> putIfAbsent(e.id, e.toVideoItem(s)) } }
    }
}

private object SampleCatalog {

    private const val MIN = 60_000L

    fun build(): Catalog {
        val now = System.currentTimeMillis()

        fun program(title: String, subtitle: String? = null, startedMinAgo: Int, lengthMin: Int) =
            EpgProgram(
                title = title,
                subtitle = subtitle,
                startMs = now - startedMinAgo * MIN,
                endMs = now + (lengthMin - startedMinAgo) * MIN,
            )

        fun channel(id: String, name: String, number: Int, program: EpgProgram, free: Boolean = false, next: String = "A seguir") =
            VideoItem(
                id = id,
                title = name,
                type = ContentType.LIVE_CHANNEL,
                source = ContentSource.BROADCAST,
                streamUrl = SampleStreams.LIVE_PLACEHOLDER,
                channelNumber = number,
                isFreeSignal = free,
                currentProgram = program,
                nextProgram = EpgProgram(next, null, program.endMs, program.endMs + 60 * MIN),
            )

        fun fillers(prefix: String, names: List<String>, firstNumber: Int, programTitle: String, free: Boolean = false) =
            names.mapIndexed { i, name ->
                channel(
                    id = "$prefix-$i",
                    name = name,
                    number = firstNumber + i,
                    program = program(programTitle, name, startedMinAgo = 10 + i * 3, lengthMin = 90),
                    free = free,
                )
            }

        // ---------- Modo Claquete ----------
        val horizonte = vod(
            "ultimo-horizonte", "O Último Horizonte", ContentType.MOVIE, (2 * 60 + 14) * MIN,
            provider = "netflix", year = 2026, rating = 9.1f, age = "14", genre = "Ficção científica",
            tags = listOf("Ficção científica", "Aventura", "Drama"),
            description = "Uma missão solitária atravessa os limites do espaço conhecido em busca de " +
                "respostas sobre o futuro da humanidade.",
            backdrop = "hero-horizonte", poster = "poster-horizonte", badge = "🔥 EM ALTA #1", preview = SampleStreams.PREVIEW_A,
        )
        val rauls = series(
            "rauls", "Rauls", seasons = 1, provider = "globoplay", year = 2026, rating = 8.6f, age = "16",
            tags = listOf("Drama", "Comédia", "Música"),
            description = "Entre o trânsito de São Paulo e as noites de estúdio, Raul tenta transformar uma " +
                "última chance em uma carreira inteira.",
            backdrop = "hero-rauls", poster = "poster-rauls", badge = "RECÉM-ADICIONADO", preview = SampleStreams.PREVIEW_B,
        )
        val duna2 = vod(
            "duna2", "Duna: Parte Dois", ContentType.MOVIE, (2 * 60 + 46) * MIN,
            provider = "max", year = 2024, rating = 9.4f, age = "14", genre = "Ficção científica",
            tags = listOf("Ficção científica", "Aventura", "Épico"),
            description = "Paul Atreides se une aos Fremen em uma jornada de vingança enquanto tenta evitar " +
                "um futuro terrível que só ele pode prever.",
            backdrop = "hero-duna2", poster = "poster-duna2", badge = "★ 9.4 • MAIS BEM AVALIADO", preview = SampleStreams.PREVIEW_A,
        )
        val ruptura = series(
            "ruptura", "Ruptura", seasons = 2, provider = "appletv", year = 2025, rating = 8.9f, age = "16",
            tags = listOf("Suspense", "Drama", "Mistério"),
            description = "Funcionários de uma empresa misteriosa passam por um procedimento que separa as " +
                "memórias do trabalho das da vida pessoal.",
            backdrop = "hero-ruptura", poster = "poster-ruptura", badge = "🔥 EM ALTA #2", preview = SampleStreams.PREVIEW_B,
        )
        val tlou = series(
            "tlou", "The Last of Us", seasons = 2, provider = "max", year = 2025, rating = 8.8f, age = "18",
            tags = listOf("Drama", "Ação", "Pós-apocalíptico"),
            description = "Vinte anos após o colapso da civilização, Joel precisa atravessar um país devastado " +
                "com Ellie, uma adolescente que pode ser a chave para a sobrevivência.",
            backdrop = "hero-tlou", poster = "poster-tlou", badge = "RECÉM-ADICIONADO", preview = SampleStreams.PREVIEW_A,
        )
        val heroSlides = listOf(horizonte, rauls, duna2, ruptura, tlou)

        val interestelar = vod(
            "interestelar-lista", "Interestelar", ContentType.MOVIE, 169 * MIN, provider = "prime", year = 2014,
            rating = 8.7f, age = "10", tags = listOf("Ficção científica", "Drama"), poster = "poster-interestelar",
            backdrop = "cw-interestelar",
        )
        val br2049 = vod(
            "br2049", "Blade Runner 2049", ContentType.MOVIE, 164 * MIN, provider = "netflix", year = 2017,
            rating = 8.0f, age = "16", tags = listOf("Ficção científica", "Neo-noir"), poster = "poster-br2049",
        )
        val oppenheimer = vod(
            "oppenheimer", "Oppenheimer", ContentType.MOVIE, 180 * MIN, provider = "prime", year = 2023,
            rating = 8.5f, age = "16", tags = listOf("Drama", "História"), poster = "poster-oppenheimer",
        )
        val retorno = vod(
            "retorno", "Retorno a Marte", ContentType.MOVIE, 118 * MIN, progress = 20 * MIN, provider = "disney",
            year = 2025, rating = 7.6f, age = "12", tags = listOf("Ficção científica", "Aventura"),
            poster = "poster-retorno", backdrop = "cw-retorno",
        )
        val succession = series(
            "succession", "Succession", seasons = 2, provider = "max", year = 2023, rating = 8.9f, age = "16",
            tags = listOf("Drama", "Sátira"), poster = "poster-succession",
        )
        val estacaoOrbita = series(
            "estacao-orbita", "Estação Órbita", seasons = 1, provider = "disney", year = 2026, rating = 7.9f, age = "12",
            tags = listOf("Ficção científica", "Suspense"), poster = "poster-estacao-orbita",
        )
        val fronteiraAco = series(
            "fronteira-aco", "Fronteira de Aço", seasons = 1, provider = "prime", year = 2025, rating = 7.7f, age = "16",
            tags = listOf("Ação", "Ficção científica"), poster = "poster-fronteira-aco",
        )
        val ultimoEngenheiro = series(
            "ultimo-engenheiro", "O Último Engenheiro", seasons = 1, provider = "globoplay", year = 2026, rating = 8.1f,
            age = "14", tags = listOf("Drama", "Mistério"), poster = "poster-ultimo-engenheiro",
        )

        val movies = listOf(horizonte, interestelar, duna2, br2049, oppenheimer, retorno)
        val seriesList = listOf(rauls, ruptura, tlou, succession, estacaoOrbita, fronteiraAco, ultimoEngenheiro)

        val continueWatching = listOf(
            vod("ep4", "Episódio 4", ContentType.EPISODE, 50 * MIN, progress = 18 * MIN, subtitle = "Temporada 1", backdrop = "cw-ep4"),
            vod(
                "interestelar", "Interestelar", ContentType.MOVIE, 169 * MIN, progress = 72 * MIN, provider = "prime",
                backdrop = "cw-interestelar", poster = "poster-interestelar",
            ),
            vod("cosmos", "Documentário: Cosmos", ContentType.DOCUMENTARY, 55 * MIN, progress = 30 * MIN, backdrop = "cw-cosmos"),
            retorno,
        )

        val myList = listOf(duna2, ruptura, succession, br2049, oppenheimer, interestelar)

        // ---------- Canais ao vivo ----------
        val globo = channel(
            "globo", "TV Globo HD", 5, program("Jornal Nacional", "TV Globo HD • Jornalismo", 25, 60),
            free = true, next = "Novela das Nove",
        )
        val multishow = channel("multishow", "Multishow", 42, program("Prêmio Multishow 2026", "Multishow • Ao vivo", 40, 180))
        val sportv = channel(
            "sportv", "SporTV", 39,
            program("Paulistão Feminino", "SporTV • Bragantino x Ferroviária • Semifinal", 30, 120),
        )
        val sportv2 = channel("sportv2", "SporTV 2", 40, program("Superliga Feminina", "SporTV 2 • Osasco x Barueri", 20, 120))
        val globoNews = channel("globonews", "GloboNews", 41, program("Jornal das Dez", "GloboNews", 15, 60))
        val telecinePremium = channel("tc-premium", "Telecine Premium", 61, program("Duna", "Telecine Premium • Filme", 50, 166))

        val telecine = listOf(telecinePremium) + fillers(
            "tc", listOf("Telecine Action", "Telecine Touch", "Telecine Fun", "Telecine Pipoca", "Telecine Cult"),
            62, "Sessão de Cinema",
        )
        val hbo = fillers(
            "hbo", listOf("HBO", "HBO 2", "HBO Family", "HBO Plus", "HBO Mundi", "HBO Pop", "HBO Xtreme", "HBO Signature"),
            70, "Série original",
        )
        val esportes = listOf(sportv, sportv2) + fillers(
            "esp", listOf("SporTV 3", "ESPN", "ESPN 2", "ESPN 3", "ESPN 4", "Premiere", "Premiere 2", "Premiere Clubes", "Band Sports", "Combate"),
            43, "Ao vivo: Esportes",
        )
        val abertos = listOf(globo) + fillers(
            "aberto", listOf("SBT", "Record", "Band", "RedeTV!", "TV Cultura", "TV Brasil", "TV Gazeta", "Futura", "Canção Nova"),
            6, "Programação local", free = true,
        )
        val noticias = listOf(globoNews) + fillers(
            "news", listOf("CNN Brasil", "BandNews", "Record News", "Jovem Pan News", "SBT News", "CNN Internacional", "BBC News"),
            100, "Jornal ao vivo",
        )
        val docs = fillers(
            "doc", listOf("Discovery", "National Geographic", "History", "History 2", "Animal Planet", "Discovery Science", "Curta!"),
            120, "Documentário",
        )

        // Ordem das pílulas da aba Canais.
        val groups = listOf(
            ChannelGroup("favoritos", "Favoritos", GroupIcon.FAVORITES, emptyList()), // preenchido pelo banco local
            ChannelGroup("abertos", "Canais Abertos", GroupIcon.OPEN_TV, abertos),
            ChannelGroup("esportes", "Esportes", GroupIcon.SPORTS, esportes),
            ChannelGroup("filmes", "Filmes", GroupIcon.CLAPPER, telecine),
            ChannelGroup("series", "Séries & Variedades", GroupIcon.TICKET, listOf(multishow) + hbo),
            ChannelGroup("noticias", "Notícias", GroupIcon.NEWS, noticias),
            ChannelGroup("docs", "Documentários", GroupIcon.DOCUMENTARY, docs),
        )

        val mostWatched = listOf(globo, multishow, sportv, sportv2, globoNews, telecinePremium)

        return Catalog(heroSlides, movies, seriesList, continueWatching, myList, groups, mostWatched)
    }

    val providers = listOf(
        StreamingProvider("netflix", "Netflix"),
        StreamingProvider("prime", "Prime Video"),
        StreamingProvider("max", "Max"),
        StreamingProvider("disney", "Disney+"),
        StreamingProvider("appletv", "Apple TV+"),
        StreamingProvider("globoplay", "Globoplay"),
    )

    /** Imagens embutidas em core/src/main/assets/media (créditos em web/src/data/media-credits.json). */
    private fun media(key: String?) = key?.let { "file:///android_asset/media/$it.jpg" }

    private fun vod(
        id: String,
        title: String,
        type: ContentType,
        durationMs: Long,
        progress: Long = 0,
        subtitle: String? = null,
        provider: String? = null,
        year: Int? = null,
        rating: Float? = null,
        age: String? = null,
        genre: String? = null,
        tags: List<String> = emptyList(),
        description: String = "",
        backdrop: String? = null,
        poster: String? = null,
        badge: String? = null,
        preview: String? = null,
        seasons: List<Season> = emptyList(),
    ) = VideoItem(
        id = id,
        title = title,
        subtitle = subtitle,
        type = type,
        source = ContentSource.STREAMING,
        // Tudo em HLS de teste; séries começam pelo primeiro episódio.
        streamUrl = SampleStreams.VOD_HLS,
        description = description,
        backdropUrl = media(backdrop) ?: media(poster),
        posterUrl = media(poster),
        year = year,
        genre = genre ?: tags.firstOrNull(),
        durationMs = durationMs,
        progressMs = progress,
        ageRating = age,
        qualityBadges = if (badge != null) listOf("4K", "HDR") else emptyList(),
        providerId = provider,
        badge = badge,
        rating = rating,
        tags = tags,
        previewUrl = preview ?: if (poster != null) (if (id.hashCode() % 2 == 0) SampleStreams.PREVIEW_A else SampleStreams.PREVIEW_B) else null,
        seasons = seasons,
    )

    private fun series(
        id: String,
        title: String,
        seasons: Int,
        provider: String,
        year: Int,
        rating: Float,
        age: String,
        tags: List<String>,
        description: String = "",
        backdrop: String? = null,
        poster: String? = null,
        badge: String? = null,
        preview: String? = null,
    ) = vod(
        id, title, ContentType.SERIES, 0, provider = provider, year = year, rating = rating, age = age, tags = tags,
        description = description.ifEmpty { "Uma série original disponível no Flow Play." },
        backdrop = backdrop, poster = poster, badge = badge, preview = preview,
        seasons = episodes(id, title, seasons),
    )

    private val EpisodeTitles = listOf(
        "O Começo", "Linha de Frente", "Sinais", "Ponto Cego", "A Travessia", "Contagem Regressiva",
        "Ecos", "Sob Pressão", "Fora do Mapa", "O Outro Lado", "Ponto de Ruptura", "Última Chamada",
    )
    private val EpisodeSynopses = listOf(
        "Uma decisão inesperada muda o rumo de todos.",
        "Antigos aliados voltam a se encontrar, mas nada é como antes.",
        "Um detalhe esquecido revela muito mais do que parecia.",
        "A pressão aumenta e alguém precisa escolher um lado.",
        "Uma viagem curta se transforma em um teste de confiança.",
        "O tempo corre contra o grupo em uma noite decisiva.",
    )
    private val EpisodeThumbs = listOf("cw-ep4", "cw-cosmos", "cw-interestelar", "cw-retorno", "hero-horizonte", "hero-duna2")

    /** Temporadas determinísticas (6 episódios cada) para a demonstração. */
    private fun episodes(seriesId: String, seriesTitle: String, seasons: Int): List<Season> {
        val seed = seriesId.hashCode() and 0x7fffffff
        return (1..seasons).map { s ->
            Season(
                number = s,
                episodes = (1..6).map { n ->
                    val i = (seed + s * 7 + n) % EpisodeTitles.size
                    Episode(
                        id = "$seriesId-t$s-e$n",
                        seriesId = seriesId,
                        seriesTitle = seriesTitle,
                        season = s,
                        number = n,
                        title = EpisodeTitles[(i + (s - 1) * 6) % EpisodeTitles.size],
                        synopsis = EpisodeSynopses[(seed + n + s) % EpisodeSynopses.size],
                        durationMs = (42 + (seed + s * 5 + n * 3) % 17) * MIN,
                        thumbnailUrl = media(EpisodeThumbs[(seed + s + n) % EpisodeThumbs.size]),
                        streamUrl = SampleStreams.VOD_HLS,
                    )
                },
            )
        }
    }
}
