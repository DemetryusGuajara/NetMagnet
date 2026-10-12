package com.example.ui.crop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onCropSuccess: (File) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf(false) }

    LaunchedEffect(imageUri) {
        try {
            val bitmap = loadBitmapFromUri(context, imageUri)
            loadedBitmap = bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            loadError = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Text(
                    text = stringResource(R.string.crop_icon_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.crop_icon_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Crop Viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = loadedBitmap
                    if (bmp != null) {
                        CropCanvas(
                            bitmap = bmp,
                            onCropApply = { croppedBmp ->
                                val savedFile = saveCroppedIcon(context, croppedBmp)
                                onCropSuccess(savedFile)
                            },
                            onCancel = onDismiss
                        )
                    } else if (loadError) {
                        Text(
                            text = "Error loading image",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CropCanvas(
    bitmap: Bitmap,
    onCropApply: (Bitmap) -> Unit,
    onCancel: () -> Unit
) {
    val density = LocalDensity.current
    val cropSizeDp = 260.dp
    val cropSizePx = with(density) { cropSizeDp.toPx() }

    val bmpWidth = bitmap.width.toFloat()
    val bmpHeight = bitmap.height.toFloat()

    // Minimum scale required to ensure the crop box is completely covered in BOTH dimensions
    // This ensures the image always fills the crop square without empty space
    val minScale = max(cropSizePx / bmpWidth, cropSizePx / bmpHeight)
    var scale by remember { mutableStateOf(minScale) }
    var panOffsetX by remember { mutableStateOf(0f) }
    var panOffsetY by remember { mutableStateOf(0f) }

    // Helper to clamp offsets to ensure no empty space appears inside crop box
    // At minimum scale, lock position to center (no pan allowed)
    fun clampOffset(s: Float, ox: Float, oy: Float): Pair<Float, Float> {
        val currentW = bmpWidth * s
        val currentH = bmpHeight * s
        val maxOx = max(0f, (currentW - cropSizePx) / 2f)
        val maxOy = max(0f, (currentH - cropSizePx) / 2f)
        
        // At minimum scale, lock to center (no pan)
        val clampedX = if (s <= minScale + 0.001f) 0f else ox.coerceIn(-maxOx, maxOx)
        val clampedY = if (s <= minScale + 0.001f) 0f else oy.coerceIn(-maxOy, maxOy)
        return Pair(clampedX, clampedY)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            // Interactive Area
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(bitmap) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(minScale, minScale * 6f)
                            val rawOx = panOffsetX + pan.x
                            val rawOy = panOffsetY + pan.y
                            val (clampedX, clampedY) = clampOffset(newScale, rawOx, rawOy)
                            scale = newScale
                            panOffsetX = clampedX
                            panOffsetY = clampedY
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // Image drawn with transform - USE ContentScale.Crop to maintain aspect ratio!
                val displayW = with(density) { (bmpWidth * scale).toDp() }
                val displayH = with(density) { (bmpHeight * scale).toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(panOffsetX.roundToInt(), panOffsetY.roundToInt()) }
                        .size(displayW, displayH)
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Source Image",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop  // Maintains aspect ratio, crops to fill
                    )
                }

                // Shading Overlay: 50% black outside the crop square, 0% inside
                val borderColor = MaterialTheme.colorScheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val canvasWidth = size.width
                    val canvasHeight = size.height

                    val cropLeft = (canvasWidth - cropSizePx) / 2f
                    val cropTop = (canvasHeight - cropSizePx) / 2f
                    val cropRight = cropLeft + cropSizePx
                    val cropBottom = cropTop + cropSizePx

                    // Full canvas dark overlay
                    val path = Path().apply {
                        fillType = PathFillType.EvenOdd
                        // Outer rect
                        addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                        // Inner cutout
                        addRect(Rect(cropLeft, cropTop, cropRight, cropBottom))
                    }
                    drawPath(path, color = Color.Black.copy(alpha = 0.55f))

                    // Border around the crop square
                    drawRect(
                        color = borderColor,
                        topLeft = Offset(cropLeft, cropTop),
                        size = Size(cropSizePx, cropSizePx),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.crop_cancel))
            }

            Button(
                onClick = {
                    // Calculate crop area in bitmap coordinates
                    val srcCropSize = cropSizePx / scale
                    val srcCenterX = (bmpWidth / 2f) - (panOffsetX / scale)
                    val srcCenterY = (bmpHeight / 2f) - (panOffsetY / scale)

                    var x0 = (srcCenterX - srcCropSize / 2f).toInt()
                    var y0 = (srcCenterY - srcCropSize / 2f).toInt()
                    var w = srcCropSize.toInt()
                    var h = srcCropSize.toInt()

                    x0 = max(0, min(x0, bitmap.width - 1))
                    y0 = max(0, min(y0, bitmap.height - 1))
                    w = min(w, bitmap.width - x0)
                    h = min(h, bitmap.height - y0)
                    val finalDim = min(w, h)

                    if (finalDim > 0) {
                        val cropped = Bitmap.createBitmap(bitmap, x0, y0, finalDim, finalDim)
                        val scaled = Bitmap.createScaledBitmap(cropped, 512, 512, true)
                        onCropApply(scaled)
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = stringResource(R.string.crop_confirm),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
}

private fun saveCroppedIcon(context: Context, bitmap: Bitmap): File {
    val iconsDir = File(context.filesDir, "icons").apply { if (!exists()) mkdirs() }
    val iconFile = File(iconsDir, "icon_${System.currentTimeMillis()}.png")
    FileOutputStream(iconFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    return iconFile
}
