package com.example.classschedulereminder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime
import java.time.LocalDate

private val dayShort = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
private val HOUR_H = 56.dp
private val GUTTER = 44.dp

private fun toMinutes(t: String): Int {
    val p = t.split(":")
    return p[0].toInt() * 60 + p[1].toInt()
}

private fun hourLabel(h: Int) = when {
    h == 0 || h == 24 -> "12 AM"
    h < 12 -> "$h AM"
    h == 12 -> "12 PM"
    else -> "${h - 12} PM"
}

@Composable
fun ScheduleScreen(
    classes: List<ClassEntity>,
    onNotes: (ClassEntity) -> Unit,
    onEdit: (ClassEntity) -> Unit,
    onDetails: (ClassEntity) -> Unit,
    onNavigate: (String) -> Unit
) {
    val today = remember { LocalDate.now().dayOfWeek.value }
    var weekView by rememberSaveable { mutableStateOf(true) }
    var selectedDay by rememberSaveable { mutableIntStateOf(today) }
    var menuFor by remember { mutableStateOf<ClassEntity?>(null) }

    // Mon-Fri always; Sat/Sun columns appear only when you have a class on them
    val lastDay = maxOf(5, classes.maxOfOrNull { it.dayOfWeek } ?: 5)
    val days = (1..lastDay).toList()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Soft blur behind the menu (Android 12+; older phones just get the dimming)
    val blurRadius by animateDpAsState(if (menuFor != null) 6.dp else 0.dp, label = "blur")

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.blur(blurRadius),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { AppBottomBar(selected = "schedule", onNavigate = onNavigate) }
        ) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Schedule",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.weight(1f)
                    )
                    ViewToggle(weekView) { weekView = it }
                }

                // Day header row
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(GUTTER))
                    days.forEach { d ->
                        val highlighted = if (weekView) d == today else d == selectedDay
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                dayShort[d - 1],
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (highlighted) Ink else muted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (highlighted) Lime else Color.Transparent)
                                    .clickable {
                                        selectedDay = d
                                        weekView = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                when {
                    classes.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No classes yet. Tap + to add one.", color = muted)
                    }
                    weekView -> WeekGrid(classes, days) { menuFor = it }
                    else -> DayList(
                        list = classes.filter { it.dayOfWeek == selectedDay }.sortedBy { it.startTime },
                        day = selectedDay,
                        onPick = { menuFor = it }
                    )
                }
            }
        }

        // The menu sits above the blurred screen, so only these three options are sharp
        val picked = menuFor
        if (picked != null) {
            BackHandler { menuFor = null }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { menuFor = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        picked.code.ifBlank { picked.subject },
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                    Text(
                        dayName(picked.dayOfWeek).take(3) + " · " +
                                formatTime12(picked.startTime) + " – " + formatTime12(picked.endTime),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    MenuPill("Notes") { menuFor = null; onNotes(picked) }
                    MenuPill("Edit class") { menuFor = null; onEdit(picked) }
                    MenuPill("Details") { menuFor = null; onDetails(picked) }
                }
            }
        }
    }
}

@Composable
private fun MenuPill(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        label,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        modifier = Modifier
            .width(180.dp)
            .shadow(8.dp, shape)
            .background(Color(0xFF2A2A2A), shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    )
}

@Composable
private fun ViewToggle(week: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Ink)
            .padding(3.dp)
    ) {
        Seg("Week", week) { onChange(true) }
        Seg("Day", !week) { onChange(false) }
    }
}

@Composable
private fun Seg(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (on) Ink else Color(0xFFBDBDB6),
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(17.dp))
            .background(if (on) Lime else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun WeekGrid(
    classes: List<ClassEntity>,
    days: List<Int>,
    onPick: (ClassEntity) -> Unit
) {
    val startHour = minOf(8, classes.minOf { toMinutes(it.startTime) } / 60)
    val endHour = maxOf(17, (classes.maxOf { toMinutes(it.endTime) } + 59) / 60)
    val hours = endHour - startHour
    val lineColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(HOUR_H * hours + 16.dp)
                .drawBehind {
                    for (h in 0..hours step 2) {
                        val y = (HOUR_H * h).toPx() + 8.dp.toPx()
                        drawLine(
                            color = lineColor,
                            start = Offset(GUTTER.toPx(), y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                .padding(top = 8.dp)
        ) {
            // Time labels
            Box(Modifier.width(GUTTER).fillMaxHeight()) {
                for (h in startHour..endHour step 2) {
                    Text(
                        hourLabel(h),
                        fontSize = 10.sp,
                        color = labelColor,
                        modifier = Modifier.offset(y = HOUR_H * (h - startHour) - 7.dp)
                    )
                }
            }
            // One column per day
            days.forEach { d ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 3.dp)
                ) {
                    classes.filter { it.dayOfWeek == d }.forEach { c ->
                        val s = toMinutes(c.startTime)
                        val e = toMinutes(c.endTime)
                        val top = HOUR_H * ((s - startHour * 60) / 60f)
                        val h = (HOUR_H * ((e - s) / 60f) - 2.dp).coerceAtLeast(22.dp)
                        ClassBlock(
                            c,
                            Modifier.offset(y = top).fillMaxWidth().height(h)
                        ) { onPick(c) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassBlock(c: ClassEntity, modifier: Modifier, onClick: () -> Unit) {
    val color = Color(c.colorTag)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .shadow(4.dp, shape)
            .background(color, shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Text(
            c.code.ifBlank { c.subject },
            color = if (color.luminance() > 0.5f) Ink else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayList(list: List<ClassEntity>, day: Int, onPick: (ClassEntity) -> Unit) {
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                "No class on ${dayName(day)}.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(list, key = { it.id }) { c -> DayCard(c) { onPick(c) } }
        }
    }
}

@Composable
private fun DayCard(item: ClassEntity, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(6.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(item.colorTag))
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                "${formatTime12(item.startTime)} – ${formatTime12(item.endTime)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(item.subject, style = MaterialTheme.typography.titleMedium)
            Text(
                listOf(item.code, item.room, item.instructor)
                    .filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}