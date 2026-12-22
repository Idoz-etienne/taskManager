package com.idoz.taskmanager

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.MIGRATION_1_2
import com.idoz.taskmanager.data.MIGRATION_2_3
import com.idoz.taskmanager.data.MIGRATION_3_4
import com.idoz.taskmanager.data.MIGRATION_4_5
import com.idoz.taskmanager.data.MIGRATION_5_6
import com.idoz.taskmanager.data.MIGRATION_6_7
import com.idoz.taskmanager.data.MIGRATION_7_8
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Migrations de la base (T-01) : chaque version créée depuis son schéma exporté (app/schemas)
 * doit migrer vers la version courante sans perte de données.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseSchemaTest {

    private val dbName = "schema-test.db"
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private fun createV1WithData() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 1).use { db ->
            // 20802 = 15/12/2026
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, active, created_at) " +
                    "VALUES (1, 'Payer le loyer', 'CIRCLE', 'BLUE', 'ONE_OFF', 20802, 1, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status, done_at) VALUES (1, 1, 20802, 'DONE', 5)")
        }
    }

    @Test
    fun migration_1_2_valide_le_schema_et_garde_les_donnees() {
        createV1WithData()
        helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2).use { db ->
            db.query("SELECT schedule_type, fixed_date, end_date, recurrence, interval_weeks FROM task").use { c ->
                c.moveToFirst()
                assertEquals("FIXED", c.getString(0))
                assertEquals(20802L, c.getLong(1))
                assertEquals(true, c.isNull(2))
                assertEquals("NONE", c.getString(3))
                assertEquals(1, c.getInt(4))
            }
            db.query("SELECT status, done_at, end_date, pinned_date FROM occurrence").use { c ->
                c.moveToFirst()
                assertEquals("DONE", c.getString(0))
                assertEquals(5L, c.getLong(1))
                assertEquals(true, c.isNull(2))
                assertEquals(true, c.isNull(3))
            }
        }
    }

    @Test
    fun migration_2_3_dates_flexibles_et_aucun_decalage() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, active, created_at) VALUES (1, 'Loyer', 'CIRCLE', 'BLUE', 'FIXED', 20802, NULL, " +
                    "'MONTHLY_DATE', 1, 1, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status) VALUES (1, 1, 20802, 'TODO')")
        }
        helper.runMigrationsAndValidate(dbName, 3, true, MIGRATION_2_3).use { db ->
            db.query("SELECT firm, recurrence FROM task").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
                assertEquals("MONTHLY_DATE", c.getString(1))
            }
            db.query("SELECT shifts, status FROM occurrence").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
                assertEquals("TODO", c.getString(1))
            }
        }
    }

    @Test
    fun migration_3_4_domicile_uniquement_et_table_des_absences() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 3).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, firm, active, created_at) VALUES (1, 'Balai', 'CIRCLE', 'BLUE', 'SLOT', 20801, 20807, " +
                    "'WEEKS', 1, 0, 1, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status, end_date, shifts) VALUES (1, 1, 20801, 'TODO', 20807, 0)")
        }
        helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4).use { db ->
            db.query("SELECT away_ok FROM task").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
            db.query("SELECT away_action, origin_date, status, end_date FROM occurrence").use { c ->
                c.moveToFirst()
                assertEquals(true, c.isNull(0))
                assertEquals(true, c.isNull(1))
                assertEquals("TODO", c.getString(2))
                assertEquals(20807L, c.getLong(3))
            }
            db.query("SELECT COUNT(*) FROM absence").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }
    }

    @Test
    fun migration_4_5_taches_sans_categorie_et_table_des_categories() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, firm, away_ok, active, created_at) VALUES (1, 'Balai', 'STAR', 'PEACH', 'FIXED', " +
                    "20802, NULL, 'NONE', 1, 0, 0, 1, 0)",
            )
        }
        helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_4_5).use { db ->
            db.query("SELECT category_id, shape_custom, shape, color FROM task").use { c ->
                c.moveToFirst()
                assertEquals(true, c.isNull(0))
                assertEquals(0, c.getInt(1))
                assertEquals("STAR", c.getString(2))
                assertEquals("PEACH", c.getString(3))
            }
            db.query("SELECT COUNT(*) FROM category").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
            }
        }
    }

    /** Incrément 11 : tables des badges vides, aucune occurrence marquée « Déjà faite ». */
    @Test
    fun migration_5_6_badges_vides_et_occurrences_intactes() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 5).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, firm, away_ok, active, created_at, category_id, shape_custom) VALUES (1, 'Balai', " +
                    "'STAR', 'PEACH', 'FIXED', 20802, NULL, 'NONE', 1, 0, 0, 1, 0, NULL, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status, done_at, shifts) VALUES (1, 1, 20802, 'DONE', 5, 0)")
        }
        helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6).use { db ->
            db.query("SELECT status, done_at, already_done FROM occurrence").use { c ->
                c.moveToFirst()
                assertEquals("DONE", c.getString(0))
                assertEquals(5L, c.getLong(1))
                assertEquals(0, c.getInt(2))
            }
            listOf("badge", "badge_draw").forEach { table ->
                db.query("SELECT COUNT(*) FROM $table").use { c ->
                    c.moveToFirst()
                    assertEquals(0, c.getInt(0))
                }
            }
        }
    }

    /** Incrément 13 (RAT-04) : manquées sans jour de manque, rien de rattrapé. */
    @Test
    fun migration_6_7_rattrapage_vide_et_occurrences_intactes() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 6).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, firm, away_ok, active, created_at, category_id, shape_custom) VALUES (1, 'Balai', " +
                    "'STAR', 'PEACH', 'FIXED', 20802, NULL, 'NONE', 1, 0, 0, 1, 0, NULL, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status, done_at, shifts, already_done) VALUES (1, 1, 20802, 'MISSED', NULL, 0, 0)")
        }
        helper.runMigrationsAndValidate(dbName, 7, true, MIGRATION_6_7).use { db ->
            db.query("SELECT status, missed_on, caught_up FROM occurrence").use { c ->
                c.moveToFirst()
                assertEquals("MISSED", c.getString(0))
                assertTrue(c.isNull(1))
                assertEquals(0, c.getInt(2))
            }
        }
    }

    /** F5 (1.4.0) : tâches existantes actives toute l'année, sans pause. */
    @Test
    fun migration_7_8_saison_et_pause_vides() {
        context.deleteDatabase(dbName)
        helper.createDatabase(dbName, 7).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, end_date, recurrence, " +
                    "interval_weeks, firm, away_ok, active, created_at, category_id, shape_custom) VALUES (1, 'Balai', " +
                    "'STAR', 'PEACH', 'FIXED', 20802, NULL, 'WEEKS', 1, 0, 0, 1, 0, NULL, 0)",
            )
        }
        helper.runMigrationsAndValidate(dbName, 8, true, MIGRATION_7_8).use { db ->
            db.query("SELECT name, season_months, resume_on FROM task").use { c ->
                c.moveToFirst()
                assertEquals("Balai", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertTrue(c.isNull(2))
            }
        }
    }

    @Test
    fun une_base_v1_migree_s_utilise_normalement_dans_l_application() {
        createV1WithData()
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()
        try {
            val repo = TaskRepository(room, FixedClock(LocalDate.of(2026, 12, 15)))
            runBlocking {
                val task = repo.observeTasks().first().single()
                assertEquals("Payer le loyer", task.name)
                assertEquals(Schedule.Fixed(LocalDate.of(2026, 12, 15)), task.schedule)
                val occ = repo.observeBetween(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15)).first().single()
                assertEquals(OccurrenceStatus.DONE, occ.status)
                assertFalse(occ.isSlot)
                assertNull(occ.pinnedDate)
            }
        } finally {
            room.close()
            context.deleteDatabase(dbName)
        }
    }
}
