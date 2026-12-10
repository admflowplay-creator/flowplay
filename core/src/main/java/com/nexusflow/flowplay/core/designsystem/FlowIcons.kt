package com.nexusflow.flowplay.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import com.nexusflow.flowplay.core.model.GroupIcon

/** [ ★ Favoritos ] [ 🎬 Telecine ] [ 🎟 HBO ] [ ⚽ Esportes ] [ 📺 Canais Abertos ] [ 🏛 Notícias ] */
val GroupIcon.imageVector: ImageVector
    get() = when (this) {
        GroupIcon.FAVORITES -> Icons.Rounded.Star
        GroupIcon.CLAPPER -> Icons.Rounded.Movie
        GroupIcon.TICKET -> Icons.Rounded.ConfirmationNumber
        GroupIcon.SPORTS -> Icons.Rounded.SportsSoccer
        GroupIcon.OPEN_TV -> Icons.Rounded.Tv
        GroupIcon.NEWS -> Icons.Rounded.AccountBalance
        GroupIcon.DOCUMENTARY -> Icons.Rounded.Science
    }
