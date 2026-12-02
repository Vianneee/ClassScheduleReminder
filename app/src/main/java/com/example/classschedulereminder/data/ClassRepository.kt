package com.example.classschedulereminder.data

import kotlinx.coroutines.flow.Flow

class ClassRepository(
    private val classDao: ClassDao,
    private val noteDao: NoteDao
) {
    val allClasses: Flow<List<ClassEntity>> = classDao.observeAll()

    fun classesForDay(day: Int): Flow<List<ClassEntity>> = classDao.observeByDay(day)

    suspend fun getClass(id: Int): ClassEntity? = classDao.getById(id)
    suspend fun addClass(item: ClassEntity): Long = classDao.insert(item)
    suspend fun updateClass(item: ClassEntity) = classDao.update(item)
    suspend fun deleteClass(item: ClassEntity) = classDao.delete(item)
    suspend fun classCount(): Int = classDao.count()

    fun notesForClass(classId: Int): Flow<List<NoteEntity>> = noteDao.observeForClass(classId)
    suspend fun addNote(note: NoteEntity): Long = noteDao.insert(note)
    suspend fun deleteNote(note: NoteEntity) = noteDao.delete(note)
}