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
            base.evaluate()
        }
    }
}
