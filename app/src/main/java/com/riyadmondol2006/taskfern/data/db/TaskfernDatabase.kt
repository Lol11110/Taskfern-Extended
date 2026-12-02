package com.riyadmondol2006.taskfern.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The single on-device database.
 *
 * Schema changes must ship a [Migration] in [MIGRATIONS] (or an auto-migration) and bump [VERSION]; the exported schema
 * JSON in app/schemas is checked by MigrationTest. There is deliberately no destructive fallback: an upgrade must never
 * silently erase someone's tasks. If a migration is missing the app fails loudly in testing instead.
 */
@Database(
    entities = [
        TaskListEntity::class,
        com.riyadmondol2006.taskfern.university.Lesson::class,
        TaskEntity::class,
        SubtaskEntity::class,
        ReminderEntity::class,
        OccurrenceLogEntity::class,
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        ItemMemoryEntity::class,
        RoutineEntity::class,
        RoutineStepEntity::class,
        RoutineCheckEntity::class,
        TemplateEntity::class,
        FocusSessionEntity::class,
        WidgetConfigEntity::class,
    ],
    version = TaskfernDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TaskfernDatabase : RoomDatabase() {
    abstract fun universityDao(): com.riyadmondol2006.taskfern.university.UniversityDao
    abstract fun taskDao(): TaskDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun routineDao(): RoutineDao
    abstract fun templateDao(): TemplateDao
    abstract fun focusDao(): FocusDao
    abstract fun widgetConfigDao(): WidgetConfigDao

    companion object {
        const val VERSION = 4
        const val NAME = "taskfern.db"

        /** 1 → 2: tasks can be planned for a week, month or year (`due_scope`, 0 = a single day). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN due_scope INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN external_id TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN planned_date INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN start_time INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN end_time INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN plan_zone TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN subject TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN subject_id TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN task_type TEXT")
                db.execSQL("CREATE UNIQUE INDEX index_tasks_external_id ON tasks(external_id)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE university_events (
                    id TEXT NOT NULL PRIMARY KEY, source TEXT NOT NULL, groupName TEXT NOT NULL, subject TEXT NOT NULL,
                    lessonType TEXT, teacher TEXT, building TEXT, room TEXT, date INTEGER NOT NULL, start INTEGER NOT NULL,
                    end INTEGER NOT NULL, subgroup TEXT, weekType TEXT, status TEXT NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("CREATE INDEX index_university_events_groupName_date ON university_events(groupName, date)")
            }
        }

        /** Every migration ever shipped, oldest first. */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun build(context: Context, inMemory: Boolean = false): TaskfernDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, TaskfernDatabase::class.java)
            } else {
                Room.databaseBuilder(context, TaskfernDatabase::class.java, NAME)
            }
            return builder
                .addMigrations(*MIGRATIONS)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
