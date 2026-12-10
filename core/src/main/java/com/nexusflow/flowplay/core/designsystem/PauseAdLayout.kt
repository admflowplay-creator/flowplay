package com.nexusflow.flowplay.core.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.nexusflow.flowplay.core.model.PauseAd
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.qr.QrCodeImage
import com.nexusflow.flowplay.core.util.formatTimecode

/** Medidas da Tela de Pausa por plataforma/orientação. */
data class PauseAdMetrics(
    val padding: Dp,
    val headline: TextUnit,
    val subhead: TextUnit,
    val miniPlayerWidth: Dp,
    val qrSize: Dp,
    val showQr: Boolean,
    /** Retrato: mini-player e pílula do parceiro empilhados na base (não cabem lado a lado). */
    val stackBottom: Boolean,
) {
    companion object {
        val Tv = PauseAdMetrics(40.dp, 52.sp, 18.sp, 300.dp, 92.dp, showQr = true, stackBottom = false)
        val MobileLandscape = PauseAdMetrics(16.dp, 28.sp, 13.sp, 200.dp, 0.dp, showQr = false, stackBottom = false)
        val Tablet = PauseAdMetrics(32.dp, 48.sp, 17.sp, 300.dp, 88.dp, showQr = true, stackBottom = false)
        val MobilePortrait = PauseAdMetrics(16.dp, 34.sp, 15.sp, 200.dp, 0.dp, showQr = false, stackBottom = true)
    }
}

/**
 * TELA DE PAUSA COM ANÚNCIO IMERSIVO (Imagem 3), compartilhada por TV e Mobile.
 *
 * ┌──────────────────────────────────────────────── [ ✕ Fechar anúncio ] ┐
 * │  FANTA ZERO AÇÚCAR                                                   │
 * │  ZERO AÇÚCAR.                                                        │
 * │  IMPOSSÍVEL RESISTIR.        (criativo full-screen + degradê)        │
 * │ ┌──────────────┐                                     [ Publicidade ] │
 * │ │ ⏸ [Ao vivo]  │                 [ Seja um Revendedor ou Anuncie  ▣ ]│
 * │ │     ( ▶ )    │                 [ flowplay.com.br/parceiros   QR ]  │
 * │ └──────────────┘                                                     │
 * │ Quem Ama Cuida • TV Globo HD                                         │
 * └──────────────────────────────────────────────────────────────────────┘
 *
 * Os botões são slots porque foco/clique diferem entre TV (D-pad) e Mobile (toque).
 * [contentModifier] é aplicado só à camada de conteúdo (ex.: systemBarsPadding no celular),
 * para o criativo continuar sangrando até as bordas.
 */
@Composable
fun PauseAdLayout(
    ad: PauseAd,
    item: VideoItem?,
    player: Player,
    positionMs: Long,
    modifier: Modifier = Modifier,
    metrics: PauseAdMetrics = PauseAdMetrics.Tv,
    contentModifier: Modifier = Modifier,
    partnerModifier: Modifier = Modifier,
    closeButton: @Composable () -> Unit,
    playButton: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        PauseAdCreative(ad, Modifier.fillMaxSize())

        // Coluna (e não Box com alinhamentos): os blocos nunca se sobrepõem, mesmo em 960x540dp.
        Column(
            contentModifier
                .fillMaxSize()
                .padding(metrics.padding),
        ) {
            // Superior direito: [ ✕ Fechar anúncio ]
            Box(Modifier.align(Alignment.End)) { closeButton() }

            Spacer(Modifier.height(if (metrics.stackBottom) 20.dp else 4.dp))
            CampaignCopy(ad = ad, metrics = metrics)
            Spacer(Modifier.weight(1f).height(16.dp))

            if (metrics.stackBottom) {
                PauseMiniPlayer(item, player, positionMs, metrics.miniPlayerWidth, playButton)
                Spacer(Modifier.height(14.dp))
                PartnerBlock(ad, metrics, partnerModifier, alignEnd = false)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    PauseMiniPlayer(item, player, positionMs, metrics.miniPlayerWidth, playButton)
                    Spacer(Modifier.weight(1f).width(24.dp))
                    PartnerBlock(ad, metrics, partnerModifier, alignEnd = true)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ criativo de fundo

/**
 * Fundo da campanha: degradê da marca + "gotas" líquidas (Liquid Kinetic) + imagem do criativo,
 * quando houver. Scrims garantem contraste do texto e dos controles sobre qualquer criativo.
 */
@Composable
fun PauseAdCreative(ad: PauseAd, modifier: Modifier = Modifier) {
    val colors = remember(ad.id) { ad.backgroundArgb.map { Color(it) }.ifEmpty { listOf(FlowColors.Violet, FlowColors.Background) } }
    val accent = remember(ad.id) { Color(ad.accentArgb) }
    Box(
        modifier
            .background(Brush.linearGradient(if (colors.size == 1) colors + colors else colors))
            .drawBehind {
                // Gotas difusas: dão profundidade sem precisar de imagem.
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.30f),
                        radius = size.minDimension * 0.55f,
                    ),
                    radius = size.minDimension * 0.55f,
                    center = Offset(size.width * 0.78f, size.height * 0.30f),
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.62f, size.height * 0.95f),
                        radius = size.minDimension * 0.7f,
                    ),
                    radius = size.minDimension * 0.7f,
                    center = Offset(size.width * 0.62f, size.height * 0.95f),
                )
            },
    ) {
        if (ad.imageUrl != null) {
            ArtworkImage(url = ad.imageUrl, seed = ad.id, modifier = Modifier.fillMaxSize(), contentDescription = ad.brand)
        }
        // Scrim lateral (texto à esquerda) + scrim inferior (mini-player e pílula).
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.6f to Color.Transparent)),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))),
        )
    }
}

@Composable
private fun CampaignCopy(ad: PauseAd, metrics: PauseAdMetrics, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = 760.dp)) {
        PillBadge(
            text = ad.brand.uppercase(),
            background = Color(ad.accentArgb),
            compact = metrics.stackBottom,
        )
        Spacer(Modifier.height(14.dp))
        FlowText(
            ad.headline,
            FlowType.Display.copy(
                fontSize = metrics.headline,
                lineHeight = (metrics.headline.value * 1.02f).sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
            ),
            maxLines = 3,
        )
        Spacer(Modifier.height(12.dp))
        FlowText(
            ad.subhead,
            FlowType.Body.copy(fontSize = metrics.subhead, lineHeight = (metrics.subhead.value * 1.4f).sp, color = Color.White.copy(alpha = 0.9f)),
            maxLines = 2,
            modifier = Modifier.widthIn(max = 560.dp),
        )
    }
}

// ------------------------------------------------------------------ mini-player (PiP)

/**
 * Mini-player flutuante com o frame pausado: ícone ⏸, badge "Ao vivo", botão ▶ central
 * (slot) e legenda "Quem Ama Cuida • TV Globo HD".
 */
@OptIn(UnstableApi::class)
@Composable
fun PauseMiniPlayer(
    item: VideoItem?,
    player: Player,
    positionMs: Long,
    width: Dp,
    playButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier) {
        Box(
            Modifier
                .width(width)
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(Color.Black)
                .border(1.dp, FlowColors.GlassBorder, shape),
        ) {
            if (item != null) ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
            FlowVideoSurface(player, Modifier.fillMaxSize(), resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f)),
            )
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(Icons.Rounded.Pause, "Pausado", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(15.dp))
                }
                if (item?.isLive == true) PillBadge("Ao vivo", FlowColors.LiveRed, compact = true)
            }
            Box(Modifier.align(Alignment.Center)) { playButton() }
        }
        Spacer(Modifier.height(8.dp))
        FlowText(
            text = item?.miniPlayerCaption(positionMs).orEmpty(),
            style = FlowType.Title.copy(fontSize = 14.sp),
            maxLines = 1,
            // A legenda pode passar da largura do vídeo ("Quem Ama Cuida • TV Globo HD").
            // Pílula escura translúcida: o contador continua legível sobre criativos claros.
            modifier = Modifier
                .widthIn(max = width * 1.8f)
                .clip(RoundedCornerShape(50))
                .background(CaptionPill)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

/** rgba(9, 9, 15, 0.78): fundo da legenda/contador do mini-player. */
private val CaptionPill = Color(0xC709090F)

/** "Quem Ama Cuida • TV Globo HD" (ao vivo) ou "Interestelar • 1:12:03" (VOD). */
private fun VideoItem.miniPlayerCaption(positionMs: Long): String =
    if (isLive) listOfNotNull(currentProgram?.subtitle ?: currentProgram?.title, title).joinToString(" • ")
    else "$title • ${formatTimecode(positionMs)}"

// ------------------------------------------------------------------ parceiro + QR

@Composable
private fun PartnerBlock(
    ad: PauseAd,
    metrics: PauseAdMetrics,
    partnerModifier: Modifier,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        // Selo obrigatório: publicidade sempre identificada como tal.
        FlowText(
            ad.disclosureLabel,
            FlowType.Label.copy(fontSize = 12.sp, color = Color.White),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            partnerModifier
                .clip(RoundedCornerShape(22.dp))
                .background(FlowColors.GlassFill)
                .background(FlowBrushes.Glass)
                .border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${ad.partnerCta}: ${ad.partnerDisplayUrl}"
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.widthIn(max = 300.dp)) {
                FlowText(ad.partnerCta, FlowType.Title.copy(fontSize = if (metrics.showQr) 16.sp else 14.sp), maxLines = 2)
                Spacer(Modifier.height(2.dp))
                FlowText(
                    ad.partnerDisplayUrl,
                    FlowType.Label.copy(fontSize = 13.sp, color = FlowColors.Amber),
                    maxLines = 1,
                )
                if (metrics.showQr) {
                    Spacer(Modifier.height(4.dp))
                    FlowText("Aponte a câmera do celular", FlowType.Caption, maxLines = 1)
                }
            }
            if (metrics.showQr) {
                Spacer(Modifier.width(16.dp))
                QrCodeImage(ad.qrCodeUrl, Modifier.size(metrics.qrSize))
            }
        }
    }
}
