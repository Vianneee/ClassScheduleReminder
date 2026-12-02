package com.example.classschedulereminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val code: String,
    val instructor: String,
    val room: String,
    val dayOfWeek: Int,          // 1 = Monday ... 7 = Sunday
    val startTime: String,       // "08:00" (24-hour, so text sorting = time sorting)
    val endTime: String,
    val colorTag: Int,           // ARGB color
    val remindersOn: Boolean = true
)