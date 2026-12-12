package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.model.CodeArtifact
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CodderWorkspaceSheet(
    artifacts: List<CodeArtifact>,
    statusBanner: String? = null,
    onDismissBanner: () -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onAskCodder: (String) -> Unit
) {
    val palette = LocalMmcColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val editableFiles = remember(artifacts) {
        mutableStateListOf<CodeArtifact>().apply {
            if (artifacts.isEmpty()) {
                add(
                    CodeArtifact(
                        id = "starter",
                        filename = "index.html",
                        language = "html",
                        code = "<!DOCTYPE html>\n<html>\n<head>\n  <style>\n    body { background: #0D0D0D; color: #FFF; font-family: sans-serif; display: grid; place-items: center; height: 100vh; }\n    .card { padding: 24px 32px; border-radius: 16px; background: #1B1B1B; border: 1px solid #397BFF; }\n  </style>\n</head>\n<body>\n  <div class=\"card\"><h2>CODDER Workspace Ready</h2><p>Ask CODDER to generate files or paste code here.</p></div>\n</body>\n</html>"
                    )
                )
            } else {
                addAll(artifacts)
            }
        }
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, (editableFiles.size - 1).coerceAtLeast(0))
    val activeFile = editableFiles[safeIndex]
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Editor, 1 = Preview
    var isEditing by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var pendingExportCode by remember { mutableStateOf<String?>(null) }

    val diagnostics = remember(activeFile.code, activeFile.language) {
        analyzeCodeDiagnostics(activeFile.code, activeFile.language)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val codeToSave = pendingExportCode ?: activeFile.code
        pendingExportCode = null
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(codeToSave.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file.")
                    }
                }
                res.onSuccess {
                    onStatusMessage("Code file saved.")
                }.onFailure { err ->
                    onStatusMessage(err.localizedMessage ?: "Failed to save code file.")
                }
            }
        }
    }

    val previewHtml = remember(editableFiles.toList()) {
        buildPreviewHtml(editableFiles)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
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
                        color = AccentPurple.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = "CODDER Workspace",
                            tint = AccentPurple,
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "CODDER Workspace",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${editableFiles.size} file(s) • Syntax, Explorer & Live Preview",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close workspace", tint = palette.textSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))

            // File Explorer Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(editableFiles) { idx, file ->
                    val selected = idx == safeIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AccentPurple.copy(alpha = 0.2f) else palette.secondaryBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) AccentPurple else palette.border
                        ),
                        modifier = Modifier.clickable {
                            selectedIndex = idx
                            copied = false
                        }
                    ) {
                        Text(
                            text = file.filename,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = if (selected) AccentPurple else palette.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Mode Tabs: Code Editor vs Live Preview
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = palette.secondaryBg,
                contentColor = AccentBlue
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Code Editor") },
                    icon = { Icon(Icons.Outlined.Code, null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Live Preview") },
                    icon = { Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp)) }
                )
            }

            Spacer(Modifier.height(8.dp))
            ModalStatusBanner(message = statusBanner, onDismiss = onDismissBanner)
            if (!statusBanner.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
            }

            if (activeTab == 0) {
                // Toolbar
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { isEditing = !isEditing },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEditing) "Done" else "Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(activeFile.code))
                            copied = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("codder_copy_button")
                    ) {
                        Icon(
                            if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            null,
                            modifier = Modifier.size(15.dp),
                            tint = if (copied) AccentEmerald else AccentBlue
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            pendingExportCode = activeFile.code
                            exportLauncher.launch(activeFile.filename)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("codder_download_button")
                    ) {
                        Icon(Icons.Outlined.Download, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (diagnostics.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AccentAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = diagnostics.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.codeBackground,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll)
                            .padding(12.dp)
                    ) {
                        val lineCount = activeFile.code.lines().size.coerceAtLeast(1)
                        Text(
                            text = (1..lineCount).joinToString("\n"),
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = palette.textSecondary.copy(alpha = 0.55f),
                            modifier = Modifier.padding(end = 12.dp)
                        )
                        if (isEditing) {
                            BasicTextField(
                                value = activeFile.code,
                                onValueChange = { updated ->
                                    editableFiles[safeIndex] = activeFile.copy(code = updated)
                                },
                                textStyle = TextStyle(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = palette.textPrimary
                                ),
                                cursorBrush = SolidColor(AccentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(hScroll)
                            )
                        } else {
                            Text(
                                text = highlightSyntax(activeFile.code, palette.textPrimary),
                                fontFamily = MonoFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(hScroll)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onAskCodder("Explain `${activeFile.filename}` line by line:\n```${activeFile.language}\n${activeFile.code}\n```")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Explain Code")
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onAskCodder("Review and debug `${activeFile.filename}` for bugs or improvements:\n```${activeFile.language}\n${activeFile.code}\n```")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.BugReport, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Debug & Fix")
                    }
                }
            } else {
                // Live HTML/CSS/JS Preview
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    if (previewHtml != null) {
                        HtmlPreviewWebView(html = previewHtml, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Live preview supports HTML, CSS, and JavaScript files. Ask CODDER to build an HTML/CSS/JS webpage or widget to preview it here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlPreviewWebView(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                webViewClient = WebViewClient()
                tag = html
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        }
    )
}

private fun analyzeCodeDiagnostics(code: String, language: String): List<String> {
    val warnings = mutableListOf<String>()
    val openBraces = code.count { it == '{' }
    val closeBraces = code.count { it == '}' }
    if (openBraces != closeBraces && language in setOf("kt", "kotlin", "js", "javascript", "ts", "css", "java", "cpp", "php")) {
        warnings.add("Unbalanced curly braces ($openBraces '{' vs $closeBraces '}')")
    }
    val openParens = code.count { it == '(' }
    val closeParens = code.count { it == ')' }
    if (openParens != closeParens) {
        warnings.add("Unbalanced parentheses ($openParens '(' vs $closeParens ')')")
    }
    if (code.contains("TODO", ignoreCase = true)) {
        warnings.add("Contains TODO marker")
    }
    return warnings
}

private fun buildPreviewHtml(files: List<CodeArtifact>): String? {
    val htmlFile = files.firstOrNull { it.language in setOf("html", "htm") || it.filename.endsWith(".html") }
        ?: return null
    val css = files.filter { it.language == "css" || it.filename.endsWith(".css") }
        .joinToString("\n") { it.code }
    val js = files.filter { it.language in setOf("js", "javascript") || it.filename.endsWith(".js") }
        .joinToString("\n") { it.code }

    var combined = htmlFile.code
    if (css.isNotBlank()) {
        combined = if (combined.contains("</head>", ignoreCase = true)) {
            combined.replace("</head>", "<style>$css</style></head>", ignoreCase = true)
        } else {
            "<style>$css</style>\n$combined"
        }
    }
    if (js.isNotBlank()) {
        combined = if (combined.contains("</body>", ignoreCase = true)) {
            combined.replace("</body>", "<script>$js</script></body>", ignoreCase = true)
        } else {
            "$combined\n<script>$js</script>"
        }
    }
    return combined
}
