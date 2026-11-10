package com.example.folio.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY sortOrder, name")
    fun observe(): Flow<List<Project>>

    @Query("SELECT * FROM projects")
    suspend fun all(): List<Project>

    @Query("SELECT id FROM projects")
    suspend fun ids(): List<Long>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: Long): Project?

    @Upsert
    suspend fun upsert(project: Project): Long

    @Query("DELETE FROM projects WHERE id IN (:ids)")
    suspend fun deleteAll(ids: Collection<Long>)

    @Query("UPDATE tasks SET projectId = NULL WHERE projectId IN (:ids)")
    suspend fun detachTasks(ids: Collection<Long>)

    @Query("UPDATE events SET projectId = NULL WHERE projectId IN (:ids)")
    suspend fun detachEvents(ids: Collection<Long>)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY id")
    fun observe(): Flow<List<Task>>

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<Task>

    @Query("SELECT id FROM tasks")
    suspend fun ids(): List<Long>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    @Upsert
    suspend fun upsert(task: Task): Long

    @Delete
    suspend fun delete(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY minute, name")
    fun observe(): Flow<List<Routine>>

    @Query("SELECT * FROM routine_logs")
    fun observeLogs(): Flow<List<RoutineLog>>

    @Query("SELECT * FROM routines")
    suspend fun all(): List<Routine>

    @Query("SELECT * FROM routine_logs")
    suspend fun allLogs(): List<RoutineLog>

    @Query("SELECT id FROM routines")
    suspend fun ids(): List<Long>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun get(id: Long): Routine?

    @Upsert
    suspend fun upsert(routine: Routine): Long

    @Delete
    suspend fun delete(routine: Routine)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLog(log: RoutineLog)

    @Query("DELETE FROM routine_logs WHERE routineId = :routineId AND day = :day")
    suspend fun deleteLog(routineId: Long, day: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM routine_logs WHERE routineId = :routineId AND day = :day)")
    suspend fun isDone(routineId: Long, day: Long): Boolean
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY day")
    fun observe(): Flow<List<Event>>

    @Query("SELECT * FROM events")
    suspend fun all(): List<Event>

    @Query("SELECT id FROM events")
    suspend fun ids(): List<Long>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun get(id: Long): Event?

    @Upsert
    suspend fun upsert(event: Event): Long

    @Delete
    suspend fun delete(event: Event)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM subjects ORDER BY name")
    fun observeSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM class_sessions ORDER BY dayOfWeek, startMinute")
    fun observeSessions(): Flow<List<ClassSession>>

    @Query("SELECT * FROM subjects")
    suspend fun allSubjects(): List<Subject>

    @Query("SELECT * FROM class_sessions")
    suspend fun allSessions(): List<ClassSession>

    @Query("SELECT id FROM subjects")
    suspend fun subjectIds(): List<Long>

    @Query("SELECT id FROM class_sessions")
    suspend fun sessionIds(): List<Long>

    @Upsert
    suspend fun upsertSubject(subject: Subject): Long

    @Upsert
    suspend fun upsertSession(session: ClassSession): Long

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteSubject(id: Long)

    @Query("DELETE FROM class_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("DELETE FROM class_sessions WHERE subjectId = :subjectId AND id NOT IN (:keep)")
    suspend fun deleteSessionsExcept(subjectId: Long, keep: Collection<Long>)

    @Query("UPDATE subjects SET projectId = NULL WHERE projectId IN (:ids)")
    suspend fun detachProjects(ids: Collection<Long>)
}
