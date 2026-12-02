package com.example.classschedulereminder.ui

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.reminder.NotificationHelper
import com.example.classschedulereminder.reminder.ReminderPrefs
import com.example.classschedulereminder.reminder.ReminderScheduler
import com.example.classschedulereminder.ui.theme.Danger
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime
import com.example.classschedulereminder.ui.theme.Sand
import kotlinx.coroutines.delay

private val leadOptions = listOf(1, 5, 10, 15, 30, 60)

private fun mmss(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)

@Composable
fun ReminderSettingsScreen(
    classes: List<ClassEntity>,
    leadMinutes: Int,
    onLeadChange: (Int) -> Unit,
    onToggleClass: (ClassEntity, Boolean) -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val exactOk = ReminderScheduler.canScheduleExact(context)
    val cardShape = RoundedCornerShape(28.dp)

    var soundName by remember { mutableStateOf(ReminderPrefs.soundName(context)) }
    var vibrate by remember { mutableStateOf(ReminderPrefs.vibrate(context)) }
    var clipStart by remember { mutableIntStateOf(ReminderPrefs.clipStartSec(context)) }
    var clipLen by remember { mutableIntStateOf(ReminderPrefs.clipLenSec(context)) }
    var showClip by remember { mutableStateOf(false) }

    val soundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ok = ReminderPrefs.importSound(context, uri)
            soundName = ReminderPrefs.soundName(context)
            clipStart = ReminderPrefs.clipStartSec(context)
            clipLen = ReminderPrefs.clipLenSec(context)
            if (ok) {
                showClip = true   // let the user choose which part rings
            } else {
                Toast.makeText(
                    context,
                    "Couldn't use that file. Pick an audio file under 10 MB.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // One entry per subject (all of its day-rows together)
    val groups = classes.groupBy { it.subject to it.code }.values.toList()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { AppBottomBar(selected = "reminders", onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text("Reminders", style = MaterialTheme.typography.headlineLarge) }

            if (!exactOk) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Danger.copy(alpha = 0.12f), cardShape)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Exact alarms are off, so reminders may arrive late.")
                        PillButton(
                            text = "Allow exact alarms",
                            filled = true,
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        )
                    }
                }
            }

            item { SectionLabel("Default lead time") }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    leadOptions.forEach { m ->
                        LeadChip("$m min", leadMinutes == m) { onLeadChange(m) }
                    }
                }
            }

            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, cardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                ) {
                    SettingRow(
                        "Reminder sound",
                        (soundName?.substringBeforeLast('.') ?: "Default alarm") + "  ›"
                    ) { soundPicker.launch(arrayOf("audio/*")) }
                    if (soundName != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingRow(
                            "Sound part",
                            "${mmss(clipStart)} · ${clipLen} s  ›"
                        ) { showClip = true }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        SettingRow("Use default sound", "Reset  ›") {
                            ReminderPrefs.clearCustomSound(context)
                            soundName = null
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SwitchSettingRow("Vibration", vibrate) {
                        vibrate = it
                        ReminderPrefs.setVibrate(context, it)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SnoozeSettingRow()
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    SettingRow("Test alarm", "Ring  ›") { NotificationHelper.showTest(context) }
                }
            }

            item {
                Text(
                    "Reminders ring like an alarm (up to 1 minute) until you tap Snooze or " +
                            "Dismiss. If they ever arrive late, set patanda's battery usage to " +
                            "\"Unrestricted\" in your phone's app settings.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item { SectionLabel("Per-class overrides") }

            if (groups.isEmpty()) {
                item {
                    Text("No classes yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(groups, key = { g -> g.minOf { it.id } }) { rows ->
                    val first = rows.first()
                    val allOn = rows.all { it.remindersOn }
                    val noneOn = rows.none { it.remindersOn }
                    val days = rows.map { it.dayOfWeek }.distinct().sorted()
                        .joinToString(" · ") { dayName(it).take(3) }
                    val status = when {
                        allOn -> "$leadMinutes min before"
                        noneOn -> "Off"
                        else -> "Some days off"
                    }
                    val shape = RoundedCornerShape(24.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, shape)
                            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
                            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .width(6.dp)
                                .height(44.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(first.colorTag))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(first.subject, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$days · $status",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = allOn,
                            onCheckedChange = { on -> rows.forEach { onToggleClass(it, on) } },
                            colors = switchColors()
                        )
                    }
                }
            }
        }
    }

    if (showClip && soundName != null) {
        ClipDialog(
            fileName = soundName.orEmpty(),
            durationSec = ReminderPrefs.soundDurationSec(context),
            startInit = clipStart,
            lenInit = clipLen,
            onSave = { s, l ->
                ReminderPrefs.setClip(context, s, l)
                clipStart = s
                clipLen = l
                showClip = false
            },
            onDismiss = { showClip = false }
        )
    }
}

/** Pick where the alarm song starts and how long that part is, with a preview. */
@Composable
private fun ClipDialog(
    fileName: String,
    durationSec: Int,
    startInit: Int,
    lenInit: Int,
    onSave: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lenOptions = listOf(15, 30, 60).filter { it <= durationSec }.ifEmpty { listOf(durationSec.coerceAtLeast(1)) }

    var len by remember { mutableIntStateOf(if (lenInit in lenOptions) lenInit else lenOptions.last()) }
    val maxStart = (durationSec - len).coerceAtLeast(0)
    var start by remember { mutableIntStateOf(startInit.coerceIn(0, maxStart)) }
    var playing by remember { mutableStateOf(false) }

    val holder = remember { object { var mp: MediaPlayer? = null } }

    fun stopPreview() {
        holder.mp?.let {
            try { it.stop() } catch (_: Exception) { }
            try { it.release() } catch (_: Exception) { }
        }
        holder.mp = null
        playing = false
    }

    fun startPreview() {
        stopPreview()
        val file = ReminderPrefs.customSoundFile(context) ?: return
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.seekTo(start * 1000L, MediaPlayer.SEEK_CLOSEST)
            mp.start()
            holder.mp = mp
            playing = true
        } catch (_: Exception) {
            stopPreview()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            holder.mp?.let {
                try { it.stop() } catch (_: Exception) { }
                try { it.release() } catch (_: Exception) { }
            }
            holder.mp = null
        }
    }
    // Stop the preview when the chosen part has played
    LaunchedEffect(playing) {
        if (playing) {
            delay(len * 1000L)
            stopPreview()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose the part that rings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    fileName.substringBeforeLast('.'),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Starts at ${mmss(start)} of ${mmss(durationSec)}",
                    fontWeight = FontWeight.SemiBold
                )
                if (maxStart > 0) {
                    Slider(
                        value = start.toFloat(),
                        onValueChange = { stopPreview(); start = it.toInt() },
                        valueRange = 0f..maxStart.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Ink,
                            activeTrackColor = Ink,
                            inactiveTrackColor = Sand
                        )
                    )
                }
                Text("Length of the part", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lenOptions.forEach { l ->
                        LeadChip("$l s", len == l) {
                            stopPreview()
                            len = l
                            start = start.coerceAtMost((durationSec - l).coerceAtLeast(0))
                        }
                    }
                }
                TextButton(onClick = { if (playing) stopPreview() else startPreview() }) {
                    Text(if (playing) "Stop preview" else "Preview this part")
                }
                Text(
                    "The alarm repeats this part and never rings longer than 1 minute.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { stopPreview(); onSave(start, len) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = { stopPreview(); onDismiss() }) { Text("Cancel") }
        }
    )
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = Ink,
    checkedThumbColor = Lime,
    checkedBorderColor = Color.Transparent,
    uncheckedTrackColor = Sand,
    uncheckedThumbColor = Color.White,
    uncheckedBorderColor = Color.Transparent
)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LeadChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Text(
        text,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        color = if (selected) MaterialTheme.colorScheme.background
        else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .then(if (selected) Modifier else Modifier.shadow(4.dp, shape))
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
private fun SettingRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The label keeps its own space; a long value (like a song name) is shortened with "..."
        Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SwitchSettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}

@Composable
private fun SnoozeSettingRow() {
    val context = LocalContext.current
    var minutes by remember { mutableStateOf(ReminderPrefs.snoozeMinutes(context)) }
    var open by remember { mutableStateOf(false) }

    SettingRow("Snooze", "$minutes min  ›") { open = true }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Snooze for") },
            text = {
                Column {
                    listOf(1, 3, 5, 10, 15, 30).forEach { m ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    minutes = m
                                    ReminderPrefs.setSnoozeMinutes(context, m)
                                    open = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$m min",
                                fontWeight = if (m == minutes) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (m == minutes) Text("✓", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Close") }
            }
        )
    }
}