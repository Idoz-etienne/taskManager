package com.idoz.taskmanager.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.ViewModels
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.ui.backup.BackupViewModel
import com.idoz.taskmanager.ui.backup.ExportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Export (US-34) : nom de fichier proposé, écriture, échec signalé. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BackupViewModelTest {

    private val env = TestEnv()
    private val vms = ViewModels()
    private lateinit var vm: BackupViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = vms.track(BackupViewModel(env.repository, "0.2.0"))
    }

    @After fun tearDown() {
        vms.close(env)
    }

    private fun awaitResult() = runBlocking { withTimeout(5_000) { vm.state.first { it.result != null } }.result }

    @Test
    fun `nom de fichier date du jour`() {
        assertEquals("hokori-sauvegarde-2026-12-15.json", vm.suggestedFileName())
    }

    @Test
    fun `export ecrit le JSON dans le fichier choisi`() {
        runBlocking { env.repository.createTask("Payer le loyer", Schedule.Fixed(DEMO_DAY)) }
        val out = ByteArrayOutputStream()
        vm.export { out }
        assertEquals(ExportResult.Success, awaitResult())
        val json = JSONObject(out.toString(Charsets.UTF_8.name()))
        assertEquals("Payer le loyer", json.getJSONArray("tasks").getJSONObject(0).getString("name"))
    }

    @Test
    fun `fichier inaccessible - echec signale`() {
        vm.export { null }
        assertTrue(awaitResult() is ExportResult.Failure)
    }
}
