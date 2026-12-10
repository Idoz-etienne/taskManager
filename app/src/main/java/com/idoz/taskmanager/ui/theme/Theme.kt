package com.idoz.taskmanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.idoz.taskmanager.core.StickerColor

val Background = Color(0xFFFAFAF7)
val Ink = Color(0xFF2F3A4F)
val Muted = Color(0xFF7A8294)

/** Couleurs de statut, réservées (aucune couleur de tâche ne les utilise). */
val DoneGreen = Color(0xFF6CC48A)
val MissedRed = Color(0xFFE57373)
val CancelledGrey = Color(0xFFBDBDBD)

fun StickerColor.toColor(): Color = when (this) {
    StickerColor.BLUE -> Color(0xFFAFCBFF)
    StickerColor.LAVENDER -> Color(0xFFC9B8F0)
    StickerColor.PEACH -> Color(0xFFFFC9A8)
    StickerColor.YELLOW -> Color(0xFFFFE59A)
    StickerColor.PINK -> Color(0xFFF7B8D0)
    StickerColor.AQUA -> Color(0xFFA6E3DD)
    StickerColor.SAND -> Color(0xFFE5D3B3)
    StickerColor.MAUVE -> Color(0xFFD7A9CF)
}

fun StickerColor.label(): String = when (this) {
    StickerColor.BLUE -> "bleu"
    StickerColor.LAVENDER -> "lavande"
    StickerColor.PEACH -> "pêche"
    StickerColor.YELLOW -> "jaune"
    StickerColor.PINK -> "rose"
    StickerColor.AQUA -> "aqua"
    StickerColor.SAND -> "sable"
    StickerColor.MAUVE -> "mauve"
}

fun com.idoz.taskmanager.core.StickerShape.label(): String = when (this) {
    com.idoz.taskmanager.core.StickerShape.CIRCLE -> "rond"
    com.idoz.taskmanager.core.StickerShape.SQUARE -> "carré"
    com.idoz.taskmanager.core.StickerShape.TRIANGLE -> "triangle"
    com.idoz.taskmanager.core.StickerShape.DIAMOND -> "losange"
    com.idoz.taskmanager.core.StickerShape.STAR -> "étoile"
    com.idoz.taskmanager.core.StickerShape.HEXAGON -> "hexagone"
    com.idoz.taskmanager.core.StickerShape.HEART -> "cœur"
    com.idoz.taskmanager.core.StickerShape.DROP -> "goutte"
}

/** « Étoile rose » : nom d'une gommette (choix de gommette, accessibilité). */
fun com.idoz.taskmanager.core.Sticker.label(): String =
    "${shape.label()} ${color.label()}".replaceFirstChar { it.titlecase() }

private val Colors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondary = Muted,
    background = Background,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0F0EA),
    onSurfaceVariant = Muted,
)

@Composable
fun TaskManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
