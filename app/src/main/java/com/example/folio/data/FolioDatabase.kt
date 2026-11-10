package com.example.folio.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Sube con cada migración; la sincronización lo usa para notar que la app se actualizó. */
const val DB_VERSION = 4

@Database(
    entities = [
        Project::class, Task::class, Routine::class, RoutineLog::class, Event::class,
        Subject::class, ClassSession::class,
    ],
    version = DB_VERSION,
    exportSchema = false,
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao
    abstract fun tasks(): TaskDao
    abstract fun routines(): RoutineDao
    abstract fun events(): EventDao
    abstract fun schedule(): ScheduleDao

    companion object {
        fun build(context: Context): FolioDatabase =
            Room.databaseBuilder(context, FolioDatabase::class.java, "folio.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()

        /** v2: avisos personalizados por tarea, rutina y evento. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("tasks", "routines", "events")) {
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_mode TEXT NOT NULL DEFAULT 'NOTIFICATION'")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_offsets TEXT NOT NULL DEFAULT '0'")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_sound TEXT NOT NULL DEFAULT 'NORMAL'")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_toneUri TEXT")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_vibrate INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_message TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_insist INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE $table ADD COLUMN alert_insistMinutes INTEGER NOT NULL DEFAULT 10")
                }
                // Los "días antes" de los eventos pasan a ser minutos de anticipación.
                db.execSQL("UPDATE events SET alert_offsets = CAST(remindDaysBefore * 1440 AS TEXT), remindDaysBefore = 0")
            }
        }

        /** v3: foto de proyecto. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN photo TEXT")
            }
        }

        /** v4: materias y horario de clases. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS subjects (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, color INTEGER NOT NULL, projectId INTEGER, teacher TEXT NOT NULL, " +
                        "weeklyMinutes INTEGER, notes TEXT NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS class_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "subjectId INTEGER NOT NULL, dayOfWeek INTEGER NOT NULL, startMinute INTEGER NOT NULL, " +
                        "endMinute INTEGER NOT NULL, room TEXT NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_class_sessions_subjectId ON class_sessions (subjectId)")
            }
        }
    }
}
