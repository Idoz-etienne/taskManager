package com.idoz.taskmanager.ui.settings

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.SparkShape
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.components.GreetingSticker
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.eclat.EclatViewModel
import com.idoz.taskmanager.ui.home.BackdropPreview
import com.idoz.taskmanager.ui.home.SparkStyle
import com.idoz.taskmanager.ui.home.drawSparks
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label
import com.idoz.taskmanager.ui.theme.tint
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable
import com.idoz.taskmanager.data.Appearance

const val TAG_ECLAT_SWITCH = "eclat_switch"
const val TAG_ECLAT_LEVEL = "eclat_level"
const val TAG_OPEN_BACKUP = "settings_backup"
const val TAG_NAME_COUNTER = "first_name_counter"
const val TAG_NAME_SAVED = "first_name_saved"
fun sparkShapeTag(shape: SparkShape) = "eclat_spark_shape_${shape.name}"
fun sparkStickerTag(shape: StickerShape) = "eclat_spark_sticker_${shape.name}"
fun sparkColorTag(color: SparkColor) = "eclat_spark_color_${color.name}"
fun finaleTag(finale: EclatFinale) = "eclat_finale_${finale.name}"
fun backgroundTag(background: EclatBackground) = "eclat_background_${background.name}"
fun stickerShapeTag(shape: StickerShape) = "eclat_shape_${shape.name}"
fun stickerColorTag(color: StickerColor) = "eclat_color_${color.name}"
fun headerTintTag(color: StickerColor) = "eclat_tint_${color.name}"

private val CardBorder: Color
    @Composable @ReadOnlyComposable get() = if (palette.dark) palette.border else Color(0xFFDCDCE2)
private val Selected: Color
    @Composable @ReadOnlyComposable get() = palette.ink
private val SavedGreen: Color
    @Composable @ReadOnlyComposable get() = if (palette.dark) Color(0xFF7FD3A0) else Color(0xFF2E7D4F)

/**
 * Réglages : prénom de l'accueil (US-17), notifications (inc.14 C4), Sauvegarde (déplacée depuis le menu, incrément 12),
 * section « Éclat » (ECL-06, ECL-07, ECL-09) : interrupteur, niveau, personnalisations débloquées.
 * Rien n'annonce les paliers suivants (décision du 17 déc.).
 */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    eclat: EclatViewModel,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    /** Moment habituel des 8 dernières semaines (« Avant mon moment habituel », inc.14 C4). */
    loadMoment: suspend () -> com.idoz.taskmanager.core.DayMoment? = { null },
    /** Recalcule le prochain rappel après un changement des réglages de notification. */
    onReminderChanged: () -> Unit = {},
) {
    val saved by settings.firstName.collectAsStateWithLifecycle()
    val e by eclat.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(saved) }
    var done by rememberSaveable { mutableStateOf(false) }
    val saveLabel = stringResource(R.string.settings_first_name_save)

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberDecorScroll()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        // Prénom (FIN-03, incrément 13) : 20 caractères, bouton disquette sur la même ligne,
        // « Prénom enregistré. » à la place du texte d'aide jusqu'à la frappe suivante.
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                colors = opaqueFieldColors(),
                value = name,
                onValueChange = {
                    name = it.take(UserSettings.MAX_FIRST_NAME)
                    done = false
                },
                label = { Text(stringResource(R.string.settings_first_name)) },
                placeholder = { Text(stringResource(R.string.settings_first_name_hint)) },
                supportingText = {
                    Row {
                        if (done) {
                            Text(stringResource(R.string.settings_first_name_saved), color = SavedGreen, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).testTag(TAG_NAME_SAVED))
                        } else {
                            Text(stringResource(R.string.settings_first_name_help), modifier = Modifier.weight(1f))
                        }
                        Text(
                            stringResource(R.string.settings_counter, name.length, UserSettings.MAX_FIRST_NAME),
                            modifier = Modifier.padding(start = 8.dp).testTag(TAG_NAME_COUNTER),
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    settings.setFirstName(name)
                    name = settings.firstName.value
                    done = true
                },
                colors = mainButtonColors(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.padding(top = 8.dp).size(56.dp).semantics { contentDescription = saveLabel },
            ) { FloppyIcon() }
        }

        // Notifications (inc.14 C4) : au-dessus de Sauvegarde, comme sur la maquette.
        NotificationSettingsSection(settings, loadMoment, onReminderChanged)

        // Sauvegarde : déplacée du menu vers les Réglages (incrément 12).
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(Card).background(palette.card)
                .clickable(onClick = onOpenBackup).padding(horizontal = 14.dp, vertical = 10.dp).testTag(TAG_OPEN_BACKUP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_backup), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(stringResource(R.string.settings_backup_sub), color = palette.muted, fontSize = 14.sp)
            }
            Text("›", fontSize = 22.sp, color = palette.muted)
        }

        HorizontalDivider()
        // Mode sombre juste au-dessus d'Éclat : tout ce qui touche au style est au même endroit.
        DarkModeSection(settings)
        EclatSection(e.enabled, e.look, e.badges, e.theme.chosenSticker, e.theme.chosenTint, e.theme.chosenBackground, e.theme.chosenFinale, e.theme.chosenSparks, eclat)
    }
}

private val Card = RoundedCornerShape(14.dp)

@Composable
private fun EclatSection(
    enabled: Boolean,
    look: EclatLook,
    badges: Int,
    sticker: Sticker,
    tint: StickerColor,
    background: EclatBackground,
    finale: EclatFinale,
    sparks: SparkChoice,
    eclat: EclatViewModel,
) {
    val eclatLabel = stringResource(R.string.settings_eclat)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.settings_eclat), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text(
                stringResource(R.string.settings_eclat_intro),
                color = palette.muted,
                fontSize = 14.sp,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = eclat::setEnabled,
            colors = SwitchDefaults.colors(checkedTrackColor = palette.button, checkedThumbColor = palette.onButton),
            modifier = Modifier.testTag(TAG_ECLAT_SWITCH).semantics { contentDescription = eclatLabel },
        )
    }
    if (!enabled) return
    Box(Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(levelLabel(LocalContext.current, look, badges), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.testTag(TAG_ECLAT_LEVEL))
    }
    if (look.stickerChoice) {
        Column(
            Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_greeting_sticker), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                GreetingSticker(sticker, size = 34.dp, saturated = look.saturatedStickers)
            }
            Text(stringResource(R.string.settings_shape), color = palette.muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerShape.entries.forEach { shape ->
                    Choice(
                        selected = shape == sticker.shape,
                        label = stringResource(R.string.settings_shape_named, shape.label()),
                        tag = stickerShapeTag(shape),
                        modifier = Modifier.weight(1f),
                        onClick = { eclat.setGreetingSticker(sticker.copy(shape = shape)) },
                    ) { StickerView(Sticker(shape, sticker.color), size = 22.dp) }
                }
            }
            Text(stringResource(R.string.settings_color), color = palette.muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerColor.entries.forEach { color ->
                    Choice(
                        selected = color == sticker.color,
                        label = stringResource(R.string.settings_color_named, color.label()),
                        tag = stickerColorTag(color),
                        modifier = Modifier.weight(1f),
                        round = true,
                        onClick = { eclat.setGreetingSticker(sticker.copy(color = color)) },
                    ) { StickerView(Sticker(StickerShape.CIRCLE, color), size = 26.dp) }
                }
            }
        }
    }
    if (look.backgroundChoice) {
        // Fond du bas de l'accueil (ECL-11, palier 5) : collines ou gommettes, aperçu dans chaque choix.
        Column(
            Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.settings_background), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(EclatBackground.HILLS to R.string.settings_background_hills, EclatBackground.STICKERS to R.string.settings_background_stickers).forEach { (option, labelRes) ->
                    val label = stringResource(labelRes)
                    val backgroundLabel = stringResource(R.string.settings_background_named, label)
                    val selected = option == background
                    val shape = RoundedCornerShape(12.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).background(BackdropBg)
                            .border(if (selected) 2.dp else 1.dp, if (selected) Selected else CardBorder, shape)
                            .clickable { eclat.setBackground(option) }
                            .testTag(backgroundTag(option))
                            .semantics(mergeDescendants = true) {
                                contentDescription = backgroundLabel
                                this.selected = selected
                                role = Role.RadioButton
                            },
                    ) {
                        BackdropPreview(option, com.idoz.taskmanager.ui.theme.LocalEclat.current.headerTint, Modifier.fillMaxWidth().height(70.dp), vivid = look.vividDecor)
                        Text(
                            label,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
    if (look.tintChoice) {
        Column(
            Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_tint), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Box(Modifier.width(64.dp).height(26.dp).background(palette.tint(tint, look.vividDecor), RoundedCornerShape(8.dp)).border(1.dp, CardBorder, RoundedCornerShape(8.dp)))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerColor.entries.forEach { color ->
                    Choice(
                        selected = color == tint,
                        label = stringResource(R.string.settings_tint_named, color.label()),
                        tag = headerTintTag(color),
                        modifier = Modifier.weight(1f),
                        fill = palette.tint(color, look.vividDecor),
                        onClick = { eclat.setHeaderTint(color) },
                    ) {}
                }
            }
        }
    }
    if (look.finaleChoice) FinaleChoice(finale, eclat)
    if (look.sparkChoice) SparksChoice(sparks, eclat)
}

/** Étincelles de la coche (palier 11) : étoile, forme de la tâche ou une des 8 formes ; dorées ou couleur de la tâche. */
@Composable
private fun SparksChoice(sparks: SparkChoice, eclat: EclatViewModel) {
    Column(
        Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_sparks), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            SparksPreview(sparks)
        }
        Text(stringResource(R.string.settings_shape), color = palette.muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(SparkShape.STAR to R.string.settings_sparks_star, SparkShape.TASK to R.string.settings_sparks_task).forEach { (value, label) ->
                val text = stringResource(label)
                Choice(
                    selected = sparks.shape == value,
                    label = stringResource(R.string.settings_sparks_shape_named, text),
                    tag = sparkShapeTag(value),
                    modifier = Modifier.weight(1f),
                    onClick = { eclat.setSparks(sparks.copy(shape = value)) },
                ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StickerShape.entries.forEach { shape ->
                Choice(
                    selected = sparks.shape == SparkShape.STICKER && sparks.sticker == shape,
                    label = stringResource(R.string.settings_sparks_shape_named, shape.label()),
                    tag = sparkStickerTag(shape),
                    modifier = Modifier.weight(1f),
                    onClick = { eclat.setSparks(sparks.copy(shape = SparkShape.STICKER, sticker = shape)) },
                ) { StickerView(Sticker(shape, StickerColor.YELLOW), size = 18.dp) }
            }
        }
        Text(stringResource(R.string.settings_color), color = palette.muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(SparkColor.GOLD to R.string.settings_sparks_gold, SparkColor.TASK to R.string.settings_sparks_task).forEach { (value, label) ->
                val text = stringResource(label)
                Choice(
                    selected = sparks.color == value,
                    label = stringResource(R.string.settings_sparks_color_named, text),
                    tag = sparkColorTag(value),
                    modifier = Modifier.weight(1f),
                    onClick = { eclat.setSparks(sparks.copy(color = value)) },
                ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
            }
        }
    }
}

/** Aperçu fixe : une tâche ronde et bleue (exemple de la maquette) et ses étincelles. */
@Composable
private fun SparksPreview(sparks: SparkChoice) {
    val task = Sticker(StickerShape.CIRCLE, StickerColor.BLUE)
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        StickerView(task, size = 22.dp)
        Canvas(Modifier.size(52.dp)) { drawSparks(Offset(size.width / 2, size.height / 2), SparkStyle.of(sparks, task), progress = 0.4f) }
    }
}

/** Animation de fin de journée (palier 8) : trois animations ou aucune. */
@Composable
private fun FinaleChoice(finale: EclatFinale, eclat: EclatViewModel) {
    Column(
        Modifier.fillMaxWidth().background(palette.card, Card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.settings_finale), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(stringResource(R.string.settings_finale_help), color = palette.muted, fontSize = 13.sp)
        listOf(
            EclatFinale.STICKERS to R.string.settings_finale_stickers,
            EclatFinale.HILLS to R.string.settings_finale_hills,
            EclatFinale.SUN to R.string.settings_finale_sun,
            EclatFinale.NONE to R.string.settings_finale_none,
        ).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (value, label) ->
                    val text = stringResource(label)
                    Choice(
                        selected = finale == value,
                        label = text,
                        tag = finaleTag(value),
                        modifier = Modifier.weight(1f),
                        onClick = { eclat.setFinale(value) },
                    ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
            }
        }
    }
}

/** « Éclat 4 · 21 badges » ; avant le palier 1 : « Pas encore d'éclat · 1 badge ». */
internal fun levelLabel(context: Context, look: EclatLook, badges: Int): String {
    val count = context.getString(if (badges <= 1) R.string.settings_badge_one else R.string.settings_badge_many, badges)
    return if (look.level == 0) {
        context.getString(R.string.settings_level_none, count)
    } else {
        context.getString(R.string.settings_level, look.level, count)
    }
}

@Composable
private fun Choice(
    selected: Boolean,
    label: String,
    tag: String,
    modifier: Modifier,
    round: Boolean = false,
    fill: Color = palette.card,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = if (round) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    Box(
        modifier.height(44.dp).background(fill, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Selected else CardBorder, shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(tag)
            .semantics {
                contentDescription = label
                this.selected = selected
                role = Role.RadioButton
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

const val TAG_DARK_MODE_SWITCH = "dark_mode_switch"
const val TAG_DARK_MODE_SYSTEM = "dark_mode_system"

/**
 * Mode sombre (F8, maquette du 22 déc.) : interrupteur jour/nuit, qui suit le téléphone tant qu'on
 * n'y a pas touché. Une fois réglé ici, un lien permet de reprendre le paramètre système.
 */
@Composable
private fun DarkModeSection(settings: UserSettings) {
    val current by settings.appearance.collectAsStateWithLifecycle()
    val dark = when (current) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    val title = stringResource(R.string.settings_dark_mode)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            if (current == Appearance.SYSTEM) {
                Text(stringResource(R.string.settings_dark_mode_follows), color = palette.muted, fontSize = 14.sp)
            } else {
                Text(stringResource(R.string.settings_dark_mode_manual), color = palette.muted, fontSize = 14.sp)
                Text(
                    stringResource(R.string.settings_dark_mode_system),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .testTag(TAG_DARK_MODE_SYSTEM)
                        .clickable(role = Role.Button) { settings.setAppearance(Appearance.SYSTEM) }
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        }
        Switch(
            checked = dark,
            onCheckedChange = { on -> settings.setAppearance(if (on) Appearance.DARK else Appearance.LIGHT) },
            thumbContent = { SunOrMoon(moon = dark) },
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.button,
                checkedThumbColor = palette.onButton,
                uncheckedTrackColor = palette.field,
                uncheckedThumbColor = palette.card,
                uncheckedBorderColor = palette.muted,
            ),
            modifier = Modifier.testTag(TAG_DARK_MODE_SWITCH).semantics { contentDescription = title },
        )
    }
}

/** Icône du bouton de l'interrupteur : soleil (jour) ou croissant de lune (nuit). */
@Composable
private fun SunOrMoon(moon: Boolean) {
    val moonColor = palette.button
    Canvas(Modifier.size(16.dp)) {
        val u = size.width / 24f
        if (moon) {
            val disc = Path().apply {
                addOval(Rect(Offset(12f * u, 12f * u), 9.5f * u))
            }
            val bite = Path().apply {
                addOval(Rect(Offset(17f * u, 8f * u), 8f * u))
            }
            drawPath(Path.combine(PathOperation.Difference, disc, bite), moonColor)
        } else {
            val sun = Color(0xFFB7791F)
            val stroke = 2.4f * u
            drawCircle(sun, radius = 4.5f * u, style = Stroke(stroke))
            repeat(8) { i ->
                val angle = i * Math.PI / 4
                val dx = kotlin.math.cos(angle).toFloat()
                val dy = kotlin.math.sin(angle).toFloat()
                drawLine(
                    sun,
                    center + Offset(dx, dy) * (8f * u),
                    center + Offset(dx, dy) * (10.5f * u),
                    stroke,
                    StrokeCap.Round,
                )
            }
        }
    }
}

private val BackdropBg: Color
    @Composable @ReadOnlyComposable get() = palette.warmBackground

/** Icône disquette du bouton « Enregistrer le prénom » (R4 : disquette plutôt que coche). */
@Composable
private fun FloppyIcon() {
    val c = palette.onButton
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2f * u)
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(5f * u, 4f * u)
            lineTo(16f * u, 4f * u)
            lineTo(20f * u, 8f * u)
            lineTo(20f * u, 19f * u)
            quadraticTo(20f * u, 20f * u, 19f * u, 20f * u)
            lineTo(5f * u, 20f * u)
            quadraticTo(4f * u, 20f * u, 4f * u, 19f * u)
            lineTo(4f * u, 5f * u)
            quadraticTo(4f * u, 4f * u, 5f * u, 4f * u)
            close()
        }
        drawPath(body, c, style = stroke)
        drawRect(c, topLeft = Offset(8f * u, 4f * u), size = Size(7f * u, 5f * u), style = stroke)
        drawRect(c, topLeft = Offset(8f * u, 13f * u), size = Size(8f * u, 7f * u), style = stroke)
    }
}
