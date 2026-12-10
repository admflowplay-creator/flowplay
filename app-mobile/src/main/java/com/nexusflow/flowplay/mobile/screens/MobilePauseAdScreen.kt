package com.nexusflow.flowplay.mobile.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.PauseAdLayout
import com.nexusflow.flowplay.core.designsystem.PauseAdMetrics
import com.nexusflow.flowplay.core.model.PauseAd
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PlayerUiState

/**
 * Tela de Pausa (Pause Ad) no celular/tablet. Mesmo layout da TV, adaptado:
 * - Retrato: headline no topo; mini-player e pílula do parceiro empilhados na base.
 * - Paisagem (celular): sem QR; a pílula é tocável e abre o link do parceiro.
 * - Tablet (menor lado >= 600dp): QR visível, como na TV (alguém no sofá pode escanear).
 * - Voltar do sistema = "Fechar anúncio".
 */
@Composable
fun MobilePauseAdScreen(
    ad: PauseAd,
    item: VideoItem?,
    playerState: PlayerUiState,
    player: Player,
    onClose: () -> Unit,
    onResumeFromPlayer: () -> Unit,
    onPartnerClick: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    BackHandler(onBack = onClose)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(FlowColors.Background),
    ) {
        val landscape = maxWidth > maxHeight
        val tablet = minOf(maxWidth, maxHeight) >= 600.dp
        val metrics = when {
            tablet -> PauseAdMetrics.Tablet
            landscape -> PauseAdMetrics.MobileLandscape
            else -> PauseAdMetrics.MobilePortrait
        }

        PauseAdLayout(
            ad = ad,
            item = item,
            player = player,
            positionMs = playerState.positionMs,
            metrics = metrics,
            contentModifier = Modifier.systemBarsPadding(),
            partnerModifier = Modifier.clickable(role = Role.Button, onClickLabel = "Abrir programa de parceiros") {
                onPartnerClick()
                runCatching { uriHandler.openUri(ad.partnerLink) }
            },
            closeButton = {
                FilledTonalButton(
                    onClick = onClose,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.40f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.border(1.dp, FlowColors.GlassBorder, CircleShape),
                ) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Fechar anúncio", fontWeight = FontWeight.SemiBold)
                }
            },
            playButton = {
                FilledIconButton(
                    onClick = onResumeFromPlayer,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(52.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.22f),
                        contentColor = Color.White,
                    ),
                ) { Icon(Icons.Rounded.PlayArrow, "Continuar assistindo", Modifier.size(32.dp)) }
            },
        )
    }
}
