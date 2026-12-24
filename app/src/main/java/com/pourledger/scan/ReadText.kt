package com.pourledger.scan

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.pourledger.ui.photoFile
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Reads the printed text in the stored photos, on the phone itself. Unreadable photos give nothing. */
suspend fun readText(context: Context, fileNames: List<String>): String = withContext(Dispatchers.IO) {
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        fileNames.map { name ->
            val image = runCatching { InputImage.fromFilePath(context, Uri.fromFile(photoFile(context, name))) }.getOrNull()
            if (image == null) "" else suspendCancellableCoroutine { waiting ->
                recognizer.process(image)
                    .addOnSuccessListener { waiting.resume(it.text) }
                    .addOnFailureListener { waiting.resume("") }
            }
        }.joinToString("\n")
    } finally {
        recognizer.close()
    }
}
