package com.riyadmondol2006.taskfern.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Accent palettes used when dynamic colour is off (or unavailable before Android 12). */
enum class Accent { FERN, MOSS, OCEAN, DUSK, CLAY }

enum class TaskSort { SMART, DUE_DATE, PRIORITY, CREATED, TITLE, MANUAL }

data class Settings(
    val glass: GlassPreferences = GlassPreferences(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val dynamicColor: Boolean = true,
    val accent: Accent = Accent.FERN,
    val userName: String = "",
    /** Time used for reminders on tasks that have a date but no time, minutes after midnight. */
    val defaultReminderMinutes: Int = 9 * 60,
    /** Whether a reminder is added automatically when a task gets a due date. */
    val autoReminder: Boolean = true,
    val dailyAgendaEnabled: Boolean = false,
    val dailyAgendaMinutes: Int = 7 * 60,
    val agendaPrivate: Boolean = true,
    val agendaSections: Set<String> = com.riyadmondol2006.taskfern.reminders.BriefSection.entries.map { it.name }.toSet(),
    val liveEnabled: Boolean = true,
    val liveTasks: Boolean = true,
    val liveLessons: Boolean = true,
    val liveAutoLessons: Boolean = false,
    val universityGroup: String = "861-912",
    val universityFaculty: Int = 320,
    val universitySubgroup: String = "1",
    val lessonNotes: Map<String, String> = emptyMap(),
    val wednesdayLanguageSubgroups: Map<String, String> = emptyMap(),
    val showOtherSubgroups: Boolean = true,
    val dimOtherSubgroups: Boolean = true,
    val freeTimeMinimum: Int = 20,
    val universityZone: String = "Europe/Moscow",
    val universityEnabled: Boolean = false,
    val universityHours: Int = 24,
    val universityReminder: Int = 15,
    val universityColor: Int = 0xff6750a4.toInt(),
    val weekStartsMonday: Boolean = true,
    val showCompletedToday: Boolean = true,
    val taskSort: TaskSort = TaskSort.SMART,
    val hideCheckedShopping: Boolean = false,
    val showShoppingPrices: Boolean = false,
    val currencySymbol: String = "",
    val focusMinutes: Int = 25,
    val trashRetentionDays: Int = 30,
    val onboardingDone: Boolean = false,
    val templatesSeeded: Boolean = false,
    val lastQuickAddListId: Long = 0,
    /** When a new day begins, minutes after midnight (0 = midnight). See LogicalDay. */
    val dayStartMinutes: Int = 0,
    /** Automatic update check: null until the user has answered the one-time question, then their answer. */
    val updateCheck: Boolean? = null,
    /** When GitHub last answered an update check, epoch milliseconds (0 = never). */
    val lastUpdateCheckAt: Long = 0,
    /** Version code the user chose to skip in the update popup (0 = none). Newer versions are offered again. */
    val skippedUpdateCode: Int = 0,
) {
    val defaultReminderTime: LocalTime get() = LocalTime.of(defaultReminderMinutes / 60, defaultReminderMinutes % 60)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** User preferences in DataStore. Every write is atomic; reads are a [Flow]. */
class SettingsRepository(private val context: Context) {

    private val lessonNotePrefix = "lesson_note/"

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val glassQuality = stringPreferencesKey("glass_quality")
        val glassEffect = intPreferencesKey("glass_effect")
        val glassBlur = intPreferencesKey("glass_blur")
        val glassHighlight = intPreferencesKey("glass_highlight")
        val glassTransparency = intPreferencesKey("glass_transparency")
        val glassSystemAccent = booleanPreferencesKey("glass_systemAccent")
        val glassSimplified = booleanPreferencesKey("glass_simplified")
        val amoled = booleanPreferencesKey("amoled_black")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val accent = stringPreferencesKey("accent")
        val userName = stringPreferencesKey("user_name")
        val defaultReminder = intPreferencesKey("default_reminder_minutes")
        val autoReminder = booleanPreferencesKey("auto_reminder")
        val agendaEnabled = booleanPreferencesKey("daily_agenda_enabled")
        val agendaPrivate = booleanPreferencesKey("agenda_private")
        val agendaSections = androidx.datastore.preferences.core.stringSetPreferencesKey("agenda_sections")
        val agendaDelivered = longPreferencesKey("agenda_delivered_day")
        val agendaMinutes = intPreferencesKey("daily_agenda_minutes")
        val liveEnabled = booleanPreferencesKey("live_enabled")
        val liveTasks = booleanPreferencesKey("live_tasks")
        val liveLessons = booleanPreferencesKey("live_lessons")
        val liveAutoLessons = booleanPreferencesKey("live_auto_lessons")
        val universityGroup = stringPreferencesKey("universityGroup")
        val universityFaculty = intPreferencesKey("universityFaculty")
        val mainSubgroup = stringPreferencesKey("universityMainSubgroup")
        val wednesdayLanguageSubgroups = stringSetPreferencesKey("wednesdayLanguageSubgroups")
        val showOtherSubgroups = booleanPreferencesKey("showOtherSubgroups")
        val dimOtherSubgroups = booleanPreferencesKey("dimOtherSubgroups")
        val freeTimeMinimum = intPreferencesKey("freeTimeMinimum")
        val universitySubgroup = stringPreferencesKey("universitySubgroup")
        val universityZone = stringPreferencesKey("universityZone")
        val universityEnabled = booleanPreferencesKey("universityEnabled")
        val universityHours = intPreferencesKey("universityHours")
        val universityReminder = intPreferencesKey("universityReminder")
        val universityColor = intPreferencesKey("universityColor")
        val weekStartsMonday = booleanPreferencesKey("week_starts_monday")
        val showCompletedToday = booleanPreferencesKey("show_completed_today")
        val taskSort = stringPreferencesKey("task_sort")
        val hideChecked = booleanPreferencesKey("hide_checked_shopping")
        val showPrices = booleanPreferencesKey("show_shopping_prices")
        val currency = stringPreferencesKey("currency_symbol")
        val focusMinutes = intPreferencesKey("focus_minutes")
        val trashDays = intPreferencesKey("trash_retention_days")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val templatesSeeded = booleanPreferencesKey("templates_seeded")
        val lastQuickAddList = longPreferencesKey("last_quick_add_list")
        val dayStart = intPreferencesKey("day_start_minutes")
        val updateCheck = booleanPreferencesKey("update_check")
        val lastUpdateCheck = longPreferencesKey("last_update_check_at")
        val skippedUpdate = intPreferencesKey("skipped_update_code")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val d = Settings()
        Settings(
            glass = p.glassPreferences(),
            themeMode = p[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            amoledBlack = p[Keys.amoled] ?: d.amoledBlack,
            dynamicColor = p[Keys.dynamic] ?: d.dynamicColor,
            accent = p[Keys.accent]?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: d.accent,
            userName = p[Keys.userName] ?: d.userName,
            defaultReminderMinutes = p[Keys.defaultReminder] ?: d.defaultReminderMinutes,
            autoReminder = p[Keys.autoReminder] ?: d.autoReminder,
            dailyAgendaEnabled = p[Keys.agendaEnabled] ?: d.dailyAgendaEnabled,
            agendaPrivate = p[Keys.agendaPrivate] ?: d.agendaPrivate,
            agendaSections = p[Keys.agendaSections] ?: d.agendaSections,
            dailyAgendaMinutes = p[Keys.agendaMinutes] ?: d.dailyAgendaMinutes,
            liveEnabled = p[Keys.liveEnabled] ?: d.liveEnabled,
            liveTasks = p[Keys.liveTasks] ?: d.liveTasks,
            liveLessons = p[Keys.liveLessons] ?: d.liveLessons,
            liveAutoLessons = p[Keys.liveAutoLessons] ?: d.liveAutoLessons,
            universityGroup = p[Keys.universityGroup] ?: d.universityGroup,
            universityFaculty = p[Keys.universityFaculty] ?: d.universityFaculty,
            universitySubgroup = p[Keys.mainSubgroup] ?: p[Keys.universitySubgroup]?.takeUnless { it == "0" } ?: d.universitySubgroup,
            lessonNotes = p.asMap().mapNotNull { (key, value) ->
                if (key.name.startsWith(lessonNotePrefix) && value is String) {
                    key.name.removePrefix(lessonNotePrefix) to value
                } else null
            }.toMap(),
            wednesdayLanguageSubgroups = p[Keys.wednesdayLanguageSubgroups].orEmpty().associate {
                it.substringBeforeLast('=') to it.substringAfterLast('=')
            },
            showOtherSubgroups = p[Keys.showOtherSubgroups] ?: d.showOtherSubgroups,
            dimOtherSubgroups = p[Keys.dimOtherSubgroups] ?: d.dimOtherSubgroups,
            freeTimeMinimum = p[Keys.freeTimeMinimum] ?: d.freeTimeMinimum,
            universityZone = p[Keys.universityZone] ?: d.universityZone,
            universityEnabled = p[Keys.universityEnabled] ?: d.universityEnabled,
            universityHours = p[Keys.universityHours] ?: d.universityHours,
            universityReminder = p[Keys.universityReminder] ?: d.universityReminder,
            universityColor = p[Keys.universityColor] ?: d.universityColor,
            weekStartsMonday = p[Keys.weekStartsMonday] ?: d.weekStartsMonday,
            showCompletedToday = p[Keys.showCompletedToday] ?: d.showCompletedToday,
            taskSort = p[Keys.taskSort]?.let { runCatching { TaskSort.valueOf(it) }.getOrNull() } ?: d.taskSort,
            hideCheckedShopping = p[Keys.hideChecked] ?: d.hideCheckedShopping,
            showShoppingPrices = p[Keys.showPrices] ?: d.showShoppingPrices,
            currencySymbol = p[Keys.currency] ?: d.currencySymbol,
            focusMinutes = p[Keys.focusMinutes] ?: d.focusMinutes,
            trashRetentionDays = p[Keys.trashDays] ?: d.trashRetentionDays,
            onboardingDone = p[Keys.onboarding] ?: d.onboardingDone,
            templatesSeeded = p[Keys.templatesSeeded] ?: d.templatesSeeded,
            lastQuickAddListId = p[Keys.lastQuickAddList] ?: d.lastQuickAddListId,
            dayStartMinutes = p[Keys.dayStart] ?: d.dayStartMinutes,
            updateCheck = p[Keys.updateCheck],
            lastUpdateCheckAt = p[Keys.lastUpdateCheck] ?: d.lastUpdateCheckAt,
            skippedUpdateCode = p[Keys.skippedUpdate] ?: d.skippedUpdateCode,
        )
    }.distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun setLive(enabled: Boolean, tasks: Boolean, lessons: Boolean) = context.dataStore.edit {
        it[Keys.liveEnabled] = enabled
        it[Keys.liveTasks] = tasks
        it[Keys.liveLessons] = lessons
    }

    suspend fun setLiveAutoLessons(enabled: Boolean) = context.dataStore.edit {
        it[Keys.liveAutoLessons] = enabled
    }

    internal suspend fun setLessonNote(lessonId: String, note: String) {
        val key = stringPreferencesKey(lessonNotePrefix + lessonId)
        context.dataStore.edit { preferences ->
            val text = note.trim()
            if (text.isEmpty()) preferences.remove(key) else preferences[key] = text
        }
    }

    internal suspend fun setWednesdayLanguageSubgroup(key: String, subgroup: String?) = context.dataStore.edit {
        val choices = it[Keys.wednesdayLanguageSubgroups].orEmpty().filterNot { entry -> entry.substringBeforeLast('=') == key }
        it[Keys.wednesdayLanguageSubgroups] = if (subgroup == null) choices.toSet() else (choices + "$key=$subgroup").toSet()
    }

    suspend fun setUniversity(group: String, faculty: Int, subgroup: String, zone: String, auto: Boolean, hours: Int, reminder: Int, color: Int,
                              showOthers: Boolean = true, dimOthers: Boolean = true, minimumFree: Int = 20) {
        require(group.isNotBlank() && faculty > 0 && subgroup.toInt() >= 0 && zone in java.time.ZoneId.getAvailableZoneIds())
        require(hours in 1..168 && reminder in -1..1440 && minimumFree in 0..1440)
        context.dataStore.edit {
            it[Keys.universityGroup] = group.trim()
            it[Keys.universityFaculty] = faculty
            it[Keys.mainSubgroup] = subgroup.toInt().toString()
            it[Keys.showOtherSubgroups] = showOthers
            it[Keys.dimOtherSubgroups] = dimOthers
            it[Keys.freeTimeMinimum] = minimumFree
            it[Keys.universityZone] = zone
            it[Keys.universityEnabled] = auto
            it[Keys.universityHours] = hours
            it[Keys.universityReminder] = reminder
            it[Keys.universityColor] = color
        }
    }

    private fun Preferences.glassPreferences(): GlassPreferences {
        val defaults = GlassPreferences()
        return GlassPreferences(
            quality = this[Keys.glassQuality].let { value -> GlassQuality.entries.firstOrNull { it.name == value } } ?: defaults.quality,
            effect = this[Keys.glassEffect]?.coerceIn(0, 100) ?: defaults.effect,
            blur = this[Keys.glassBlur]?.coerceIn(0, 100) ?: defaults.blur,
            highlight = this[Keys.glassHighlight]?.coerceIn(0, 100) ?: defaults.highlight,
            transparency = this[Keys.glassTransparency]?.coerceIn(0, 100) ?: defaults.transparency,
            systemAccent = this[Keys.glassSystemAccent] ?: defaults.systemAccent,
            simplified = this[Keys.glassSimplified] ?: defaults.simplified,
        )
    }

    suspend fun setGlass(change: (GlassPreferences) -> GlassPreferences) = context.dataStore.edit { values ->
        val next = change(values.glassPreferences())
        values[Keys.glassQuality] = next.quality.name
        values[Keys.glassEffect] = next.effect.coerceIn(0, 100)
        values[Keys.glassBlur] = next.blur.coerceIn(0, 100)
        values[Keys.glassHighlight] = next.highlight.coerceIn(0, 100)
        values[Keys.glassTransparency] = next.transparency.coerceIn(0, 100)
        values[Keys.glassSystemAccent] = next.systemAccent
        values[Keys.glassSimplified] = next.simplified
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = mode.name }
    suspend fun setAmoledBlack(value: Boolean) = context.dataStore.edit { it[Keys.amoled] = value }
    suspend fun setDynamicColor(value: Boolean) = context.dataStore.edit { it[Keys.dynamic] = value }
    suspend fun setAccent(accent: Accent) = context.dataStore.edit { it[Keys.accent] = accent.name }
    suspend fun setUserName(name: String) = context.dataStore.edit { it[Keys.userName] = name.trim().take(40) }
    suspend fun setDefaultReminderMinutes(minutes: Int) =
        context.dataStore.edit { it[Keys.defaultReminder] = minutes.coerceIn(0, 24 * 60 - 1) }
    suspend fun setAutoReminder(value: Boolean) = context.dataStore.edit { it[Keys.autoReminder] = value }
    suspend fun setAgendaPrivate(value: Boolean) = context.dataStore.edit { it[Keys.agendaPrivate] = value }
    suspend fun setAgendaSection(key: String, value: Boolean) = context.dataStore.edit {
        val sections = it[Keys.agendaSections] ?: Settings().agendaSections
        it[Keys.agendaSections] = if (value) sections + key else sections - key
    }

    suspend fun claimAgenda(day: Long): Boolean {
        var claimed = false
        context.dataStore.edit {
            if (it[Keys.agendaEnabled] == true && (it[Keys.agendaDelivered] ?: Long.MIN_VALUE) < day) {
                it[Keys.agendaDelivered] = day
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setDailyAgendaEnabled(value: Boolean) = context.dataStore.edit { it[Keys.agendaEnabled] = value }
    suspend fun setDailyAgendaMinutes(minutes: Int) =
        context.dataStore.edit { it[Keys.agendaMinutes] = minutes.coerceIn(0, 24 * 60 - 1) }
    suspend fun setWeekStartsMonday(value: Boolean) = context.dataStore.edit { it[Keys.weekStartsMonday] = value }
    suspend fun setShowCompletedToday(value: Boolean) = context.dataStore.edit { it[Keys.showCompletedToday] = value }
    suspend fun setTaskSort(sort: TaskSort) = context.dataStore.edit { it[Keys.taskSort] = sort.name }
    suspend fun setHideCheckedShopping(value: Boolean) = context.dataStore.edit { it[Keys.hideChecked] = value }
    suspend fun setShowShoppingPrices(value: Boolean) = context.dataStore.edit { it[Keys.showPrices] = value }
    suspend fun setCurrencySymbol(value: String) = context.dataStore.edit { it[Keys.currency] = value.trim().take(4) }
    suspend fun setFocusMinutes(value: Int) = context.dataStore.edit { it[Keys.focusMinutes] = value.coerceIn(1, 180) }
    suspend fun setTrashRetentionDays(value: Int) = context.dataStore.edit { it[Keys.trashDays] = value.coerceIn(1, 365) }
    suspend fun setOnboardingDone(value: Boolean) = context.dataStore.edit { it[Keys.onboarding] = value }
    suspend fun setTemplatesSeeded(value: Boolean) = context.dataStore.edit { it[Keys.templatesSeeded] = value }
    suspend fun setLastQuickAddListId(id: Long) = context.dataStore.edit { it[Keys.lastQuickAddList] = id }
    suspend fun setDayStartMinutes(minutes: Int) =
        context.dataStore.edit { it[Keys.dayStart] = minutes.coerceIn(0, com.riyadmondol2006.taskfern.domain.LogicalDay.MAX_START_MINUTES) }
    suspend fun setUpdateCheck(enabled: Boolean) = context.dataStore.edit { it[Keys.updateCheck] = enabled }
    suspend fun setLastUpdateCheckAt(millis: Long) = context.dataStore.edit { it[Keys.lastUpdateCheck] = millis }
    suspend fun setSkippedUpdateCode(code: Int) = context.dataStore.edit { it[Keys.skippedUpdate] = code }
}
