package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleGalleryItem
import com.example.domain.model.BigAppleStyle
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface BigAppleUiState {
    data object Idle : BigAppleUiState
    data object Loading : BigAppleUiState
    data class Success(val item: BigAppleGalleryItem, val bitmap: Bitmap) : BigAppleUiState
    data class Error(val message: String) : BigAppleUiState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigAppleWorkspaceSheet(
    state: BigAppleUiState,
    gallery: List<BigAppleGalleryItem>,
    initialPrompt: String = "",
    preferredLanguage: String = "en",
    statusBanner: String? = null,
    onDismissBanner: () -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onTranscribeAudio: (suspend (ByteArray, String, String) -> Result<String>)? = null,
    onGenerate: (
        prompt: String,
        style: BigAppleStyle,
        aspectRatio: BigAppleAspectRatio,
        referenceBitmap: Bitmap?,
        postToChat: Boolean
    ) -> Unit,
    onSendGalleryItemToChat: (BigAppleGalleryItem) -> Unit = {},
    onDeleteGalleryItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var prompt by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var selectedStyle by remember { mutableStateOf(BigAppleStyle.REALISTIC) }
    var selectedRatio by remember { mutableStateOf(BigAppleAspectRatio.SQUARE_1_1) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var postToChat by remember { mutableStateOf(true) }
    var bitmapToExport by remember { mutableStateOf<Bitmap?>(null) }
    var filePathToExport by remember { mutableStateOf<String?>(null) }
    var expandedImagePreview by remember { mutableStateOf<ImagePreviewData?>(null) }

    val voiceInputManager = remember(context, scope, onTranscribeAudio) {
        VoiceInputManager(
            context = context,
            scope = scope,
            onTranscriptUpdate = { prompt = it },
            onErrorMessage = onStatusMessage,
            onTranscribeAudio = onTranscribeAudio
        )
    }

    DisposableEffect(voiceInputManager) {
        onDispose { voiceInputManager.destroy() }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceInputManager.startListening(prompt, preferredLanguage)
        } else {
            onStatusMessage(context.getString(R.string.voice_permission_denied))
        }
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = VoiceInputManager.extractSpokenResults(result.data)
            if (spoken.isNotBlank()) {
                prompt = VoiceInputManager.mergeTranscript(prompt, spoken)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = runCatching {
                    withContext(Dispatchers.IO) {
                        decodeSampledBitmapFromUri(context, uri)
                    }
                }
                decoded.onSuccess { bmp ->
                    if (bmp != null) {
                        referenceBitmap = bmp
                    } else {
                        onStatusMessage("Could not read selected reference image.")
                    }
                }.onFailure { err ->
                    onStatusMessage(err.localizedMessage ?: "Failed to load reference image.")
                }
            }
        }
    }

    val exportImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bmp = bitmapToExport
        val filePath = filePathToExport
        bitmapToExport = null
        filePathToExport = null
        if (uri != null && (bmp != null || !filePath.isNullOrBlank())) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            if (!filePath.isNullOrBlank()) {
                                File(filePath).inputStream().use { input -> input.copyTo(out) }
                            } else if (bmp != null) {
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                        } ?: error("Unable to open destination file.")
                    }
                }
                res.onSuccess {
                    onStatusMessage("Artwork saved.")
                }.onFailure { err ->
                    onStatusMessage(err.localizedMessage ?: "Failed to save image.")
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEC4899).copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "AI Image Studio",
                            tint = Color(0xFFEC4899),
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "AI Image Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Gemini image synthesis, style presets & chat display",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close studio", tint = palette.textSecondary)
                }
            }

            ModalStatusBanner(message = statusBanner, onDismiss = onDismissBanner)

            // Prompt & Reference Image
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe what you want to create or edit") },
                placeholder = { Text("e.g., Futuristic electric sports car under neon rain in Tokyo") },
                minLines = 2,
                maxLines = 4,
                trailingIcon = {
                    IconButton(
                        enabled = !voiceInputManager.isTranscribing,
                        onClick = {
                            if (voiceInputManager.isListening) {
                                voiceInputManager.stopListening()
                            } else {
                                when (voiceInputManager.resolveAvailableEngine(preferredLanguage)) {
                                    VoiceInputEngine.SYSTEM_SPEECH,
                                    VoiceInputEngine.GEMINI_AUDIO_FALLBACK -> {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            voiceInputManager.startListening(prompt, preferredLanguage)
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                    VoiceInputEngine.INTENT_ACTIVITY -> {
                                        val intent = VoiceInputManager.createRecognizeSpeechIntent(
                                            preferredLanguage = preferredLanguage,
                                            promptHint = context.getString(R.string.voice_activity_prompt),
                                            callingPackage = context.packageName
                                        )
                                        try {
                                            speechActivityLauncher.launch(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            onStatusMessage(context.getString(R.string.voice_not_available))
                                        }
                                    }
                                    VoiceInputEngine.UNAVAILABLE -> {
                                        onStatusMessage(context.getString(R.string.voice_not_available))
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("bigapple_voice_button")
                    ) {
                        when {
                            voiceInputManager.isTranscribing -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AccentBlue
                            )
                            voiceInputManager.isListening -> Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.voice_input_stop),
                                tint = AccentBlue
                            )
                            else -> Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.voice_input_start),
                                tint = palette.textSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bigapple_prompt_input")
            )

            AnimatedVisibility(visible = voiceInputManager.isBusy) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (voiceInputManager.isTranscribing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentBlue
                                )
                                Text(
                                    text = stringResource(R.string.voice_input_transcribing),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            } else {
                                VoiceWaveformVisualizer(rmsLevel = voiceInputManager.rmsLevel)
                                Text(
                                    text = "${stringResource(R.string.voice_input_listening)} ${VoiceInputManager.formatElapsedDuration(voiceInputManager.elapsedSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (!voiceInputManager.isTranscribing) {
                            Text(
                                text = stringResource(R.string.voice_input_stop),
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { voiceInputManager.stopListening() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (referenceBitmap == null) "Reference Image" else "Change Reference")
                }

                if (referenceBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.secondaryBg,
                        border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                bitmap = referenceBitmap!!.asImageBitmap(),
                                contentDescription = "Reference image",
                                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text("Edit mode", style = MaterialTheme.typography.labelSmall, color = AccentBlue)
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove reference",
                                modifier = Modifier.size(16.dp).clickable { referenceBitmap = null },
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // Aspect Ratios
            Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BigAppleAspectRatio.entries) { ratio ->
                    val selected = selectedRatio == ratio
                    FilterChip(
                        selected = selected,
                        onClick = { selectedRatio = ratio },
                        label = { Text(ratio.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentBlue.copy(alpha = 0.22f),
                            selectedLabelColor = AccentBlue
                        )
                    )
                }
            }

            // Style Presets
            Text("Style", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BigAppleStyle.entries) { style ->
                    val selected = selectedStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { selectedStyle = style },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentPurple.copy(alpha = 0.22f),
                            selectedLabelColor = AccentPurple
                        )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Display in chat conversation",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Post the generated prompt and image into chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = postToChat,
                        onCheckedChange = { postToChat = it },
                        modifier = Modifier.testTag("ai_image_studio_post_to_chat_switch")
                    )
                }
            }

            Button(
                onClick = {
                    if (prompt.isNotBlank()) {
                        onGenerate(prompt, selectedStyle, selectedRatio, referenceBitmap, postToChat)
                    }
                },
                enabled = prompt.isNotBlank() && state !is BigAppleUiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bigapple_generate_button")
            ) {
                if (state is BigAppleUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Generating with Gemini (20–50s)…")
                } else {
                    Icon(Icons.Outlined.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (referenceBitmap != null) "Edit Image with Gemini" else "Generate Image")
                }
            }

            // Active Output Area
            when (state) {
                is BigAppleUiState.Loading -> {
                    ImageSynthesisShimmerBox(
                        prompt = "“$prompt”",
                        subtitle = "AI Image Studio is synthesizing…"
                    )
                }

                is BigAppleUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is BigAppleUiState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.secondaryBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val localPath = state.item.localFilePath
                                        val model: Any = if (localPath.isNotBlank() && File(localPath).exists()) {
                                            File(localPath)
                                        } else {
                                            state.bitmap
                                        }
                                        expandedImagePreview = ImagePreviewData(
                                            model = model,
                                            title = "BIGAPPLE Artwork",
                                            prompt = state.item.prompt,
                                            subtitle = "${state.item.styleLabel} · ${state.item.aspectRatioLabel}",
                                            localFilePath = localPath.takeIf { it.isNotBlank() },
                                            bitmap = state.bitmap
                                        )
                                    }
                                    .testTag("bigapple_result_image_preview")
                            ) {
                                val localPath = state.item.localFilePath
                                val activeModel: Any = if (localPath.isNotBlank() && File(localPath).exists()) {
                                    File(localPath)
                                } else {
                                    state.bitmap
                                }
                                AsyncImage(
                                    model = activeModel,
                                    contentDescription = state.item.prompt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.FillWidth
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomOutMap,
                                            contentDescription = "Expand generated artwork",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Expand",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        filePathToExport = null
                                        bitmapToExport = state.bitmap
                                        exportImageLauncher.launch("mmc_bolt_${System.currentTimeMillis()}.png")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onGenerate(state.item.prompt, selectedStyle, selectedRatio, referenceBitmap, postToChat)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { referenceBitmap = state.bitmap },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (!postToChat) {
                                OutlinedButton(
                                    onClick = {
                                        onSendGalleryItemToChat(state.item)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_image_studio_send_to_chat_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Display in Chat")
                                }
                            }
                        }
                    }
                }

                BigAppleUiState.Idle -> Unit
            }

            // Image Gallery (rendered in 2-column rows inside main scroll container to avoid nested scrolling conflicts)
            if (gallery.isNotEmpty()) {
                Text(
                    text = "Studio Gallery (${gallery.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gallery.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.secondaryBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clickable {
                                                    expandedImagePreview = ImagePreviewData(
                                                        model = File(item.localFilePath),
                                                        title = "BIGAPPLE Gallery",
                                                        prompt = item.prompt,
                                                        subtitle = "${item.styleLabel} · ${item.aspectRatioLabel}",
                                                        localFilePath = item.localFilePath
                                                    )
                                                }
                                                .testTag("bigapple_gallery_item_${item.id}")
                                        ) {
                                            AsyncImage(
                                                model = File(item.localFilePath),
                                                contentDescription = item.prompt,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Row(
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clickable {
                                                            bitmapToExport = null
                                                            filePathToExport = item.localFilePath
                                                            exportImageLauncher.launch("bigapple_${item.id}.png")
                                                        }
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.Black.copy(alpha = 0.65f)
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.Download,
                                                            contentDescription = "Save image",
                                                            tint = Color.White,
                                                            modifier = Modifier.padding(6.dp).size(15.dp)
                                                        )
                                                    }
                                                }
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clickable { onDeleteGalleryItem(item.id) }
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.Black.copy(alpha = 0.65f)
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.DeleteOutline,
                                                            contentDescription = "Delete image",
                                                            tint = Color.White,
                                                            modifier = Modifier.padding(6.dp).size(15.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.prompt,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = AccentBlue.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        onSendGalleryItemToChat(item)
                                                        onDismiss()
                                                    }
                                                    .testTag("bigapple_gallery_send_chat_${item.id}")
                                            ) {
                                                Text(
                                                    text = "Chat",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AccentBlue,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    expandedImagePreview?.let { preview ->
        ImagePreviewOverlay(
            preview = preview,
            onDismiss = { expandedImagePreview = null },
            onStatusMessage = onStatusMessage
        )
    }
}
