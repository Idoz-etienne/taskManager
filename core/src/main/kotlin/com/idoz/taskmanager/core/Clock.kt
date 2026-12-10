package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.ZoneId

/** Source de la date du jour, injectable pour tester les règles sans attendre les vrais jours. */
fun interface Clock {
    fun today(): LocalDate
}

class SystemClock(private val zone: () -> ZoneId = { ZoneId.systemDefault() }) : Clock {
    override fun today(): LocalDate = LocalDate.now(zone())
}

class FixedClock(var date: LocalDate) : Clock {
    override fun today(): LocalDate = date
}
