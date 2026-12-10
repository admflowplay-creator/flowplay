package com.nexusflow.flowplay.core.data

import com.nexusflow.flowplay.core.model.ChannelGroup
import com.nexusflow.flowplay.core.model.StreamingProvider
import com.nexusflow.flowplay.core.model.VideoItem
import kotlinx.coroutines.flow.Flow

/**
 * Fonte de catálogo. A implementação simulada é [FakeMediaRepository]; em produção,
 * troque por uma que combine a API de catálogo própria + provedor de EPG (XMLTV/JSON).
 */
interface MediaRepository {
    /** Carrossel do hero ("Em alta", mais bem avaliados e recém-adicionados). */
    fun heroSlides(): Flow<List<VideoItem>>
    /** Hubs de plataformas/produtoras exibidos abaixo do hero. */
    fun providers(): Flow<List<StreamingProvider>>
    fun movies(): Flow<List<VideoItem>>
    fun series(): Flow<List<VideoItem>>
    fun continueWatching(): Flow<List<VideoItem>>
    /** "Minha Lista": títulos que o usuário salvou para ver depois. */
    fun myList(): Flow<List<VideoItem>>
    fun channelGroups(): Flow<List<ChannelGroup>>
    fun mostWatchedChannels(): Flow<List<VideoItem>>
    suspend fun findById(id: String): VideoItem?

    /** Salva a posição de um VOD (alimenta "Continuar Assistindo"). Ignora canais ao vivo. */
    suspend fun saveProgress(item: VideoItem, positionMs: Long, durationMs: Long)

    suspend fun setFavorite(channelId: String, favorite: Boolean)

    /** Adiciona/remove um título da Minha Lista. */
    suspend fun setInMyList(itemId: String, inList: Boolean)
}
