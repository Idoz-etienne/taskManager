package com.idoz.taskmanager

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.idoz.taskmanager.data.AppDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

/**
 * Vérifie que la base réelle correspond au schéma exporté (app/schemas). À chaque nouvelle
 * version, ajouter ici un test `runMigrationsAndValidate(version)` avec des données existantes.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseSchemaTest {

    private val dbName = "schema-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun la_version_1_creee_depuis_le_schema_exporte_s_ouvre_avec_room_et_garde_ses_donnees() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO task (id, name, shape, color, schedule_type, fixed_date, active, created_at) " +
                    "VALUES (1, 'Payer le loyer', 'CIRCLE', 'BLUE', 'ONE_OFF', 20802, 1, 0)",
            )
            db.execSQL("INSERT INTO occurrence (id, task_id, date, status, done_at) VALUES (1, 1, 20802, 'TODO', NULL)")
        }
        helper.runMigrationsAndValidate(dbName, 1, true).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName).build()
        try {
            room.openHelper.readableDatabase.query("SELECT name FROM task").use { c ->
                c.moveToFirst()
                assertEquals("Payer le loyer", c.getString(0))
            }
        } finally {
            room.close()
        }
    }
}
