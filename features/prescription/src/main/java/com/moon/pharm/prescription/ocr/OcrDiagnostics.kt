package com.moon.pharm.prescription.ocr

import android.util.Log
import com.google.mlkit.common.MlKitException

internal object OcrDiagnostics {
    private const val TAG = "PrescriptionOcr"

    fun log(failure: OcrFailure) {
        val cause = failure.cause
        val category = when (failure) {
            is OcrFailure.ImageInput -> "image_input"
            is OcrFailure.TextRecognition -> "text_recognition"
        }
        val exceptionType = cause?.javaClass?.name ?: "none"
        val mlKitErrorCode = (cause as? MlKitException)?.errorCode?.toString() ?: "none"

        Log.e(
            TAG,
            "Korean OCR failed. category=$category, exception=$exceptionType, mlKitCode=$mlKitErrorCode"
        )
    }
}
