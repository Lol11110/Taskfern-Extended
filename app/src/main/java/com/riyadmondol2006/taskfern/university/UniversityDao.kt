package com.riyadmondol2006.taskfern.university

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface UniversityDao {
    @Upsert suspend fun upsert(lessons: List<Lesson>)
    @Query("SELECT * FROM university_events WHERE groupName=:groupName ORDER BY date, start, subject")
    suspend fun snapshot(groupName: String): List<Lesson>

    @Query("SELECT * FROM university_events WHERE groupName=:groupName AND status='scheduled' AND (:subgroup='0' OR subgroup IS NULL OR subgroup=:subgroup) AND date BETWEEN :from AND :to ORDER BY date, start, subject")
    fun period(groupName: String, subgroup: String, from: LocalDate, to: LocalDate): Flow<List<Lesson>>

    @Query("SELECT DISTINCT subject FROM university_events WHERE groupName=:groupName ORDER BY subject")
    fun subjects(groupName: String): Flow<List<String>>

    @Query("SELECT * FROM university_events WHERE id=:id")
    suspend fun get(id: String): Lesson?
}
