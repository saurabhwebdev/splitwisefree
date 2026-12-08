package com.tabby.app.data

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tabby.app.core.Receipt
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads the text in a photo on the phone itself (Google's ML Kit). Nothing is uploaded. */
object Ocr {
    suspend fun rows(ctx: Context, uri: Uri): List<String> = suspendCancellableCoroutine { cont ->
        val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        rec.process(InputImage.fromFilePath(ctx, uri))
            .addOnSuccessListener { t ->
                val boxes = t.textBlocks.flatMap { it.lines }.mapNotNull { l -> l.boundingBox?.let { Receipt.Box(l.text, it.left, it.top, it.bottom) } }
                if (com.tabby.app.BuildConfig.DEBUG) boxes.forEach { android.util.Log.d("TabbyOcr", "${it.top}-${it.bottom} x${it.left}: ${it.text}") }
                cont.resume(Receipt.rows(boxes)); rec.close()
            }
            .addOnFailureListener { cont.resumeWithException(it); rec.close() }
    }
}
