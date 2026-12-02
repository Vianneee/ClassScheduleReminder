package com.example.classschedulereminder.ui

import android.app.Application
import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.classschedulereminder.data.AppDatabase
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.data.ClassRepository
import com.example.classschedulereminder.data.NoteEntity
import com.example.classschedulereminder.reminder.NotificationHelper
import com.example.classschedulereminder.reminder.ReminderPrefs
import com.example.classschedulereminder.reminder.ReminderScheduler
import com.example.classschedulereminder.scan.ScannedClass
import com.example.classschedulereminder.sync.CloudBackup
import com.example.classschedulereminder.sync.GoogleAuth
import com.example.classschedulereminder.sync.SyncPrefs
import com.example.classschedulereminder.widget.ClassWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Account screen needs to show. */
data class AccountUi(
    val email: String? = null,
    val name: String? = null,
    val busy: Boolean = false,
    val status: String? = null,
    val lastBackup: String? = null,
    val autoBackup: Boolean = false
)

class ClassViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext = app.applicationContext
    private val db = AppDatabase.get(app)
    private val repo = ClassRepository(db.classDao(), db.noteDao())

    val classes: StateFlow<List<ClassEntity>> = repo.allClasses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _leadMinutes = MutableStateFlow(ReminderPrefs.leadMinutes(appContext))
    val leadMinutes: StateFlow<Int> = _leadMinutes.asStateFlow()

    private val _scan = MutableStateFlow<List<ScannedClass>>(emptyList())
    val scan: StateFlow<List<ScannedClass>> = _scan.asStateFlow()

    private val _scanRaw = MutableStateFlow("")
    val scanRaw: StateFlow<String> = _scanRaw.asStateFlow()

    // ---- Optional Google account ----
    private val _account = MutableStateFlow(readAccount())
    val account: StateFlow<AccountUi> = _account.asStateFlow()
    private var autoJob: Job? = null

    private fun readAccount(): AccountUi {
        val u = GoogleAuth.currentUser()
        return AccountUi(
            email = u?.email,
            name = u?.displayName,
            lastBackup = SyncPrefs.lastBackupText(appContext),
            autoBackup = SyncPrefs.autoBackup(appContext)
        )
    }

    init {
        NotificationHelper.createChannel(appContext)
        // Keep the home screen widget in step with the database
        viewModelScope.launch {
            repo.allClasses.collect { ClassWidget().updateAll(appContext) }
        }
    }

    // ---- Classes ----
    fun addClass(item: ClassEntity) {
        viewModelScope.launch {
            val id = repo.addClass(item).toInt()
            ReminderScheduler.schedule(appContext, item.copy(id = id))
            queueAutoBackup()
        }
    }

    // Several days at once (Add screen): one row + one reminder per day
    fun addClasses(items: List<ClassEntity>) {
        viewModelScope.launch {
            items.forEach { item ->
                val id = repo.addClass(item).toInt()
                ReminderScheduler.schedule(appContext, item.copy(id = id))
            }
            queueAutoBackup()
        }
    }

    fun updateClass(item: ClassEntity) {
        viewModelScope.launch {
            repo.updateClass(item)
            ReminderScheduler.schedule(appContext, item) // cancels if reminders are off
            queueAutoBackup()
        }
    }

    fun deleteClass(item: ClassEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, item.id)
            repo.deleteClass(item)
            queueAutoBackup()
        }
    }

    // ---- Notes ----
    fun notesFor(classId: Int): Flow<List<NoteEntity>> = repo.notesForClass(classId)

    fun addNote(note: NoteEntity) {
        viewModelScope.launch {
            repo.addNote(note)
            queueAutoBackup()
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repo.deleteNote(note)
            queueAutoBackup()
        }
    }

    // ---- Reminders ----
    fun setReminderEnabled(item: ClassEntity, enabled: Boolean) {
        updateClass(item.copy(remindersOn = enabled))
    }

    fun setLeadMinutes(minutes: Int) {
        ReminderPrefs.setLeadMinutes(appContext, minutes)
        _leadMinutes.value = minutes
        rescheduleAll()
    }

    fun rescheduleAll() {
        viewModelScope.launch {
            ReminderScheduler.scheduleAll(appContext, db.classDao().getAll())
            ClassWidget().updateAll(appContext)
        }
    }

    // ---- Scan COR ----
    fun setScan(items: List<ScannedClass>, raw: String) {
        _scan.value = items
        _scanRaw.value = raw
    }

    fun saveScanned(items: List<ScannedClass>) {
        val palette = listOf(0xFF4C7DFF, 0xFFFF6B4A, 0xFF2EC27E, 0xFF9B6BFF, 0xFFFFB020)
        val colorFor = mutableMapOf<String, Int>()   // same subject = same color
        viewModelScope.launch {
            items.forEach { s ->
                val key = s.code.ifBlank { s.subject }
                val color = colorFor.getOrPut(key) { palette[colorFor.size % palette.size].toInt() }
                val entity = ClassEntity(
                    subject = s.subject.trim().ifBlank { s.code },
                    code = s.code.trim(),
                    instructor = s.instructor.trim(),
                    room = s.room.trim(),
                    dayOfWeek = s.dayOfWeek,
                    startTime = s.startTime,
                    endTime = s.endTime,
                    colorTag = color
                )
                val id = repo.addClass(entity).toInt()
                ReminderScheduler.schedule(appContext, entity.copy(id = id))
            }
            _scan.value = emptyList()
            _scanRaw.value = ""
            queueAutoBackup()
        }
    }

    // ---- Account / backup (all optional) ----

    /** Pass an Activity context (LocalContext.current in a composable). */
    fun signIn(activityContext: Context) {
        viewModelScope.launch {
            _account.update { it.copy(busy = true, status = null) }
            val result = GoogleAuth.signIn(activityContext)
            result.onSuccess {
                _account.value = readAccount().copy(
                    status = "Signed in. Tap Back up now, or Restore if you already have a backup."
                )
            }.onFailure { e ->
                _account.update {
                    it.copy(
                        busy = false,
                        status = if (e is GetCredentialCancellationException) null
                        else "Sign-in failed. Check your internet and try again."
                    )
                }
            }
        }
    }

    fun backupNow() {
        viewModelScope.launch {
            _account.update { it.copy(busy = true, status = null) }
            CloudBackup.backup(appContext)
                .onSuccess { n ->
                    _account.update {
                        it.copy(
                            busy = false,
                            lastBackup = SyncPrefs.lastBackupText(appContext),
                            status = "Backed up $n class${if (n == 1) "" else "es"}."
                        )
                    }
                }
                .onFailure {
                    _account.update {
                        it.copy(busy = false, status = "Backup failed. Check your internet and try again.")
                    }
                }
        }
    }

    fun restoreNow() {
        viewModelScope.launch {
            _account.update { it.copy(busy = true, status = null) }
            CloudBackup.restore(appContext)
                .onSuccess { n ->
                    _leadMinutes.value = ReminderPrefs.leadMinutes(appContext)
                    ClassWidget().updateAll(appContext)
                    _account.update {
                        it.copy(busy = false, status = "Restored $n class${if (n == 1) "" else "es"} to this phone.")
                    }
                }
                .onFailure { e ->
                    _account.update {
                        it.copy(
                            busy = false,
                            status = e.message?.takeIf { m -> m.startsWith("No backup") }
                                ?: "Restore failed. Check your internet and try again."
                        )
                    }
                }
        }
    }

    fun setAutoBackup(on: Boolean) {
        SyncPrefs.setAutoBackup(appContext, on)
        _account.update { it.copy(autoBackup = on) }
        if (on) backupNow()
    }

    fun signOut(activityContext: Context) {
        viewModelScope.launch {
            autoJob?.cancel()
            GoogleAuth.signOut(activityContext)
            SyncPrefs.setAutoBackup(appContext, false)
            _account.value = readAccount()
        }
    }

    // Waits a few seconds after the last change, then uploads (only if signed in + switch on)
    private fun queueAutoBackup() {
        if (GoogleAuth.currentUser() == null || !SyncPrefs.autoBackup(appContext)) return
        autoJob?.cancel()
        autoJob = viewModelScope.launch {
            delay(3_000)
            CloudBackup.backup(appContext).onSuccess {
                _account.update { it.copy(lastBackup = SyncPrefs.lastBackupText(appContext)) }
            }
        }
    }
}