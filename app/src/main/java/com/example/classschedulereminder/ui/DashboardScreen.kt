package com.example.classschedulereminder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    classes: List<ClassEntity>,
    userName: String,
    onClassClick: (ClassEntity) -> Unit,
    onAccountClick: () -> Unit,
    onNavigate: (String) -> Unit
) {
    // Refresh the clock every 30 seconds so the countdown stays current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }

    val next = findNextClass(classes, now)
    val todayAll = classes.filter { it.dayOfWeek == now.dayOfWeek.value }
    val later = todayAll
        .filter {
            LocalTime.parse(it.startTime).isAfter(now.toLocalTime()) &&
                    it.id != next?.item?.id
        }
        .sortedBy { it.startTime }

    val hello = when {
        now.hour < 12 -> "Good morning"
        now.hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
    val greeting = if (userName.isBlank()) hello else "$hello, $userName"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { AppBottomBar(selected = "home", onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Today", style = MaterialTheme.typography.headlineLarge)
                    }
                    // Account / backup button (optional feature)
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Ink)
                            .clickable(onClick = onAccountClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            userName.trim().firstOrNull()?.uppercase() ?: "P",
                            color = Lime,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }

            item {
                if (next == null) {
                    EmptyNextCard()
                } else {
                    NextClassCard(next, now, onClick = { onClassClick(next.item) })
                }
            }

            item {
                Text("Later today", style = MaterialTheme.typography.titleSmall)
            }

            if (later.isEmpty()) {
                item {
                    Text(
                        if (todayAll.isEmpty()) "No class today." else "No more classes today.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(later, key = { it.id }) { c ->
                    LaterCard(c, onClick = { onClassClick(c) })
                }
            }
        }
    }
}

private fun bigCountdown(info: NextClassInfo, now: LocalDateTime): String {
    var m: Long = info.minutesAway
    if (info.isToday) {
        // Round UP: 40 seconds left shows "1 min"; "Now" only once the class has started
        val secs = java.time.Duration.between(
            now.toLocalTime(), LocalTime.parse(info.item.startTime)
        ).seconds
        m = if (secs <= 0L) 0L else (secs + 59L) / 60L
    }
    return when {
        m < 1L -> "Now"
        m < 60L -> "$m min"
        m < 24L * 60L -> "${m / 60L} h ${m % 60L} min"
        else -> "${m / (24L * 60L)} d ${(m % (24L * 60L)) / 60L} h"
    }
}

@Composable
private fun EmptyNextCard() {
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(14.dp, shape)
            .background(Ink, shape)
            .padding(24.dp)
    ) {
        Text("NEXT CLASS", color = Lime, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "No classes yet",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(4.dp))
        Text("Open Schedule and add one.", color = Color(0xFFA8A8A2))
    }
}

@Composable
private fun NextClassCard(info: NextClassInfo, now: LocalDateTime, onClick: () -> Unit) {
    val c = info.item
    val shape = RoundedCornerShape(32.dp)
    val pill = (if (info.isToday) "" else dayName(c.dayOfWeek).take(3) + " ") +
            formatTime12(c.startTime)

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(14.dp, shape)
            .background(Ink, shape)
            .clickable(onClick = onClick)
            .padding(24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "NEXT CLASS",
                color = Lime,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                pill,
                color = Lime,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF2A2A2A))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            c.subject,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            listOf(c.code, c.room, c.instructor).filter { it.isNotBlank() }.joinToString(" · "),
            color = Color(0xFFA8A8A2),
            fontSize = 14.sp
        )
        Spacer(Modifier.height(24.dp))
        Text("starts in", color = Color(0xFFA8A8A2), fontSize = 13.sp)
        Text(
            bigCountdown(info, now),
            color = Lime,
            fontSize = 52.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp
        )
    }
}

@Composable
private fun LaterCard(item: ClassEntity, onClick: () -> Unit) {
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
                .height(48.dp)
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
                listOf(item.code, item.room).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}