package com.idoz.taskmanager.data

import com.idoz.taskmanager.core.CategoryRules
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Format d'export JSON (US-34), non chiffré et lisible. Toute évolution incompatible
 * incrémente [FORMAT_VERSION] ; l'import (US-35) devra accepter les versions antérieures.
 *
 * Incrément 3 : clés `firm` (tâche) et `shifts` (occurrence) ajoutées, absentes = false / 0.
 * Incrément 5 : clés `absences` (racine), `awayOk` (tâche), `awayAction` et `origin`
 * (occurrence : décision de conflit d'absence et état d'origine) ; absentes = aucune absence.
 * Incrément 6 : lecture ([parse]) pour l'import (US-35). Format inchangé (version 1).
 * Incrément 8 : clés `categories` (racine), `categoryId` et `shapeCustom` (tâche) ; absentes =
 * aucune catégorie. Version 2 depuis la 0.8.1 (décision du 17 déc.) : une app plus ancienne refuse
 * ce fichier au lieu d'ignorer les catégories ; les exports en version 1 restent importables.
 * Incrément 11 : clé `badges` (racine : date de début d'Hokori, badges gagnés, tirages des
 * surprises) et `alreadyDone` (occurrence) ; version 3 (même règle : une app plus ancienne
 * refuse le fichier). Une sauvegarde sans badges s'importe : ils sont recalculés.
 * Incrément 12 : clé `preferences` (racine : prénom, interrupteur de l'éclat, gommette de l'accueil,
 * teinte de l'en-tête, palier d'éclat le plus haut atteint) ; version 4 (même règle). Une
 * sauvegarde sans `preferences` s'importe : les réglages actuels sont gardés.
 * Incrément 13 : clé `background` dans `preferences.eclat` (fond du bas de l'accueil, ECL-11) ;
 * version 5 (même règle). Absente (version 4) = collines.
 * Incrément 13 (0.13.2) : `missedOn` et `caughtUp` (occurrence, rattrapage RAT-04) ; version 6
 * (même règle). Absents = rien de rattrapé, jour de manque déduit.
 * F5 (1.4.0) : `seasonMonths` (masque des mois, 0 = toute l'année) et `resumeOn` (tâche, pause) ;
 * version 7 (même règle). Absents = toute l'année, sans pause.
 * Éclat, palier 7 (1.10.0) : `highest` peut dépasser 6 ; version 8 (même règle).
 * Éclat, palier 8 (1.12.0) : `finale` dans `preferences.eclat` ; version 9 (même règle). Absente = pluie
 * de gommettes.
 * Éclat, palier 11 (1.13.0) : `sparks` dans `preferences.eclat` ; version 10 (même règle). Absent =
 * étoile dorée.
 * Éclat, paliers 14 et 15 (1.14.0) : `highest` peut aller jusqu'à 15 ; version 11 (même règle).
 */
object BackupFormat {
    const val FORMAT = "hokori-export"
    const val FORMAT_VERSION = 11

    fun fileName(date: java.time.LocalDate) = "hokori-sauvegarde-$date.json"

    fun export(
        tasks: List<TaskEntity>,
        occurrences: List<OccurrenceEntity>,
        absences: List<AbsenceEntity> = emptyList(),
        categories: List<CategoryEntity> = emptyList(),
        badges: BadgeBackup? = null,
        preferences: PreferencesBackup? = null,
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
        root.put("absences", JSONArray(absences.map { it.toJson() }))
        root.put("categories", JSONArray(categories.map { it.toJson() }))
        if (badges != null) root.put("badges", badges.toJson())
        if (preferences != null) root.put("preferences", preferences.toJson())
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
        put("awayOk", awayOk)
        put("active", active)
        put("createdAt", Instant.ofEpochMilli(createdAt).toString())
        put("categoryId", categoryId ?: JSONObject.NULL)
        put("shapeCustom", shapeCustom)
        put("seasonMonths", seasonMonths)
        put("resumeOn", date(resumeOn))
    }

    private fun BadgeBackup.toJson() = JSONObject().apply {
        put("startDate", startDate?.toString() ?: JSONObject.NULL)
        put(
            "earned",
            JSONArray(
                earned.map { JSONObject().put("code", it.code).put("year", it.year).put("earnedOn", date(it.earnedOn)) },
            ),
        )
        put(
            "draws",
            JSONArray(
                draws.map { JSONObject().put("year", it.year).put("code", it.code).put("position", it.position).put("active", it.active) },
            ),
        )
    }

    private fun PreferencesBackup.toJson() = JSONObject().apply {
        put("firstName", firstName)
        put(
            "eclat",
            JSONObject().apply {
                put("enabled", eclatEnabled)
                put("sticker", JSONObject().put("shape", greetingSticker.shape.name).put("color", greetingSticker.color.name))
                put("headerTint", headerTint.name)
                put("highest", eclatHighest)
                put("background", background.name)
                put("finale", finale.name)
                put(
                    "sparks",
                    JSONObject().put("shape", sparks.shape.name).put("sticker", sparks.sticker.name).put("color", sparks.color.name),
                )
            },
        )
    }

    private fun CategoryEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("shape", shape)
        put("createdAt", Instant.ofEpochMilli(createdAt).toString())
    }

    private fun AbsenceEntity.toJson() = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("start", date(startDate))
        put("end", date(endDate))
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
        // Adaptation à une absence (incrément 5) : décision de conflit et état d'origine.
        put("awayAction", awayAction ?: JSONObject.NULL)
        if (awayAction != null) {
            put(
                "origin",
                JSONObject().apply {
                    put("start", date(originDate))
                    put("end", date(originEnd ?: originDate))
                    put("pinned", date(originPinned))
                    put("shifts", originShifts ?: 0)
                },
            )
        }
        put("doneAt", doneAt?.let { Instant.ofEpochMilli(it).toString() } ?: JSONObject.NULL)
        put("alreadyDone", alreadyDone)
        put("missedOn", date(missedOn))
        put("caughtUp", caughtUp)
    }

    // ------------------------------------------------------------------ Import (US-35)

    /**
     * Lit un export. Toute anomalie (JSON invalide, autre format, version plus récente,
     * valeur inconnue, occurrence sans tâche…) donne [ImportParse.Invalid] : rien n'est importé.
     * Les clés ajoutées après la 1ʳᵉ version (firm, shifts, awayOk, absences…) sont facultatives.
     */
    fun parse(text: String): ImportParse = try {
        ImportParse.Valid(read(text))
    } catch (e: InvalidBackup) {
        ImportParse.Invalid(e.message ?: "fichier invalide")
    } catch (e: org.json.JSONException) {
        ImportParse.Invalid("ce n'est pas un fichier JSON lisible")
    }

    private class InvalidBackup(message: String) : Exception(message)

    private fun invalid(message: String): Nothing = throw InvalidBackup(message)

    private val SCHEDULE_TYPES = setOf("FIXED", "SLOT", "ONE_OFF")
    private val RECURRENCES = setOf("NONE", "WEEKS", "MONTHLY_DATE", "MONTHLY_WEEKDAY")
    private val STATUSES = com.idoz.taskmanager.core.OccurrenceStatus.entries.map { it.name }.toSet()
    private val AWAY_ACTIONS = setOf(AWAY_PENDING, AWAY_CANCELLED, AWAY_REDUCED, "BEFORE", "AFTER", "CANCEL", "MISS")
    private val SHAPES = com.idoz.taskmanager.core.StickerShape.entries.map { it.name }.toSet()
    private val COLORS = com.idoz.taskmanager.core.StickerColor.entries.map { it.name }.toSet()
    private val SPARK_SHAPES = com.idoz.taskmanager.core.SparkShape.entries.map { it.name }.toSet()
    private val SPARK_COLORS = com.idoz.taskmanager.core.SparkColor.entries.map { it.name }.toSet()
    private val FINALES = com.idoz.taskmanager.core.EclatFinale.entries.map { it.name }.toSet()
    private val BACKGROUNDS = com.idoz.taskmanager.core.EclatBackground.entries.map { it.name }.toSet()

    private fun read(text: String): BackupData {
        val root = JSONObject(text)
        if (root.optString("format") != FORMAT) invalid("ce fichier n'est pas une sauvegarde Hokori")
        val version = root.optInt("formatVersion", -1)
        if (version < 1) invalid("version de format absente")
        if (version > FORMAT_VERSION) invalid("sauvegarde d'une version plus récente de l'app : mettez Hokori à jour")

        val categories = array(root, "categories", required = false).map { readCategory(it) }
        if (categories.map { it.id }.toSet().size != categories.size) invalid("catégories en double")
        if (categories.map { CategoryRules.key(it.name) }.toSet().size != categories.size) invalid("noms de catégorie en double")
        val categoryIds = categories.map { it.id }.toSet()
        val tasks = array(root, "tasks", required = true).map { readTask(it) }
        tasks.firstOrNull { it.categoryId != null && it.categoryId !in categoryIds }
            ?.let { invalid("tâche ${it.id} : catégorie inconnue") }
        val taskIds = tasks.map { it.id }.toSet()
        if (taskIds.size != tasks.size) invalid("tâches en double")
        val slotTasks = tasks.filter { it.scheduleType == TYPE_SLOT }.map { it.id }.toSet()
        val occurrences = array(root, "occurrences", required = true).map { readOccurrence(it, slotTasks) }
        if (occurrences.map { it.id }.toSet().size != occurrences.size) invalid("occurrences en double")
        occurrences.firstOrNull { it.taskId !in taskIds }?.let { invalid("occurrence ${it.id} sans tâche") }
        val absences = array(root, "absences", required = false).map { readAbsence(it) }
        if (absences.map { it.id }.toSet().size != absences.size) invalid("absences en double")
        val badges = root.optJSONObject("badges")?.let { readBadges(it) }
        val preferences = root.optJSONObject("preferences")?.let { readPreferences(it) }
        return BackupData(
            badges = badges,
            preferences = preferences,
            tasks = tasks,
            occurrences = occurrences,
            absences = absences,
            categories = categories,
            exportedAt = root.optString("exportedAt").takeIf { it.isNotEmpty() },
            appVersion = root.optString("appVersion").takeIf { it.isNotEmpty() },
        )
    }

    private fun array(root: JSONObject, key: String, required: Boolean): List<JSONObject> {
        if (!root.has(key)) return if (required) invalid("clé « $key » absente") else emptyList()
        val a = root.optJSONArray(key) ?: invalid("clé « $key » invalide")
        return (0 until a.length()).map { a.optJSONObject(it) ?: invalid("élément de « $key » invalide") }
    }

    private fun JSONObject.id(): Long {
        val v = opt("id")
        if (v !is Number || v.toLong() <= 0) invalid("identifiant invalide")
        return v.toLong()
    }

    private fun JSONObject.day(key: String, required: Boolean = true): Long? {
        if (!has(key) || isNull(key)) return if (required) invalid("date « $key » absente") else null
        return try {
            java.time.LocalDate.parse(getString(key)).toEpochDay()
        } catch (e: java.time.format.DateTimeParseException) {
            invalid("date « $key » invalide")
        }
    }

    private fun JSONObject.instant(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return try {
            Instant.parse(getString(key)).toEpochMilli()
        } catch (e: java.time.format.DateTimeParseException) {
            invalid("horodatage « $key » invalide")
        }
    }

    private fun JSONObject.oneOf(key: String, allowed: Set<String>, default: String? = null): String {
        val v = if (has(key) && !isNull(key)) getString(key) else default ?: invalid("« $key » absent")
        if (v !in allowed) invalid("valeur « $v » inconnue pour « $key »")
        return v
    }

    private fun readTask(o: JSONObject): TaskEntity {
        val name = o.optString("name").trim()
        if (name.isEmpty() || name.length > com.idoz.taskmanager.core.TaskRules.MAX_NAME_LENGTH) invalid("nom de tâche invalide")
        val sticker = o.optJSONObject("sticker") ?: invalid("gommette absente")
        val type = o.oneOf("type", SCHEDULE_TYPES).let { if (it == "ONE_OFF") TYPE_FIXED else it }
        val start = o.day("start")!!
        val end = o.day("end", required = false)
        if (type == TYPE_SLOT && (end == null || end < start)) invalid("créneau invalide")
        val weeks = o.optInt("intervalWeeks", 1)
        if (weeks !in 1..com.idoz.taskmanager.core.TaskRules.MAX_WEEKS) invalid("intervalle invalide")
        return TaskEntity(
            id = o.id(),
            name = name,
            shape = sticker.oneOf("shape", SHAPES),
            color = sticker.oneOf("color", COLORS),
            scheduleType = type,
            startDate = start,
            endDate = if (type == TYPE_SLOT) end else null,
            recurrence = o.oneOf("recurrence", RECURRENCES, default = "NONE"),
            intervalWeeks = weeks,
            firm = o.optBoolean("firm", false) && type == TYPE_FIXED,
            awayOk = o.optBoolean("awayOk", false),
            active = o.optBoolean("active", true),
            createdAt = o.instant("createdAt") ?: 0L,
            categoryId = if (o.has("categoryId") && !o.isNull("categoryId")) o.getLong("categoryId") else null,
            shapeCustom = o.optBoolean("shapeCustom", false) && o.has("categoryId") && !o.isNull("categoryId"),
            // Version 7 (F5) : saison et pause ; absentes = toute l'année, sans pause.
            seasonMonths = o.optInt("seasonMonths", 0).takeIf { it in 0 until (1 shl 12) } ?: invalid("saison invalide"),
            resumeOn = o.day("resumeOn", required = false),
        )
    }

    private fun readCategory(o: JSONObject): CategoryEntity {
        val name = CategoryRules.normalizeName(o.optString("name"))
        if (name.isEmpty() || name.length > CategoryRules.MAX_NAME_LENGTH) invalid("nom de catégorie invalide")
        return CategoryEntity(id = o.id(), name = name, shape = o.oneOf("shape", SHAPES), createdAt = o.instant("createdAt") ?: 0L)
    }

    /** [slotTasks] : tâches sur créneau, seules à avoir une fin d'occurrence stockée. */
    private fun readOccurrence(o: JSONObject, slotTasks: Set<Long>): OccurrenceEntity {
        val taskId = o.optLong("taskId", -1)
        val slot = taskId in slotTasks
        val start = o.day("start")!!
        val end = o.day("end", required = false) ?: start
        if (end < start) invalid("occurrence ${o.id()} : fin avant début")
        val shifts = o.optInt("shifts", 0)
        if (shifts !in 0..10) invalid("décalages invalides")
        val action = if (o.has("awayAction") && !o.isNull("awayAction")) o.oneOf("awayAction", AWAY_ACTIONS) else null
        val origin = if (action != null) o.optJSONObject("origin") else null
        val status = o.oneOf("status", STATUSES)
        return OccurrenceEntity(
            id = o.id(),
            taskId = taskId,
            date = start,
            status = status,
            doneAt = o.instant("doneAt"),
            // Date fixe : pas de fin stockée (fin = début à l'export).
            endDate = if (slot) end else null,
            pinnedDate = o.day("pinned", required = false),
            shifts = shifts,
            awayAction = action,
            originDate = origin?.day("start", required = false),
            originEnd = if (slot) origin?.day("end", required = false) else null,
            originPinned = origin?.day("pinned", required = false),
            originShifts = origin?.optInt("shifts", 0),
            alreadyDone = o.optBoolean("alreadyDone", false) && status == "DONE",
            missedOn = if (status == "MISSED") o.day("missedOn", required = false) else null,
            caughtUp = o.optBoolean("caughtUp", false) && status == "DONE",
        )
    }

    /** Badges (incrément 11) : codes du catalogue seulement, sans doublon. */
    private fun readBadges(o: JSONObject): BadgeBackup {
        val earned = array(o, "earned", required = false).map {
            val code = it.optString("code")
            if (com.idoz.taskmanager.core.BadgeCatalog.find(code) == null) invalid("badge « $code » inconnu")
            val year = it.optInt("year", -1)
            if (year < 0) invalid("année de badge invalide")
            BadgeEntity(code, year, it.day("earnedOn")!!, seen = true)
        }
        if (earned.map { it.code to it.year }.toSet().size != earned.size) invalid("badges en double")
        val draws = array(o, "draws", required = false).map {
            val code = it.optString("code")
            if (com.idoz.taskmanager.core.BadgeCatalog.find(code)?.family != com.idoz.taskmanager.core.BadgeFamily.SURPRISE) {
                invalid("surprise « $code » inconnue")
            }
            BadgeDrawEntity(it.optInt("year", 0), code, it.optInt("position", 0), it.optBoolean("active", true))
        }
        if (draws.map { it.year to it.code }.toSet().size != draws.size) invalid("tirages en double")
        val start = o.day("startDate", required = false)?.toDate()
        return BadgeBackup(earned, draws, start)
    }

    /** Réglages (incrément 12) : valeurs inconnues refusées, clés absentes = valeurs par défaut. */
    private fun readPreferences(o: JSONObject): PreferencesBackup {
        val eclat = o.optJSONObject("eclat") ?: JSONObject()
        val sticker = eclat.optJSONObject("sticker")
        val highest = eclat.optInt("highest", 0)
        if (highest !in 0..com.idoz.taskmanager.core.Eclat.MAX_PALIER) invalid("palier d'éclat invalide")
        return PreferencesBackup(
            firstName = UserSettings.normalizeFirstName(o.optString("firstName")),
            eclatEnabled = eclat.optBoolean("enabled", true),
            greetingSticker = if (sticker == null) {
                UserSettings.DEFAULT_STICKER
            } else {
                com.idoz.taskmanager.core.Sticker(
                    com.idoz.taskmanager.core.StickerShape.valueOf(sticker.oneOf("shape", SHAPES)),
                    com.idoz.taskmanager.core.StickerColor.valueOf(sticker.oneOf("color", COLORS)),
                )
            },
            headerTint = com.idoz.taskmanager.core.StickerColor.valueOf(
                eclat.oneOf("headerTint", COLORS, default = UserSettings.DEFAULT_TINT.name),
            ),
            eclatHighest = highest,
            background = com.idoz.taskmanager.core.EclatBackground.valueOf(
                eclat.oneOf("background", BACKGROUNDS, default = com.idoz.taskmanager.core.EclatBackground.HILLS.name),
            ),
            finale = com.idoz.taskmanager.core.EclatFinale.valueOf(
                eclat.oneOf("finale", FINALES, default = com.idoz.taskmanager.core.EclatFinale.STICKERS.name),
            ),
            sparks = (eclat.optJSONObject("sparks") ?: JSONObject()).let { s ->
                val default = com.idoz.taskmanager.core.SparkChoice()
                com.idoz.taskmanager.core.SparkChoice(
                    shape = com.idoz.taskmanager.core.SparkShape.valueOf(s.oneOf("shape", SPARK_SHAPES, default = default.shape.name)),
                    sticker = com.idoz.taskmanager.core.StickerShape.valueOf(s.oneOf("sticker", SHAPES, default = default.sticker.name)),
                    color = com.idoz.taskmanager.core.SparkColor.valueOf(s.oneOf("color", SPARK_COLORS, default = default.color.name)),
                )
            },
        )
    }

    private fun readAbsence(o: JSONObject): AbsenceEntity {
        val start = o.day("start")!!
        val end = o.day("end")!!
        if (end < start) invalid("absence : fin avant début")
        val name = o.optString("name").trim().ifEmpty { "Absence" }
        return AbsenceEntity(id = o.id(), name = name, startDate = start, endDate = end, createdAt = o.instant("createdAt") ?: 0L)
    }
}

/** Contenu d'un export lu par [BackupFormat.parse]. */
data class BackupData(
    val tasks: List<TaskEntity>,
    val occurrences: List<OccurrenceEntity>,
    val absences: List<AbsenceEntity>,
    val categories: List<CategoryEntity> = emptyList(),
    /** Badges (incrément 11) ; null pour une sauvegarde plus ancienne (recalculés à l'import). */
    val badges: BadgeBackup? = null,
    /** Réglages (incrément 12) ; null pour une sauvegarde plus ancienne (réglages actuels gardés). */
    val preferences: PreferencesBackup? = null,
    val exportedAt: String? = null,
    val appVersion: String? = null,
) {
    /** Tâches actives (celles qu'on voit dans « Mes tâches »). */
    val activeTasks: Int get() = tasks.count { it.active }
}

sealed interface ImportParse {
    data class Valid(val data: BackupData) : ImportParse
    data class Invalid(val reason: String) : ImportParse
}

/**
 * Badges d'une sauvegarde (incrément 11). [startDate] : date de début d'Hokori (création de la
 * plus ancienne tâche), exportée pour information ; elle se recalcule depuis les tâches.
 */
data class BadgeBackup(
    val earned: List<BadgeEntity>,
    val draws: List<BadgeDrawEntity>,
    val startDate: java.time.LocalDate? = null,
)
