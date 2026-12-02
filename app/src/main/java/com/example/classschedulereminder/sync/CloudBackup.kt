package com.example.classschedulereminder.sync

import android.content.Context
import androidx.room.withTransaction
import com.example.classschedulereminder.data.AppDatabase
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.data.NoteEntity
import com.example.classschedulereminder.reminder.ReminderPrefs
import com.example.classschedulereminder.reminder.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestore
import java.text.DateFormat
import java.util.Date

/** Remembers the user's sync choices on this phone only. */
object SyncPrefs {
    private fun p(c: Context) = c.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)

    fun autoBackup(c: Context) = p(c).getBoolean("auto", false)
    fun setAutoBackup(c: Context, on: Boolean) = p(c).edit().putBoolean("auto", on).apply()

    fun lastBackupMillis(c: Context) = p(c).getLong("last", 0L)
    fun setLastBackupMillis(c: Context, t: Long) = p(c).edit().putLong("last", t).apply()

    fun lastBackupText(c: Context): String? {
        val t = lastBackupMillis(c)
        return if (t == 0L) null
        else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))
    }
}

/**
 * Snapshot backup: one Firestore document per user at users/{uid}.
 * Backup overwrites the cloud copy; restore replaces the data on this phone.
 */
object CloudBackup {

    private fun docRef(uid: String) =
        FirebaseFirestore.getInstance().collection("users").document(uid)

    /** Uploads everything. Returns the number of classes saved. */
    suspend fun backup(context: Context): Result<Int> {
        val user = GoogleAuth.currentUser()
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val db = AppDatabase.get(context)
            val classes = db.classDao().getAll()
            val notes = db.noteDao().getAll()

            val data = hashMapOf<String, Any>(
                "classes" to classes.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "code" to it.code,
                        "instructor" to it.instructor,
                        "room" to it.room,
                        "dayOfWeek" to it.dayOfWeek,
                        "startTime" to it.startTime,
                        "endTime" to it.endTime,
                        "colorTag" to it.colorTag,
                        "remindersOn" to it.remindersOn
                    )
                },
                "notes" to notes.map {
                    mapOf(
                        "id" to it.id,
                        "classId" to it.classId,
                        "type" to it.type,
                        "content" to it.content,
                        "dueDate" to (it.dueDate ?: "")
                    )
                },
                "leadMinutes" to ReminderPrefs.leadMinutes(context),
                "updatedAt" to System.currentTimeMillis()
            )
            docRef(user.uid).set(data).awaitTask()
            SyncPrefs.setLastBackupMillis(context, System.currentTimeMillis())
            Result.success(classes.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Replaces local classes + notes with the cloud copy. Returns the number of classes restored. */
    suspend fun restore(context: Context): Result<Int> {
        val user = GoogleAuth.currentUser()
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val snap = docRef(user.uid).get().awaitTask()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("No backup found for this account yet"))
            }

            @Suppress("UNCHECKED_CAST")
            val rawClasses = snap.get("classes") as? List<Map<String, Any?>> ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val rawNotes = snap.get("notes") as? List<Map<String, Any?>> ?: emptyList()

            val classes = rawClasses.map {
                ClassEntity(
                    id = (it["id"] as Number).toInt(),
                    subject = it["subject"] as String,
                    code = it["code"] as String,
                    instructor = it["instructor"] as String,
                    room = it["room"] as String,
                    dayOfWeek = (it["dayOfWeek"] as Number).toInt(),
                    startTime = it["startTime"] as String,
                    endTime = it["endTime"] as String,
                    colorTag = (it["colorTag"] as Number).toInt(),
                    remindersOn = it["remindersOn"] as? Boolean ?: true
                )
            }
            val classIds = classes.map { it.id }.toSet()
            val notes = rawNotes.map {
                NoteEntity(
                    id = (it["id"] as Number).toInt(),
                    classId = (it["classId"] as Number).toInt(),
                    type = it["type"] as String,
                    content = it["content"] as String,
                    dueDate = (it["dueDate"] as? String)?.ifBlank { null }
                )
            }.filter { it.classId in classIds }

            val db = AppDatabase.get(context)

            // Stop alarms for what is about to be replaced
            db.classDao().getAll().forEach { ReminderScheduler.cancel(context, it.id) }

            db.withTransaction {
                db.classDao().clearAll()          // notes go too (cascade)
                db.classDao().insertAll(classes)
                db.noteDao().insertAll(notes)
            }

            (snap.get("leadMinutes") as? Number)?.toInt()?.let {
                ReminderPrefs.setLeadMinutes(context, it)
            }
            ReminderScheduler.scheduleAll(context, classes)
            Result.success(classes.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}