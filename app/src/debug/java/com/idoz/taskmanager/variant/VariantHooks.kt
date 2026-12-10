package com.idoz.taskmanager.variant

import android.content.Context
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.debugtools.DebugSettings
import com.idoz.taskmanager.notify.NextAlarmSource
import com.idoz.taskmanager.notify.ReminderAlarm
import java.time.LocalDateTime

/**
 * Variante debug : la date de l'app et l'alarme du réveil passent par les réglages du menu
 * « Outils de test » ([DebugSettings]). Réglages par défaut = temps réel, alarme réelle.
 * La version de `src/release` a la même API et renvoie toujours le réel.
 */
object VariantHooks {
    fun clock(context: Context): Clock {
        val settings = DebugSettings(context)
        return Clock { settings.time.now(LocalDateTime.now()).toLocalDate() }
    }

    fun now(context: Context): () -> LocalDateTime {
        val settings = DebugSettings(context)
        return { settings.time.now(LocalDateTime.now()) }
    }

    fun nextAlarm(context: Context, real: NextAlarmSource): NextAlarmSource {
        val settings = DebugSettings(context)
        return NextAlarmSource { settings.time.nextAlarm(LocalDateTime.now(), real.nextAlarm()) }
    }

    /** Le rappel est prévu en heure de l'app ; l'alarme Android est posée à l'instant réel correspondant. */
    fun scheduler(context: Context, real: ReminderAlarm): ReminderAlarm {
        val settings = DebugSettings(context)
        return ReminderAlarm { at -> real.scheduleAt(settings.time.toReal(at)) }
    }
}
