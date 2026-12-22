package com.idoz.taskmanager

import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.ui.absences.TAG_FOLDED
import com.idoz.taskmanager.ui.home.TAG_CALENDAR
import com.idoz.taskmanager.ui.home.TAG_HATCHED
import com.idoz.taskmanager.ui.home.TAG_LEGEND
import com.idoz.taskmanager.ui.home.TAG_LEGEND_SHOW
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Tests système de l'incrément 7 (ergonomie) : application complète sur émulateur, base en
 * mémoire, horloge de test. Aujourd'hui : mardi 15 décembre 2026.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Increment7ScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15) // mardi
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false // incrément 11 : pas de popin de badges dans ces scénarios
        app.settings.setAbsenceLegendHidden(false)
        manager.cancelAll()
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.settings.setAbsenceLegendHidden(false)
        manager.cancelAll()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    /** Retour dans l'app (onResume) : l'accueil relit le jour et applique les règles. */
    private fun comeBack() {
        scenario!!.moveToState(Lifecycle.State.CREATED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
    }

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    private fun waitForTag(tag: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForNode(description: String, status: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description) and state(status), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun occurrence(name: String) = runBlocking {
        repository.observeBetween(day(1), day(31)).first().single { it.taskName == name }
    }

    private fun waitUntil(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (condition()) return
            Thread.sleep(100)
        }
        fail("Condition non atteinte")
    }

    private fun taskNotification(title: String): Notification? =
        manager.activeNotifications.map { it.notification }
            .firstOrNull { it.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == title }

    @Test
    fun demo_glisser_sur_le_calendrier_change_de_semaine_puis_de_mois() {
        launch()
        waitForText("À faire aujourd'hui")
        compose.onNodeWithTag(TAG_CALENDAR).performTouchInput { swipeLeft() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Mardi 22 décembre"), 5_000)
        compose.onNodeWithTag(TAG_CALENDAR).performTouchInput { swipeRight() }
        compose.onNodeWithTag(TAG_CALENDAR).performTouchInput { swipeRight() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Mardi 8 décembre"), 5_000)
        click("Aujourd'hui")
        click("Mois")
        waitForText("Décembre 2026")
        compose.onNodeWithTag(TAG_CALENDAR).performTouchInput { swipeLeft() }
        waitForText("Janvier 2027")
        compose.onNodeWithTag(TAG_CALENDAR).performTouchInput { swipeRight() }
        waitForText("Décembre 2026")
        // Un simple toucher reste un toucher de jour (fenêtre du jour).
        compose.onNodeWithContentDescription("Vendredi 18 décembre").performClick()
        waitForText("Fermer")
    }

    @Test
    fun calendrier_et_liste_du_jour_a_faire_avant_faites() {
        runBlocking {
            repository.createTask("Arroser", Schedule.Fixed(today))
            repository.createTask("Balai", Schedule.Fixed(today))
            repository.markDone(repository.todayItems().first { it.taskName == "Arroser" }.occurrenceId)
        }
        launch()
        waitForNode("Arroser", "faite")
        waitForNode("Balai", "à faire")
        val arroser = compose.onAllNodes(hasContentDescription("Arroser"), useUnmergedTree = true).fetchSemanticsNodes().single()
        val balai = compose.onAllNodes(hasContentDescription("Balai"), useUnmergedTree = true).fetchSemanticsNodes().single()
        assertTrue(balai.boundsInRoot.top < arroser.boundsInRoot.top, "à faire au-dessus de faite")
    }

    @Test
    fun hachures_sous_la_lettre_du_jour_jusqu_en_bas_de_la_semaine() {
        runBlocking {
            repository.createTask("A", Schedule.Fixed(today))
            repository.createTask("B", Schedule.Fixed(today))
            repository.createTask("C", Schedule.Fixed(today))
            repository.addAbsence("Lyon", day(18), day(18))
        }
        launch()
        waitForTag(TAG_HATCHED)
        val hatched = compose.onAllNodes(hasTestTag(TAG_HATCHED), useUnmergedTree = true).fetchSemanticsNodes().single()
        val lastSticker = compose.onAllNodes(hasContentDescription("C"), useUnmergedTree = true).fetchSemanticsNodes().single()
        // Le bloc hachuré du vendredi descend au moins aussi bas que la 3ᵉ gommette du mardi.
        assertTrue(hatched.boundsInRoot.bottom >= lastSticker.boundsInRoot.bottom, "hachures jusqu'en bas")
        // La lettre du jour (V) est au-dessus des hachures.
        val friday = compose.onNodeWithContentDescription("Vendredi 18 décembre").fetchSemanticsNode()
        assertTrue(hatched.boundsInRoot.top > friday.boundsInRoot.top, "lettre du jour hors hachures")
    }

    @Test
    fun hachures_espace_entre_deux_jours_d_absence_en_semaine() {
        // Inc.14 C1 (maquette validée le 18 déc.) : 4 dp entre deux jours hachurés voisins.
        runBlocking { repository.addAbsence("Lyon", day(17), day(18)) }
        launch()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(TAG_HATCHED), useUnmergedTree = true).fetchSemanticsNodes().size == 2
        }
        val (thursday, friday) = compose.onAllNodes(hasTestTag(TAG_HATCHED), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.left }
        val gap = friday.left - thursday.right
        val fourDp = with(compose.density) { 4.dp.toPx() }
        assertTrue(gap >= fourDp - 1f, "espace entre les hachures : $gap px, attendu ${fourDp} px")
    }

    @Test
    fun legende_des_absences_masquee_et_memorisee() {
        runBlocking { repository.addAbsence("Lyon", day(18), day(20)) }
        launch()
        waitForTag(TAG_LEGEND)
        waitForText("Absences cette semaine")
        waitForText("Lyon : ", substring = true)
        click("Masquer")
        waitForTag(TAG_LEGEND_SHOW)
        assertTrue(app.settings.absenceLegendHidden.value)
        // Relancée, l'app s'en souvient.
        scenario!!.recreate()
        waitForText("Afficher la légende des absences (1)")
        click("Afficher la légende des absences (1)")
        waitForTag(TAG_LEGEND)
    }

    @Test
    fun absences_repliees_pendant_la_saisie_puis_redepliees() {
        runBlocking { repository.addAbsence("Lyon", day(18), day(20)) }
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Absences").performClick()
        waitForText("Mes absences")
        waitForText("Lyon")
        click("Nouvelle absence") // 0.8.1 : par le menu, le formulaire s'ouvre avec ce bouton
        compose.onNode(hasSetTextAction()).performTextInput("Nantes")
        waitForTag(TAG_FOLDED)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Lyon")).fetchSemanticsNodes().isEmpty() }
        click("Annuler la saisie")
        waitForText("Lyon")
        assertTrue(compose.onAllNodes(hasTestTag(TAG_FOLDED), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun absences_par_le_menu_un_bouton_ouvre_le_formulaire_annuler_ferme_le_clavier() {
        // 0.8.1 : par le menu, pas de formulaire mais un bouton ; Annuler remet le bouton et lâche le clavier.
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Absences").performClick()
        waitForText("Mes absences")
        waitForText("Nouvelle absence")
        assertTrue(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        click("Nouvelle absence")
        compose.onNode(hasSetTextAction()).performTextInput("Nantes") // le champ a le focus, clavier ouvert
        click("Annuler la saisie")
        compose.waitUntil(5_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
        assertTrue(compose.onAllNodes(isFocused()).fetchSemanticsNodes().isEmpty(), "plus rien n'a le focus")
        waitForText("Nouvelle absence")
    }

    @Test
    fun absences_depuis_le_bouton_plus_le_curseur_est_dans_le_nom() {
        launch()
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle absence").performClick()
        waitForText("Mes absences")
        try {
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasSetTextAction() and isFocused(), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            // Diagnostic : arbre sémantique dans le message d'échec.
            throw AssertionError(
                "Champ du nom sans le focus. Arbre : " +
                    compose.onAllNodes(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNodes()
                        .joinToString { it.config.toString() },
                e,
            )
        }
    }

    @Test
    fun absences_formulaire_en_haut_de_l_ecran() {
        // 0.7.1 : le formulaire passe au-dessus de l'intro et de la liste.
        runBlocking { repository.addAbsence("Lyon", day(18), day(20)) }
        launch()
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Absences").performClick()
        waitForText("Lyon")
        val form = compose.onNodeWithText("Nouvelle absence").getUnclippedBoundsInRoot().top
        val intro = compose.onNodeWithText("En cours et dans les 30 prochains jours").getUnclippedBoundsInRoot().top
        val lyon = compose.onNodeWithText("Lyon").getUnclippedBoundsInRoot().top
        assertTrue(form < intro, "formulaire ($form) au-dessus de la liste ($intro)")
        assertTrue(intro < lyon)
    }

    @Test
    fun demo_a_1_h_du_matin_on_coche_encore_la_veille_puis_4_h_change_de_jour() {
        runBlocking {
            repository.createTask("Vaisselle", Schedule.Fixed(today))
            repository.createTask("Arroser", Schedule.Fixed(today))
        }
        clock.date = day(16)
        clock.time = LocalTime.of(1, 0)
        launch()
        // Mercredi 1 h = encore mardi : les deux tâches sont à faire, sans décalage.
        waitForText("Vaisselle")
        assertEquals(0, occurrence("Arroser").shifts)
        compose.onNodeWithText("Vaisselle").performTouchInput { swipeRight() }
        // Cochée une fois la ligne au bout (1.14.1) : attente de Compose, qui fait avancer le glissement.
        compose.waitUntil(10_000) { occurrence("Vaisselle").status == OccurrenceStatus.DONE }
        assertEquals(today, occurrence("Vaisselle").date)

        // 4 h : mercredi commence, « Arroser » glisse au mercredi.
        clock.time = LocalTime.of(4, 0)
        comeBack()
        waitUntil { occurrence("Arroser").shifts == 1 }
        assertEquals(day(16), occurrence("Arroser").date)
        waitForText("Décalée du", substring = true)
    }

    @Test
    fun notification_par_tache_bouton_fait_et_bouton_decaler() {
        runBlocking {
            repository.createTask("Arroser", Schedule.Fixed(today))
            repository.createTask("Loyer", Schedule.Fixed(today), firm = true)
            val items = repository.todayItems()
            app.notifier.showReminder(items, repository.postponableIds(items))
        }
        waitUntil { taskNotification("Arroser") != null && taskNotification("Loyer") != null }
        val arroser = taskNotification("Arroser")!!
        assertEquals(listOf("Fait", "Décaler"), arroser.actions.map { it.title.toString() })
        assertEquals(listOf("Fait"), taskNotification("Loyer")!!.actions.map { it.title.toString() })
        assertEquals(Notifier.GROUP_TODAY, arroser.group)

        arroser.actions.single { it.title.toString() == "Décaler" }.actionIntent.send()
        waitUntil { occurrence("Arroser").date == day(16) }
        waitUntil { taskNotification("Arroser") == null }

        taskNotification("Loyer")!!.actions.single().actionIntent.send()
        waitUntil { occurrence("Loyer").status == OccurrenceStatus.DONE }
        waitUntil { taskNotification("Loyer") == null }
    }
}
