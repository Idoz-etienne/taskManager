package com.idoz.taskmanager.debugtools

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.idoz.taskmanager.MainActivity
import com.idoz.taskmanager.TaskManagerApp
import com.idoz.taskmanager.core.HistorySample
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.SimulatedAlarm
import com.idoz.taskmanager.core.SimulatedTime
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import com.idoz.taskmanager.notify.SystemNextAlarm
import com.idoz.taskmanager.ui.longLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.TaskManagerTheme
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Menu « Outils de test », présent seulement dans l'APK debug (src/debug) : appui long sur
 * l'icône Hokori › « Outils de test ». Simule la date, l'alarme du réveil, et déclenche les
 * notifications sans attendre.
 */
class DebugToolsActivity : ComponentActivity() {

    private lateinit var tools: DebugTools
    private var state by mutableStateOf<DebugTools.State?>(null)
    private var message by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var customTime by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TaskManagerApp
        val realAlarm = SystemNextAlarm(app)
        tools = DebugTools.from(app) { realAlarm.nextAlarm() }
        enableEdgeToEdge()
        setContent {
            TaskManagerTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Screen() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        state = tools.state()
    }

    /** Une action à la fois ; l'état affiché est relu ensuite. */
    private fun run(action: suspend () -> String) {
        if (busy) return
        busy = true
        lifecycleScope.launch {
            message = try {
                action()
            } catch (e: Exception) {
                "Erreur : ${e.message}"
            }
            refresh()
            busy = false
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun Screen() {
        val s = state ?: return
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Outils de test", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Version debug uniquement. Absent de l'APK release.", color = Muted)
            if (message.isNotEmpty()) {
                Text(message, color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.testTag(TAG_MESSAGE))
            }

            Section("Date et heure simulées")
            Text("Maintenant (réel) : ${dateTime(s.realNow)}")
            Text(
                "Heure de l'app : ${dateTime(s.simulatedNow)} (${offsetLabel(s.offsetMinutes)})",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(TAG_DATE),
            )
            Text(
                "Journée de l'app : ${s.appDay.longLabel()}" +
                    if (s.appDay != s.simulatedNow.toLocalDate()) " (avant 4 h : encore la veille)" else "",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(TAG_APP_DAY),
            )
            Text(
                "La journée de l'app commence à 4 h. L'heure simulée continue d'avancer avec " +
                    "l'heure réelle : « 3 h 59 » puis une minute d'attente fait passer 4 h en direct. " +
                    "Changer de jour applique les règles comme à l'ouverture de l'app ce jour-là : " +
                    "décalages (avec notification), manquées, rappel recalculé. Revenir en arrière " +
                    "n'annule pas ce qui a déjà été appliqué.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("−1 jour") { tools.moveDays(-1); "Date de l'app reculée d'un jour." }
                Action("+1 jour") { tools.moveDays(1); "Date de l'app avancée d'un jour." }
                Action("+7 jours") { tools.moveDays(7); "Date de l'app avancée de 7 jours." }
                Action("−1 h") { tools.moveMinutes(-60); "Heure de l'app reculée d'une heure." }
                Action("+1 h") { tools.moveMinutes(60); "Heure de l'app avancée d'une heure." }
                Action("+15 min") { tools.moveMinutes(15); "Heure de l'app avancée de 15 minutes." }
            }
            Text("Aller à la prochaine… (jamais dans le passé)", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { time ->
                    val label = hour(time)
                    Action(label) { tools.goToNext(time); "Heure de l'app : prochaine $label." }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customTime,
                    onValueChange = { customTime = it.take(5) },
                    label = { Text("HH:MM") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag(TAG_TIME_FIELD),
                )
                Action("Aller à") {
                    val time = parseTime(customTime) ?: return@Action "Heure invalide : tape par ex. 01:30."
                    tools.goToNext(time)
                    "Heure de l'app : prochaine ${hour(time)}."
                }
            }
            Action("Date réelle") { tools.backToRealDate(); "Retour à la date réelle." }

            Section("Alarme du réveil")
            Text("Réglage : ${alarmLabel(s.alarm)}")
            Text("Prochaine alarme vue par l'app : ${s.seenAlarm?.let(::dateTime) ?: "aucune (rappel à 9 h 30)"}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Réveil réel") { tools.setAlarm(SimulatedAlarm.Real); "Alarme réelle du téléphone." }
                Action("Aucune alarme") { tools.setAlarm(SimulatedAlarm.None); "Aucune alarme : rappel à 9 h 30." }
                Action("Réveil à 7 h 00") {
                    tools.setAlarm(SimulatedAlarm.At(LocalTime.of(7, 0)))
                    "Réveil simulé chaque jour à 7 h 00."
                }
                Action("Réveil dans 2 min") {
                    tools.alarmIn(2)
                    "Réveil simulé dans 2 min environ, rappel du jour réarmé : il part à cette heure " +
                        "si une tâche est à faire (ne fermez pas l'app de force)."
                }
            }

            Section("Rappel quotidien")
            Text("Dernier jour traité : ${s.lastHandledDay?.longLabel() ?: "aucun"}")
            Text("Prochain passage : ${s.planned?.let(::dateTime) ?: "non programmé"}", modifier = Modifier.testTag(TAG_PLANNED))
            Action("Envoyer le rappel maintenant", primary = true) {
                when (val n = tools.sendReminderNow()) {
                    0 -> "Aucune tâche aujourd'hui : pas de rappel (comportement normal)."
                    else -> "Rappel envoyé ($n tâche${if (n > 1) "s" else ""})."
                }
            }
            Action("Réarmer le rappel du jour") {
                tools.rearmToday()
                "Rappel du jour réarmé et recalculé."
            }

            Section("Notification de décalage")
            Action("Renvoyer les notifications de décalage", primary = true) {
                when (val n = tools.resendShiftNotices()) {
                    0 -> "Aucune date flexible décalée à faire aujourd'hui. Créez une date flexible " +
                        "pour aujourd'hui sans la faire, puis « +1 jour »."
                    else -> "$n notification${if (n > 1) "s" else ""} de décalage envoyée${if (n > 1) "s" else ""}."
                }
            }

            Section("Statistiques")
            Action("Générer un historique", primary = true) {
                val entries = tools.generateHistory()
                val done = entries.count { it.status == OccurrenceStatus.DONE }
                val missed = entries.count { it.status == OccurrenceStatus.MISSED }
                val late = entries.count { it.status == OccurrenceStatus.TODO }
                "${entries.size} tâches ajoutées sur ${HistorySample.WEEKS} semaines : $done faites, " +
                    "$missed manquées, $late en retard aujourd'hui (4 tâches « (test) », à supprimer depuis Tâches)."
            }

            Section("Badges")
            Action("Débloquer tous les badges") {
                tools.unlockAllBadges()
                "Badges de l'année et Héritage débloqués : popin à l'ouverture d'Hokori."
            }
            Action("Effacer tous les badges") {
                tools.clearBadges()
                "Badges, tirage et éclat effacés. Ils seront recalculés depuis l'historique à la prochaine ouverture."
            }
            Action("Refaire le tirage des surprises") {
                val codes = tools.redrawBadges()
                "Nouveau tirage : ${codes.size} surprises (${codes.joinToString(", ")})."
            }

            Section("Éclat")
            Text("Palier forcé : ${tools.forcedEclat()?.toString() ?: "aucun (calcul normal)"}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..com.idoz.taskmanager.core.Eclat.MAX_PALIER).forEach { p ->
                    Action("Palier $p") {
                        tools.forceEclat(p)
                        "Palier d'éclat forcé à $p : annonce et animation à l'ouverture d'Hokori si c'est un nouveau palier."
                    }
                }
            }
            Action("Revenir au calcul normal") {
                tools.forceEclat(null)
                "Palier d'éclat calculé depuis les badges."
            }

            Action("Rejouer la fin de journée") {
                tools.replayFinale()
                "Fin de journée : rejouée au retour sur l'accueil si « Tout est fait » est affiché (palier 8 ou plus)."
            }

            HorizontalDivider()
            Action("Tout remettre au réel") { tools.resetAll(); "Date et alarme réelles." }
            Action("Ouvrir Hokori") {
                startActivity(
                    Intent(this@DebugToolsActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
                ""
            }
        }
    }

    @Composable
    private fun Section(title: String) {
        HorizontalDivider()
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }

    @Composable
    private fun Action(label: String, primary: Boolean = false, action: suspend () -> String) {
        val onClick = { run(action) }
        if (primary) {
            Button(
                onClick = onClick,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = Ink),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(label) }
        } else {
            OutlinedButton(onClick = onClick, enabled = !busy) { Text(label) }
        }
    }

    companion object {
        const val TAG_MESSAGE = "debug_message"
        const val TAG_DATE = "debug_date"
        const val TAG_PLANNED = "debug_planned"
        const val TAG_APP_DAY = "debug_app_day"
        const val TAG_TIME_FIELD = "debug_time_field"

        /** Heures utiles autour de la frontière de 4 h et du rappel de 9 h 30. */
        val PRESETS: List<LocalTime> = listOf(
            LocalTime.of(23, 0),
            LocalTime.of(1, 0),
            LocalTime.of(3, 59),
            LocalTime.of(4, 0),
            LocalTime.of(9, 29),
        )

        private val time = DateTimeFormatter.ofPattern("HH:mm")

        /** « 3 h 59 », « 23 h 00 ». */
        fun hour(t: LocalTime) = "${t.hour} h ${"%02d".format(t.minute)}"

        /** « 1:30 », « 01:30 », « 1h30 » ; null si illisible. */
        fun parseTime(text: String): LocalTime? {
            val m = Regex("""^\s*(\d{1,2})\s*[:hH]\s*(\d{2})\s*$""").find(text) ?: return null
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            return if (h in 0..23 && min in 0..59) LocalTime.of(h, min) else null
        }

        fun dateTime(at: LocalDateTime) = "${at.toLocalDate().longLabel()} à ${at.format(time)}"

        /** « réelle », « J+1 », « J−2 », « J+1 +2 h 30 », « −1 h ». */
        fun offsetLabel(minutes: Long): String {
            if (minutes == 0L) return "réelle"
            val sign = if (minutes < 0) "−" else "+"
            val abs = kotlin.math.abs(minutes)
            val days = abs / SimulatedTime.MINUTES_PER_DAY
            val rest = abs % SimulatedTime.MINUTES_PER_DAY
            val parts = listOfNotNull(
                if (days > 0) "J$sign$days" else null,
                if (rest > 0) "$sign${rest / 60} h ${"%02d".format(rest % 60)}" else null,
            )
            return parts.joinToString(" ")
        }

        fun alarmLabel(alarm: SimulatedAlarm) = when (alarm) {
            SimulatedAlarm.Real -> "alarme réelle du téléphone"
            SimulatedAlarm.None -> "aucune alarme"
            is SimulatedAlarm.At -> "réveil simulé chaque jour à ${alarm.time.format(time)}"
        }
    }
}
