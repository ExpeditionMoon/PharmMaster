package com.moon.pharm.prescription.ocr

sealed interface OcrResult {
    data class Text(val value: String) : OcrResult

    data object NoText : OcrResult

    data class Failure(val reason: OcrFailure) : OcrResult
}

sealed interface OcrFailure {
    val cause: Throwable?

    data class ImageInput(
        override val cause: Throwable?
    ) : OcrFailure

    data class TextRecognition(
        override val cause: Throwable
    ) : OcrFailure
}
