package com.example.classschedulereminder.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.classschedulereminder.MainActivity
import com.example.classschedulereminder.data.AppDatabase
import com.example.classschedulereminder.data.ClassEntity
import com.example.classschedulereminder.ui.NextClassInfo
import com.example.classschedulereminder.ui.cleanSubjectName
import com.example.classschedulereminder.ui.dayName
import com.example.classschedulereminder.ui.findNextClass
import com.example.classschedulereminder.ui.formatTime12
import com.example.classschedulereminder.ui.shortCountdown
import java.time.LocalDateTime
import java.time.LocalTime

class ClassWidget : GlanceAppWidget() {

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)     // 2x2: next class
        private val MEDIUM = DpSize(250.dp, 130.dp)    // 4x2: today's list (2 rows)
        private val LARGE = DpSize(250.dp, 240.dp)     // taller: more rows
        private val XLARGE = DpSize(250.dp, 340.dp)    // tallest: most rows

        private fun fixed(c: Long) = ColorProvider(day = Color(c), night = Color(c))

        private val INK = fixed(0xFF121212)
        private val LIME = fixed(0xFFD4FF3F)
        private val GRAY = fixed(0xFFA8A8A2)
        private val WHITE = fixed(0xFFFFFFFF)

        private val CARD = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1E1E1E))
        private val TEXT = ColorProvider(day = Color(0xFF121212), night = Color(0xFFF6F5F1))
        private val SUBTLE = ColorProvider(day = Color(0xFF8C8C86), night = Color(0xFFA8A8A2))

        private const val ROW_DP = 38f
    }

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE, XLARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val classes = AppDatabase.get(context).classDao().getAll()
        provideContent { WidgetContent(classes) }
    }

    @Composable
    private fun WidgetContent(classes: List<ClassEntity>) {
        val context = LocalContext.current
        val now = LocalDateTime.now()
        val size = LocalSize.current
        val wide = size.width >= MEDIUM.width
        val maxRows = ((size.height.value - 50f) / ROW_DP).toInt().coerceAtLeast(1)
        val next = findNextClass(classes, now)
        val remaining = classes
            .filter {
                it.dayOfWeek == now.dayOfWeek.value &&
                        LocalTime.parse(it.endTime).isAfter(now.toLocalTime())
            }
            .sortedBy { it.startTime }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(if (wide) CARD else INK)
                .cornerRadius(28.dp)
                .padding(16.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))
        ) {
            when {
                classes.isEmpty() -> EmptyContent(wide)
                wide -> TodayList(next, remaining, maxRows)
                else -> NextClassCard(next)
            }
        }
    }

    @Composable
    private fun EmptyContent(wide: Boolean) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("No classes yet", style = textStyle(16, true, if (wide) TEXT else WHITE))
            Text("Open Patanda to add some", style = textStyle(14, false, if (wide) SUBTLE else GRAY))
        }
    }

    // Small: black card
    @Composable
    private fun NextClassCard(next: NextClassInfo?) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (next == null) {
                Text("No upcoming classes", style = textStyle(16, true, WHITE))
            } else {
                val c = next.item
                Text("NEXT", style = textStyle(12, true, LIME))
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    c.code.ifBlank { cleanSubjectName(c.subject) },
                    style = textStyle(24, true, WHITE),
                    maxLines = 1
                )
                Text(
                    (if (next.isToday) "" else dayName(c.dayOfWeek).take(3) + " · ") +
                            c.room.ifBlank { formatTime12(c.startTime) },
                    style = textStyle(14, false, GRAY),
                    maxLines = 1
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(shortCountdown(next), style = textStyle(30, true, LIME), maxLines = 1)
            }
        }
    }

    // Medium and up: white card with today's classes
    @Composable
    private fun TodayList(next: NextClassInfo?, remaining: List<ClassEntity>, maxRows: Int) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "TODAY",
                    style = textStyle(13, true, SUBTLE),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (next != null && next.isToday) {
                    Box(
                        modifier = GlanceModifier
                            .background(INK)
                            .cornerRadius(16.dp)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            shortCountdown(next).replace(" min", "m"),
                            style = textStyle(15, true, LIME)
                        )
                    }
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            if (remaining.isEmpty()) {
                Text("No more classes today", style = textStyle(15, false, TEXT))
            } else {
                remaining.take(maxRows).forEach { c -> ClassRow(c) }
            }
        }
    }

    @Composable
    private fun ClassRow(c: ClassEntity) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(5.dp)
                    .height(28.dp)
                    .cornerRadius(3.dp)
                    .background(Color(c.colorTag))
            ) {}
            Spacer(GlanceModifier.width(10.dp))
            Text(
                formatTime12(c.startTime),
                style = textStyle(14, false, SUBTLE),
                modifier = GlanceModifier.width(76.dp),
                maxLines = 1
            )
            Text(
                cleanSubjectName(c.subject),
                style = textStyle(16, true, TEXT),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

private fun textStyle(size: Int, bold: Boolean, color: androidx.glance.unit.ColorProvider) = TextStyle(
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    color = color
)

class ClassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClassWidget()
}