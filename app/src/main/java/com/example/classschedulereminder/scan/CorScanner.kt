package com.example.classschedulereminder.scan

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.suspendCancellableCoroutine

object CorScanner {

    private data class OcrLine(val text: String, val left: Int, val centerY: Int, val height: Int)

    // Reads the image and returns its text grouped into table-like rows
    suspend fun readRows(context: Context, uri: Uri): List<String> {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = suspendCancellableCoroutine<Text> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            val allLines = result.textBlocks.flatMap { it.lines }

            // The "Particulars / Amount" fees table sits to the right of the schedule: drop it
            val cutX = allLines.flatMap { it.elements }
                .firstOrNull { it.text.startsWith("Particulars", ignoreCase = true) }
                ?.boundingBox?.left

            val lines = allLines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                if (cutX != null && box.left >= cutX - 10) return@mapNotNull null
                OcrLine(line.text, box.left, box.centerY(), box.height())
            }
            return groupIntoRows(lines)
        } finally {
            recognizer.close()
        }
    }

    // Lines at about the same height belong to the same table row
    private fun groupIntoRows(lines: List<OcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedBy { it.centerY }
        val medianHeight = sorted.map { it.height }.sorted()[sorted.size / 2].coerceAtLeast(1)

        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in sorted) {
            val current = rows.lastOrNull()
            if (current != null &&
                abs(line.centerY - current.map { it.centerY }.average()) < medianHeight * 0.6
            ) {
                current.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }
        return rows.map { r -> r.sortedBy { it.left }.joinToString("  ") { it.text } }
    }
}