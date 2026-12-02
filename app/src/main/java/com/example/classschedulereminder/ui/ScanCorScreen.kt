package com.example.classschedulereminder.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.example.classschedulereminder.scan.CorParser
import com.example.classschedulereminder.scan.CorScanner
import com.example.classschedulereminder.scan.ScannedClass
import com.example.classschedulereminder.scan.UepCorParser
import com.example.classschedulereminder.ui.theme.Amber
import com.example.classschedulereminder.ui.theme.Ink
import com.example.classschedulereminder.ui.theme.Lime
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun ScanCorScreen(
    onBack: () -> Unit,
    onManual: () -> Unit,
    onParsed: (items: List<ScannedClass>, rawText: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var rawOnFail by remember { mutableStateOf("") }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun process(uri: Uri) {
        scope.launch {
            busy = true
            error = null
            rawOnFail = ""
            try {
                val rows = CorScanner.readRows(context, uri)
                val raw = rows.joinToString("\n")
                val items = UepCorParser.parse(rows).ifEmpty { CorParser.parse(rows) }
                if (items.isEmpty()) {
                    rawOnFail = raw
                    error = if (rows.isEmpty()) "No text was found in that image."
                    else "Text was found, but no class schedule could be recognized."
                } else {
                    onParsed(items, raw)
                }
            } catch (e: Exception) {
                error = "Couldn't read that image."
            } finally {
                busy = false
            }
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) process(uri) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = cameraUri
        if (ok && uri != null) process(uri)
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File.createTempFile("schedule_", ".jpg", dir)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri = uri
        takePicture.launch(uri)
    }

    if (error != null) {
        FailedContent(
            details = error.orEmpty(),
            raw = rawOnFail,
            onTryAgain = { error = null; rawOnFail = "" },
            onManual = onManual
        )
    } else {
        ScannerContent(
            busy = busy,
            onBack = onBack,
            onUpload = {
                pickImage.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakePhoto = { launchCamera() }
        )
    }
}

// Makes the clock / battery icons white on dark screens, and restores them on exit
@Composable
fun WhiteStatusBarIcons() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        if (window == null) return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        val old = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = old }
    }
}

@Composable
private fun ScannerContent(
    busy: Boolean,
    onBack: () -> Unit,
    onUpload: () -> Unit,
    onTakePhoto: () -> Unit
) {
    WhiteStatusBarIcons()

    Box(Modifier.fillMaxSize().background(Color(0xFF1A1A1A))) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                "‹  Back",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Scan your schedule",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Use your COR or the Schedule page of the student portal. " +
                        "Take a photo, or pick a screenshot you already have. " +
                        "We'll read your classes for you to check.",
                color = Color(0xFFBDBDB6),
                fontSize = 14.sp
            )

            Spacer(Modifier.height(20.dp))
            ScanFrame(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(12.dp))
            Text(
                "Tips: for the portal, screenshot your Schedule tab and crop it to the " +
                        "subject list. For a COR, keep the whole table in view, in good light.",
                color = Color(0xFF8C8C86),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))
            DarkButton("Take photo", filled = true, enabled = !busy, onClick = onTakePhoto)
            Spacer(Modifier.height(12.dp))
            DarkButton("Upload from gallery", filled = false, enabled = !busy, onClick = onUpload)
        }

    }

    if (busy) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Lime)
                Spacer(Modifier.height(16.dp))
                Text("Reading your schedule...", color = Color.White)
            }
        }
    }
}

// Buttons for the dark scanner screen
@Composable
private fun DarkButton(text: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(
                if (filled) Modifier.background(Lime)
                else Modifier.border(1.5.dp, Color.White, shape)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = if (filled) Ink else Color.White
        )
    }
}

// Decorative illustration of a document being scanned
@Composable
private fun ScanFrame(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "scan")
    val p by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "p"
    )
    val shape = RoundedCornerShape(32.dp)
    Canvas(
        modifier
            .clip(shape)
            .background(Color(0xFF2A2A2A))
            .border(2.dp, Lime, shape)
    ) {
        val pad = size.width * 0.12f
        val widths = listOf(1f, 1f, 0.6f, 1f, 1f, 0.6f, 1f, 1f)
        val rowH = size.height / (widths.size + 1)
        widths.forEachIndexed { i, w ->
            drawRoundRect(
                color = Color(0xFF444444),
                topLeft = Offset(pad, rowH * (i + 0.7f)),
                size = Size((size.width - 2 * pad) * w, 12.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
        }
        drawRect(
            color = Lime,
            topLeft = Offset(0f, size.height * p),
            size = Size(size.width, 3.dp.toPx())
        )
    }
}

@Composable
private fun FailedContent(
    details: String,
    raw: String,
    onTryAgain: () -> Unit,
    onManual: () -> Unit
) {
    var showDetails by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(96.dp))
        Box(
            Modifier.size(100.dp).clip(CircleShape).background(Amber),
            contentAlignment = Alignment.Center
        ) {
            Text("!", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(32.dp))
        Text(
            "Couldn't read your schedule",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "The image looks blurry or cropped. Try again in better light, crop a screenshot " +
                    "to just the subject list, or add your classes manually.",
            color = muted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))
        PillButton("Try again", filled = true, onClick = onTryAgain)
        Spacer(Modifier.height(12.dp))
        PillButton("Enter manually", filled = false, onClick = onManual)

        Spacer(Modifier.height(20.dp))
        Text(
            if (showDetails) "Hide details" else "Show details",
            color = muted,
            fontSize = 13.sp,
            modifier = Modifier.clickable { showDetails = !showDetails }.padding(8.dp)
        )
        if (showDetails) {
            Text(details, color = muted, fontSize = 13.sp)
            if (raw.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainer,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        Text(raw, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}