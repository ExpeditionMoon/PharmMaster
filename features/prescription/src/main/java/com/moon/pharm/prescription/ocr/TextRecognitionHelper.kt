package com.moon.pharm.prescription.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject

class TextRecognitionHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) : OcrTextExtractor {
    private val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())

    override suspend fun extractTextFromUri(imageUri: Uri): OcrResult {
        val image = try {
            InputImage.fromFilePath(context, imageUri)
        } catch (exception: IOException) {
            return OcrResult.Failure(OcrFailure.ImageInput(exception)).also {
                OcrDiagnostics.log(it.reason)
            }
        }

        return try {
            recognizer.process(image).await().text.toOcrResult()
        } catch (exception: Exception) {
            OcrResult.Failure(OcrFailure.TextRecognition(exception)).also {
                OcrDiagnostics.log(it.reason)
            }
        }
    }
}

internal fun String.toOcrResult(): OcrResult =
    if (isBlank()) OcrResult.NoText else OcrResult.Text(this)
