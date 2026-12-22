package com.idoz.taskmanager

import android.Manifest
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Accorde la permission de notifier (Android 13+) avant le test, comme si l'utilisateur
 * l'avait acceptée : pas de bandeau « Notifications coupées » ni de boîte de dialogue système.
 * Sans effet avant Android 13 (pas de permission à demander).
 *
 * Incrément 12 : remet aussi l'éclat à zéro (réglages conservés d'un test à l'autre sur l'appareil :
 * un palier atteint dans un scénario de badges ne doit pas colorer les scénarios suivants).
 */
class NotificationsAllowed : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            if (Build.VERSION.SDK_INT >= 33) {
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                instrumentation.uiAutomation.grantRuntimePermission(
                    instrumentation.targetContext.packageName,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            }
            val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TaskManagerApp
            app.settings.resetEclat()
            app.settings.setEclatForced(null)
            app.settings.setFinale(com.idoz.taskmanager.core.EclatFinale.STICKERS)
            app.settings.setFinalePlayedOn(null)
            app.settings.setSparks(com.idoz.taskmanager.core.SparkChoice())
            app.settings.setEclatEnabled(true, reached = 0)
            // Inc.14 C4 : réglages des notifications par défaut avant chaque scénario.
            app.settings.setReminderEnabled(true)
            app.settings.setReminderWhen(com.idoz.taskmanager.data.ReminderWhen.MORNING)
            app.settings.setReminderFixed(java.time.LocalTime.of(9, 30))
            app.settings.setShiftNotices(true)
            // F8 : scénarios en clair, quel que soit le mode du téléphone de test.
            app.settings.setAppearance(com.idoz.taskmanager.data.Appearance.LIGHT)
            base.evaluate()
        }
    }
}
