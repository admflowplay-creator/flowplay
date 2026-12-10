package com.nexusflow.flowplay.tv.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.config.FlowDomains
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.StartTab
import com.nexusflow.flowplay.core.model.UserSession
import com.nexusflow.flowplay.core.qr.QrCodeImage
import com.nexusflow.flowplay.tv.components.TvChipButton
import com.nexusflow.flowplay.tv.components.TvFocusSurface

/**
 * Perfil (👤): gaveta de vidro à direita com conta, assinatura, "Abrir o app em",
 * atalho para o Programa de Parceiros & Revenda (QR) e "Sair da conta".
 * O foco fica preso na gaveta; Voltar fecha.
 */
@Composable
fun TvProfileDrawer(
    session: UserSession,
    startTab: StartTab,
    onStartTab: (StartTab) -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    var showPartners by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }
    val sub = session.subscription

    BackHandler { if (showPartners) showPartners = false else onClose() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(0f to Color.Transparent, 0.55f to Color.Black.copy(alpha = 0.7f))),
    ) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(440.dp)
                .background(Color(0xEB181620))
                .border(1.dp, FlowColors.GlassBorder)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Conta
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(64.dp)
                        .background(FlowBrushes.Kinetic, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(session.initial, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold) }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(session.displayName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        if (session.guest) "Acesso de convidado • sem cadastro" else session.email ?: "Sem e-mail",
                        color = FlowColors.TextTertiary,
                        fontSize = 14.sp,
                        maxLines = 1,
                    )
                }
            }

            // Assinatura
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                    .border(1.dp, if (sub.active) FlowBrushes.KineticHorizontal else Brush.linearGradient(listOf(FlowColors.GlassBorder, FlowColors.GlassBorder)), RoundedCornerShape(16.dp))
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sub.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "• ${sub.status}",
                        color = if (sub.active) Color(0xFF3DDC97) else FlowColors.TextTertiary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(sub.planLine, color = FlowColors.TextSecondary, fontSize = 13.sp)
                Text(sub.providersLine, color = FlowColors.TextTertiary, fontSize = 13.sp)
            }

            // Preferência de abertura
            Text("ABRIR O APP EM", color = FlowColors.TextTertiary, fontSize = 12.sp, letterSpacing = 1.4.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StartTab.entries.forEach { tab ->
                    OptionPill(
                        text = tab.label,
                        selected = tab == startTab,
                        onClick = { onStartTab(tab) },
                        modifier = if (tab == startTab) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
            }

            // Parceiros
            TvChipButton(
                if (showPartners) "Ocultar Programa de Parceiros" else "Programa de Parceiros & Revenda",
                onClick = { showPartners = !showPartners },
                leading = Icons.Rounded.Handshake,
            )
            AnimatedVisibility(showPartners) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QrCodeImage(FlowDomains.PARTNERS, Modifier.size(128.dp), sizePx = 384)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Seja um Revendedor ou Anuncie", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Aponte a câmera do celular ou acesse", color = FlowColors.TextTertiary, fontSize = 13.sp)
                        Text(FlowDomains.display(FlowDomains.PARTNERS), color = FlowColors.Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            TvChipButton("Sair da conta", onClick = onSignOut, leading = Icons.AutoMirrored.Rounded.Logout)
        }
    }
}

@Composable
private fun OptionPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvFocusSurface(onClick = onClick, modifier = modifier, shape = CircleShape, focusedScale = 1.06f, glow = false) { focused ->
        Text(
            text,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier
                .then(
                    when {
                        selected -> Modifier.background(FlowBrushes.SunsetMagenta)
                        focused -> Modifier.background(Color.White.copy(alpha = 0.18f))
                        else -> Modifier.background(Color.White.copy(alpha = 0.06f))
                    },
                )
                .padding(horizontal = 22.dp, vertical = 10.dp),
        )
    }
}
