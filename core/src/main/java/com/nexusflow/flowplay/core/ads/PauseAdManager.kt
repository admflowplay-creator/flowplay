package com.nexusflow.flowplay.core.ads

import com.nexusflow.flowplay.core.data.local.AdEventDao
import com.nexusflow.flowplay.core.data.local.AdEventEntity
import com.nexusflow.flowplay.core.model.AdEventType
import com.nexusflow.flowplay.core.model.PauseAd
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Gerenciador de anúncios da Tela de Pausa.
 *
 * - Rotação "shuffle bag": cada campanha aparece uma vez por ciclo, nunca duas seguidas.
 * - Frequency cap por campanha (impressões/hora), lido do banco local.
 * - Todas as campanhas no limite = pausa comum, sem anúncio (`null`).
 * - Registra impressão, fechamento, retomada pelo mini-player e clique no parceiro.
 */
class PauseAdManager(
    private val repository: PauseAdRepository,
    private val events: AdEventDao,
    private val maxImpressionsPerHour: Int = 6,
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
) {
    private val mutex = Mutex()
    private val bag = ArrayDeque<PauseAd>()
    private var last: PauseAd? = null

    /** Chamado a cada pausa do usuário. Já registra a IMPRESSION da campanha escolhida. */
    suspend fun nextAd(contentId: String?): PauseAd? = mutex.withLock {
        val campaigns = repository.activeCampaigns()
        if (campaigns.isEmpty()) return@withLock null

        val oneHourAgo = clock() - HOUR_MS
        // No máximo um ciclo completo de tentativas para achar uma campanha fora do limite.
        repeat(campaigns.size + 1) {
            if (bag.isEmpty()) refill(campaigns)
            val candidate = bag.removeFirst()
            if (events.impressionsSince(candidate.id, oneHourAgo) < maxImpressionsPerHour) {
                last = candidate
                track(candidate, AdEventType.IMPRESSION, contentId)
                return@withLock candidate
            }
        }
        null
    }

    suspend fun track(ad: PauseAd, type: AdEventType, contentId: String?) {
        events.insert(AdEventEntity(adId = ad.id, type = type, contentId = contentId, timestampMs = clock()))
    }

    private fun refill(campaigns: List<PauseAd>) {
        val shuffled = campaigns.shuffled(random).toMutableList()
        if (shuffled.size > 1 && shuffled.first().id == last?.id) shuffled.add(shuffled.removeAt(0))
        bag.addAll(shuffled)
    }

    private companion object {
        const val HOUR_MS = 60 * 60 * 1000L
    }
}
