package com.idoz.taskmanager.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.ReminderPolicy
import com.idoz.taskmanager.data.ReminderWhen
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalTime

const val TAG_REMINDER_SWITCH = "reminder_switch"
const val TAG_SHIFT_SWITCH = "shift_notices_switch"
const val TAG_REMINDER_FIXED_TIME = "reminder_fixed_time"
const val TAG_REMINDER_TIME_ERROR = "reminder_time_error"
fun reminderWhenTag(value: ReminderWhen) = "reminder_when_${value.name}"

private val CardShape = RoundedCornerShape(14.dp)
private val ErrorRed = Color(0xFFB3261E)

/** « 9 h 30 », « 17 h ». */
fun hourLabel(time: LocalTime): String =
    if (time.minute == 0) "${time.hour} h" else "${time.hour} h ${"%02d".format(time.minute)}"

/** « 09:30 » : heure du rappel « À heure fixe », comme sur la maquette. */
private fun clockLabel(time: LocalTime): String = "%02d:%02d".format(time.hour, time.minute)

/** Ligne d'explication sous « Avant mon moment habituel » (décisions du 18 déc.). */
fun momentHint(moment: DayMoment?): String = when (moment) {
    null -> "Pas encore assez de tâches pour connaître votre moment : rappel du matin"
    DayMoment.MORNING -> "Vous faites surtout vos tâches le matin : rappel à l'heure de votre réveil, sinon 9 h 30"
    else -> "Vous faites surtout vos tâches ${moment.label} : rappel à ${hourLabel(ReminderPolicy.beforeMoment(moment)!!)}"
}

/**
 * Bloc « Notifications » des Réglages (inc.14 C4, maquette validée le 18 déc.) : rappel du jour
 * (interrupteur, « Quand ? » grisé s'il est éteint) et interrupteur « Tâches décalées ».
 * [onChanged] recalcule le prochain rappel après chaque changement.
 */
@Composable
fun NotificationSettingsSection(
    settings: UserSettings,
    loadMoment: suspend () -> DayMoment?,
    onChanged: () -> Unit,
) {
    val reminderOn by settings.reminderEnabled.collectAsStateWithLifecycle()
    val whenValue by settings.reminderWhen.collectAsStateWithLifecycle()
    val fixed by settings.reminderFixed.collectAsStateWithLifecycle()
    val shiftOn by settings.shiftNotices.collectAsStateWithLifecycle()
    var moment by remember { mutableStateOf<DayMoment?>(null) }
    LaunchedEffect(Unit) { moment = loadMoment() }
    var timeError by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(Color.White).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SwitchRow(
            title = "Rappel du jour",
            subtitle = "Une notification par jour s'il y a des tâches",
            checked = reminderOn,
            tag = TAG_REMINDER_SWITCH,
        ) {
            settings.setReminderEnabled(it)
            onChanged()
        }
        Column(Modifier.alpha(if (reminderOn) 1f else 0.4f)) {
            Text("Quand ?", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            fun choose(value: ReminderWhen) {
                settings.setReminderWhen(value)
                onChanged()
            }
            WhenOption(ReminderWhen.MORNING, whenValue, reminderOn, "Le matin", "À l'heure de votre réveil, sinon 9 h 30", ::choose)
            WhenOption(ReminderWhen.MOMENT, whenValue, reminderOn, "Avant mon moment habituel", momentHint(moment), ::choose)
            WhenOption(ReminderWhen.FIXED, whenValue, reminderOn, "À heure fixe", null, ::choose) {
                // Sélecteur d'heure d'Android (24 h) : pas de saisie au clavier, donc pas de « : » à taper.
                TextButton(
                    enabled = reminderOn,
                    onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            timeError = !settings.setReminderFixed(LocalTime.of(h, m))
                            if (!timeError) choose(ReminderWhen.FIXED)
                        }, fixed.hour, fixed.minute, true).show()
                    },
                    modifier = Modifier.testTag(TAG_REMINDER_FIXED_TIME)
                        .semantics { contentDescription = "Heure du rappel : ${hourLabel(fixed)}" },
                ) { Text(clockLabel(fixed), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink) }
            }
            if (timeError) {
                Text(
                    "La journée Hokori commence à 4 h : choisissez une heure à partir de 4 h.",
                    color = ErrorRed,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 36.dp).testTag(TAG_REMINDER_TIME_ERROR),
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        SwitchRow(
            title = "Tâches décalées",
            subtitle = "Prévenir quand une date flexible glisse au lendemain",
            checked = shiftOn,
            tag = TAG_SHIFT_SWITCH,
        ) { settings.setShiftNotices(it) }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = Muted, fontSize = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Ink),
            modifier = Modifier.testTag(tag).semantics { contentDescription = title },
        )
    }
}

@Composable
private fun WhenOption(
    value: ReminderWhen,
    current: ReminderWhen,
    enabled: Boolean,
    title: String,
    hint: String?,
    onChoose: (ReminderWhen) -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    val selected = value == current
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { onChoose(value) }
            .padding(vertical = 6.dp)
            .testTag(reminderWhenTag(value)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).clip(CircleShape)
                .border(2.dp, if (selected) Ink else Muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Ink))
        }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            if (hint != null) Text(hint, color = Muted, fontSize = 13.sp)
        }
        trailing()
    }
}
