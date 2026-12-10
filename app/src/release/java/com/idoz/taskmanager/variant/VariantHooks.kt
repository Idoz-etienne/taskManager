package com.idoz.taskmanager.variant

import android.content.Context
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.SystemClock
import com.idoz.taskmanager.notify.NextAlarmSource
import com.idoz.taskmanager.notify.ReminderAlarm
import java.time.LocalDateTime

/**
 * Variante release : temps réel, alarme réelle, sans aucun outil de test.
 * Même API que la version de `src/debug`, qui branche le menu de test.
 */
@Suppress("UNUSED_PARAMETER")
object VariantHooks {
    fun clock(context: Context): Clock = SystemClock()
    fun now(context: Context): () -> LocalDateTime = LocalDateTime::now
    fun nextAlarm(context: Context, real: NextAlarmSource): NextAlarmSource = real
    fun scheduler(context: Context, real: ReminderAlarm): ReminderAlarm = real
}
