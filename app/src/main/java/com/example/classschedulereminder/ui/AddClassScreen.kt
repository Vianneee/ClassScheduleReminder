package com.example.classschedulereminder.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.ui.theme.Amber
import com.example.classschedulereminder.ui.theme.Danger
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime

private val dayLetters = listOf("M", "T", "W", "Th", "F", "S", "Su")

private val colorChoices = listOf(
    0xFF4C7DFF, 0xFFFF6B4A, 0xFF2EC27E, 0xFF9B6BFF, 0xFFFFB020
).map { it.toInt() }

/**
 * Add / Edit screen.
 * Adding: several days can be ticked, and one class is saved per day.
 * Editing: one day only (it edits a single row). onSave always gets a list.
 */
@Composable
fun AddClassScreen(
    initial: ClassEntity? = null,
    existing: List<ClassEntity> = emptyList(),
    onScanClick: () -> Unit = {},
    onSave: (List<ClassEntity>) -> Unit,
    onBack: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val editing = initial != null

    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var instructor by remember { mutableStateOf(initial?.instructor ?: "") }
    var room by remember { mutableStateOf(initial?.room ?: "") }
    var days by remember { mutableStateOf(setOf(initial?.dayOfWeek ?: 1)) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "08:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "09:00") }
    var color by remember { mutableIntStateOf(initial?.colorTag ?: colorChoices[0]) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmConflict by remember { mutableStateOf(false) }

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = MaterialTheme.colorScheme.onSurface

    // Other classes, on any ticked day, whose time overlaps this one
    val conflicts = existing.filter {
        it.id != (initial?.id ?: -1) &&
                it.dayOfWeek in days &&
                endTime > startTime &&
                startTime < it.endTime &&
                endTime > it.startTime
    }.sortedBy { it.dayOfWeek }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val (h, m) = current.split(":").map { it.toInt() }
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked("%02d:%02d".format(hour, minute)) },
            h, m, false
        ).show()
    }

    fun doSave() {
        error = null
        saving = true
        val list = if (initial != null) {
            listOf(
                initial.copy(
                    subject = subject.trim(),
                    code = code.trim(),
                    instructor = instructor.trim(),
                    room = room.trim(),
                    dayOfWeek = days.first(),
                    startTime = startTime,
                    endTime = endTime,
                    colorTag = color
                )
            )
        } else {
            // One row per ticked day, same subject / time / room / color
            days.sorted().map { d ->
                ClassEntity(
                    subject = subject.trim(),
                    code = code.trim(),
                    instructor = instructor.trim(),
                    room = room.trim(),
                    dayOfWeek = d,
                    startTime = startTime,
                    endTime = endTime,
                    colorTag = color
                )
            }
        }
        onSave(list)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this class?") },
            text = {
                Text("This removes ${initial?.subject ?: "it"} on ${dayName(days.first())}.")
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete?.invoke() }) {
                    Text("Delete", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmConflict) {
        AlertDialog(
            onDismissRequest = { confirmConflict = false },
            title = { Text("This overlaps another class") },
            text = {
                Text(
                    "It clashes with " +
                            conflicts.joinToString { "${it.subject} (${dayName(it.dayOfWeek)})" } +
                            ". Save anyway?"
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmConflict = false; doSave() }) {
                    Text("Save anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmConflict = false }) { Text("Go back") }
            }
        )
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "‹  Back",
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
            )

            if (editing) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth(0.8f)
                        .shadow(12.dp, RoundedCornerShape(36.dp))
                        .background(Color(0xFF121212), RoundedCornerShape(36.dp))
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "EDIT CLASS",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Text("Add class", style = MaterialTheme.typography.headlineLarge)

                val scanShape = RoundedCornerShape(30.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, scanShape)
                        .background(Ink, scanShape)
                        .clip(scanShape)
                        .clickable(onClick = onScanClick)
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Scan COR", color = Lime, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.weight(1f))
                    Text("Auto-fill from photo", color = Color(0xFF8C8C86), fontSize = 13.sp)
                }
                Text(
                    "or enter manually",
                    color = muted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FormField("Subject", subject, { subject = it })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField("Code", code, { code = it }, Modifier.weight(1f))
                FormField("Room", room, { room = it }, Modifier.weight(1f))
            }
            FormField("Instructor", instructor, { instructor = it })

            FieldLabel(if (editing) "Day" else "Days")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayLetters.forEachIndexed { i, letter ->
                    val d = i + 1
                    val selected = d in days
                    Box(
                        Modifier
                            .size(40.dp)
                            .then(
                                if (selected) Modifier else Modifier.shadow(3.dp, CircleShape)
                            )
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable {
                                days = when {
                                    editing -> setOf(d)                    // edit = one day
                                    selected && days.size > 1 -> days - d  // untick (keep one)
                                    selected -> days
                                    else -> days + d                       // tick
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.background
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (!editing) {
                Text(
                    "Same time on more than one day? Tap each day.",
                    fontSize = 12.sp,
                    color = muted
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerField("Start", formatTime12(startTime), Modifier.weight(1f)) {
                    pickTime(startTime) { startTime = it }
                }
                PickerField("End", formatTime12(endTime), Modifier.weight(1f)) {
                    pickTime(endTime) { endTime = it }
                }
            }

            if (conflicts.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Amber.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "Schedule conflict",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFFB36B00)
                    )
                    conflicts.forEach { c ->
                        Text(
                            "${c.subject} · ${dayName(c.dayOfWeek)} · " +
                                    "${formatTime12(c.startTime)} – ${formatTime12(c.endTime)}",
                            fontSize = 13.sp
                        )
                    }
                }
            }

            FieldLabel("Color tag")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                colorChoices.forEach { c ->
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .then(
                                if (color == c) Modifier.border(3.dp, ring, CircleShape)
                                else Modifier
                            )
                            .clickable { color = c }
                    )
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Spacer(Modifier.height(8.dp))
            PillButton(
                text = if (!editing && days.size > 1) "Save ${days.size} classes" else "Save class",
                filled = true,
                enabled = !saving,
                onClick = {
                    when {
                        subject.isBlank() -> error = "Please enter a subject."
                        days.isEmpty() -> error = "Please pick at least one day."
                        endTime <= startTime -> error = "End time must be after start time."
                        conflicts.isNotEmpty() -> {
                            error = null
                            confirmConflict = true
                        }
                        else -> doSave()
                    }
                }
            )
            if (editing && onDelete != null) {
                PillButton(
                    text = "Delete class",
                    filled = false,
                    danger = true,
                    onClick = { confirmDelete = true }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// The three helpers below are shared with the Scan review screen
@Composable
internal fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .shadow(6.dp, shape)
                .background(MaterialTheme.colorScheme.surfaceContainer, shape)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun PickerField(
    label: String,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .shadow(6.dp, shape)
                .background(MaterialTheme.colorScheme.surfaceContainer, shape)
                .clip(shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(text, fontSize = 16.sp)
        }
    }
}