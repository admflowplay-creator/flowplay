package com.nexusflow.flowplay.mobile

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nexusflow.flowplay.core.designsystem.FlowSplash
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.mobile.theme.FlowMobileTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: FlowViewModel by viewModels { FlowViewModel.Factory }
    private var isInPip by mutableStateOf(false)

    private val supportsPip: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ícones claros na status/navigation bar: o app é sempre escuro (Obsidian Black).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            FlowMobileTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Crossfade(targetState = showSplash, animationSpec = tween(450), label = "splash") { splash ->
                    if (splash) FlowSplash(onFinished = { showSplash = false }, compact = true)
                    else FlowMobileApp(vm, isInPip)
                }
            }
        }

        // Android 12+: auto-enter PiP somente enquanto há vídeo tocando.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPip) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    vm.playerState.map { it.isPlaying }.distinctUntilChanged().collect { playing ->
                        setPictureInPictureParams(pipParams(autoEnter = playing))
                    }
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipParams(autoEnter: Boolean): PictureInPictureParams =
        PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(autoEnter)
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()

    /** Android 8–11: entra em PiP manualmente ao apertar Home com vídeo tocando. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            supportsPip &&
            vm.playerState.value.isPlaying
        ) {
            enterPictureInPictureMode(pipParams(autoEnter = false))
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
        vm.onPipModeChanged(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        // Janela PiP fechada ou app em segundo plano: pausa técnica, sem anúncio.
        vm.onAppBackgrounded()
    }
}
