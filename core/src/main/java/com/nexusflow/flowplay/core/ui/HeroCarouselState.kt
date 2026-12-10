package com.nexusflow.flowplay.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis

/**
 * Estado do carrossel do hero (TV e Mobile): slide ativo, tempo decorrido do slide
 * (alimenta a barra da pílula ativa) e som da prévia.
 */
@Stable
class HeroCarouselState(val count: Int) {
    var index by mutableIntStateOf(0)
        private set
    var elapsedMs by mutableLongStateOf(0L)
        internal set
    var muted by mutableStateOf(true)

    /** 0..1 do slide ativo. */
    val progress: Float get() = (elapsedMs.toFloat() / SLIDE_MS).coerceIn(0f, 1f)

    fun go(i: Int) {
        if (count == 0) return
        index = ((i % count) + count) % count
        elapsedMs = 0L
    }

    fun next() = go(index + 1)
    fun previous() = go(index - 1)

    companion object {
        /** Auto-rotação a cada 15 s. */
        const val SLIDE_MS = 15_000L
        /** A prévia em vídeo entra 1,5 s depois que o slide fica ativo. */
        const val PREVIEW_DELAY_MS = 1_500L
    }
}

@Composable
fun rememberHeroCarouselState(count: Int): HeroCarouselState = remember(count) { HeroCarouselState(count) }

/**
 * Avança o slide a cada [HeroCarouselState.SLIDE_MS]. Pausado (hover/foco no hero, detalhes
 * abertos, som ligado, hero fora da tela), o tempo para e é retomado de onde parou.
 */
@Composable
fun HeroAutoRotation(state: HeroCarouselState, paused: Boolean) {
    LaunchedEffect(state, state.index, paused) {
        if (paused || state.count < 2) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            state.elapsedMs += now - last
            last = now
            if (state.elapsedMs >= HeroCarouselState.SLIDE_MS) {
                state.next()
                break
            }
        }
    }
}
