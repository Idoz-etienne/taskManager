package com.idoz.taskmanager.increment12

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Eclat
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.SparkShape
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import com.idoz.taskmanager.data.PreferencesBackup
import com.idoz.taskmanager.data.TaskRepository
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.backup.BackupViewModel
import com.idoz.taskmanager.ui.eclat.EclatUiState
import com.idoz.taskmanager.ui.eclat.EclatViewModel
import com.idoz.taskmanager.ui.settings.levelLabel
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.MissedRed
import com.idoz.taskmanager.ui.theme.toColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Incrément 12 côté app : réglages de l'éclat (ECL-01, ECL-06, ECL-07, ECL-09), annonce et
 * animation une seule fois (ECL-08), sauvegarde v4 avec prénom et éclat, couleurs saturées.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class EclatTest {

    private val env = TestEnv()
    private val vms = ViewModels()
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("test_eclat", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val settings = UserSettings(prefs)
    private val count = MutableStateFlow(0)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        vms.close(env)
    }

    private fun EclatViewModel.await(p: (EclatUiState) -> Boolean) = runBlocking {
        withTimeout(5_000) { state.first(p) }
    }

    // ------------------------------------------------------------------ Réglages

    @Test
    fun `reglages par defaut puis relus au redemarrage`() {
        assertTrue(settings.eclatEnabled.value, "éclat allumé par défaut")
        assertEquals(Sticker(StickerShape.CIRCLE, StickerColor.PINK), settings.greetingSticker.value)
        assertEquals(StickerColor.LAVENDER, settings.headerTint.value)
        settings.setGreetingSticker(Sticker(StickerShape.HEXAGON, StickerColor.AQUA))
        settings.setHeaderTint(StickerColor.PEACH)
        settings.setEclatEnabled(false)
        settings.raiseEclatHighest(3)
        val again = UserSettings(prefs)
        assertEquals(Sticker(StickerShape.HEXAGON, StickerColor.AQUA), again.greetingSticker.value)
        assertEquals(StickerColor.PEACH, again.headerTint.value)
        assertFalse(again.eclatEnabled.value)
        assertEquals(3, again.eclatHighest.value)
    }

    @Test
    fun `ECL-01 le palier retenu ne redescend jamais, sauf tout effacer des outils de test`() {
        settings.raiseEclatHighest(4)
        settings.raiseEclatHighest(2)
        assertEquals(4, settings.eclatHighest.value)
        settings.raiseEclatHighest(99)
        assertEquals(Eclat.MAX_PALIER, settings.eclatHighest.value)
        settings.resetEclat()
        assertEquals(0, settings.eclatHighest.value)
        assertEquals(0, settings.eclatAnnounced.value)
        assertEquals(0, settings.eclatAnimated.value)
    }

    // ------------------------------------------------------------------ Vue

    @Test
    fun `ECL-01 a ECL-08 palier calcule depuis les badges, annonce et animation une seule fois`() {
        val vm = vms.track(EclatViewModel(settings, count))
        assertEquals(0, vm.state.value.look.palier)
        assertNull(vm.state.value.announcement)

        count.value = 2 // palier 1
        val p1 = vm.await { it.reached == 1 }
        assertEquals(1, settings.eclatHighest.value, "palier retenu")
        assertEquals(setOf(EclatElement.STICKER), p1.arrivals)
        assertEquals("Hokori s'illumine un peu.", p1.announcement?.title)
        vm.announcementShown()
        vm.arrivalsPlayed()
        val done = vm.await { it.announcement == null && it.arrivals.isEmpty() }
        assertEquals(1, done.look.palier)

        count.value = 8 // palier 3 : gommette au choix + collines
        val p3 = vm.await { it.reached == 3 }
        assertEquals(setOf(EclatElement.HEADER, EclatElement.HILLS), p3.arrivals)
        assertEquals("Nouveau : vous pouvez choisir la gommette de l'accueil dans Réglages.", p3.announcement?.detail)

        // Badges perdus (import ancien) : le palier ne baisse pas.
        count.value = 0
        assertEquals(3, vm.await { it.badges == 0 }.look.palier)
    }

    @Test
    fun `ECL-06 ECL-07 personnalisations prises en compte seulement une fois debloquees`() {
        settings.setGreetingSticker(Sticker(StickerShape.HEXAGON, StickerColor.AQUA))
        settings.setHeaderTint(StickerColor.PEACH)
        val vm = vms.track(EclatViewModel(settings, count))
        count.value = 5 // palier 2 : ni l'une ni l'autre
        val p2 = vm.await { it.reached == 2 }
        assertEquals(Sticker(StickerShape.CIRCLE, StickerColor.PINK), p2.theme.greetingSticker)
        assertEquals(StickerColor.LAVENDER, p2.theme.headerTint)
        count.value = 8
        assertEquals(Sticker(StickerShape.HEXAGON, StickerColor.AQUA), vm.await { it.reached == 3 }.theme.greetingSticker)
        count.value = 20
        assertEquals(StickerColor.PEACH, vm.await { it.reached == 6 }.theme.headerTint)
    }

    @Test
    fun `ECL-09 eteint = design d'origine, rien d'annonce ni d'anime au rallumage`() {
        val vm = vms.track(EclatViewModel(settings, count))
        vm.setEnabled(false)
        count.value = 12
        val off = vm.await { it.reached == 4 && !it.enabled }
        assertEquals(EclatLook.ORIGINAL, off.look)
        assertNull(off.announcement)
        assertTrue(off.arrivals.isEmpty())
        vm.setEnabled(true)
        val on = vm.await { it.enabled }
        assertEquals(4, on.look.palier)
        assertNull(on.announcement)
        assertTrue(on.arrivals.isEmpty())
    }

    @Test
    fun `ECL-10 palier force par les outils de test`() {
        val vm = vms.track(EclatViewModel(settings, count))
        settings.setEclatForced(5)
        val forced = vm.await { it.forced == 5 }
        assertEquals(5, forced.look.palier)
        assertNotNull(forced.announcement)
        settings.setEclatForced(null)
        assertEquals(0, vm.await { it.forced == null }.look.palier)
    }

    @Test
    fun `niveau affiche dans Reglages`() {
        assertEquals("Pas encore d'éclat · 1 badge", levelLabel(ApplicationProvider.getApplicationContext(), EclatLook(0), 1))
        assertEquals("Éclat 2 · 8 badges", levelLabel(ApplicationProvider.getApplicationContext(), EclatLook(3), 8))
        assertEquals("Éclat 4 · 21 badges", levelLabel(ApplicationProvider.getApplicationContext(), EclatLook(6), 21))
    }

    // ------------------------------------------------------------------ Sauvegarde v4

    @Test
    fun `sauvegarde v4 - prenom et eclat exportes puis reimportes, palier jamais en baisse`() {
        val repo = TaskRepository(env.db, FixedClock(DEMO_DAY), badgeRandom = Random(1))
        runBlocking { repo.createTask("Balai", Schedule.Fixed(DEMO_DAY)) }
        settings.setFirstName("Camille")
        settings.setGreetingSticker(Sticker(StickerShape.DROP, StickerColor.BLUE))
        settings.setHeaderTint(StickerColor.AQUA)
        settings.setFinale(EclatFinale.SUN)
        val sparks = SparkChoice(SparkShape.STICKER, StickerShape.STAR, SparkColor.TASK)
        settings.setSparks(sparks)
        settings.raiseEclatHighest(5)
        val json = runBlocking { repo.exportJson("0.12.0", settings.preferences()) }
        val root = JSONObject(json)
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, root.getInt("formatVersion"))
        assertEquals("Camille", root.getJSONObject("preferences").getString("firstName"))

        val parsed = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data
        assertEquals(
            PreferencesBackup("Camille", true, Sticker(StickerShape.DROP, StickerColor.BLUE), StickerColor.AQUA, 5, finale = EclatFinale.SUN, sparks = sparks),
            parsed.preferences,
        )

        // Un autre téléphone, déjà au palier 6 : le prénom et les choix reviennent, le palier reste 6.
        val otherPrefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("test_eclat_other", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
        val other = UserSettings(otherPrefs)
        other.raiseEclatHighest(6)
        val target = TestEnv()
        try {
            val vm = vms.track(BackupViewModel(target.repository, "0.12.0", preferences = other::preferences, restorePreferences = other::restore))
            vm.readImport { ByteArrayInputStream(json.toByteArray()) }
            runBlocking { withTimeout(5_000) { vm.state.first { it.pendingImport != null } } }
            vm.confirmImport()
            val result = runBlocking { withTimeout(5_000) { vm.state.first { it.importResult != null } } }.importResult
            assertIs<com.idoz.taskmanager.ui.backup.ImportResult.Success>(result)
        } finally {
            target.close()
        }
        assertEquals("Camille", other.firstName.value)
        assertEquals(Sticker(StickerShape.DROP, StickerColor.BLUE), other.greetingSticker.value)
        assertEquals(StickerColor.AQUA, other.headerTint.value)
        assertEquals(EclatFinale.SUN, other.finale.value)
        assertEquals(sparks, other.sparks.value)
        assertEquals(6, other.eclatHighest.value)
        assertEquals(6, other.eclatAnnounced.value, "rien n'est ré-annoncé après un import")
    }

    @Test
    fun `sauvegarde ancienne sans reglages - reglages actuels gardes, palier invalide refuse`() {
        val repo = TaskRepository(env.db, FixedClock(DEMO_DAY), badgeRandom = Random(1))
        val json = runBlocking { repo.exportJson("0.11.0") } // sans réglages
        assertNull(assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data.preferences)
        val bad = JSONObject(json).put("preferences", JSONObject().put("eclat", JSONObject().put("highest", Eclat.MAX_PALIER + 1)))
        assertIs<ImportParse.Invalid>(BackupFormat.parse(bad.toString()))
        val unknown = JSONObject(json).put("preferences", JSONObject().put("eclat", JSONObject().put("headerTint", "VERT")))
        assertIs<ImportParse.Invalid>(BackupFormat.parse(unknown.toString()))
    }

    // ------------------------------------------------------------------ Couleurs (ECL-05)

    private fun lab(c: Color): Triple<Double, Double, Double> {
        fun lin(u: Float) = if (u > 0.04045f) ((u + 0.055) / 1.055).pow(2.4) else u / 12.92
        val r = lin(c.red)
        val g = lin(c.green)
        val b = lin(c.blue)
        val x = (r * 0.4124 + g * 0.3576 + b * 0.1805) / 0.95047
        val y = r * 0.2126 + g * 0.7152 + b * 0.0722
        val z = (r * 0.0193 + g * 0.1192 + b * 0.9505) / 1.08883
        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116
        return Triple(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    private fun deltaE(a: Color, b: Color): Double {
        val (l1, a1, b1) = lab(a)
        val (l2, a2, b2) = lab(b)
        return sqrt((l1 - l2).pow(2) + (a1 - a2).pow(2) + (b1 - b2).pow(2))
    }

    @Test
    fun `ECL-05 pastels satures - 8 couleurs plus distinctes, loin du vert et du rouge`() {
        val saturated = StickerColor.entries.map { it.toColor(saturated = true) }
        val original = StickerColor.entries.map { it.toColor(saturated = false) }
        fun minPair(list: List<Color>) = list.indices.flatMap { i -> (i + 1 until list.size).map { j -> deltaE(list[i], list[j]) } }.min()
        assertTrue(minPair(saturated) >= minPair(original), "les 8 couleurs ne se rapprochent pas")
        assertTrue(minPair(saturated) > 15)
        saturated.forEach {
            assertTrue(deltaE(it, MissedRed) > 25, "loin du rouge « manqué »")
            assertTrue(deltaE(it, DoneGreen) > 25, "loin du vert « fait »")
        }
    }
}
