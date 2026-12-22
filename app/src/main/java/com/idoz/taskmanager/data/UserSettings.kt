package com.idoz.taskmanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.idoz.taskmanager.core.Eclat
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.ReturnGreeting
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.SparkShape
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import java.time.LocalDate
import java.time.LocalTime
import com.idoz.taskmanager.core.AppDay
import com.idoz.taskmanager.core.DayMoment
import com.idoz.taskmanager.core.ReminderMode

/**
 * Réglages de l'utilisateur : prénom de l'accueil (US-17), légende des absences masquée
 * (incrément 7), dernier retour d'absence salué (incrément 10), éclat et personnalisations
 * (incrément 12). Prénom et éclat sont exportés dans la sauvegarde ([preferences], [restore]).
 */
class UserSettings(private val prefs: SharedPreferences) : ReturnGreetingStore {

    constructor(context: Context) : this(context.getSharedPreferences(NAME, Context.MODE_PRIVATE))

    private val _firstName = MutableStateFlow(prefs.getString(KEY_FIRST_NAME, "").orEmpty())

    /** Prénom affiché dans « Bonjour …, » ; vide = « Bonjour, ». */
    val firstName: StateFlow<String> = _firstName.asStateFlow()

    fun setFirstName(value: String) {
        val clean = normalizeFirstName(value)
        prefs.edit().putString(KEY_FIRST_NAME, clean).apply()
        _firstName.value = clean
    }

    private val _absenceLegendHidden = MutableStateFlow(prefs.getBoolean(KEY_LEGEND_HIDDEN, false))

    /** Légende des absences de l'accueil masquée (incrément 7), mémorisé. */
    val absenceLegendHidden: StateFlow<Boolean> = _absenceLegendHidden.asStateFlow()

    fun setAbsenceLegendHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_LEGEND_HIDDEN, hidden).apply()
        _absenceLegendHidden.value = hidden
    }

    // ------------------------------------------------------------ Éclat (incrément 12)

    private val _eclatEnabled = MutableStateFlow(prefs.getBoolean(KEY_ECLAT_ON, true))

    /** Interrupteur « Éclat » des Réglages (ECL-09), allumé par défaut. */
    val eclatEnabled: StateFlow<Boolean> = _eclatEnabled.asStateFlow()

    private val _greetingSticker = MutableStateFlow(readSticker())

    /** Gommette devant « Bonjour » (ECL-02, ECL-06) ; par défaut rond rose, comme le logo. */
    val greetingSticker: StateFlow<Sticker> = _greetingSticker.asStateFlow()

    private val _headerTint = MutableStateFlow(readColor(KEY_HEADER_TINT, DEFAULT_TINT))

    /** Teinte de la bande d'en-tête (ECL-03, ECL-07) ; par défaut lavande. */
    val headerTint: StateFlow<StickerColor> = _headerTint.asStateFlow()

    private val _background = MutableStateFlow(
        prefs.getString(KEY_BACKGROUND, null)?.let { n -> EclatBackground.entries.firstOrNull { it.name == n } } ?: EclatBackground.HILLS,
    )

    /** Fond du bas de l'accueil (ECL-11, incrément 13) ; par défaut les collines. */
    val background: StateFlow<EclatBackground> = _background.asStateFlow()

    fun setBackground(value: EclatBackground) {
        prefs.edit().putString(KEY_BACKGROUND, value.name).apply()
        _background.value = value
    }

    private val _finale = MutableStateFlow(
        prefs.getString(KEY_FINALE, null)?.let { n -> EclatFinale.entries.firstOrNull { it.name == n } } ?: EclatFinale.STICKERS,
    )

    /** Animation de fin de journée (palier 8) ; par défaut la pluie de gommettes. */
    val finale: StateFlow<EclatFinale> = _finale.asStateFlow()

    /** Un nouveau choix se voit tout de suite : l'animation du jour peut être rejouée. */
    fun setFinale(value: EclatFinale) {
        if (value == _finale.value) return
        prefs.edit().putString(KEY_FINALE, value.name).apply()
        _finale.value = value
        setFinalePlayedOn(null)
    }

    private val _sparks = MutableStateFlow(
        SparkChoice(
            shape = prefs.getString(KEY_SPARK_SHAPE, null)?.let { n -> SparkShape.entries.firstOrNull { it.name == n } } ?: SparkShape.STAR,
            sticker = prefs.getString(KEY_SPARK_STICKER, null)?.let { n -> StickerShape.entries.firstOrNull { it.name == n } } ?: StickerShape.HEART,
            color = prefs.getString(KEY_SPARK_COLOR, null)?.let { n -> SparkColor.entries.firstOrNull { it.name == n } } ?: SparkColor.GOLD,
        ),
    )

    /** Étincelles de la coche (palier 11) ; par défaut étoile dorée. */
    val sparks: StateFlow<SparkChoice> = _sparks.asStateFlow()

    fun setSparks(value: SparkChoice) {
        prefs.edit()
            .putString(KEY_SPARK_SHAPE, value.shape.name)
            .putString(KEY_SPARK_STICKER, value.sticker.name)
            .putString(KEY_SPARK_COLOR, value.color.name)
            .apply()
        _sparks.value = value
    }

    private val _finalePlayedOn = MutableStateFlow(
        if (prefs.contains(KEY_FINALE_DAY)) LocalDate.ofEpochDay(prefs.getLong(KEY_FINALE_DAY, 0)) else null,
    )

    /** Dernier jour où l'animation de fin de journée a été jouée (une fois par jour). */
    val finalePlayedOn: StateFlow<LocalDate?> = _finalePlayedOn.asStateFlow()

    fun setFinalePlayedOn(day: LocalDate?) {
        prefs.edit().apply { if (day == null) remove(KEY_FINALE_DAY) else putLong(KEY_FINALE_DAY, day.toEpochDay()) }.apply()
        _finalePlayedOn.value = day
    }

    private val _eclatHighest = MutableStateFlow(prefs.getInt(KEY_ECLAT_HIGHEST, 0))

    /** Palier le plus haut atteint (ECL-01) : le palier ne redescend jamais. */
    val eclatHighest: StateFlow<Int> = _eclatHighest.asStateFlow()

    private val _eclatAnnounced = MutableStateFlow(prefs.getInt(KEY_ECLAT_ANNOUNCED, 0))

    /** Dernier palier annoncé (ECL-08). */
    val eclatAnnounced: StateFlow<Int> = _eclatAnnounced.asStateFlow()

    private val _eclatAnimated = MutableStateFlow(prefs.getInt(KEY_ECLAT_ANIMATED, 0))

    /** Dernier palier dont l'arrivée a été animée sur l'accueil. */
    val eclatAnimated: StateFlow<Int> = _eclatAnimated.asStateFlow()

    private val _eclatForced = MutableStateFlow(prefs.getInt(KEY_ECLAT_FORCED, -1).takeIf { it >= 0 })

    /** Palier forcé par les outils de test (APK debug seulement ; jamais écrit en release). */
    val eclatForced: StateFlow<Int?> = _eclatForced.asStateFlow()

    /**
     * Allume ou éteint l'éclat. Au rallumage, rien n'est annoncé ni animé après coup : le palier
     * atteint ([reached]) est noté comme vu.
     */
    fun setEclatEnabled(enabled: Boolean, reached: Int = _eclatHighest.value) {
        prefs.edit().putBoolean(KEY_ECLAT_ON, enabled).apply()
        _eclatEnabled.value = enabled
        if (enabled) {
            setEclatAnnounced(maxOf(_eclatAnnounced.value, reached))
            setEclatAnimated(maxOf(_eclatAnimated.value, reached))
        }
    }

    fun setGreetingSticker(sticker: Sticker) {
        prefs.edit().putString(KEY_STICKER_SHAPE, sticker.shape.name).putString(KEY_STICKER_COLOR, sticker.color.name).apply()
        _greetingSticker.value = sticker
    }

    fun setHeaderTint(color: StickerColor) {
        prefs.edit().putString(KEY_HEADER_TINT, color.name).apply()
        _headerTint.value = color
    }

    /** Retient un palier atteint ; jamais en dessous du plus haut déjà retenu. */
    fun raiseEclatHighest(palier: Int) {
        val value = maxOf(_eclatHighest.value, palier.coerceIn(0, Eclat.MAX_PALIER))
        if (value == _eclatHighest.value) return
        prefs.edit().putInt(KEY_ECLAT_HIGHEST, value).apply()
        _eclatHighest.value = value
    }

    fun setEclatAnnounced(palier: Int) {
        prefs.edit().putInt(KEY_ECLAT_ANNOUNCED, palier).apply()
        _eclatAnnounced.value = palier
    }

    fun setEclatAnimated(palier: Int) {
        prefs.edit().putInt(KEY_ECLAT_ANIMATED, palier).apply()
        _eclatAnimated.value = palier
    }

    /** Outils de test : force un palier (null = calcul normal). */
    fun setEclatForced(palier: Int?) {
        prefs.edit().putInt(KEY_ECLAT_FORCED, palier ?: -1).apply()
        _eclatForced.value = palier
    }

    /** Outils de test, « Effacer tous les badges » : l'éclat repart de zéro (seule exception au « jamais redescendre »). */
    fun resetEclat() {
        prefs.edit().putInt(KEY_ECLAT_HIGHEST, 0).putInt(KEY_ECLAT_ANNOUNCED, 0).putInt(KEY_ECLAT_ANIMATED, 0).apply()
        _eclatHighest.value = 0
        _eclatAnnounced.value = 0
        _eclatAnimated.value = 0
    }

    // -------------------------------------------------------- Sauvegarde (incrément 12)

    /** Réglages exportés : prénom, interrupteur, personnalisations, palier le plus haut atteint. */
    fun preferences() = PreferencesBackup(
        firstName = _firstName.value,
        eclatEnabled = _eclatEnabled.value,
        greetingSticker = _greetingSticker.value,
        headerTint = _headerTint.value,
        eclatHighest = _eclatHighest.value,
        background = _background.value,
        finale = _finale.value,
        sparks = _sparks.value,
    )

    /**
     * Import : reprend les réglages de la sauvegarde. Le palier ne redescend pas (le plus haut des
     * deux), et ce qui est déjà atteint n'est ni ré-annoncé ni ré-animé.
     */
    fun restore(p: PreferencesBackup) {
        setFirstName(p.firstName)
        setGreetingSticker(p.greetingSticker)
        setHeaderTint(p.headerTint)
        setBackground(p.background)
        setFinale(p.finale)
        setSparks(p.sparks)
        raiseEclatHighest(p.eclatHighest)
        setEclatEnabled(p.eclatEnabled, _eclatHighest.value)
        setEclatAnnounced(maxOf(_eclatAnnounced.value, _eclatHighest.value))
        setEclatAnimated(maxOf(_eclatAnimated.value, _eclatHighest.value))
    }

    private fun readSticker(): Sticker {
        val shape = prefs.getString(KEY_STICKER_SHAPE, null)?.let { n -> StickerShape.entries.firstOrNull { it.name == n } }
        return Sticker(shape ?: DEFAULT_STICKER.shape, readColor(KEY_STICKER_COLOR, DEFAULT_STICKER.color))
    }

    private fun readColor(key: String, default: StickerColor): StickerColor =
        prefs.getString(key, null)?.let { n -> StickerColor.entries.firstOrNull { it.name == n } } ?: default

    override fun read(): ReturnGreeting? {
        if (!prefs.contains(KEY_RETURN_END)) return null
        return ReturnGreeting(
            absenceEnd = LocalDate.ofEpochDay(prefs.getLong(KEY_RETURN_END, 0)),
            on = LocalDate.ofEpochDay(prefs.getLong(KEY_RETURN_ON, 0)),
            greeted = prefs.getBoolean(KEY_RETURN_GREETED, false),
        )
    }

    override fun write(record: ReturnGreeting) {
        prefs.edit()
            .putLong(KEY_RETURN_END, record.absenceEnd.toEpochDay())
            .putLong(KEY_RETURN_ON, record.on.toEpochDay())
            .putBoolean(KEY_RETURN_GREETED, record.greeted)
            .apply()
    }

    // ------------------------------------------- Notifications (inc.14 C4, maquette du 18 déc.)

    private val _reminderEnabled = MutableStateFlow(prefs.getBoolean(KEY_REMINDER_ON, true))

    /** Rappel du jour allumé ; allumé par défaut. */
    val reminderEnabled: StateFlow<Boolean> = _reminderEnabled.asStateFlow()

    fun setReminderEnabled(on: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ON, on).apply()
        _reminderEnabled.value = on
    }

    private val _reminderWhen = MutableStateFlow(
        prefs.getString(KEY_REMINDER_WHEN, null)?.let { n -> ReminderWhen.entries.firstOrNull { it.name == n } } ?: ReminderWhen.MORNING,
    )

    /** « Quand ? » : le matin (par défaut), avant mon moment habituel, à heure fixe. */
    val reminderWhen: StateFlow<ReminderWhen> = _reminderWhen.asStateFlow()

    fun setReminderWhen(value: ReminderWhen) {
        prefs.edit().putString(KEY_REMINDER_WHEN, value.name).apply()
        _reminderWhen.value = value
    }

    private val _reminderFixed = MutableStateFlow(
        LocalTime.ofSecondOfDay(prefs.getInt(KEY_REMINDER_FIXED, DEFAULT_FIXED.toSecondOfDay()).toLong()),
    )

    /** Heure du rappel « À heure fixe » (9 h 30 par défaut). */
    val reminderFixed: StateFlow<LocalTime> = _reminderFixed.asStateFlow()

    /** Refuse une heure avant 4 h (la journée Hokori commence à 4 h) : renvoie faux. */
    fun setReminderFixed(time: LocalTime): Boolean {
        if (time.isBefore(AppDay.START)) return false
        val clean = time.withSecond(0).withNano(0)
        prefs.edit().putInt(KEY_REMINDER_FIXED, clean.toSecondOfDay()).apply()
        _reminderFixed.value = clean
        return true
    }

    private val _shiftNotices = MutableStateFlow(prefs.getBoolean(KEY_SHIFT_NOTICES, true))

    /** « Tâches décalées » : prévenir quand une date flexible glisse au lendemain ; allumé par défaut. */
    val shiftNotices: StateFlow<Boolean> = _shiftNotices.asStateFlow()

    fun setShiftNotices(on: Boolean) {
        prefs.edit().putBoolean(KEY_SHIFT_NOTICES, on).apply()
        _shiftNotices.value = on
    }

    // ------------------------------------------------------------ Mode sombre (F8)

    private val _appearance = MutableStateFlow(
        prefs.getString(KEY_APPEARANCE, null)?.let { n -> Appearance.entries.firstOrNull { it.name == n } } ?: Appearance.SYSTEM,
    )

    /** Réglages › Mode sombre (F8) : suit le téléphone tant que rien n'est choisi. */
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    fun setAppearance(value: Appearance) {
        prefs.edit().putString(KEY_APPEARANCE, value.name).apply()
        _appearance.value = value
    }

    /** Mode du rappel pour le moteur, avec le moment habituel connu ([moment], pour « avant mon moment »). */
    fun reminderMode(moment: DayMoment?): ReminderMode = when (reminderWhen.value) {
        ReminderWhen.MORNING -> ReminderMode.Morning
        ReminderWhen.MOMENT -> ReminderMode.BeforeMoment(moment)
        ReminderWhen.FIXED -> ReminderMode.Fixed(reminderFixed.value)
    }

    companion object {
        const val NAME = "user_settings"
        private const val KEY_REMINDER_ON = "reminder_on"
        private const val KEY_REMINDER_WHEN = "reminder_when"
        private const val KEY_REMINDER_FIXED = "reminder_fixed_seconds"
        private const val KEY_SHIFT_NOTICES = "shift_notices_on"
        val DEFAULT_FIXED: LocalTime = LocalTime.of(9, 30)
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LEGEND_HIDDEN = "absence_legend_hidden"
        private const val KEY_RETURN_END = "return_absence_end"
        private const val KEY_RETURN_ON = "return_seen_on"
        private const val KEY_RETURN_GREETED = "return_greeted"
        private const val KEY_ECLAT_ON = "eclat_on"
        private const val KEY_STICKER_SHAPE = "eclat_sticker_shape"
        private const val KEY_STICKER_COLOR = "eclat_sticker_color"
        private const val KEY_HEADER_TINT = "eclat_header_tint"
        private const val KEY_ECLAT_HIGHEST = "eclat_highest"
        private const val KEY_ECLAT_ANNOUNCED = "eclat_announced"
        private const val KEY_ECLAT_ANIMATED = "eclat_animated"
        private const val KEY_ECLAT_FORCED = "eclat_forced"
        private const val KEY_BACKGROUND = "eclat_background"
        private const val KEY_SPARK_SHAPE = "eclat_spark_shape"
        private const val KEY_SPARK_STICKER = "eclat_spark_sticker"
        private const val KEY_SPARK_COLOR = "eclat_spark_color"
        private const val KEY_FINALE = "eclat_finale"
        private const val KEY_FINALE_DAY = "eclat_finale_day"
        private const val KEY_APPEARANCE = "appearance"

        /** Prénom : 20 caractères au plus (FIN-03, incrément 13 ; 30 avant). */
        const val MAX_FIRST_NAME = 20

        /** Gommette par défaut devant « Bonjour » : rond rose coché, comme le logo. */
        val DEFAULT_STICKER = Sticker(StickerShape.CIRCLE, StickerColor.PINK)

        /** Teinte par défaut de la bande d'en-tête. */
        val DEFAULT_TINT = StickerColor.LAVENDER

        /** Espaces superflus retirés, [MAX_FIRST_NAME] caractères au plus (un prénom importé plus long est coupé). */
        fun normalizeFirstName(value: String): String =
            value.trim().replace(Regex("\\s+"), " ").take(MAX_FIRST_NAME).trim()
    }
}

/** Réglages repris dans la sauvegarde (incrément 12, format 4 ; fond : format 5). */
data class PreferencesBackup(
    val firstName: String = "",
    val eclatEnabled: Boolean = true,
    val greetingSticker: Sticker = UserSettings.DEFAULT_STICKER,
    val headerTint: StickerColor = UserSettings.DEFAULT_TINT,
    val eclatHighest: Int = 0,
    /** Fond du bas de l'accueil (format 5, incrément 13) ; collines pour les sauvegardes plus anciennes. */
    val background: EclatBackground = EclatBackground.HILLS,
    /** Animation de fin de journée (format 9, palier 8) ; pluie de gommettes pour les plus anciennes. */
    val finale: EclatFinale = EclatFinale.STICKERS,
    /** Étincelles de la coche (format 10, palier 11) ; étoile dorée pour les plus anciennes. */
    val sparks: SparkChoice = SparkChoice(),
)

/** Réglage « Quand ? » du rappel du jour (inc.14 C4). */
enum class ReminderWhen { MORNING, MOMENT, FIXED }

/** Mode clair ou sombre ; [SYSTEM] : celui du téléphone (F8). */
enum class Appearance { SYSTEM, LIGHT, DARK }
