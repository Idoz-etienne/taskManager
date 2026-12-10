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
import com.idoz.taskmanager.core.SimulatedAlarm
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

            Section("Date simulée")
            Text("Date réelle : ${s.realDate.longLabel()}")
            Text(
                "Date de l'app : ${s.simulatedNow.toLocalDate().longLabel()} (${offsetLabel(s.offsetDays)})",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(TAG_DATE),
            )
            Text(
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
                Action("Date réelle") { tools.backToRealDate(); "Retour à la date réelle." }
            }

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

        private val time = DateTimeFormatter.ofPattern("HH:mm")

        fun dateTime(at: LocalDateTime) = "${at.toLocalDate().longLabel()} à ${at.format(time)}"

        fun offsetLabel(days: Long) = when {
            days == 0L -> "réelle"
            days > 0 -> "J+$days"
            else -> "J$days"
        }

        fun alarmLabel(alarm: SimulatedAlarm) = when (alarm) {
            SimulatedAlarm.Real -> "alarme réelle du téléphone"
            SimulatedAlarm.None -> "aucune alarme"
            is SimulatedAlarm.At -> "réveil simulé chaque jour à ${alarm.time.format(time)}"
        }
    }
}
