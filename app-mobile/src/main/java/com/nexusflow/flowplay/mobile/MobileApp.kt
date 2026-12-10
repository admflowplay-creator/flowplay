package com.nexusflow.flowplay.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.rememberLatestNonNull
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.mobile.components.MobileDockBar
import com.nexusflow.flowplay.mobile.components.MobileTab
import com.nexusflow.flowplay.mobile.components.MobileTopBar
import com.nexusflow.flowplay.mobile.screens.ChannelsMobile
import com.nexusflow.flowplay.mobile.screens.MobileProfileSheet
import com.nexusflow.flowplay.mobile.screens.MobileSearchScreen
import com.nexusflow.flowplay.core.designsystem.FlowLoginScreen
import com.nexusflow.flowplay.core.model.StartTab
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.nexusflow.flowplay.mobile.screens.MobilePauseAdScreen
import com.nexusflow.flowplay.mobile.screens.MobilePlayerScreen
import com.nexusflow.flowplay.mobile.screens.MobileTitleGrid
import com.nexusflow.flowplay.mobile.screens.StreamingHomeMobile

object MobileRoutes {
    const val PLAYER = "player"
}

/**
 * App unificado (sem modos): topo com a marca, Dock de vidro na base com as mesmas abas da TV
 * (Início, Filmes, Séries, Canais, Minha Lista) e a Tela de Pausa (Pause Ad) por cima de tudo,
 * em VOD e ao vivo.
 */
@Composable
fun FlowMobileApp(vm: FlowViewModel, isInPip: Boolean) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()

    // Em PiP: só o vídeo, sem chrome nem anúncio.
    if (isInPip) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) { FlowVideoSurface(vm.playerController.player, Modifier.fillMaxSize()) }
        return
    }

    val session by vm.session.collectAsStateWithLifecycle()
    val current = session
    if (current == null) {
        FlowLoginScreen(onSignIn = vm::signIn, onGuest = vm::continueAsGuest)
        return
    }
    val startTab by vm.startTab.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    // A aba inicial respeita "Abrir o app em" (lida uma vez, ao montar o NavHost).
    val startRoute = remember { if (vm.startTab.value == StartTab.CHANNELS) MobileTab.CHANNELS.route else MobileTab.HOME.route }

    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showChrome = route != MobileRoutes.PLAYER
    val currentTab = MobileTab.entries.firstOrNull { it.route == route }

    // Saiu da aba Canais para outra aba (não para a tela cheia): o canal ao vivo para.
    DisposableEffect(nav) {
        val listener = NavController.OnDestinationChangedListener { _, dest, _ ->
            if (dest.route != MobileTab.CHANNELS.route && dest.route != MobileRoutes.PLAYER) vm.leaveChannels()
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }

    val openPlayer = { nav.navigate(MobileRoutes.PLAYER) { launchSingleTop = true } }
    val goTab: (MobileTab) -> Unit = { tab -> nav.navigateToTab(tab) }
    val playTitle: (com.nexusflow.flowplay.core.model.VideoItem) -> Unit = { vm.playTitle(it); openPlayer() }
    val playEpisode: (com.nexusflow.flowplay.core.model.VideoItem, com.nexusflow.flowplay.core.model.Episode) -> Unit =
        { series, ep -> vm.playEpisode(series, ep); openPlayer() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = FlowColors.Background,
            topBar = {
                if (showChrome) {
                    MobileTopBar(
                        avatarInitial = current.initial,
                        onSearch = { searchOpen = true },
                        onProfile = { profileOpen = true },
                        modifier = Modifier.statusBarsPadding(),
                    )
                }
            },
            bottomBar = {
                if (showChrome) MobileDockBar(currentTab, onSelect = goTab, modifier = Modifier.navigationBarsPadding())
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = startRoute,
                modifier = Modifier.padding(if (showChrome) padding else PaddingValues()),
            ) {
                composable(MobileTab.HOME.route) {
                    StreamingHomeMobile(
                        state = state,
                        onPlayTitle = playTitle,
                        onPlay = { vm.play(it); openPlayer() },
                        onPlayEpisode = playEpisode,
                        onSelectProvider = vm::selectProvider,
                        onClearProvider = vm::clearProviderFilter,
                        onToggleMyList = vm::toggleMyList,
                        onOpenChannel = { ch ->
                            vm.play(ch)
                            goTab(MobileTab.CHANNELS)
                        },
                    )
                }
                composable(MobileTab.MOVIES.route) {
                    MobileTitleGrid(
                        "Filmes", state.movies, state, "Nenhum filme no catálogo de demonstração.",
                        playTitle, playEpisode, vm::toggleMyList,
                    )
                }
                composable(MobileTab.SERIES.route) {
                    MobileTitleGrid(
                        "Séries", state.series, state, "Nenhuma série no catálogo de demonstração.",
                        playTitle, playEpisode, vm::toggleMyList,
                    )
                }
                composable(MobileTab.CHANNELS.route) {
                    LaunchedEffect(Unit) { vm.enterChannels() }
                    ChannelsMobile(state, playerState, vm, onFullscreen = openPlayer)
                }
                composable(MobileTab.MY_LIST.route) {
                    MobileTitleGrid(
                        "Minha Lista", state.myList, state,
                        "Sua lista está vazia. Use o + de um título para salvar e ver depois.",
                        playTitle, playEpisode, vm::toggleMyList,
                    )
                }
                composable(MobileRoutes.PLAYER) {
                    MobilePlayerScreen(state, playerState, vm, onExit = { nav.popBackStack() })
                }
            }
        }

        if (searchOpen) {
            MobileSearchScreen(
                state = state,
                onPlayTitle = { searchOpen = false; playTitle(it) },
                onPlayEpisode = { s, ep -> searchOpen = false; playEpisode(s, ep) },
                onToggleMyList = vm::toggleMyList,
                onOpenChannel = { ch ->
                    searchOpen = false
                    vm.play(ch)
                    goTab(MobileTab.CHANNELS)
                },
                onClose = { searchOpen = false },
            )
        }
        if (profileOpen) {
            MobileProfileSheet(
                session = current,
                startTab = startTab,
                onStartTab = vm::setStartTab,
                onSignOut = {
                    profileOpen = false
                    vm.signOut()
                },
                onDismiss = { profileOpen = false },
            )
        }

        val ad = rememberLatestNonNull(state.pauseAd)
        AnimatedVisibility(
            visible = state.pauseAd != null,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(200)),
        ) {
            if (ad != null) {
                MobilePauseAdScreen(
                    ad = ad,
                    item = state.nowPlaying,
                    playerState = playerState,
                    player = vm.playerController.player,
                    onClose = vm::closePauseAd,
                    onResumeFromPlayer = vm::resumeFromMiniPlayer,
                    onPartnerClick = vm::onPartnerClick,
                )
            }
        }
    }
}

private fun NavHostController.navigateToTab(tab: MobileTab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
