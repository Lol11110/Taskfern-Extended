package com.riyadmondol2006.taskfern.university

import com.riyadmondol2006.taskfern.data.prefs.Settings
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

private val languageSubjects = setOf("иностранный язык", "английский язык", "foreign language", "english", "english language")

private fun wednesdayLanguageKey(group: String, date: LocalDate, subject: String): String? {
    if (date.dayOfWeek != DayOfWeek.WEDNESDAY) return null
    val name = subject.trim().lowercase(Locale.ROOT)
    return if (name in languageSubjects) "$date/$group/$name" else null
}

internal fun Lesson.wednesdayLanguageKey(): String? = wednesdayLanguageKey(groupName, date, subject)

internal fun Settings.attendsLesson(group: String, date: LocalDate, subject: String, subgroup: String?): Boolean {
    if (subgroup.isNullOrBlank()) return true
    val choice = if (wednesdayLanguageSubgroups.isEmpty()) null else
        wednesdayLanguageKey(group, date, subject)?.let(wednesdayLanguageSubgroups::get)
    val required = choice ?: universitySubgroup
    return required == "0" || subgroup == required
}

internal fun Lesson.belongsTo(settings: Settings): Boolean =
    settings.attendsLesson(groupName, date, subject, subgroup)

internal fun Lesson.isActiveFor(settings: Settings): Boolean = status == "scheduled" && belongsTo(settings)
