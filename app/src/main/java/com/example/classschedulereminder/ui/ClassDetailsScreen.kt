package com.example.classschedulereminder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.data.NoteEntity
import com.example.classschedulereminder.ui.theme.Danger
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime
import com.example.classschedulereminder.ui.theme.Sand

// ---------------------------------------------------------------------------
// Class details
// ---------------------------------------------------------------------------

@Composable
fun ClassDetailsScreen(
    item: ClassEntity?,
    allClasses: List<ClassEntity>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNotes: () -> Unit,
    onToggleReminders: (List<ClassEntity>, Boolean) -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    if (item == null) {
        Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().padding(24.dp)) {
            Text("‹  Back", modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Spacer(Modifier.height(24.dp))
            Text("This class no longer exists.", color = muted)
        }
        return
    }

    // All day-rows of the same subject
    val siblings = allClasses
        .filter { it.subject == item.subject && it.code == item.code }
        .ifEmpty { listOf(item) }
    val days = siblings.map { it.dayOfWeek }.distinct().sorted()
        .joinToString(" · ") { dayName(it).take(3) }
    val remindersOn = siblings.all { it.remindersOn }

    val color = Color(item.colorTag)
    val onColor = if (color.luminance() > 0.5f) Ink else Color.White
    val pillText = dayName(item.dayOfWeek).take(3) + " · " +
            formatTime12(item.startTime) + " – " + formatTime12(item.endTime)
    val cardShape = RoundedCornerShape(32.dp)

    Column(
        Modifier
            .fillMaxSize()
            .background(bg)
            .verticalScroll(rememberScrollState())
    ) {
        // Colored header
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(color)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                "‹  Back",
                color = onColor,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
            )
            Spacer(Modifier.height(48.dp))
            Text(item.subject, color = onColor, style = MaterialTheme.typography.headlineLarge)
            if (item.code.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(item.code, color = onColor.copy(alpha = 0.8f), fontSize = 16.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                pillText,
                color = onColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.18f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
            Spacer(Modifier.height(8.dp))
        }

        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, cardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                InfoRow("Instructor", item.instructor.ifBlank { "—" })
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                InfoRow("Room", item.room.ifBlank { "—" })
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                InfoRow("Days", days)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Reminder", color = muted, fontSize = 14.sp)
                    Switch(
                        checked = remindersOn,
                        onCheckedChange = { onToggleReminders(siblings, it) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = Ink,
                            checkedThumbColor = Lime,
                            checkedBorderColor = Color.Transparent,
                            uncheckedTrackColor = Sand,
                            uncheckedThumbColor = Color.White,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }

            PillButton("Edit class", filled = true, onClick = onEdit)
            PillButton("Notes", filled = false, onClick = onNotes)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

// ---------------------------------------------------------------------------
// Notes page (reached from the Notes button on the details screen)
// ---------------------------------------------------------------------------

@Composable
fun NotesScreen(
    item: ClassEntity?,
    classId: Int,
    notes: List<NoteEntity>,
    onBack: () -> Unit,
    onAddNote: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }

    val color = item?.let { Color(it.colorTag) } ?: Ink
    val onColor = if (color.luminance() > 0.5f) Ink else Color.White
    val label = (item?.let { it.code.ifBlank { it.subject } } ?: "Class") + " NOTES"
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val bannerShape = RoundedCornerShape(36.dp)

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).imePadding(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    "‹  Back",
                    fontSize = 14.sp,
                    modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
                )
            }

            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, bannerShape)
                        .background(color, bannerShape)
                        .padding(horizontal = 28.dp, vertical = 22.dp)
                ) {
                    Text(
                        label.uppercase(),
                        color = onColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Write a new note
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold
                        ),
                        cursorBrush = SolidColor(ink),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        decorationBox = { inner ->
                            Box {
                                if (title.isEmpty()) {
                                    Text(
                                        "TITLE",
                                        color = ink,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = TextStyle(color = ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                            .padding(horizontal = 4.dp),
                        decorationBox = { inner ->
                            Box {
                                if (body.isEmpty()) {
                                    Text("note....", color = muted, fontSize = 16.sp)
                                }
                                inner()
                            }
                        }
                    )
                    if (title.isNotBlank() || body.isNotBlank()) {
                        PillButton(
                            text = "Save note",
                            filled = true,
                            onClick = {
                                onAddNote(
                                    NoteEntity(
                                        classId = classId,
                                        type = title.trim().ifBlank { "Note" },
                                        content = body.trim()
                                    )
                                )
                                title = ""
                                body = ""
                            }
                        )
                    }
                }
            }

            if (notes.isNotEmpty()) {
                item {
                    Text("Saved notes", style = MaterialTheme.typography.titleSmall)
                }
            }
            items(notes.sortedByDescending { it.id }, key = { it.id }) { n ->
                val shape = RoundedCornerShape(24.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, shape)
                        .background(MaterialTheme.colorScheme.surfaceContainer, shape)
                        .padding(20.dp)
                ) {
                    Text(n.type, style = MaterialTheme.typography.titleMedium)
                    if (n.content.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(n.content, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            "Delete",
                            color = Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onDeleteNote(n) }
                        )
                    }
                }
            }
        }
    }
}