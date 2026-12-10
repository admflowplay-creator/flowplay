package com.nexusflow.flowplay.core.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexusflow.flowplay.core.ads.FakePauseAdRepository
import com.nexusflow.flowplay.core.ads.PauseAdManager
import com.nexusflow.flowplay.core.data.FakeMediaRepository
import com.nexusflow.flowplay.core.data.MediaRepository
import com.nexusflow.flowplay.core.data.SessionStore
import com.nexusflow.flowplay.core.model.StartTab
import com.nexusflow.flowplay.core.model.UserSession
import com.nexusflow.flowplay.core.data.local.FlowLocalDatabase
import com.nexusflow.flowplay.core.data.local.InMemoryFlowDatabase
import com.nexusflow.flowplay.core.model.AdEventType
import com.nexusflow.flowplay.core.model.ChannelGroup
import com.nexusflow.flowplay.core.model.Episode
import com.nexusflow.flowplay.core.model.PauseAd
import com.nexusflow.flowplay.core.model.StreamingProvider
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.FlowPlayerController
import com.nexusflow.flowplay.core.player.PlayerEvent
import com.nexusflow.flowplay.core.player.PlayerUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FlowUiState(
    val isLoading: Boolean = true,
    // Catálogo (Início, Filmes, Séries, Minha Lista)
    val heroSlides: List<VideoItem> = emptyList(),
    val providers: List<StreamingProvider> = emptyList(),
    /** Hub selecionado (null = catálogo completo). */
    val selectedProviderId: String? = null,
    val movies: List<VideoItem> = emptyList(),
    val series: List<VideoItem> = emptyList(),
    val continueWatching: List<VideoItem> = emptyList(),
    val myList: List<VideoItem> = emptyList(),
    // Canais ao vivo (aba Canais + fileira "Agora na TV" da Início)
    val channelGroups: List<ChannelGroup> = emptyList(),
    val selectedGroupId: String? = null,
    val mostWatched: List<VideoItem> = emptyList(),
    // Reprodução
    val nowPlaying: VideoItem? = null,
    /** Não nulo = Tela de Pausa com anúncio imersivo visível. */
    val pauseAd: PauseAd? = null,
) {
    val selectedGroup: ChannelGroup? get() = channelGroups.firstOrNull { it.id == selectedGroupId }

    val selectedProvider: StreamingProvider? get() = providers.firstOrNull { it.id == selectedProviderId }

    /** Aplica o filtro do hub selecionado a uma fileira. */
    fun filtered(items: List<VideoItem>): List<VideoItem> =
        if (selectedProviderId == null) items else items.filter { it.providerId == selectedProviderId }

    fun isInMyList(item: VideoItem): Boolean = myList.any { it.id == item.id }

    fun providerName(item: VideoItem): String? = providers.firstOrNull { it.id == item.providerId }?.name
}

private data class VodCatalog(
    val heroSlides: List<VideoItem>,
    val providers: List<StreamingProvider>,
    val movies: List<VideoItem>,
    val series: List<VideoItem>,
)

private data class CatalogState(
    val vod: VodCatalog,
    val continueWatching: List<VideoItem>,
    val myList: List<VideoItem>,
    val groups: List<ChannelGroup>,
    val mostWatched: List<VideoItem>,
)

/**
 * ViewModel único, com escopo de Activity, compartilhado por todas as telas de TV e Mobile.
 * Estado de catálogo/modo/anúncio em [uiState]; posição do player (alta frequência) em [playerState]
 * separado, para não recompor a árvore inteira a cada 500 ms.
 */
class FlowViewModel(
    private val repository: MediaRepository,
    private val adManager: PauseAdManager,
    private val sessionStore: SessionStore,
    val playerController: FlowPlayerController,
) : ViewModel() {

    private val selectedGroupId = MutableStateFlow<String?>(DEFAULT_GROUP_ID)
    private val selectedProviderId = MutableStateFlow<String?>(null)
    private val nowPlaying = MutableStateFlow<VideoItem?>(null)
    private val pauseAd = MutableStateFlow<PauseAd?>(null)
    private var pauseAdsSuppressed = false
    private var adRequest: Job? = null

    private val vodCatalog = combine(
        repository.heroSlides(),
        repository.providers(),
        repository.movies(),
        repository.series(),
    ) { slides, providers, movies, series -> VodCatalog(slides, providers, movies, series) }

    private val catalog = combine(
        vodCatalog,
        repository.continueWatching(),
        repository.myList(),
        repository.channelGroups(),
        repository.mostWatchedChannels(),
    ) { vod, cw, list, groups, most -> CatalogState(vod, cw, list, groups, most) }

    private val selections = combine(selectedGroupId, selectedProviderId) { g, p -> g to p }

    val uiState: StateFlow<FlowUiState> = combine(
        catalog,
        selections,
        nowPlaying,
        pauseAd,
    ) { c, (groupId, providerId), playing, ad ->
        FlowUiState(
            isLoading = false,
            heroSlides = c.vod.heroSlides,
            providers = c.vod.providers,
            selectedProviderId = providerId,
            movies = c.vod.movies,
            series = c.vod.series,
            continueWatching = c.continueWatching,
            myList = c.myList,
            channelGroups = c.groups,
            selectedGroupId = groupId,
            mostWatched = c.mostWatched,
            nowPlaying = playing,
            pauseAd = ad,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FlowUiState())

    val playerState: StateFlow<PlayerUiState> = playerController.state

    /** Sessão atual: null = tela de login. */
    val session: StateFlow<UserSession?> = sessionStore.session

    /** Aba em que o app abre (preferência do Perfil). */
    val startTab: StateFlow<StartTab> = sessionStore.startTab

    init {
        viewModelScope.launch {
            playerController.events.collect { event ->
                when (event) {
                    PlayerEvent.UserPaused -> onUserPaused()
                    PlayerEvent.UserResumed, PlayerEvent.Ended -> dismissAd()
                }
            }
        }
    }

    // ------------------------------------------------------------------ conta

    /** "Entrar": o nome pode vir vazio (usa a parte local do e-mail). */
    fun signIn(name: String, email: String) =
        sessionStore.signIn(UserSession(name = name.trim(), email = email.trim().ifBlank { null }, guest = false))

    fun continueAsGuest() = sessionStore.signIn(UserSession.Guest)

    /** "Sair da conta": para o que estiver tocando e volta à tela de login. */
    fun signOut() {
        stopPlayback()
        sessionStore.signOut()
    }

    fun setStartTab(tab: StartTab) = sessionStore.setStartTab(tab)

    // ------------------------------------------------------------------ aba Canais

    /**
     * Entrou na aba Canais do Dock: se nada ao vivo estiver tocando, sintoniza o canal em
     * destaque (o primeiro dos mais assistidos, TV Globo HD).
     */
    fun enterChannels() {
        if (nowPlaying.value?.isLive == true) return
        viewModelScope.launch { repository.mostWatchedChannels().first().firstOrNull()?.let(::play) }
    }

    /** Saiu da aba Canais (para outra aba do Dock): o canal ao vivo para de tocar. */
    fun leaveChannels() {
        if (nowPlaying.value?.isLive == true) stopPlayback()
    }

    // ------------------------------------------------------------------ catálogo

    fun selectGroup(groupId: String) {
        selectedGroupId.value = groupId
    }

    fun setFavorite(channel: VideoItem, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(channel.id, favorite) }
    }

    /** Hub de plataforma: filtra as fileiras do Modo Claquete. Tocar de novo (ou null) limpa. */
    fun selectProvider(providerId: String?) {
        selectedProviderId.value = if (providerId == selectedProviderId.value) null else providerId
    }

    fun clearProviderFilter() {
        selectedProviderId.value = null
    }

    fun toggleMyList(item: VideoItem) {
        val inList = uiState.value.isInMyList(item)
        viewModelScope.launch { repository.setInMyList(item.id, !inList) }
    }

    /** Toca um episódio direto da lista de detalhes. */
    fun playEpisode(series: VideoItem, episode: Episode) = play(episode.toVideoItem(series))

    /** "▶ Assistir" de um título: série começa pelo T1:E1; filme toca direto. */
    fun playTitle(item: VideoItem) {
        val first = item.seasons.firstOrNull()?.episodes?.firstOrNull()
        if (item.isSeries && first != null) playEpisode(item, first) else play(item)
    }

    // ------------------------------------------------------------------ player

    fun play(item: VideoItem) {
        saveCurrentProgress()
        dismissAd()
        nowPlaying.value = item
        playerController.load(item)
    }

    fun stopPlayback() {
        saveCurrentProgress()
        dismissAd()
        nowPlaying.value = null
        playerController.stop()
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun seekBack() = playerController.seekBack()
    fun seekForward() = playerController.seekForward()
    fun watchFromStart() = playerController.watchFromStart()
    fun goLive() = playerController.goLive()
    fun toggleMute() = playerController.toggleMute()
    fun setVolume(volume: Float) = playerController.setVolume(volume)
    fun toggleSubtitles() = playerController.toggleSubtitles()

    // ------------------------------------------------------------------ Tela de Pausa (Pause Ad)

    private fun onUserPaused() {
        if (pauseAdsSuppressed) return
        val item = nowPlaying.value ?: return
        saveCurrentProgress()
        adRequest?.cancel()
        adRequest = viewModelScope.launch {
            val ad = adManager.nextAd(contentId = item.id) ?: return@launch // frequency cap: pausa comum
            // O usuário pode ter retomado enquanto o anúncio era escolhido.
            if (!playerController.state.value.isPlaying && nowPlaying.value?.id == item.id) pauseAd.value = ad
        }
    }

    /** "✕ Fechar anúncio": retoma o vídeo instantaneamente. */
    fun closePauseAd() = resumeFromPause(AdEventType.CLOSE)

    /** Botão ▶ do mini-player flutuante (ou Play do controle remoto). */
    fun resumeFromMiniPlayer() = resumeFromPause(AdEventType.RESUME_FROM_PLAYER)

    /** Celular: toque na pílula "Seja um Revendedor ou Anuncie" (abre o link do parceiro). */
    fun onPartnerClick() {
        val ad = pauseAd.value ?: return
        viewModelScope.launch { adManager.track(ad, AdEventType.PARTNER_CLICK, nowPlaying.value?.id) }
    }

    private fun resumeFromPause(reason: AdEventType) {
        pauseAd.value?.let { ad -> viewModelScope.launch { adManager.track(ad, reason, nowPlaying.value?.id) } }
        dismissAd()
        playerController.resume()
    }

    private fun dismissAd() {
        adRequest?.cancel()
        adRequest = null
        pauseAd.value = null
    }

    private fun saveCurrentProgress() {
        val item = nowPlaying.value?.takeUnless { it.isLive } ?: return
        val s = playerController.state.value
        viewModelScope.launch { repository.saveProgress(item, s.positionMs, s.durationMs) }
    }

    // ------------------------------------------------------------------ ciclo de vida

    /** App foi para segundo plano: pausa técnica, sem anúncio. */
    fun onAppBackgrounded() {
        saveCurrentProgress()
        playerController.pause(showAd = false)
    }

    /** Em PiP não há espaço para o anúncio: suprime e fecha se estiver aberto. */
    fun onPipModeChanged(inPip: Boolean) {
        pauseAdsSuppressed = inPip
        if (inPip) dismissAd()
    }

    override fun onCleared() {
        playerController.release()
    }

    companion object {
        const val DEFAULT_GROUP_ID = "favoritos"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                FlowViewModel(
                    repository = FlowServiceLocator.mediaRepository,
                    adManager = FlowServiceLocator.pauseAdManager,
                    sessionStore = SessionStore(app),
                    playerController = FlowPlayerController(app),
                )
            }
        }
    }
}

/** DI manual e mínima. Troque por Hilt/Koin quando os repositórios reais chegarem. */
object FlowServiceLocator {
    val database: FlowLocalDatabase by lazy { InMemoryFlowDatabase(seedFavorites = FakeMediaRepository.DEFAULT_FAVORITES) }
    val mediaRepository: MediaRepository by lazy { FakeMediaRepository(database) }
    val pauseAdManager: PauseAdManager by lazy { PauseAdManager(FakePauseAdRepository(), database.adEventDao()) }
}
