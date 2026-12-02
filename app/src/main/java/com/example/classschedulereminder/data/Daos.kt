package com.example.classschedulereminder.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassDao {
    @Insert suspend fun insert(item: ClassEntity): Long
    @Update suspend fun update(item: ClassEntity)
    @Delete suspend fun delete(item: ClassEntity)

    @Query("SELECT * FROM classes ORDER BY dayOfWeek, startTime")
    fun observeAll(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes WHERE dayOfWeek = :day ORDER BY startTime")
    fun observeByDay(day: Int): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes WHERE id = :id")
    suspend fun getById(id: Int): ClassEntity?

    @Query("SELECT COUNT(*) FROM classes")
    suspend fun count(): Int

    @Query("SELECT * FROM classes")
    suspend fun getAll(): List<ClassEntity>

    // ---- used by cloud restore ----
    @Query("DELETE FROM classes")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ClassEntity>)
}

@Dao
interface NoteDao {
    @Insert suspend fun insert(note: NoteEntity): Long
    @Update suspend fun update(note: NoteEntity)
    @Delete suspend fun delete(note: NoteEntity)

    @Query("SELECT * FROM notes WHERE classId = :classId ORDER BY id DESC")
    fun observeForClass(classId: Int): Flow<List<NoteEntity>>

    // ---- used by cloud backup/restore ----
    @Query("SELECT * FROM notes")
    suspend fun getAll(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<NoteEntity>)
}