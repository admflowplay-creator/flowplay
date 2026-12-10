package com.nexusflow.flowplay.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.withFrameNanos
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.tv.screens.details.TvDetailsOverlay
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowSplash
import com.nexusflow.flowplay.core.designsystem.rememberLatestNonNull
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.tv.components.DockTab
import com.nexusflow.flowplay.core.designsystem.FlowLoginScreen
import com.nexusflow.flowplay.core.model.StartTab
import com.nexusflow.flowplay.tv.screens.profile.TvProfileDrawer
import com.nexusflow.flowplay.tv.screens.search.TvSearchOverlay
import androidx.compose.animation.slideInHorizontally
import com.nexusflow.flowplay.tv.components.TvTopBar
import com.nexusflow.flowplay.tv.screens.live.TvChannelsScreen
import com.nexusflow.flowplay.tv.screens.streaming.TvCatalogScreen
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.nexusflow.flowplay.tv.screens.pause.TvPauseAdScreen
import com.nexusflow.flowplay.tv.screens.player.TvPlayerScreen
import com.nexusflow.flowplay.tv.screens.streaming.StreamingHomeScreen
import com.nexusflow.flowplay.tv.theme.FlowTvTheme
import com.nexusflow.flowplay.tv.theme.TvDimens

object TvRoutes {
    const val HOME = "home"
    const val PLAYER = "player"
}

/**
 * Raiz da UI de TV: NavHost (home ⇄ player) + Tela de Pausa (Pause Ad) sobreposta a tudo.
 * A Tela de Pausa mora aqui (e não dentro de cada tela) para funcionar igual em VOD e ao vivo.
 */
@Composable
fun TvApp(vm: FlowViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    FlowTvTheme {
        // Splash (fitas Liquid Kinetic + logo) → fade para a home.
        Crossfade(targetState = showSplash, animationSpec = tween(500), label = "splash") { splash ->
            if (splash) {
                FlowSplash(onFinished = { showSplash = false })
            } else {
                val session by vm.session.collectAsStateWithLifecycle()
                Crossfade(targetState = session == null, animationSpec = tween(400), label = "session") { loggedOut ->
                    if (loggedOut) {
                        FlowLoginScreen(onSignIn = vm::signIn, onGuest = vm::continueAsGuest, tv = true)
                    } else {
                        TvRoot(state, playerState, vm, nav)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvRoot(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    nav: NavHostController,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(FlowColors.Background),
    ) {
        NavHost(navController = nav, startDestination = TvRoutes.HOME) {
            composable(TvRoutes.HOME) {
                TvHomeScreen(
                    state = state,
                    playerState = playerState,
                    vm = vm,
                    onOpenPlayer = { nav.navigate(TvRoutes.PLAYER) },
                )
            }
            composable(TvRoutes.PLAYER) {
                TvPlayerScreen(state, playerState, vm, onExit = { nav.popBackStack() })
            }
        }

        // Tela de Pausa com anúncio imersivo: cobre tudo, igual em VOD e ao vivo.
        val ad = rememberLatestNonNull(state.pauseAd)
        AnimatedVisibility(
            visible = state.pauseAd != null,
            enter = fadeIn(tween(350)),
            exit = fadeOut(tween(200)),
        ) {
            if (ad != null) {
                TvPauseAdScreen(
                    ad = ad,
                    item = state.nowPlaying,
                    playerState = playerState,
                    player = vm.playerController.player,
                    onClose = vm::closePauseAd,
                    onResumeFromPlayer = vm::resumeFromMiniPlayer,
                )
            }
        }
    }
}

/**
 * Home unificada com o Dock central (estilo Apple TV OS): Início, Filmes, Séries, Canais e
 * Minha Lista. A barra superior fica por cima do conteúdo; o conteúdo é um focusGroup cujo
 * ▲ "de saída" (shelf mais alta da aba) devolve o foco ao Dock, na aba ativa.
 */
@Composable
private fun TvHomeScreen(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    onOpenPlayer: () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val startTab by vm.startTab.collectAsStateWithLifecycle()
    // A aba inicial respeita a preferência "Abrir o app em" do Perfil.
    var tab by rememberSaveable { mutableStateOf(if (vm.startTab.value == StartTab.CHANNELS) DockTab.CHANNELS else DockTab.HOME) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    val dockRequesters = remember { DockTab.entries.associateWith { FocusRequester() } }
    val contentFocus = remember { FocusRequester() }
    // Detalhes abertos por cima da home (sem navegar); o foco volta ao card/botão de origem.
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreFocus by remember { mutableStateOf(false) }
    var focusDockTab by remember { mutableStateOf<DockTab?>(null) }
    val details = detailsId?.let { id -> (state.heroSlides + state.movies + state.series + state.myList).firstOrNull { it.id == id } }

    val selectTab: (DockTab) -> Unit = { t ->
        if (t != tab) {
            if (tab == DockTab.CHANNELS) vm.leaveChannels()
            tab = t
            if (t == DockTab.CHANNELS) vm.enterChannels()
        }
    }
    // Volta de outra rota (player) com a aba Canais aberta: garante um canal tocando.
    LaunchedEffect(Unit) { if (tab == DockTab.CHANNELS) vm.enterChannels() }

    val openDetails: (VideoItem) -> Unit = { item ->
        contentFocus.saveFocusedChild()
        detailsId = item.id
    }
    val closeDetails = {
        detailsId = null
        restoreFocus = true
    }
    LaunchedEffect(restoreFocus) {
        if (restoreFocus) {
            withFrameNanos { }
            if (!contentFocus.restoreFocusedChild()) runCatching { dockRequesters.getValue(tab).requestFocus() }
            restoreFocus = false
        }
    }
    LaunchedEffect(focusDockTab) {
        val t = focusDockTab ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { dockRequesters.getValue(t).requestFocus() }
        focusDockTab = null
    }
    val playTitle: (VideoItem) -> Unit = { item ->
        vm.playTitle(item)
        onOpenPlayer()
    }
    /** Card da fileira "Canais ao vivo" da Início: sintoniza e abre a aba Canais. */
    val openChannel: (VideoItem) -> Unit = { ch ->
        tab = DockTab.CHANNELS
        vm.play(ch)
        focusDockTab = DockTab.CHANNELS
    }

    val closeOverlay: (DockTab?) -> Unit = { focusTab ->
        searchOpen = false
        profileOpen = false
        focusDockTab = focusTab ?: tab
    }

    // Voltar numa aba que não é a Início: retorna à Início (foco no Dock).
    BackHandler(enabled = tab != DockTab.HOME && details == null && !searchOpen && !profileOpen) {
        selectTab(DockTab.HOME)
        focusDockTab = DockTab.HOME
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(contentFocus)
                .focusProperties {
                    // ▲ na shelf mais alta: sai do conteúdo e volta ao Dock (aba ativa).
                    onExit = {
                        if (requestedFocusDirection == FocusDirection.Up) {
                            contentFocus.saveFocusedChild()
                            dockRequesters.getValue(tab).requestFocus()
                        }
                    }
                }
                .focusGroup(),
        ) {
            Crossfade(targetState = tab, animationSpec = tween(350), label = "dock-tab") { t ->
                when (t) {
                    DockTab.HOME -> StreamingHomeScreen(
                        state = state,
                        detailsOpen = details != null,
                        onPlay = playTitle,
                        onDetails = openDetails,
                        onSelectProvider = vm::selectProvider,
                        onClearProvider = vm::clearProviderFilter,
                        onToggleMyList = vm::toggleMyList,
                        onOpenChannel = openChannel,
                    )
                    DockTab.MOVIES -> TvCatalogScreen(
                        title = "Filmes",
                        items = state.movies,
                        state = state,
                        emptyMessage = "Nenhum filme no catálogo de demonstração.",
                        onPlay = playTitle,
                        onDetails = openDetails,
                        onToggleMyList = vm::toggleMyList,
                    )
                    DockTab.SERIES -> TvCatalogScreen(
                        title = "Séries",
                        items = state.series,
                        state = state,
                        emptyMessage = "Nenhuma série no catálogo de demonstração.",
                        onPlay = playTitle,
                        onDetails = openDetails,
                        onToggleMyList = vm::toggleMyList,
                    )
                    DockTab.CHANNELS -> TvChannelsScreen(
                        state = state,
                        playerState = playerState,
                        vm = vm,
                        onFullscreen = onOpenPlayer,
                    )
                    DockTab.MY_LIST -> TvCatalogScreen(
                        title = "Minha Lista",
                        items = state.myList,
                        state = state,
                        emptyMessage = "Sua lista está vazia. Use o + de um título para salvar e ver depois.",
                        onPlay = playTitle,
                        onDetails = openDetails,
                        onToggleMyList = vm::toggleMyList,
                    )
                }
            }
        }

        TvTopBar(
            selected = tab,
            onSelect = selectTab,
            dockRequesters = dockRequesters,
            onDockExitDown = {
                if (!contentFocus.restoreFocusedChild()) runCatching { contentFocus.requestFocus() }
            },
            avatarInitial = session?.initial ?: "C",
            onSearch = { searchOpen = true },
            onProfile = { profileOpen = true },
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(TvDimens.TopBarHeight)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                .padding(horizontal = TvDimens.SafeH),
        )

        AnimatedVisibility(visible = searchOpen, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
            TvSearchOverlay(
                state = state,
                onOpenTitle = { item ->
                    closeOverlay(null)
                    detailsId = item.id
                },
                onOpenChannel = { ch ->
                    closeOverlay(DockTab.CHANNELS)
                    openChannel(ch)
                },
                onClose = { closeOverlay(null) },
            )
        }

        AnimatedVisibility(
            visible = profileOpen,
            enter = fadeIn(tween(200)) + slideInHorizontally { it / 3 },
            exit = fadeOut(tween(150)),
        ) {
            val s = rememberLatestNonNull(session)
            if (s != null) {
                TvProfileDrawer(
                    session = s,
                    startTab = startTab,
                    onStartTab = vm::setStartTab,
                    onSignOut = {
                        profileOpen = false
                        vm.signOut()
                    },
                    onClose = { closeOverlay(null) },
                )
            }
        }

        AnimatedVisibility(
            visible = details != null,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(200)),
        ) {
            val item = rememberLatestNonNull(details)
            if (item != null) {
                TvDetailsOverlay(
                    item = item,
                    inMyList = state.isInMyList(item),
                    providerName = state.providerName(item),
                    onPlay = {
                        closeDetails()
                        playTitle(item)
                    },
                    onToggleMyList = { vm.toggleMyList(item) },
                    onPlayEpisode = { ep ->
                        closeDetails()
                        vm.playEpisode(item, ep)
                        onOpenPlayer()
                    },
                    onClose = closeDetails,
                )
            }
        }
    }

    // Primeiro elemento focável do D-pad: a aba ativa do Dock.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { dockRequesters.getValue(tab).requestFocus() }
    }
}
