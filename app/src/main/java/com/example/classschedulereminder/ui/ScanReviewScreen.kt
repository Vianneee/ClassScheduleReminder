package com.example.classschedulereminder.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.scan.ScannedClass
import com.example.classschedulereminder.ui.theme.Amber
import com.example.classschedulereminder.ui.theme.Danger

private val dayLetters = listOf("M", "T", "W", "Th", "F", "S", "Su")
private val previewPalette = listOf(
    0xFF4C7DFF, 0xFFFF6B4A, 0xFF2EC27E, 0xFF9B6BFF, 0xFFFFB020
).map { it.toInt() }

@Composable
fun ScanReviewScreen(
    initial: List<ScannedClass>,
    rawText: String,
    onConfirm: (List<ScannedClass>) -> Unit,
    onBack: () -> Unit
) {
    // Edits live here so typing stays smooth; the final list is handed over on Confirm
    val list = remember { mutableStateListOf<ScannedClass>().apply { addAll(initial) } }
    var showRaw by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<Any?>(null) }

    val valid = list.isNotEmpty() &&
            list.all { it.subject.isNotBlank() && it.endTime > it.startTime }

    // Same subject = same color (matches how the app saves them)
    val keyOrder = list.map { it.code.ifBlank { it.subject } }.distinct()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PillButton(
                    text = "Confirm all",
                    filled = true,
                    enabled = valid && !saving,
                    onClick = {
                        saving = true
                        onConfirm(list.toList())
                    }
                )
                Text(
                    "Rescan",
                    color = muted,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onBack).padding(top = 14.dp, bottom = 4.dp)
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("Review scan", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${keyOrder.size} subjects · ${list.size} classes found · tap Edit to fix",
                        color = muted,
                        fontSize = 13.sp
                    )
                }
            }

            itemsIndexed(list, key = { _, item -> item.localId }) { index, item ->
                val key = item.code.ifBlank { item.subject }
                val colorIdx = keyOrder.indexOf(key).coerceAtLeast(0) % previewPalette.size
                ScannedClassCard(
                    item = item,
                    color = Color(previewPalette[colorIdx]),
                    expanded = expanded == item.localId,
                    onToggle = {
                        expanded = if (expanded == item.localId) null else item.localId
                    },
                    onChange = { list[index] = it },
                    onRemove = { list.removeAt(index) }
                )
            }

            item {
                Text(
                    if (showRaw) "Hide scanned text" else "Show scanned text",
                    color = muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showRaw = !showRaw }
                        .padding(12.dp)
                )
            }
            if (showRaw) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceContainer,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp)
                    ) {
                        SelectionContainer { Text(rawText, fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedClassCard(
    item: ScannedClass,
    color: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    onChange: (ScannedClass) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(24.dp)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val (h, m) = current.split(":").map { it.toInt() }
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked("%02d:%02d".format(hour, minute)) },
            h, m, false
        ).show()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .then(if (item.needsCheck) Modifier.border(2.dp, Amber, shape) else Modifier)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(6.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    dayName(item.dayOfWeek).take(3) + " " + formatTime12(item.startTime) +
                            " – " + formatTime12(item.endTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted
                )
                Text(
                    item.subject.ifBlank { "(no subject)" },
                    style = MaterialTheme.typography.titleMedium
                )
                if (item.needsCheck) {
                    Text(
                        "Check this class",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFB36B00)
                    )
                } else {
                    Text(
                        listOf(item.code, item.room).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
            }
            Text(
                if (expanded) "Done" else "Edit",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }

        if (expanded) {
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    "Subject", item.subject,
                    { onChange(item.copy(subject = it, needsCheck = false)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormField(
                        "Code", item.code, { onChange(item.copy(code = it)) },
                        Modifier.weight(1f)
                    )
                    FormField(
                        "Room", item.room, { onChange(item.copy(room = it)) },
                        Modifier.weight(1f)
                    )
                }
                FormField(
                    "Instructor", item.instructor,
                    { onChange(item.copy(instructor = it)) }
                )

                FieldLabel("Day")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLetters.forEachIndexed { i, letter ->
                        val selected = item.dayOfWeek == i + 1
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    onChange(item.copy(dayOfWeek = i + 1, needsCheck = false))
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

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickerField("Start", formatTime12(item.startTime), Modifier.weight(1f)) {
                        pickTime(item.startTime) { onChange(item.copy(startTime = it)) }
                    }
                    PickerField("End", formatTime12(item.endTime), Modifier.weight(1f)) {
                        pickTime(item.endTime) { onChange(item.copy(endTime = it)) }
                    }
                }

                if (item.endTime <= item.startTime) {
                    Text(
                        "End time must be after start time.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                Text(
                    "Remove this class",
                    color = Danger,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onRemove).padding(vertical = 6.dp)
                )
            }
        }
    }
}