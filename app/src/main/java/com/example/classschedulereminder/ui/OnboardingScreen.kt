package com.example.classschedulereminder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.classschedulereminder.ui.theme.Amber
import com.example.classschedulereminder.ui.theme.Coral
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime

@Composable
fun OnboardingScreen(onFinish: (String) -> Unit) {
    WhiteStatusBarIcons()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }

    val bg by animateColorAsState(if (step == 0) Color(0xFF444444) else Ink, label = "bg")
    val big by animateColorAsState(
        when (step) {
            0 -> Lime
            1 -> Color(0xFF381BBC)
            else -> Color(0xFFFF0099)
        }, label = "big"
    )
    val small by animateColorAsState(
        if (step == 0) Color(0xFFFF8A70) else Coral, label = "small"
    )

    Box(Modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = big,
                radius = size.width * 0.385f,
                center = Offset(size.width * 0.2f, size.height * 0.31f)
            )
            drawCircle(
                color = small,
                radius = size.width * 0.14f,
                center = Offset(size.width * 0.65f, size.height * 0.42f)
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Box(Modifier.height(32.dp)) {
                if (step > 0) {
                    Text(
                        "Back",
                        color = Ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Amber)
                            .clickable { step-- }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            when (step) {
                0 -> {
                    Text(
                        "Patanda",
                        color = Color(0xFF7259FF),
                        fontSize = 60.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Add classes, scan your COR, and never miss a lecture.",
                        color = Color(0xFFBDBDB6),
                        fontSize = 16.sp
                    )
                }
                1 -> {
                    BigTitle("Your week,\nsimplified.")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Customize with different color tags.",
                        color = Color(0xFFBDBDB6),
                        fontSize = 16.sp
                    )
                }
                else -> {
                    BigTitle("Let me\nknow you.")
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        placeholder = { Text("enter your name", color = Color(0xFFA8A8A2)) },
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White,
                            cursorColor = Lime
                        ),
                        modifier = Modifier.fillMaxWidth(0.7f)
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { i ->
                    Box(
                        Modifier
                            .height(8.dp)
                            .width(if (i == step) 28.dp else 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (i == step) Lime else Color(0xFF555555))
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Lime)
                    .clickable { if (step < 2) step++ else onFinish(name) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (step < 2) "next" else "get started",
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
private fun BigTitle(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.ExtraBold
    )
}