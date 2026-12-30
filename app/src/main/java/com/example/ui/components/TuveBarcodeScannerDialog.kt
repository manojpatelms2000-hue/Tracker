package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SheetEmeraldLight
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import kotlinx.coroutines.delay

@Composable
fun TuveBarcodeScannerDialog(
    initialLines: List<String>,
    onDismiss: () -> Unit,
    onDone: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val scannedItems = remember {
        mutableStateListOf<String>().apply {
            addAll(initialLines.map { it.trim() }.filter { it.isNotEmpty() })
        }
    }
    var lastStatusText by remember { mutableStateOf<String?>(null) }
    var lastStatusIsDuplicate by remember { mutableStateOf(false) }
    var statusTick by remember { mutableLongStateOf(0L) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastScanValue by remember { mutableStateOf("") }
    var lastScanAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(statusTick) {
        if (statusTick > 0L) {
            delay(1800L)
            lastStatusText = null
        }
    }

    fun handleBarcodeDetected(raw: String) {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return
        val now = System.currentTimeMillis()
        // Prevent rapid duplicate frame triggers for the same barcode
        if (cleaned.equals(lastScanValue, ignoreCase = true) && (now - lastScanAtMs) < 1400L) {
            return
        }
        lastScanValue = cleaned
        lastScanAtMs = now

        val alreadyExists = scannedItems.any { it.equals(cleaned, ignoreCase = true) }
        if (alreadyExists) {
            lastStatusText = "Already added: $cleaned"
            lastStatusIsDuplicate = true
            statusTick = now
        } else {
            scannedItems.add(cleaned)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            lastStatusText = "Added: $cleaned"
            lastStatusIsDuplicate = false
            statusTick = now
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (hasCameraPermission && cameraError == null) {
                BarcodeCameraPreview(
                    torchEnabled = torchEnabled,
                    onHasFlashChanged = { hasFlashUnit = it },
                    onBarcodeScanned = ::handleBarcodeDetected,
                    onCameraError = { msg -> cameraError = msg },
                    modifier = Modifier.fillMaxSize()
                )
                ScannerReticleOverlay(modifier = Modifier.fillMaxSize())
            } else {
                CameraUnavailablePane(
                    permissionDenied = !hasCameraPermission,
                    errorMessage = cameraError,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onClose = onDismiss,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top overlay bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("scanner_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close scanner",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scan TUVE SL NO",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Point at barcode or QR — adds one per line",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasCameraPermission && hasFlashUnit && cameraError == null) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier.testTag("scanner_torch_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = if (torchEnabled) "Turn flash off" else "Turn flash on",
                            tint = if (torchEnabled) Color(0xFFFCE8B2) else Color.White
                        )
                    }
                }
            }

            // Scan feedback pill
            AnimatedVisibility(
                visible = lastStatusText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 190.dp)
            ) {
                lastStatusText?.let { feedback ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (lastStatusIsDuplicate) {
                            Color(0xFF5C4300).copy(alpha = 0.92f)
                        } else {
                            Color(0xFF0A3818).copy(alpha = 0.94f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (lastStatusIsDuplicate) Color(0xFFFCE8B2) else SheetEmeraldLight
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (lastStatusIsDuplicate) Icons.Rounded.QrCodeScanner else Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (lastStatusIsDuplicate) Color(0xFFFCE8B2) else SheetEmeraldLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = feedback,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Bottom scanned list & Done bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TUVE Numbers (${scannedItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (scannedItems.isNotEmpty()) {
                            TextButton(
                                onClick = { scannedItems.clear() },
                                modifier = Modifier.testTag("scanner_clear_all_button")
                            ) {
                                Text("Clear all")
                            }
                        }
                    }

                    if (scannedItems.isEmpty()) {
                        Text(
                            text = "No serial numbers scanned yet. Align a barcode inside the frame to add it automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val chipScroll = rememberScrollState()
                        LaunchedEffect(scannedItems.size) {
                            chipScroll.animateScrollTo(chipScroll.maxValue)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(chipScroll),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            scannedItems.forEachIndexed { idx, value ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = value,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        IconButton(
                                            onClick = { scannedItems.removeAt(idx) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove $value",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_cancel_button")
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = { onDone(scannedItems.toList()) },
                            modifier = Modifier
                                .weight(2f)
                                .testTag("scanner_done_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (scannedItems.isEmpty()) "Done" else "Use ${scannedItems.size} Scanned"
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun BarcodeCameraPreview(
    torchEnabled: Boolean,
    onHasFlashChanged: (Boolean) -> Unit,
    onBarcodeScanned: (String) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(torchEnabled, cameraRef) {
        val cam = cameraRef ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(torchEnabled)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                cameraProviderRef = provider

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstNotNullOfOrNull { barcode ->
                                    barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() }
                                }
                                if (raw != null) {
                                    mainExecutor.execute { onBarcodeScanned(raw) }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                provider.unbindAll()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                val cam = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
                cameraRef = cam
                onHasFlashChanged(cam.cameraInfo.hasFlashUnit())
            }.onFailure { err ->
                onCameraError(err.localizedMessage ?: "Camera preview is unavailable on this device.")
            }
        }, mainExecutor)

        onDispose {
            runCatching {
                cameraRef?.cameraControl?.enableTorch(false)
                cameraProviderRef?.unbindAll()
            }
            scanner.close()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun ScannerReticleOverlay(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        drawRect(color = Color.Black.copy(alpha = 0.45f))

        val boxW = size.width * 0.78f
        val boxH = (size.height * 0.22f).coerceIn(140.dp.toPx(), 230.dp.toPx())
        val left = (size.width - boxW) / 2f
        val top = (size.height - boxH) / 2f - 48.dp.toPx()

        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            blendMode = BlendMode.Clear
        )

        val cornerLen = 28.dp.toPx()
        val strokePx = 4.dp.toPx()
        val accent = SheetEmeraldLight

        // Subtle frame outline
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Four corner brackets
        val corners = listOf(
            // Top-left
            Offset(left, top + cornerLen) to Offset(left, top),
            Offset(left, top) to Offset(left + cornerLen, top),
            // Top-right
            Offset(left + boxW - cornerLen, top) to Offset(left + boxW, top),
            Offset(left + boxW, top) to Offset(left + boxW, top + cornerLen),
            // Bottom-left
            Offset(left, top + boxH - cornerLen) to Offset(left, top + boxH),
            Offset(left, top + boxH) to Offset(left + cornerLen, top + boxH),
            // Bottom-right
            Offset(left + boxW - cornerLen, top + boxH) to Offset(left + boxW, top + boxH),
            Offset(left + boxW, top + boxH) to Offset(left + boxW, top + boxH - cornerLen)
        )
        corners.forEach { (start, end) ->
            drawLine(
                color = accent,
                start = start,
                end = end,
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Center scan guide line
        drawLine(
            color = accent.copy(alpha = 0.65f),
            start = Offset(left + 16.dp.toPx(), top + boxH / 2f),
            end = Offset(left + boxW - 16.dp.toPx(), top + boxH / 2f),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun CameraUnavailablePane(
    permissionDenied: Boolean,
    errorMessage: String?,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xFF121517))
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = SheetEmeraldLight,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (permissionDenied) "Camera Permission Needed" else "Camera Unavailable",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (permissionDenied) {
                "Allow camera access to scan TUVE serial number barcodes directly into this work order."
            } else {
                errorMessage ?: "Could not open camera on this device. You can still type TUVE serial numbers manually."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        if (permissionDenied) {
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.testTag("scanner_grant_permission_button")
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Allow Camera Access")
            }
        } else {
            OutlinedButton(onClick = onClose) {
                Text("Back to Form", color = Color.White)
            }
        }
    }
}
