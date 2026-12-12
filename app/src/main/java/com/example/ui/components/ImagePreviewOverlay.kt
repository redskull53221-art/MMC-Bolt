package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Immutable
data class ImagePreviewData(
    val model: Any,
    val title: String,
    val prompt: String? = null,
    val subtitle: String? = null,
    val localFilePath: String? = null,
    val bitmap: Bitmap? = null,
    val showStudioShortcut: Boolean = false
)

internal object ImagePreviewZoomMath {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
    const val DOUBLE_TAP_SCALE = 2.5f

    fun clampScale(targetScale: Float): Float = targetScale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun clampPanOffset(
        offset: Offset,
        scale: Float,
        viewportSize: IntSize
    ): Offset {
        if (scale <= 1.01f || viewportSize.width <= 0 || viewportSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = ((viewportSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((viewportSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = offset.x.coerceIn(-maxX, maxX),
            y = offset.y.coerceIn(-maxY, maxY)
        )
    }

    fun nextDoubleTapScale(currentScale: Float): Float =
        if (currentScale > 1.25f) MIN_SCALE else DOUBLE_TAP_SCALE
}

@Composable
fun ImagePreviewOverlay(
    preview: ImagePreviewData,
    onDismiss: () -> Unit,
    onStatusMessage: (String) -> Unit = {},
    onOpenStudio: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var scale by remember(preview) { mutableFloatStateOf(1f) }
    var panOffset by remember(preview) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var showHud by remember(preview) { mutableStateOf(true) }
    var painterState by remember(preview) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    val canExportLocally = remember(preview) {
        !preview.localFilePath.isNullOrBlank() || preview.bitmap != null
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            val filePath = preview.localFilePath
                            val bmp = preview.bitmap
                            when {
                                !filePath.isNullOrBlank() && File(filePath).exists() -> {
                                    File(filePath).inputStream().use { input -> input.copyTo(out) }
                                }
                                bmp != null -> {
                                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                else -> error("No local image data available to save.")
                            }
                        } ?: error("Unable to open destination file.")
                    }
                }
                res.onSuccess {
                    onStatusMessage(context.getString(R.string.image_preview_saved))
                }.onFailure { err ->
                    onStatusMessage(err.localizedMessage ?: context.getString(R.string.image_preview_save_failed))
                }
            }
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
                .background(Color.Black.copy(alpha = 0.96f))
                .testTag("image_preview_overlay")
        ) {
            // Interactive Coil image stage (pinch-to-zoom, pan, double-tap zoom, single-tap HUD toggle)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(preview) {
                        detectTapGestures(
                            onTap = { showHud = !showHud },
                            onDoubleTap = {
                                val nextScale = ImagePreviewZoomMath.nextDoubleTapScale(scale)
                                scale = nextScale
                                if (nextScale <= 1.01f) {
                                    panOffset = Offset.Zero
                                } else {
                                    panOffset = ImagePreviewZoomMath.clampPanOffset(panOffset, nextScale, viewportSize)
                                }
                            }
                        )
                    }
                    .pointerInput(preview) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = ImagePreviewZoomMath.clampScale(scale * zoom)
                            val candidateOffset = if (newScale > 1.01f) panOffset + pan else Offset.Zero
                            scale = newScale
                            panOffset = ImagePreviewZoomMath.clampPanOffset(candidateOffset, newScale, viewportSize)
                        }
                    }
            ) {
                val imageRequest = remember(preview.model, context) {
                    ImageRequest.Builder(context)
                        .data(preview.model)
                        .crossfade(true)
                        .build()
                }

                AsyncImage(
                    model = imageRequest,
                    contentDescription = preview.prompt ?: preview.title,
                    contentScale = ContentScale.Fit,
                    onState = { painterState = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 24.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                        .testTag("image_preview_coil_image")
                )

                when (painterState) {
                    is AsyncImagePainter.State.Loading -> {
                        CircularProgressIndicator(color = AccentPurple)
                    }
                    is AsyncImagePainter.State.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BrokenImage,
                                    contentDescription = stringResource(R.string.image_preview_load_failed),
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = stringResource(R.string.image_preview_load_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Top Action HUD
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss)
                                .testTag("image_preview_close")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.image_preview_close_cd),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preview.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (scale > 1.05f) {
                                    String.format(Locale.US, "%.1fx · %s", scale, stringResource(R.string.image_preview_zoom_hint))
                                } else {
                                    stringResource(R.string.image_preview_zoom_hint)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (scale > 1.05f) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        scale = 1f
                                        panOffset = Offset.Zero
                                    }
                                    .testTag("image_preview_reset_zoom")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = AccentBlue.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.7f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomOutMap,
                                            contentDescription = stringResource(R.string.image_preview_reset_zoom_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (canExportLocally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        saveDocumentLauncher.launch("mmc_bolt_${System.currentTimeMillis()}.png")
                                    }
                                    .testTag("image_preview_save")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = stringResource(R.string.image_preview_save_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        scope.launch {
                                            val shareResult = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
                                                    val shareFile = File(shareDir, "mmc_bolt_share_${System.currentTimeMillis()}.png")
                                                    val srcPath = preview.localFilePath
                                                    val bmp = preview.bitmap
                                                    when {
                                                        !srcPath.isNullOrBlank() && File(srcPath).exists() -> {
                                                            File(srcPath).copyTo(shareFile, overwrite = true)
                                                        }
                                                        bmp != null -> {
                                                            FileOutputStream(shareFile).use { out ->
                                                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                                                            }
                                                        }
                                                        else -> error("Image file unavailable")
                                                    }
                                                    FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.fileprovider",
                                                        shareFile
                                                    )
                                                }
                                            }
                                            shareResult.onSuccess { contentUri ->
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(Intent.EXTRA_STREAM, contentUri)
                                                    putExtra(Intent.EXTRA_TEXT, preview.prompt ?: preview.title)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                runCatching {
                                                    context.startActivity(
                                                        Intent.createChooser(
                                                            sendIntent,
                                                            context.getString(R.string.image_preview_share_chooser)
                                                        )
                                                    )
                                                }.onFailure {
                                                    onStatusMessage(context.getString(R.string.export_no_share_app))
                                                }
                                            }.onFailure { err ->
                                                onStatusMessage(err.localizedMessage ?: context.getString(R.string.image_preview_share_failed))
                                            }
                                        }
                                    }
                                    .testTag("image_preview_share")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = stringResource(R.string.image_preview_share_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (preview.showStudioShortcut && onOpenStudio != null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = AccentPurple.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenStudio()
                                    }
                                    .testTag("image_preview_open_studio")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoFixHigh,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.image_preview_studio_action),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Caption Card
            AnimatedVisibility(
                visible = showHud && (!preview.prompt.isNullOrBlank() || !preview.subtitle.isNullOrBlank()),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.74f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .heightIn(max = 120.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!preview.subtitle.isNullOrBlank()) {
                            Text(
                                text = preview.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentPurple,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!preview.prompt.isNullOrBlank()) {
                            Text(
                                text = preview.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }
    }
}
