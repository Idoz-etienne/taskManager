package com.idoz.taskmanager.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.components.GreetingSticker
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.eclat.EclatViewModel
import com.idoz.taskmanager.ui.theme.label
import com.idoz.taskmanager.ui.theme.tint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted

const val TAG_ECLAT_SWITCH = "eclat_switch"
const val TAG_ECLAT_LEVEL = "eclat_level"
const val TAG_OPEN_BACKUP = "settings_backup"
fun stickerShapeTag(shape: StickerShape) = "eclat_shape_${shape.name}"
fun stickerColorTag(color: StickerColor) = "eclat_color_${color.name}"
fun headerTintTag(color: StickerColor) = "eclat_tint_${color.name}"

private val CardBorder = Color(0xFFDCDCE2)
private val Selected = Color(0xFF2F3A4F)

/**
 * Réglages : prénom de l'accueil (US-17), Sauvegarde (déplacée depuis le menu, incrément 12),
 * section « Éclat » (ECL-06, ECL-07, ECL-09) : interrupteur, niveau, personnalisations débloquées.
 * Rien n'annonce les paliers suivants (décision du 17 déc.).
 */
@Composable
fun SettingsScreen(settings: UserSettings, eclat: EclatViewModel, onBack: () -> Unit, onOpenBackup: () -> Unit) {
    val saved by settings.firstName.collectAsStateWithLifecycle()
    val e by eclat.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(saved) }
    var done by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text("Réglages", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it.take(UserSettings.MAX_FIRST_NAME)
                done = false
            },
            label = { Text("Votre prénom") },
            placeholder = { Text("Ex. Camille") },
            supportingText = { Text("Affiché dans « Bonjour …, » sur l'accueil. Laissez vide pour « Bonjour, ».") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                settings.setFirstName(name)
                name = settings.firstName.value
                done = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Enregistrer") }
        if (done) Text("Prénom enregistré.", color = Muted)

        // Sauvegarde : déplacée du menu vers les Réglages (incrément 12).
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(Card).background(Color.White)
                .clickable(onClick = onOpenBackup).padding(horizontal = 14.dp, vertical = 10.dp).testTag(TAG_OPEN_BACKUP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sauvegarde", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Exporter ou importer vos données", color = Muted, fontSize = 14.sp)
            }
            Text("›", fontSize = 22.sp, color = Muted)
        }

        HorizontalDivider()
        EclatSection(e.enabled, e.look, e.badges, e.theme.chosenSticker, e.theme.chosenTint, eclat)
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
    eclat: EclatViewModel,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Éclat", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text(
                "Hokori prend un peu de couleur au fil de vos badges. Éteint : l'apparence d'origine, vos choix sont gardés.",
                color = Muted,
                fontSize = 14.sp,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = eclat::setEnabled,
            colors = SwitchDefaults.colors(checkedTrackColor = Ink),
            modifier = Modifier.testTag(TAG_ECLAT_SWITCH).semantics { contentDescription = "Éclat" },
        )
    }
    if (!enabled) return
    Box(Modifier.fillMaxWidth().background(Color.White, Card).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(levelLabel(look, badges), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.testTag(TAG_ECLAT_LEVEL))
    }
    if (look.stickerChoice) {
        Column(
            Modifier.fillMaxWidth().background(Color.White, Card).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gommette de l'accueil", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                GreetingSticker(sticker, size = 34.dp, saturated = look.saturatedStickers)
            }
            Text("Forme", color = Muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerShape.entries.forEach { shape ->
                    Choice(
                        selected = shape == sticker.shape,
                        label = "Forme ${shape.label()}",
                        tag = stickerShapeTag(shape),
                        modifier = Modifier.weight(1f),
                        onClick = { eclat.setGreetingSticker(sticker.copy(shape = shape)) },
                    ) { StickerView(Sticker(shape, sticker.color), size = 22.dp) }
                }
            }
            Text("Couleur", color = Muted, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerColor.entries.forEach { color ->
                    Choice(
                        selected = color == sticker.color,
                        label = "Couleur ${color.label()}",
                        tag = stickerColorTag(color),
                        modifier = Modifier.weight(1f),
                        round = true,
                        onClick = { eclat.setGreetingSticker(sticker.copy(color = color)) },
                    ) { StickerView(Sticker(StickerShape.CIRCLE, color), size = 26.dp) }
                }
            }
        }
    }
    if (look.tintChoice) {
        Column(
            Modifier.fillMaxWidth().background(Color.White, Card).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Teinte de l'en-tête", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Box(Modifier.width(64.dp).height(26.dp).background(tint.tint(), RoundedCornerShape(8.dp)).border(1.dp, CardBorder, RoundedCornerShape(8.dp)))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StickerColor.entries.forEach { color ->
                    Choice(
                        selected = color == tint,
                        label = "Teinte ${color.label()}",
                        tag = headerTintTag(color),
                        modifier = Modifier.weight(1f),
                        fill = color.tint(),
                        onClick = { eclat.setHeaderTint(color) },
                    ) {}
                }
            }
        }
    }
}

/** « Éclat 4 · 21 badges » ; avant le palier 1 : « Pas encore d'éclat · 1 badge ». */
internal fun levelLabel(look: EclatLook, badges: Int): String {
    val count = if (badges <= 1) "$badges badge" else "$badges badges"
    return if (look.level == 0) "Pas encore d'éclat · $count" else "Éclat ${look.level} · $count"
}

@Composable
private fun Choice(
    selected: Boolean,
    label: String,
    tag: String,
    modifier: Modifier,
    round: Boolean = false,
    fill: Color = Color.White,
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
