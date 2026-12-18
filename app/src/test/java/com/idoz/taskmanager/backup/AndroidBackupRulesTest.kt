package com.idoz.taskmanager.backup

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.R
import com.idoz.taskmanager.data.UserSettings
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Règles de la sauvegarde Android (0.13.3, K2) : seuls la base et les réglages sont inclus,
 * donc ni l'état du rappel ni les outils de test, avec les mêmes règles pour
 * Android 12 et plus (sauvegarde et transfert) et pour Android 11 et moins.
 */
@RunWith(AndroidJUnit4::class)
class AndroidBackupRulesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Une règle : "include" ou "exclude", domaine, chemin. */
    private data class Rule(val kind: String, val domain: String, val path: String)

    /** Règles par section ("cloud-backup", "device-transfer", ou "full-backup-content"). */
    private fun rules(xml: Int): Map<String, Set<Rule>> {
        val parser: XmlResourceParser = context.resources.getXml(xml)
        val result = mutableMapOf<String, MutableSet<Rule>>()
        var section = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "cloud-backup", "device-transfer", "full-backup-content" -> section = parser.name
                "include", "exclude" -> result.getOrPut(section) { mutableSetOf() } += Rule(
                    parser.name,
                    parser.getAttributeValue(null, "domain"),
                    parser.getAttributeValue(null, "path"),
                )
            }
        }
        return result
    }

    private val expected = setOf(
        Rule("include", "database", "."),
        Rule("include", "sharedpref", "${UserSettings.NAME}.xml"),
    )

    /** Préférences jamais sauvegardées : un include par fichier suffit à les laisser dehors. */
    private val left = listOf("reminder.xml", "debug_tools.xml")

    @Test
    fun `Android 12 et plus - sauvegarde et transfert gardent la base et les reglages`() {
        val rules = rules(R.xml.data_extraction_rules)
        assertEquals(setOf("cloud-backup", "device-transfer"), rules.keys)
        assertEquals(expected, rules.getValue("cloud-backup"))
        assertEquals(expected, rules.getValue("device-transfer"))
        rules.values.flatten().forEach { rule -> assertTrue(rule.path !in left, "$rule") }
    }

    @Test
    fun `Android 11 et moins - memes regles`() {
        assertEquals(expected, rules(R.xml.backup_rules).getValue("full-backup-content"))
    }

    @Test
    fun `la sauvegarde Android reste activee`() {
        val flags = context.applicationInfo.flags
        assertTrue(flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }
}
