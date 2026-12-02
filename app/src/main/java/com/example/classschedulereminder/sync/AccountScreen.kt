package com.example.classschedulereminder.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF121212)
private val Paper = Color(0xFFF6F5F1)
private val Lime = Color(0xFFD4FF3F)
private val Muted = Color(0xFF8C8C86)
private val Fog = Color(0xFFE6E4DD)
private val Green = Color(0xFF2EC27E)

/**
 * Optional Google account backup. Fully stateless: MainActivity owns the state and actions.
 * email == null means "not signed in" (the app works the same, data just stays on the phone).
 */
@Composable
fun AccountScreen(
    email: String?,
    name: String?,
    busy: Boolean,
    status: String?,
    lastBackup: String?,
    autoBackup: Boolean,
    onSignIn: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onSignOut: () -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Paper)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Ink)
            }
            Text("Account & backup", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (email == null) {
                // ---- Signed out ----
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Ink, RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Keep your schedule safe",
                        color = Lime, fontSize = 22.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Sign in with Google to back up your classes and notes online, " +
                                "and restore them if you change phones or reinstall the app.",
                        color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp
                    )
                    Text(
                        "Totally optional. patanda works fully without an account.",
                        color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
                    )
                }
                PillButton(
                    text = if (busy) "Signing in..." else "Continue with Google",
                    filled = true,
                    onClick = onSignIn,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy
                )
            } else {
                // ---- Signed in ----
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .background(Ink, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (name?.firstOrNull() ?: email.first()).uppercase(),
                            color = Lime, fontWeight = FontWeight.Bold, fontSize = 18.sp
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            name ?: "Signed in", fontWeight = FontWeight.Bold,
                            color = Ink, fontSize = 16.sp
                        )
                        Text(email, color = Muted, fontSize = 13.sp)
                    }
                    Box(Modifier.size(10.dp).background(Green, CircleShape))
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Cloud backup", fontWeight = FontWeight.Bold, color = Ink, fontSize = 15.sp)
                    Text(
                        if (lastBackup != null) "Last backup: $lastBackup" else "No backup yet",
                        color = Muted, fontSize = 13.sp
                    )
                    PillButton(
                        text = "Back up now", filled = true, onClick = onBackup,
                        modifier = Modifier.fillMaxWidth(), enabled = !busy
                    )
                    PillButton(
                        text = "Restore from backup", filled = false,
                        onClick = { confirmRestore = true },
                        modifier = Modifier.fillMaxWidth(), enabled = !busy
                    )
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Back up automatically", fontWeight = FontWeight.Bold, color = Ink, fontSize = 15.sp)
                        Text(
                            "Upload after every change you make",
                            color = Muted, fontSize = 13.sp
                        )
                    }
                    Switch(
                        checked = autoBackup,
                        onCheckedChange = onAutoBackupChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink,
                            checkedTrackColor = Lime,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Muted
                        )
                    )
                }

                PillButton(
                    text = "Sign out", filled = false, danger = true,
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.fillMaxWidth(), enabled = !busy
                )
            }

            if (busy) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Ink
                    )
                    Spacer(Modifier.size(10.dp))
                    Text("Working...", color = Muted, fontSize = 13.sp)
                }
            }
            if (status != null) {
                Text(
                    status, color = Ink, fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(BorderStroke(1.dp, Fog), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .border(BorderStroke(1.dp, Fog), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Also protected by your phone", fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp)
                Text(
                    "Android also backs up patanda's data with your phone's own Google backup. " +
                            "It restores automatically when you install the app on a new phone, " +
                            "even if you never sign in here. You can check it in your phone's " +
                            "Settings > Google > Backup.",
                    color = Muted, fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore from backup?") },
            text = {
                Text("This replaces the classes and notes on this phone with your last cloud backup.")
            },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; onRestore() }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text("Cancel") }
            }
        )
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your data stays on this phone. Cloud backups stay saved in your account.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            }
        )
    }
}