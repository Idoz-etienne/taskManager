package com.idoz.taskmanager.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Format d'export JSON (US-34), non chiffré et lisible. Toute évolution incompatible
 * incrémente [FORMAT_VERSION] ; l'import (US-35) devra accepter les versions antérieures.
 *
 * Incrément 3 : clés `firm` (tâche) et `shifts` (occurrence) ajoutées, absentes = false / 0.
 * Absences et décisions de conflit n'existent pas encore (incrément 5) : elles s'ajouteront
 * dans de nouvelles clés, sans changer les clés actuelles.
 */
object BackupFormat {
    const val FORMAT = "hokori-export"
    const val FORMAT_VERSION = 1

    fun fileName(date: java.time.LocalDate) = "hokori-sauvegarde-$date.json"

    fun export(
        tasks: List<TaskEntity>,
        occurrences: List<OccurrenceEntity>,
        exportedAt: Long,
        appVersion: String,
    ): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("formatVersion", FORMAT_VERSION)
        root.put("appVersion", appVersion)
        root.put("exportedAt", Instant.ofEpochMilli(exportedAt).toString())
        root.put("tasks", JSONArray(tasks.map { it.toJson() }))
        root.put("occurrences", JSONArray(occurrences.map { it.toJson() }))
        return root.toString(2)
    }

    private fun date(day: Long?): Any = day?.toDate()?.toString() ?: JSONObject.NULL

    private fun TaskEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("sticker", JSONObject().put("shape", shape).put("color", color))
        put("type", scheduleType)
        put("start", date(startDate))
        put("end", date(endDate))
        put("recurrence", recurrence)
        put("intervalWeeks", intervalWeeks)
        put("firm", firm)
        put("active", active)
        put("createdAt", Instant.ofEpochMilli(createdAt).toString())
    }

    private fun OccurrenceEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("start", date(date))
        put("end", date(endDate ?: date))
        put("pinned", date(pinnedDate))
        put("status", status)
        put("shifts", shifts)
        put("doneAt", doneAt?.let { Instant.ofEpochMilli(it).toString() } ?: JSONObject.NULL)
    }
}
