package com.idoz.taskmanager

import android.provider.Settings
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpRect
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.SparkShape
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.BadgeEntity
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.ui.badges.TAG_BADGE_POPIN
import com.idoz.taskmanager.ui.home.TAG_ALL_DONE
import com.idoz.taskmanager.ui.home.TAG_CALENDAR
import com.idoz.taskmanager.ui.home.TAG_CALENDAR_GRADIENT
import com.idoz.taskmanager.ui.home.TAG_ECLAT_DECOR
import com.idoz.taskmanager.ui.home.TAG_ECLAT_DECOR_BAND
import com.idoz.taskmanager.ui.home.TAG_ECLAT_HEADER
import com.idoz.taskmanager.ui.home.TAG_ECLAT_HILLS
import com.idoz.taskmanager.ui.home.TAG_DONE_SKELETON
import com.idoz.taskmanager.ui.home.TAG_FINALE
import com.idoz.taskmanager.ui.home.TAG_HOME_LIST
import com.idoz.taskmanager.ui.home.TAG_SPARKS
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_LEVEL
import com.idoz.taskmanager.ui.settings.TAG_ECLAT_SWITCH
import com.idoz.taskmanager.ui.settings.finaleTag
import com.idoz.taskmanager.ui.settings.sparkColorTag
import com.idoz.taskmanager.ui.settings.sparkShapeTag
import com.idoz.taskmanager.ui.settings.sparkStickerTag
import com.idoz.taskmanager.ui.stats.TAG_DETAIL_PERIOD
import com.idoz.taskmanager.ui.stats.TAG_STATS_TOTAL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Éclat, paliers 7 et suivants : le palier est forcé, comme dans les Outils de test. Les animations
 * de l'émulateur sont coupées : ces scénarios vérifient l'état final et l'absence d'animation.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EclatPaliersScenarioTest {

    @get:Rule val notifications = NotificationsAllowed()
    @get:Rule val compose = createEmptyComposeRule()

    private val today = LocalDate.of(2026, 12, 15)
    private val clock = FixedClock(today)
    private val app = ApplicationProvider.getApplicationContext<TaskManagerApp>()
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        repository = TaskRepository(db, clock, events = app.notifier)
        app.repository = repository
        app.badgePopins = false
    }

    @After fun tearDown() {
        scenario?.close()
        db.close()
        app.badgePopins = false
        app.settings.setEclatForced(null)
        app.settings.setFinale(EclatFinale.STICKERS)
        setAnimations(on = false)
    }

    /** Durée des animations du téléphone : coupées par la CI, rétablies pour voir la fin de journée. */
    private fun setAnimations(on: Boolean) {
        val scale = if (on) 1f else 0f
        val key = Settings.Global.ANIMATOR_DURATION_SCALE
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("settings put global $key $scale").close()
        val end = System.currentTimeMillis() + 5_000
        while (Settings.Global.getFloat(app.contentResolver, key, 1f) != scale && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    /** Tous les badges déjà gagnés et vus : aucune popin ne vient retarder l'animation. */
    private fun noMoreBadges() = runBlocking {
        repository.badges.unlockAll()
        repository.badges.markAllSeen()
    }

    /**
     * Avance image par image (l'attente ordinaire des tests saute les animations jusqu'à leur fin)
     * jusqu'à ce que [tag] soit affiché, ou absent si [shown] est faux.
     */
    private fun stepUntil(tag: String, shown: Boolean = true): Boolean {
        compose.mainClock.autoAdvance = false
        repeat(500) {
            compose.mainClock.advanceTimeByFrame()
            if (compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() == shown) return true
            Thread.sleep(5)
        }
        return false
    }

    /** Coche [task] d'un geste, puis regarde l'animation de fin de journée du début à la fin. */
    private fun finishDayWith(task: String) {
        waitForText(task)
        compose.onNodeWithText(task).performTouchInput { swipeRight() }
        assertTrue(stepUntil(TAG_FINALE), "l'animation se joue après « $task »")
        assertTrue(stepUntil(TAG_FINALE, shown = false), "elle se termine")
        compose.mainClock.autoAdvance = true
        compose.waitUntil(5_000) { app.settings.finalePlayedOn.value == clock.date }
    }

    /** Palier forcé, déjà annoncé et animé : l'accueil s'ouvre dans son état stable. */
    private fun launchAt(palier: Int, announced: Int = palier) {
        app.settings.setEclatForced(palier)
        app.settings.setEclatAnnounced(announced)
        app.settings.setEclatAnimated(palier)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), timeoutMillis = 5_000)

    /** Palier 7 : la coche marche comme avant ; animations coupées = aucune étincelle. */
    @Test
    fun palier_7_coche_sans_etincelles_si_animations_coupees() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(7)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        compose.onNodeWithTag(TAG_SPARKS).assertDoesNotExist()
    }

    /**
     * Palier 7, retour de test du 22 déc. : la ligne glisse jusqu'au bout avant que la tâche soit
     * cochée (son squelette reste ensuite) ; « Annuler » la remet à sa place, sans la recocher.
     */
    @Test
    fun palier_7_la_ligne_finit_de_glisser_avant_la_coche() {
        setAnimations(on = true)
        fun status() = runBlocking { repository.observeBetween(today, today).first().single().status }
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        noMoreBadges()
        launchAt(7)
        waitForText("Balai")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        assertEquals(OccurrenceStatus.TODO, status(), "encore en train de glisser")
        // Puis son squelette reste le temps des étincelles, avant la carte « Tout est fait ».
        assertTrue(stepUntil(TAG_DONE_SKELETON), "squelette une fois au bout")
        compose.onNodeWithTag(TAG_ALL_DONE).assertDoesNotExist()
        compose.onNodeWithText("Balai").assertDoesNotExist()
        assertTrue(stepUntil(TAG_ALL_DONE), "carte une fois les étincelles finies")
        compose.onNodeWithTag(TAG_DONE_SKELETON).assertDoesNotExist()
        assertEquals(OccurrenceStatus.DONE, status())
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Annuler").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_ALL_DONE), 5_000)
        waitForText("Balai")
        compose.waitForIdle()
        assertEquals(OccurrenceStatus.TODO, status())
    }

    /** « Annuler » pendant les étincelles : la ligne revient entière, et se recoche. */
    @Test
    fun palier_7_annuler_pendant_les_etincelles() {
        setAnimations(on = true)
        fun status() = runBlocking { repository.observeBetween(today, today).first().single().status }
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        noMoreBadges()
        launchAt(7)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        assertTrue(stepUntil(TAG_DONE_SKELETON), "squelette")
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Annuler").performClick()
        compose.mainClock.autoAdvance = true
        waitForText("Balai")
        compose.waitUntil(5_000) { status() == OccurrenceStatus.TODO }
        compose.onNodeWithTag(TAG_DONE_SKELETON).assertDoesNotExist()
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        compose.waitUntil(5_000) { status() == OccurrenceStatus.DONE }
    }

    /** Palier 8 : le soleil et les vagues se jouent aussi du début à la fin (3,6 et 5,5 s). */
    @Test
    fun palier_8_soleil_jusqu_au_bout() = finaleToTheEnd(EclatFinale.SUN)

    @Test
    fun palier_8_vagues_jusqu_au_bout() {
        setAnimations(on = true)
        app.settings.setFinale(EclatFinale.HILLS)
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        noMoreBadges()
        launchAt(8)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        compose.waitUntil(15_000) { app.settings.finalePlayedOn.value == today }
    }

    private fun finaleToTheEnd(finale: EclatFinale) {
        setAnimations(on = true)
        app.settings.setFinale(finale)
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        noMoreBadges()
        launchAt(8)
        finishDayWith("Balai")
    }

    private fun openStats() {
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Statistiques").performClick()
        waitForTag(TAG_STATS_TOTAL)
    }

    /** Palier 7 : le Détail s'ouvre du bas des Statistiques et montre faites et manquées, sans %. */
    @Test
    fun palier_7_detail_depuis_les_statistiques() {
        runBlocking {
            clock.date = today.minusDays(3)
            repository.createTask("Balai", Schedule.Fixed(today.minusDays(3)))
            repository.createTask("Poubelles", Schedule.Fixed(today.minusDays(3)), firm = true)
            val balai = repository.observeBetween(clock.date, clock.date).first().first { it.taskName == "Balai" }
            repository.markDone(balai.occurrenceId)
            clock.date = today
            repository.refreshDay()
        }
        launchAt(7)
        openStats()
        compose.onNodeWithText("Voir le détail").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_DETAIL_PERIOD) and hasText("Décembre 2026"), 5_000)
        compose.waitUntilAtLeastOneExists(hasContentDescription("1 faite"), 5_000)
        compose.onNodeWithContentDescription("1 manquée").assertExists()
        compose.onNodeWithContentDescription("0 rattrapée").assertExists()
        waitForText("Poubelles")
        // Vue Année : le graphique mois par mois.
        compose.onNodeWithText("Année").performClick()
        waitForText("Mois par mois")
        compose.onNodeWithContentDescription("décembre : 1 faite, 1 manquée").assertExists()
        assertTrue(compose.onAllNodes(hasText("%", substring = true)).fetchSemanticsNodes().isEmpty())
        // Une semaine vide : rien à montrer, et retour aux Statistiques.
        compose.onNodeWithText("Semaine").performClick()
        waitForText("Semaine du", substring = true)
        compose.onNodeWithText("‹ Statistiques").performScrollTo().performClick()
        waitForTag(TAG_STATS_TOTAL)
    }

    /** Avant le palier 7, rien n'annonce l'écran Détail. */
    @Test
    fun palier_6_pas_de_lien_vers_le_detail() {
        launchAt(6)
        openStats()
        compose.onNodeWithText("Voir le détail").assertDoesNotExist()
    }

    private fun openSettings() {
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Réglages").performClick()
        waitForTag(TAG_ECLAT_SWITCH)
    }

    /**
     * Palier 8 : l'animation de fin de journée compte pour le jour après la dernière coche, une fois.
     * La 1re tâche de l'année donne aussi un badge : l'animation attend que sa popin soit fermée.
     */
    @Test
    fun palier_8_fin_de_journee_une_fois_par_jour_puis_autre_choix() {
        app.badgePopins = true
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(8)
        waitForText("Balai")
        assertNull(app.settings.finalePlayedOn.value)
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
        waitForTag(TAG_BADGE_POPIN)
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_BADGE_POPIN), timeoutMillis = 5_000)
        compose.waitUntil(5_000) { app.settings.finalePlayedOn.value == today }
        compose.onNodeWithTag(TAG_FINALE).assertDoesNotExist() // animations coupées sur l'émulateur
        openSettings()
        compose.onNodeWithTag(finaleTag(EclatFinale.SUN)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.finale.value == EclatFinale.SUN }
        assertNull(app.settings.finalePlayedOn.value, "le nouveau choix se voit au retour sur l'accueil")
    }

    /**
     * Retour de test du 22 déc. : l'animation se rejoue le lendemain, app restée ouverte (comme après
     * « +1 jour » dans les Outils de test), puis le surlendemain, app relancée.
     */
    @Test
    fun palier_8_fin_de_journee_rejouee_chaque_jour() {
        setAnimations(on = true)
        runBlocking {
            repository.createTask("Balai", Schedule.Fixed(today))
            repository.createTask("Poubelles", Schedule.Fixed(today.plusDays(1)))
            repository.createTask("Courses", Schedule.Fixed(today.plusDays(2)))
        }
        noMoreBadges()
        launchAt(8)
        finishDayWith("Balai")

        scenario?.moveToState(Lifecycle.State.CREATED)
        clock.date = today.plusDays(1)
        runBlocking { repository.refreshDay() }
        scenario?.moveToState(Lifecycle.State.RESUMED)
        finishDayWith("Poubelles")

        scenario?.close()
        clock.date = today.plusDays(2)
        launchAt(8)
        finishDayWith("Courses")
    }

    /** Un badge arrivé pendant l'animation la cache : elle se rejoue une fois la popin fermée. */
    @Test
    fun palier_8_fin_de_journee_rejouee_apres_une_popin_tardive() {
        setAnimations(on = true)
        app.badgePopins = true
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        noMoreBadges()
        launchAt(8)
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        assertTrue(stepUntil(TAG_FINALE), "l'animation commence")
        runBlocking { db.badgeDao().insertAll(listOf(BadgeEntity("S01", 2025, today.toEpochDay(), seen = false))) }
        assertTrue(stepUntil(TAG_BADGE_POPIN), "la popin s'ouvre")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        assertTrue(stepUntil(TAG_FINALE), "l'animation reprend une fois la popin fermée")
        assertTrue(stepUntil(TAG_FINALE, shown = false), "elle se termine")
        compose.mainClock.autoAdvance = true
        compose.waitUntil(5_000) { app.settings.finalePlayedOn.value == today }
    }

    /** Avant le palier 8, pas de choix dans Réglages. */
    @Test
    fun palier_7_pas_de_choix_de_fin_de_journee() {
        launchAt(7)
        openSettings()
        compose.onNodeWithTag(finaleTag(EclatFinale.NONE)).assertDoesNotExist()
    }

    /** Paliers 9 à 12 : l'accueil s'ouvre et se coche ; étincelles réglables dès le palier 11. */
    @Test
    fun palier_12_accueil_et_choix_des_etincelles() {
        runBlocking { repository.createTask("Balai", Schedule.Fixed(today)) }
        launchAt(12)
        waitForText("Balai")
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_LEVEL).assertTextContains("Éclat 8", substring = true)
        compose.onNodeWithTag(sparkStickerTag(StickerShape.HEART)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value.shape == SparkShape.STICKER }
        compose.onNodeWithTag(sparkColorTag(SparkColor.TASK)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value == SparkChoice(SparkShape.STICKER, StickerShape.HEART, SparkColor.TASK) }
        compose.onNodeWithTag(sparkShapeTag(SparkShape.TASK)).performScrollTo().performClick()
        compose.waitUntil(5_000) { app.settings.sparks.value.shape == SparkShape.TASK }
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForText("Balai")
        compose.onNodeWithText("Balai").performTouchInput { swipeRight() }
        waitForTag(TAG_ALL_DONE)
    }

    @Test
    fun palier_10_pas_de_choix_des_etincelles() {
        launchAt(10)
        openSettings()
        compose.onNodeWithTag(sparkColorTag(SparkColor.TASK)).assertDoesNotExist()
    }

    /** Palier 14 : calendrier sur son dégradé, en semaine et en mois ; les autres écrans sans décor. */
    @Test
    fun palier_14_degrade_du_calendrier() {
        launchAt(14)
        waitForTag(TAG_CALENDAR_GRADIENT)
        compose.onNodeWithText("Mois").performClick()
        waitForText("Décembre 2026")
        compose.onNodeWithTag(TAG_CALENDAR_GRADIENT).assertExists()
        openSettings()
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertDoesNotExist()
    }

    /** Palier 15 : décor sur tous les autres écrans, formulaire compris ; annonce du dernier niveau. */
    @Test
    fun palier_15_eclat_partout_et_annonce() {
        launchAt(15, announced = 14)
        waitForText("Hokori a trouvé tout son éclat.")
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertDoesNotExist()
        openSettings()
        waitForTag(TAG_ECLAT_DECOR)
        compose.onNodeWithTag(TAG_ECLAT_LEVEL).assertTextContains("Éclat 10", substring = true)
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        openStats()
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertExists()
        compose.onNodeWithText("‹ Retour").performScrollTo().performClick()
        waitForText("Bonjour", substring = true)
        compose.onNodeWithContentDescription("Ajouter").performClick()
        compose.onNodeWithText("Nouvelle tâche").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(TAG_CALENDAR), 5_000)
        waitForText("Nouvelle tâche")
        compose.onNodeWithTag(TAG_ECLAT_DECOR).assertExists()
    }

    /** Pixel de la bande d'en-tête de l'accueil, tout en haut à gauche de l'écran. */
    private fun topLeftColor() = compose.onNodeWithTag(TAG_ECLAT_HEADER).captureToImage().toPixelMap()[3, 3]

    /** Retour du 22 déc. : la couleur de l'en-tête défile avec le contenu, le fond du bas reste en place. */
    @Test
    fun entete_defile_et_fond_du_bas_fixe() {
        val name = { i: Int -> "Tâche $i" }
        runBlocking { repeat(12) { repository.createTask(name(it), Schedule.Fixed(today)) } }
        launchAt(6)
        waitForTag(TAG_ECLAT_HEADER)
        compose.waitForIdle()
        val band = topLeftColor()
        val hills = compose.onNodeWithTag(TAG_ECLAT_HILLS).getUnclippedBoundsInRoot()
        compose.onNodeWithTag(TAG_HOME_LIST).performScrollToNode(hasText(name(11)))
        compose.waitForIdle()
        assertNotEquals(band, topLeftColor(), "la bande est sortie par le haut")
        assertEquals(hills, compose.onNodeWithTag(TAG_ECLAT_HILLS).getUnclippedBoundsInRoot())
        compose.onNodeWithTag(TAG_HOME_LIST).performScrollToIndex(0)
        compose.waitForIdle()
        assertEquals(band, topLeftColor(), "elle revient avec le haut de la liste")
    }

    /** Palier 15 : même règle sur les autres écrans. */
    @Test
    fun palier_15_bande_defile_avec_les_reglages() {
        launchAt(15)
        openSettings()
        waitForTag(TAG_ECLAT_DECOR_BAND)
        val band = compose.onNodeWithTag(TAG_ECLAT_DECOR_BAND).getUnclippedBoundsInRoot()
        val hills = compose.onNodeWithTag(TAG_ECLAT_HILLS).getUnclippedBoundsInRoot()
        compose.onNodeWithText("Sauvegarde").performScrollTo()
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag(TAG_ECLAT_DECOR_BAND).getUnclippedBoundsInRoot().top < band.top)
        assertEquals(hills, compose.onNodeWithTag(TAG_ECLAT_HILLS).getUnclippedBoundsInRoot())
        compose.onNodeWithText("‹ Retour").performScrollTo()
        compose.waitForIdle()
        openStatsBand(band)
    }

    /** Un autre écran s'ouvre avec sa bande en haut, quel que soit le défilement du précédent. */
    private fun openStatsBand(expected: DpRect) {
        compose.onNodeWithText("‹ Retour").performClick()
        openStats()
        assertEquals(expected, compose.onNodeWithTag(TAG_ECLAT_DECOR_BAND).getUnclippedBoundsInRoot())
    }
}
