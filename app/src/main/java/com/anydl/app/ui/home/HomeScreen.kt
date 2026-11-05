package com.anydl.app.ui.home

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.data.extractor.PlatformClassifier
import com.anydl.app.data.extractor.UnifiedExtractorEngine
import com.anydl.app.data.repository.DownloadRepository
import com.anydl.app.data.repository.EnqueueResult
import com.anydl.app.ui.components.MediaPreviewCard
import com.anydl.app.ui.components.PlatformSelectorTabs
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    initialUrl: String? = null,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val extractorEngine = remember { UnifiedExtractorEngine() }
    val repository = remember { DownloadRepository(context) }

    var urlInput by remember { mutableStateOf(initialUrl ?: "") }
    var selectedPlatform by remember { mutableStateOf(Platform.ALL) }
    var isLoading by remember { mutableStateOf(false) }
    var extractedPost by remember { mutableStateOf<PostMetadata?>(null) }

    // Notification Permission State
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Auto-detect URL from initial intent
    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            urlInput = initialUrl
            selectedPlatform = PlatformClassifier.classify(initialUrl)
            isLoading = true
            scope.launch {
                val result = extractorEngine.extract(initialUrl)
                isLoading = false
                if (result.isSuccess) {
                    extractedPost = result.getOrNull()
                } else {
                    snackbarHostState.showSnackbar(result.exceptionOrNull()?.message ?: "Extraction failed")
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Notification Permission Banner (Non-silent request)
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notification",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Download Alerts",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Get realtime status bar progress and tap to open media in your Gallery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Allow")
                    }
                }
            }
        }

        // Platform filter tabs
        PlatformSelectorTabs(
            selectedPlatform = selectedPlatform,
            onPlatformSelected = { selectedPlatform = it }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Input Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    if (it.isNotBlank()) {
                        selectedPlatform = PlatformClassifier.classify(it)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = if (urlInput.isEmpty()) {
                    {
                        Text(
                            text = "Paste link",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                ),
                trailingIcon = {
                    Row {
                        if (urlInput.isNotBlank()) {
                            IconButton(onClick = { urlInput = ""; extractedPost = null }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        } else {
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    urlInput = clipText
                                    selectedPlatform = PlatformClassifier.classify(clipText)
                                }
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (urlInput.isNotBlank()) {
                        isLoading = true
                        scope.launch {
                            val result = extractorEngine.extract(urlInput)
                            isLoading = false
                            if (result.isSuccess) {
                                extractedPost = result.getOrNull()
                            } else {
                                snackbarHostState.showSnackbar(result.exceptionOrNull()?.message ?: "Extraction failed")
                            }
                        }
                    }
                })
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Fetch Button
            Button(
                onClick = {
                    if (urlInput.isNotBlank()) {
                        isLoading = true
                        extractedPost = null
                        scope.launch {
                            val result = extractorEngine.extract(urlInput)
                            isLoading = false
                            if (result.isSuccess) {
                                extractedPost = result.getOrNull()
                            } else {
                                snackbarHostState.showSnackbar(result.exceptionOrNull()?.message ?: "Extraction failed")
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                enabled = urlInput.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp).width(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Extracting…")
                } else {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Fetch Media")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Extracted Post Card
        extractedPost?.let { post ->
            MediaPreviewCard(
                post = post,
                onDownloadSelected = { selectedItems ->
                    scope.launch {
                        val res = repository.enqueueDownload(post, selectedItems)
                        when (res) {
                            is EnqueueResult.AlreadyDownloaded -> {
                                snackbarHostState.showSnackbar("Already downloaded! Tap notification to open in Gallery.")
                            }
                            is EnqueueResult.Enqueued -> {
                                snackbarHostState.showSnackbar("Download started! Track progress in status bar.")
                            }
                        }
                    }
                },
                onDownloadAudioOnly = {
                    scope.launch {
                        val videoItem = post.mediaItems.firstOrNull { it.type == com.anydl.app.core.model.MediaType.VIDEO }
                        if (videoItem != null) {
                            val baseName = videoItem.filename?.substringBeforeLast(".") ?: "AnyDL_${post.id}_audio"
                            val audioItem = videoItem.copy(
                                downloadUrl = videoItem.audioUrl ?: videoItem.downloadUrl,
                                type = com.anydl.app.core.model.MediaType.AUDIO,
                                qualityLabel = "Audio Track",
                                filename = "$baseName.m4a"
                            )
                            val res = repository.enqueueDownload(post, listOf(audioItem))
                            when (res) {
                                is EnqueueResult.AlreadyDownloaded -> {
                                    snackbarHostState.showSnackbar("Audio already downloaded! Check your Music player.")
                                }
                                is EnqueueResult.Enqueued -> {
                                    snackbarHostState.showSnackbar("Extracting audio… Track in status bar.")
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}
