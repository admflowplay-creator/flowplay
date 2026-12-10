package com.nexusflow.flowplay.core.data.local

import com.nexusflow.flowplay.core.model.AdEventType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/*
 * "ROOM SIMULADO"
 *
 * As entidades e DAOs abaixo têm o mesmo formato que teriam no Room (@Entity/@Dao), mas a
 * implementação é em memória, com StateFlow. Para migrar:
 *   1. adicione room-runtime/room-ktx + KSP (room-compiler);
 *   2. anote as data classes com @Entity e as interfaces com @Dao (@Query/@Upsert);
 *   3. troque InMemoryFlowDatabase por Room.databaseBuilder(...) no FlowServiceLocator.
 * Nenhuma tela muda: todas dependem só das interfaces.
 */

// ------------------------------------------------------------------ entidades

/** @Entity(tableName = "watch_progress") */
data class WatchProgressEntity(
    /** @PrimaryKey */
    val itemId: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
)

/** @Entity(tableName = "favorite_channels") */
data class FavoriteChannelEntity(
    /** @PrimaryKey */
    val channelId: String,
    val addedAtMs: Long,
)

/** @Entity(tableName = "ad_events") */
data class AdEventEntity(
    /** @PrimaryKey(autoGenerate = true) */
    val id: Long = 0,
    val adId: String,
    val type: AdEventType,
    /** Conteúdo que estava pausado (canal ou VOD), para relatório ao anunciante. */
    val contentId: String?,
    val timestampMs: Long,
)

// ------------------------------------------------------------------ DAOs

/** @Dao */
interface WatchProgressDao {
    /** @Query("SELECT * FROM watch_progress ORDER BY updatedAtMs DESC") */
    fun observeAll(): Flow<List<WatchProgressEntity>>

    /** @Upsert */
    suspend fun upsert(entity: WatchProgressEntity)

    /** @Query("DELETE FROM watch_progress WHERE itemId = :itemId") */
    suspend fun delete(itemId: String)
}

/** @Dao */
interface FavoriteChannelDao {
    /** @Query("SELECT channelId FROM favorite_channels ORDER BY addedAtMs") */
    fun observeIds(): Flow<List<String>>

    /** @Upsert */
    suspend fun add(entity: FavoriteChannelEntity)

    /** @Query("DELETE FROM favorite_channels WHERE channelId = :channelId") */
    suspend fun remove(channelId: String)
}

/** @Dao */
interface AdEventDao {
    /** @Insert */
    suspend fun insert(event: AdEventEntity)

    /** @Query("SELECT * FROM ad_events WHERE timestampMs > :sinceMs") */
    suspend fun since(sinceMs: Long): List<AdEventEntity>

    /** @Query("SELECT COUNT(*) FROM ad_events WHERE adId = :adId AND type = 'IMPRESSION' AND timestampMs > :sinceMs") */
    suspend fun impressionsSince(adId: String, sinceMs: Long): Int
}

/** @Database(entities = [...], version = 1) */
interface FlowLocalDatabase {
    fun watchProgressDao(): WatchProgressDao
    fun favoriteChannelDao(): FavoriteChannelDao
    fun adEventDao(): AdEventDao
}

// ------------------------------------------------------------------ implementação em memória

class InMemoryFlowDatabase(
    seedFavorites: List<String> = emptyList(),
) : FlowLocalDatabase {

    private val progress = MutableStateFlow<Map<String, WatchProgressEntity>>(emptyMap())
    private val favorites = MutableStateFlow(
        seedFavorites.mapIndexed { i, id -> FavoriteChannelEntity(id, addedAtMs = i.toLong()) }.associateBy { it.channelId },
    )
    private val adEvents = MutableStateFlow<List<AdEventEntity>>(emptyList())

    private val watchProgressDao = object : WatchProgressDao {
        override fun observeAll() = progress.asStateFlow().map { m -> m.values.sortedByDescending { it.updatedAtMs } }
        override suspend fun upsert(entity: WatchProgressEntity) = progress.update { it + (entity.itemId to entity) }
        override suspend fun delete(itemId: String) = progress.update { it - itemId }
    }

    private val favoriteChannelDao = object : FavoriteChannelDao {
        override fun observeIds() = favorites.asStateFlow().map { m -> m.values.sortedBy { it.addedAtMs }.map { it.channelId } }
        override suspend fun add(entity: FavoriteChannelEntity) = favorites.update { it + (entity.channelId to entity) }
        override suspend fun remove(channelId: String) = favorites.update { it - channelId }
    }

    private val adEventDao = object : AdEventDao {
        override suspend fun insert(event: AdEventEntity) =
            adEvents.update { it + event.copy(id = (it.lastOrNull()?.id ?: 0) + 1) }

        override suspend fun since(sinceMs: Long) = adEvents.value.filter { it.timestampMs > sinceMs }

        override suspend fun impressionsSince(adId: String, sinceMs: Long) =
            adEvents.value.count { it.adId == adId && it.type == AdEventType.IMPRESSION && it.timestampMs > sinceMs }
    }

    override fun watchProgressDao(): WatchProgressDao = watchProgressDao
    override fun favoriteChannelDao(): FavoriteChannelDao = favoriteChannelDao
    override fun adEventDao(): AdEventDao = adEventDao
}
