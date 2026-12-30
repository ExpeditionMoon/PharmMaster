package com.moon.pharm.prescription.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moon.pharm.domain.model.prescription.PrescriptionException
import com.moon.pharm.domain.result.DataResourceResult
import com.moon.pharm.domain.usecase.prescription.ExtractDrugNamesFromOcrUseCase
import com.moon.pharm.prescription.ocr.OcrTextExtractor
import com.moon.pharm.prescription.ocr.OcrResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrescriptionViewModel @Inject constructor(
    private val ocrTextExtractor: OcrTextExtractor,
    private val extractDrugNamesUseCase: ExtractDrugNamesFromOcrUseCase
) : ViewModel() {

    private val _uiEvent = MutableSharedFlow<PrescriptionUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    private val _uiState = MutableStateFlow<PrescriptionUiState>(PrescriptionUiState.Idle)
    val uiState = _uiState.asStateFlow()

    private var latestImageUri: Uri? = null
    private var latestOcrText: String? = null

    fun onCameraOcrResult(result: OcrResult) {
        if (_uiState.value is PrescriptionUiState.Loading) return
        latestImageUri = null
        latestOcrText = null
        viewModelScope.launch {
            _uiState.value = PrescriptionUiState.Loading
            handleOcrResult(result)
        }
    }

    fun analyzeImageFromUri(uri: Uri) {
        if (_uiState.value is PrescriptionUiState.Loading) return
        latestImageUri = uri
        latestOcrText = null
        viewModelScope.launch {
            _uiState.value = PrescriptionUiState.Loading
            handleOcrResult(ocrTextExtractor.extractTextFromUri(uri))
        }
    }

    fun retry() {
        latestOcrText?.let(::submitOcrText)
            ?: latestImageUri?.let(::analyzeImageFromUri)
    }

    fun openManualMedicationReview() {
        viewModelScope.launch {
            _uiEvent.emit(PrescriptionUiEvent.NavigateToMedicationReview(emptyList()))
            _uiState.value = PrescriptionUiState.Idle
        }
    }

    private fun submitOcrText(rawText: String) {
        if (_uiState.value is PrescriptionUiState.Loading) return
        latestOcrText = rawText
        viewModelScope.launch {
            _uiState.value = PrescriptionUiState.Loading
            processTextWithAi(rawText)
        }
    }

    private suspend fun handleOcrResult(result: OcrResult) {
        when (result) {
            is OcrResult.Text -> {
                latestOcrText = result.value
                processTextWithAi(result.value)
            }
            OcrResult.NoText -> {
                _uiState.value = PrescriptionUiState.Error(PrescriptionError.OCR_NO_TEXT)
            }
            is OcrResult.Failure -> {
                _uiState.value = PrescriptionUiState.Error(PrescriptionError.OCR_PROCESSING)
            }
        }
    }

    private suspend fun processTextWithAi(rawText: String) {
        when (val result = extractDrugNamesUseCase(rawText)) {
            is DataResourceResult.Success -> {
                val medicationNames = result.resultData
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinct()

                if (medicationNames.isEmpty()) {
                    _uiState.value = PrescriptionUiState.Error(PrescriptionError.EMPTY_RESULT)
                } else {
                    navigateToMedicationReview(medicationNames)
                }
            }
            is DataResourceResult.Failure -> {
                _uiState.value = PrescriptionUiState.Error(result.exception.toPrescriptionError())
            }
            DataResourceResult.Loading -> Unit
        }
    }

    private suspend fun navigateToMedicationReview(medicationNames: List<String> = emptyList()) {
        _uiEvent.emit(
            PrescriptionUiEvent.NavigateToMedicationReview(scannedMedicationNames = medicationNames)
        )
        _uiState.value = PrescriptionUiState.Idle
    }

    private fun Throwable.toPrescriptionError(): PrescriptionError = when (this) {
        PrescriptionException.Network -> PrescriptionError.NETWORK
        PrescriptionException.DrugNameNotFound -> PrescriptionError.EMPTY_RESULT
        PrescriptionException.OcrNoText -> PrescriptionError.OCR_NO_TEXT
        else -> PrescriptionError.GEMINI
    }
}
