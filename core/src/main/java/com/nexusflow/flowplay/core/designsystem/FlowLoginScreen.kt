package com.nexusflow.flowplay.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tela de login compartilhada por TV e celular (só compose.foundation): nome, e-mail,
 * "Entrar" e "Continuar como convidado". Na TV os campos abrem o teclado do sistema e
 * todos os elementos são focáveis pelo D-pad (borda Kinetic no foco).
 */
@Composable
fun FlowLoginScreen(
    onSignIn: (name: String, email: String) -> Unit,
    onGuest: () -> Unit,
    modifier: Modifier = Modifier,
    tv: Boolean = false,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    val submit = {
        when {
            name.isBlank() && email.isBlank() -> error = "Informe seu nome ou e-mail."
            email.isNotBlank() && !email.contains('@') -> error = "E-mail inválido."
            else -> onSignIn(name, email)
        }
    }
    LaunchedEffect(Unit) { if (tv) runCatching { first.requestFocus() } }

    Box(
        modifier
            .fillMaxSize()
            .background(FlowColors.Background)
            .background(
                Brush.radialGradient(
                    listOf(FlowColors.VividMagenta.copy(alpha = 0.22f), Color.Transparent),
                    radius = 1400f,
                ),
            )
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FlowWordmark(fontSize = if (tv) 30.sp else 26.sp, showDivision = true)
            Spacer(Modifier.height(4.dp))
            BasicText(
                "Entre para continuar assistindo",
                style = TextStyle(color = FlowColors.TextSecondary, fontSize = 15.sp, fontFamily = FlowFonts.Inter),
            )
            GlassField(name, { name = it; error = null }, "Seu nome", KeyboardType.Text, ImeAction.Next, Modifier.focusRequester(first))
            GlassField(email, { email = it; error = null }, "E-mail", KeyboardType.Email, ImeAction.Done, onDone = submit)
            error?.let {
                BasicText(it, style = TextStyle(color = FlowColors.LiveRed, fontSize = 13.sp, fontFamily = FlowFonts.Inter))
            }
            LoginButton("Entrar", primary = true, onClick = submit)
            LoginButton("Continuar como convidado", primary = false, onClick = onGuest)
            BasicText(
                "Demonstração: nenhum dado sai do aparelho.",
                style = TextStyle(color = FlowColors.TextTertiary, fontSize = 12.sp, textAlign = TextAlign.Center, fontFamily = FlowFonts.Inter),
            )
        }
    }
}

@Composable
private fun GlassField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardType,
    ime: ImeAction,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 17.sp, fontFamily = FlowFonts.Inter),
        cursorBrush = SolidColor(FlowColors.VividMagenta),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(FlowColors.WarmSlate, shape)
                    .border(if (focused) 2.dp else 1.dp, if (focused) FlowBrushes.KineticHorizontal else SolidColor(FlowColors.GlassBorder), shape)
                    .padding(horizontal = 18.dp, vertical = 15.dp),
            ) {
                if (value.isEmpty()) {
                    BasicText(placeholder, style = TextStyle(color = FlowColors.TextTertiary, fontSize = 17.sp, fontFamily = FlowFonts.Inter))
                }
                inner()
            }
        },
    )
}

@Composable
private fun LoginButton(text: String, primary: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .then(
                if (primary) Modifier.background(Color.White) else Modifier.background(Color.White.copy(alpha = 0.08f)),
            )
            .border(if (focused) 3.dp else 1.dp, if (focused) FlowBrushes.KineticHorizontal else SolidColor(FlowColors.GlassBorder), CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text,
            style = TextStyle(
                color = if (primary) FlowColors.Background else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FlowFonts.Inter,
            ),
        )
    }
}
