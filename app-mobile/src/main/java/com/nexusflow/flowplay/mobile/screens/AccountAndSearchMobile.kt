package com.nexusflow.flowplay.mobile.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusflow.flowplay.core.config.FlowDomains
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.Episode
import com.nexusflow.flowplay.core.model.StartTab
import com.nexusflow.flowplay.core.model.UserSession
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.qr.QrCodeImage
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.search
import com.nexusflow.flowplay.mobile.components.HorizontalShelf
import com.nexusflow.flowplay.mobile.components.LiveChannelTile
import com.nexusflow.flowplay.mobile.components.PosterTile
import com.nexusflow.flowplay.mobile.components.SectionHeader

/**
 * Busca no celular (🔍): campo com teclado do sistema (foco automático), resultados em tempo
 * real agrupados em "Filmes & Séries" e "Canais ao vivo". Título abre os detalhes; canal
 * sintoniza e leva à aba Canais.
 */
@Composable
fun MobileSearchScreen(
    state: FlowUiState,
    onPlayTitle: (VideoItem) -> Unit,
    onPlayEpisode: (VideoItem, Episode) -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    onOpenChannel: (VideoItem) -> Unit,
    onClose: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    val results = remember(query, state) { state.search(query) }
    val focus = remember { FocusRequester() }
    val details = detailsId?.let { id -> (state.movies + state.series + state.heroSlides).firstOrNull { it.id == id } }

    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // Surface: o overlay fica fora do Scaffold, então define a cor de conteúdo (texto branco).
    Surface(Modifier.fillMaxSize(), color = FlowColors.Background, contentColor = Color.White) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Fechar busca") }
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Filmes, séries, canais ou gêneros") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Limpar") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = FlowColors.WarmSlate,
                    unfocusedContainerColor = FlowColors.WarmSlate,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = FlowColors.Magenta,
                ),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, FlowBrushes.KineticHorizontal, CircleShape)
                    .focusRequester(focus),
            )
        }

        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            when {
                query.isBlank() -> item(key = "suggest") {
                    Column {
                        SectionHeader("Em alta agora")
                        HorizontalShelf(state.heroSlides, key = { it.id }) {
                            PosterTile(it, onClick = { detailsId = it.id }, modifier = Modifier.width(112.dp))
                        }
                    }
                }
                results.isEmpty -> item(key = "none") {
                    Text(
                        "Nada encontrado para “${query.trim()}”. Tente um gênero, uma plataforma ou uma categoria (ex.: esportes).",
                        color = FlowColors.TextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> {
                    if (results.titles.isNotEmpty()) item(key = "titles") {
                        Column {
                            SectionHeader("Filmes & Séries • ${results.titles.size}")
                            HorizontalShelf(results.titles, key = { it.id }) {
                                PosterTile(it, onClick = { detailsId = it.id }, modifier = Modifier.width(112.dp))
                            }
                        }
                    }
                    if (results.channels.isNotEmpty()) item(key = "channels") {
                        Column {
                            SectionHeader("Canais ao vivo • ${results.channels.size}", Modifier.padding(top = 12.dp))
                            HorizontalShelf(results.channels, key = { it.id }) {
                                LiveChannelTile(it, isWatching = false, onClick = { onOpenChannel(it) }, modifier = Modifier.width(196.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (details != null) {
        MobileDetailsSheet(
            item = details,
            inMyList = state.isInMyList(details),
            providerName = state.providerName(details),
            onPlay = {
                detailsId = null
                onPlayTitle(details)
            },
            onToggleMyList = { onToggleMyList(details) },
            onPlayEpisode = { ep ->
                detailsId = null
                onPlayEpisode(details, ep)
            },
            onDismiss = { detailsId = null },
        )
    }
}

/**
 * Perfil (👤) no celular: bottom sheet com conta, assinatura, "Abrir o app em",
 * Programa de Parceiros & Revenda (QR + link) e "Sair da conta".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileProfileSheet(
    session: UserSession,
    startTab: StartTab,
    onStartTab: (StartTab) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uri = LocalUriHandler.current
    var showPartners by rememberSaveable { mutableStateOf(false) }
    val sub = session.subscription

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = FlowColors.WarmSlate) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(56.dp)
                        .background(FlowBrushes.Kinetic, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(session.initial, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(session.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (session.guest) "Acesso de convidado • sem cadastro" else session.email ?: "Sem e-mail",
                        color = FlowColors.TextTertiary,
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                    .then(
                        if (sub.active) Modifier.border(1.dp, FlowBrushes.KineticHorizontal, RoundedCornerShape(16.dp))
                        else Modifier.border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(16.dp)),
                    )
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sub.title, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text("• ${sub.status}", color = if (sub.active) Color(0xFF3DDC97) else FlowColors.TextTertiary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(sub.planLine, style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary)
                Text(sub.providersLine, style = MaterialTheme.typography.bodySmall, color = FlowColors.TextTertiary)
            }

            Text("Abrir o app em", style = MaterialTheme.typography.labelLarge, color = FlowColors.TextTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StartTab.entries.forEach { tab ->
                    FilterChip(
                        selected = tab == startTab,
                        onClick = { onStartTab(tab) },
                        label = { Text(tab.label) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FlowColors.Magenta,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            OutlinedButton(onClick = { showPartners = !showPartners }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Handshake, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Programa de Parceiros & Revenda")
            }
            if (showPartners) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QrCodeImage(FlowDomains.PARTNERS, Modifier.size(104.dp), sizePx = 320)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Seja um Revendedor ou Anuncie", fontWeight = FontWeight.SemiBold)
                        Text(FlowDomains.display(FlowDomains.PARTNERS), color = FlowColors.Amber)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { uri.openUri(FlowDomains.PARTNERS) }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Abrir site")
                        }
                    }
                }
            }

            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp), tint = FlowColors.LiveRed)
                Spacer(Modifier.width(8.dp))
                Text("Sair da conta", color = FlowColors.LiveRed)
            }
        }
    }
}
