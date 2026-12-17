package com.idoz.taskmanager.data

import com.idoz.taskmanager.core.ReturnGreeting

/** Dernier retour d'absence vu à l'accueil (inc.10 : salué à la 1re ouverture après l'absence). */
interface ReturnGreetingStore {
    fun read(): ReturnGreeting?
    fun write(record: ReturnGreeting)
}

/** Version en mémoire (tests, et défaut du ViewModel). */
class InMemoryReturnGreetingStore(private var record: ReturnGreeting? = null) : ReturnGreetingStore {
    override fun read(): ReturnGreeting? = record
    override fun write(record: ReturnGreeting) {
        this.record = record
    }
}
