package com.idoz.taskmanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor

val Background = Color(0xFFFAFAF7)

/** Fond un peu plus chaud (éclat 3, palier 4 : incrément 12). */
val WarmBackground = Color(0xFFFCF8EF)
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

/** Mélange composante par composante, comme les couleurs relevées sur la maquette ([lerp] passe par Oklab). */
private fun Color.mix(other: Color, t: Float): Color =
    Color(red + (other.red - red) * t, green + (other.green - green) * t, blue + (other.blue - blue) * t)

/** Couleur assombrie, chaque composante multipliée par [k] (bords des gommettes : 0,8). */
fun Color.shade(k: Float): Color = copy(red = red * k, green = green * k, blue = blue * k)

/**
 * Pastel un cran plus saturé (éclat 4, palier 5 : incrément 12). Écart minimal entre deux couleurs
 * 12 → 17 (ΔE CIELAB), écart au rouge « manqué » ≥ 28, au vert « fait » ≥ 30 (EclatColorsTest).
 */
fun StickerColor.toColor(saturated: Boolean): Color = if (!saturated) toColor() else when (this) {
    StickerColor.BLUE -> Color(0xFF9BBEFF)
    StickerColor.LAVENDER -> Color(0xFFB99EF5)
    StickerColor.PEACH -> Color(0xFFFFBC94)
    StickerColor.YELLOW -> Color(0xFFFFE086)
    StickerColor.PINK -> Color(0xFFFF9CC2)
    StickerColor.AQUA -> Color(0xFF8EE7DE)
    StickerColor.SAND -> Color(0xFFE7CC9C)
    StickerColor.MAUVE -> Color(0xFFD794CC)
}

/** Teinte claire de la bande d'en-tête (éclat 2 ; 30 % du pastel sur le fond d'origine). */
fun StickerColor.tint(): Color = when (this) {
    StickerColor.BLUE -> Color(0xFFE4ECF9)
    StickerColor.LAVENDER -> Color(0xFFEBE6F5)
    StickerColor.PEACH -> Color(0xFFFCEBDF)
    StickerColor.YELLOW -> Color(0xFFFCF4DB)
    StickerColor.PINK -> Color(0xFFF9E6EB)
    StickerColor.AQUA -> Color(0xFFE1F3EF)
    StickerColor.SAND -> Color(0xFFF4EEE3)
    StickerColor.MAUVE -> Color(0xFFF0E2EB)
}

/** Collines pastel du bas de l'accueil (palier 3) : arrière (lavande) et avant (pêche) ; un peu plus vives au palier 5. */
fun hillColors(saturated: Boolean): Pair<Color, Color> =
    if (saturated) Color(0xFFEFE7FA) to Color(0xFFFCE9DC) else Color(0xFFF1EDF7) to Color(0xFFFBEFE6)

/**
 * Éclat affiché (incrément 12) : ce que montre le palier, la gommette de l'accueil et la teinte de
 * l'en-tête. Lu par la gommette ([com.idoz.taskmanager.ui.components.StickerView]) et l'accueil.
 */
data class EclatTheme(
    val look: EclatLook = EclatLook.ORIGINAL,
    /** Gommette choisie dans Réglages (prise en compte à partir du palier 3). */
    val chosenSticker: Sticker = DefaultGreetingSticker,
    /** Teinte choisie dans Réglages (prise en compte à partir du palier 6). */
    val chosenTint: StickerColor = StickerColor.LAVENDER,
    /** Fond du bas de l'accueil choisi dans Réglages (pris en compte à partir du palier 5). */
    val chosenBackground: com.idoz.taskmanager.core.EclatBackground = com.idoz.taskmanager.core.EclatBackground.HILLS,
    /** Animation de fin de journée choisie dans Réglages (prise en compte à partir du palier 8). */
    val chosenFinale: com.idoz.taskmanager.core.EclatFinale = com.idoz.taskmanager.core.EclatFinale.STICKERS,
    /** Étincelles choisies dans Réglages (prises en compte à partir du palier 11). */
    val chosenSparks: com.idoz.taskmanager.core.SparkChoice = com.idoz.taskmanager.core.SparkChoice(),
) {
    /** Étincelles de la coche : étoile dorée avant le palier 11. */
    val sparks: com.idoz.taskmanager.core.SparkChoice
        get() = if (look.sparkChoice) chosenSparks else com.idoz.taskmanager.core.SparkChoice()

    /** Animation à jouer quand tout est fait ; aucune avant le palier 8. */
    val finale: com.idoz.taskmanager.core.EclatFinale
        get() = if (look.finaleChoice) chosenFinale else com.idoz.taskmanager.core.EclatFinale.NONE

    /** Fond affiché en bas de l'accueil : le choisi si la personnalisation est débloquée (ECL-11). */
    val background: com.idoz.taskmanager.core.EclatBackground
        get() = if (look.backgroundChoice) chosenBackground else com.idoz.taskmanager.core.EclatBackground.HILLS

    /** Gommette affichée devant « Bonjour » : la choisie si la personnalisation est débloquée. */
    val greetingSticker: Sticker get() = if (look.stickerChoice) chosenSticker else DefaultGreetingSticker

    /** Teinte affichée de la bande d'en-tête. */
    val headerTint: StickerColor get() = if (look.tintChoice) chosenTint else StickerColor.LAVENDER
}

/** Gommette par défaut devant « Bonjour » : rond rose coché, comme le logo. */
val DefaultGreetingSticker = Sticker(com.idoz.taskmanager.core.StickerShape.CIRCLE, StickerColor.PINK)

val LocalEclat = staticCompositionLocalOf { EclatTheme() }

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

/**
 * Couleurs de l'interface, claires ou sombres (F8, maquette validée le 18 déc. :
 * https://claude.ai/artifact/XRencCEET2mieJBrndZr9W). Les pastels des gommettes, le vert « fait »
 * et le rouge « manqué » ne changent pas ; les badges non plus.
 */
data class Palette(
    val dark: Boolean,
    val background: Color,
    /** Fond un peu plus chaud (éclat 3, palier 4). */
    val warmBackground: Color,
    /** Cartes, dialogues, champs. */
    val card: Color,
    /** Puces et boutons secondaires (Fixer, Modifier, Historique…). */
    val chip: Color,
    val ink: Color,
    val muted: Color,
    /** Bouton principal et son texte. */
    val button: Color,
    val onButton: Color,
    val cancelled: Color,
    /** Contour du jour fixé, pointillés du retard. */
    val outline: Color,
    /** Liseré des gommettes : blanc en clair, sombre en sombre. */
    val stickerEdge: Color,
    /** Traits des hachures d'absence. */
    val hatch: Color,
    /** Formulaires : fond des onglets, bordures, avertissement, erreur, notes. */
    val field: Color,
    val border: Color,
    val warn: Color,
    val error: Color,
    val note: Color,
    val tabText: Color,
    /** Calendriers : bande d'un créneau, jours passés, jour en défaut. */
    val band: Color,
    val pastText: Color,
    val faultyFill: Color,
    val faultyText: Color,
    val divider: Color,
) {
    /** Teinte de la bande d'en-tête (éclat 2) : 30 % du pastel en clair, 16 % sur le fond sombre. */
    fun tint(color: StickerColor): Color = if (dark) lerp(background, color.toColor(), 0.16f) else color.tint()

    /** Teinte plus soutenue (palier 10, lavande = #DFD5F5 de la maquette) ; 22 % du pastel en sombre. */
    fun tint(color: StickerColor, vivid: Boolean): Color = when {
        !vivid -> tint(color)
        dark -> background.mix(color.toColor(), 0.22f)
        else -> color.tint().mix(color.toColor(saturated = true), 0.24f)
    }

    /** Message du jour sur la bande : gris de la maquette, plus foncé, quand la bande est plus soutenue. */
    fun onBand(vivid: Boolean): Color = if (vivid && !dark) Color(0xFF5D6577) else muted

    /** Motif de la bande (palier 9), ton sur ton : plus foncé que la bande en clair, plus clair en sombre. */
    fun motif(color: StickerColor, vivid: Boolean): Color {
        val band = tint(color, vivid)
        return if (dark) lerp(band, color.toColor(), 0.4f).copy(alpha = 0.4f) else band.shade(0.64f).copy(alpha = 0.4f)
    }

    /** Collines (palier 3) : arrière, avant ; 12 % et 20 % du pastel sur le fond sombre. */
    fun hills(saturated: Boolean, vivid: Boolean = false): Pair<Color, Color> = if (!dark) {
        if (vivid) Color(0xFFDDCDF7) to Color(0xFFFAD2B8) else hillColors(saturated)
    } else {
        // Palier 10 : 20 % et 28 %.
        if (vivid) {
            background.mix(StickerColor.LAVENDER.toColor(saturated), 0.20f) to background.mix(StickerColor.PEACH.toColor(saturated), 0.28f)
        } else {
            lerp(background, StickerColor.LAVENDER.toColor(saturated), 0.12f) to lerp(background, StickerColor.PEACH.toColor(saturated), 0.20f)
        }
    }
}

val LightPalette = Palette(
    dark = false,
    background = Background,
    warmBackground = WarmBackground,
    card = Color.White,
    chip = Color(0xFFF0F0EA),
    ink = Ink,
    muted = Muted,
    button = Ink,
    onButton = Color.White,
    cancelled = CancelledGrey,
    outline = Ink,
    stickerEdge = Color.White,
    hatch = Color(0x333C4048),
    field = Color(0xFFEEF1F6),
    border = Color(0xFFC9CDD6),
    warn = Color(0xFF9A3B2E),
    error = Color(0xFFB3261E),
    note = Color(0xFF5B6273),
    tabText = Color(0xFF4A5163),
    band = Color(0xFFE3E7F0),
    pastText = Color(0xFF959BA8),
    faultyFill = Color(0xFFF4D5D5),
    faultyText = Color(0xFF8A1F1F),
    divider = Color(0xFFEEF0F4),
)

val DarkPalette = Palette(
    dark = true,
    background = Color(0xFF171B24),
    warmBackground = Color(0xFF1E1B21),
    card = Color(0xFF232835),
    chip = Color(0xFF2E3442),
    ink = Color(0xFFECEEF3),
    muted = Color(0xFFA3AABA),
    button = Color(0xFFC9CDD8),
    onButton = Color(0xFF171B24),
    cancelled = Color(0xFF5E6475),
    outline = Color(0xFFECEEF3),
    stickerEdge = Color(0xFF171B24),
    hatch = Color.White.copy(alpha = 0.28f),
    field = Color(0xFF2A3040),
    border = Color(0xFF465065),
    warn = Color(0xFFF2A69A),
    error = Color(0xFFF2B8B5),
    note = Color(0xFFA3AABA),
    tabText = Color(0xFFC2C7D3),
    band = Color(0xFF343B4C),
    pastText = Color(0xFF6E7586),
    faultyFill = Color(0xFF4A2A2E),
    faultyText = Color(0xFFF4C7C7),
    divider = Color(0xFF2E3442),
)

/** Pas « static » : au changement de mode, la palette change à chaque image et seuls ses lecteurs se redessinent. */
val LocalPalette = compositionLocalOf { LightPalette }

/** Couleurs du thème en cours (clair ou sombre). */
val palette: Palette
    @Composable @ReadOnlyComposable
    get() = LocalPalette.current

private fun Palette.colorScheme() = if (dark) {
    darkColorScheme(
        primary = button,
        onPrimary = onButton,
        secondary = muted,
        background = background,
        onBackground = ink,
        surface = card,
        onSurface = ink,
        surfaceVariant = chip,
        onSurfaceVariant = muted,
        outline = muted,
    )
} else {
    lightColorScheme(
        primary = button,
        onPrimary = onButton,
        secondary = muted,
        background = background,
        onBackground = ink,
        surface = card,
        onSurface = ink,
        surfaceVariant = chip,
        onSurfaceVariant = muted,
    )
}

/**
 * Palette pendant un changement de mode : 0 = claire, 1 = sombre, une part par groupe. Le fond
 * change d'abord, puis les textes, puis les blocs (retour du 22 déc.).
 */
internal fun paletteBetween(background: Float, text: Float, blocks: Float): Palette {
    if (background == 0f && text == 0f && blocks == 0f) return LightPalette
    if (background == 1f && text == 1f && blocks == 1f) return DarkPalette
    val a = LightPalette
    val b = DarkPalette
    return Palette(
        dark = text >= 0.5f,
        background = lerp(a.background, b.background, background),
        warmBackground = lerp(a.warmBackground, b.warmBackground, background),
        stickerEdge = lerp(a.stickerEdge, b.stickerEdge, background),
        ink = lerp(a.ink, b.ink, text),
        muted = lerp(a.muted, b.muted, text),
        cancelled = lerp(a.cancelled, b.cancelled, text),
        outline = lerp(a.outline, b.outline, text),
        hatch = lerp(a.hatch, b.hatch, text),
        warn = lerp(a.warn, b.warn, text),
        error = lerp(a.error, b.error, text),
        note = lerp(a.note, b.note, text),
        tabText = lerp(a.tabText, b.tabText, text),
        pastText = lerp(a.pastText, b.pastText, text),
        faultyText = lerp(a.faultyText, b.faultyText, text),
        card = lerp(a.card, b.card, blocks),
        chip = lerp(a.chip, b.chip, blocks),
        button = lerp(a.button, b.button, blocks),
        onButton = lerp(a.onButton, b.onButton, blocks),
        field = lerp(a.field, b.field, blocks),
        border = lerp(a.border, b.border, blocks),
        band = lerp(a.band, b.band, blocks),
        faultyFill = lerp(a.faultyFill, b.faultyFill, blocks),
        divider = lerp(a.divider, b.divider, blocks),
    )
}

private const val MODE_STEP_MILLIS = 300

@Composable
private fun modeShare(dark: Boolean, delayMillis: Int, label: String): Float {
    val share by animateFloatAsState(if (dark) 1f else 0f, tween(MODE_STEP_MILLIS, delayMillis), label = label)
    return share
}

@Composable
fun TaskManagerTheme(eclat: EclatTheme = EclatTheme(), dark: Boolean = false, content: @Composable () -> Unit) {
    val p = paletteBetween(
        background = modeShare(dark, 0, "mode fond"),
        text = modeShare(dark, MODE_STEP_MILLIS / 2, "mode textes"),
        blocks = modeShare(dark, MODE_STEP_MILLIS, "mode blocs"),
    )
    // Fondu doux du fond quand il devient plus chaud (« l'éclat qui arrive »).
    val warm by animateFloatAsState(if (eclat.look.warmBackground) 1f else 0f, tween(800), label = "fond chaud")
    val background = when (warm) {
        0f -> p.background
        1f -> p.warmBackground
        else -> lerp(p.background, p.warmBackground, warm)
    }
    val colors = p.colorScheme().copy(background = background)
    CompositionLocalProvider(LocalEclat provides eclat, LocalPalette provides p) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
