package com.moon.pharm.prescription.screen

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moon.pharm.designsystem.component.button.PharmPrimaryButton
import com.moon.pharm.designsystem.component.card.InfoCardType
import com.moon.pharm.designsystem.component.card.PharmInfoCard
import com.moon.pharm.designsystem.component.progress.CircularProgressBar
import com.moon.pharm.designsystem.theme.PharmMasterTheme
import com.moon.pharm.designsystem.theme.PharmTheme
import com.moon.pharm.designsystem.util.ThemePreviews
import com.moon.pharm.prescription.R
import com.moon.pharm.prescription.ocr.OcrResult
import com.moon.pharm.prescription.viewmodel.PrescriptionError
import com.moon.pharm.prescription.viewmodel.PrescriptionUiEvent
import com.moon.pharm.prescription.viewmodel.PrescriptionUiState
import com.moon.pharm.prescription.viewmodel.PrescriptionViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun PrescriptionScreen(
    viewModel: PrescriptionViewModel = hiltViewModel(),
    onNavigateToMedicationReview: (List<String>) -> Unit
) {
    val context = LocalContext.current
    var showCamera by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isLoading = uiState is PrescriptionUiState.Loading
    val permissionRequiredMessage = stringResource(id = R.string.toast_camera_permission_required)

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is PrescriptionUiEvent.NavigateToMedicationReview -> {
                    onNavigateToMedicationReview(event.scannedMedicationNames)
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                showCamera = false
                viewModel.analyzeImageFromUri(uri)
            }
        }
    )
    val selectImageFromGallery = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showCamera = true
        } else {
            Toast.makeText(context, permissionRequiredMessage, Toast.LENGTH_SHORT).show()
        }
    }

    if (showCamera) {
        CameraPreviewScreen(
            onOcrResult = { result ->
                viewModel.onCameraOcrResult(result)
                if (result is OcrResult.Text) {
                    showCamera = false
                }
            },
            onSelectFromGallery = selectImageFromGallery,
            onManualEntry = viewModel::openManualMedicationReview
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = stringResource(id = R.string.prescription_select_method_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(30.dp))

            PharmPrimaryButton(
                text = stringResource(id = R.string.prescription_btn_camera),
                onClick = {
                    val permission = Manifest.permission.CAMERA
                    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                        showCamera = true
                    } else {
                        permissionLauncher.launch(permission)
                    }
                },
                enabled = !isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            PharmPrimaryButton(
                text = stringResource(id = R.string.prescription_btn_gallery),
                onClick = selectImageFromGallery,
                enabled = !isLoading
            )

            Spacer(modifier = Modifier.height(8.dp))

            PharmInfoCard(
                message = stringResource(id = R.string.prescription_security_notice),
                type = InfoCardType.NOTICE
            )

            if (uiState is PrescriptionUiState.Error) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(id = (uiState as PrescriptionUiState.Error).type.messageResId()),
                    color = PharmTheme.colors.error,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                PharmPrimaryButton(
                    text = stringResource(id = R.string.prescription_btn_retry),
                    onClick = viewModel::retry
                )
                Spacer(modifier = Modifier.height(8.dp))
                PharmPrimaryButton(
                    text = stringResource(id = R.string.prescription_btn_manual_entry),
                    onClick = viewModel::openManualMedicationReview
                )
            }
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PharmTheme.colors.onSurface.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressBar()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(id = R.string.prescription_analyzing_loading),
                    color = PharmTheme.colors.surface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun PrescriptionError.messageResId(): Int = when (this) {
    PrescriptionError.GEMINI -> R.string.prescription_error_gemini
    PrescriptionError.NETWORK -> R.string.prescription_error_network
    PrescriptionError.EMPTY_RESULT -> R.string.prescription_error_empty_result
    PrescriptionError.OCR_NO_TEXT -> R.string.prescription_error_ocr_no_text
    PrescriptionError.OCR_PROCESSING -> R.string.prescription_error_ocr_processing
}

@ThemePreviews
@Composable
private fun PrescriptionScreenDefaultPreview() {
    PharmMasterTheme {
        Box(modifier = Modifier.fillMaxSize().background(PharmTheme.colors.background)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(id = R.string.prescription_select_method_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = PharmTheme.colors.onSurface
                )
                Spacer(modifier = Modifier.height(30.dp))

                PharmPrimaryButton(
                    text = stringResource(id = R.string.prescription_btn_camera),
                    onClick = {},
                    enabled = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                PharmPrimaryButton(
                    text = stringResource(id = R.string.prescription_btn_gallery),
                    onClick = {},
                    enabled = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                PharmInfoCard(
                    message = stringResource(id = R.string.prescription_security_notice),
                    type = InfoCardType.NOTICE
                )
            }
        }
    }
}
