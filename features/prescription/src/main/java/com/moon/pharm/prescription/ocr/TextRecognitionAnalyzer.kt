package com.moon.pharm.prescription.ocr

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions

class TextRecognitionAnalyzer(
    private val onResult: (OcrResult) -> Unit,
    private val onComplete: () -> Unit = {}
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val image = try {
            imageProxy.image?.let { mediaImage ->
                InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            }
        } catch (exception: Exception) {
            reportFailure(imageProxy, OcrFailure.ImageInput(exception))
            return
        }

        if (image == null) {
            reportFailure(imageProxy, OcrFailure.ImageInput(cause = null))
            return
        }

        try {
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    onResult(visionText.text.toOcrResult())
                }
                .addOnFailureListener { exception ->
                    val failure = OcrFailure.TextRecognition(exception)
                    OcrDiagnostics.log(failure)
                    onResult(OcrResult.Failure(failure))
                }
                .addOnCompleteListener {
                    imageProxy.close()
                    onComplete()
                }
        } catch (exception: Exception) {
            reportFailure(imageProxy, OcrFailure.TextRecognition(exception))
        }
    }

    private fun reportFailure(imageProxy: ImageProxy, failure: OcrFailure) {
        imageProxy.close()
        OcrDiagnostics.log(failure)
        onResult(OcrResult.Failure(failure))
        onComplete()
    }
}
