package com.anydl.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.anydl.app.R
import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
import com.anydl.app.core.model.Platform
import com.anydl.app.core.model.PostMetadata
import com.anydl.app.data.extractor.UnifiedExtractorEngine
import com.anydl.app.data.repository.DownloadRepository
import com.anydl.app.data.repository.EnqueueResult
import com.anydl.app.ui.theme.AnyDlTheme
import kotlinx.coroutines.launch

class ShareDialogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedUrl = extractSharedUrl(intent)

        if (sharedUrl.isBlank()) {
            Toast.makeText(this, "No valid link found in share intent", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            AnyDlTheme {
                ShareOverlayContent(
                    url = sharedUrl,
                    onDismiss = {
                        finish()
                        overridePendingTransition(0, android.R.anim.fade_out)
                    }
                )
            }
        }
    }

    private fun extractSharedUrl(incomingIntent: Intent?): String {
        if (incomingIntent == null) return ""
        val candidates = mutableListOf<String>()

        incomingIntent.getStringExtra(Intent.EXTRA_TEXT)?.let { candidates.add(it) }
        incomingIntent.data?.toString()?.let { candidates.add(it) }
        incomingIntent.clipData?.let { clipData ->
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i).text?.toString()?.let { candidates.add(it) }
                clipData.getItemAt(i).uri?.toString()?.let { candidates.add(it) }
            }
        }

        val urlRegex = Regex("""https?://[^\s]+""")
        for (candidate in candidates) {
            val matched = urlRegex.find(candidate)?.value
            if (!matched.isNullOrBlank()) return matched
            if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
                return candidate.trim()
            }
        }
        return ""
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}

private enum class ConfigDownloadType {
    VIDEO,
    AUDIO,
    CAROUSEL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareOverlayContent(
    url: String,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { DownloadRepository(context) }
    val extractorEngine = remember { UnifiedExtractorEngine() }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var postMetadata by remember { mutableStateOf<PostMetadata?>(null) }

    // Download configuration state
    var selectedType by remember { mutableStateOf(ConfigDownloadType.VIDEO) }
    var selectedQuality by remember { mutableStateOf("1080p") }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        isLoading = true
        errorMessage = null
        val result = extractorEngine.extract(url)
        isLoading = false
        if (result.isSuccess) {
            val metadata = result.getOrNull()
            postMetadata = metadata
            if (metadata != null) {
                val hasVideo = metadata.mediaItems.any { it.type == MediaType.VIDEO }
                val isMultiImage = metadata.mediaItems.size > 1 && metadata.mediaItems.all { it.type == MediaType.IMAGE }
                selectedType = when {
                    isMultiImage -> ConfigDownloadType.CAROUSEL
                    hasVideo -> ConfigDownloadType.VIDEO
                    else -> ConfigDownloadType.VIDEO
                }
                val bestQuality = metadata.mediaItems.firstOrNull { !it.qualityLabel.isNullOrBlank() }?.qualityLabel
                if (!bestQuality.isNullOrBlank()) {
                    selectedQuality = bestQuality
                }
            }
        } else {
            errorMessage = result.exceptionOrNull()?.message ?: "Failed to extract media. Link may be private or invalid."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag handle pill
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Badge Icon
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title and Subtitle matching reference
            Text(
                text = "Configure before download",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Adjust this download",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Analyzing media stream…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (errorMessage != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Extraction Failed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            } else if (postMetadata != null) {
                val post = postMetadata!!
                val hasVideo = post.mediaItems.any { it.type == MediaType.VIDEO }
                val hasAudio = hasVideo || post.mediaItems.any { it.type == MediaType.AUDIO }
                val isMulti = post.mediaItems.size > 1

                // Compact Post Info Strip
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val previewThumb = post.mediaItems.firstOrNull()?.previewUrl ?: post.authorAvatarUrl
                        if (!previewThumb.isNullOrBlank()) {
                            AsyncImage(
                                model = previewThumb,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (post.authorName.isNotBlank()) post.authorName else post.platform.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (post.authorHandle.isNotBlank()) {
                                Text(
                                    text = "@${post.authorHandle.removePrefix("@")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = post.platform.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 1: Download type
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Download type",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasAudio) {
                            ConfigChip(
                                label = "Audio",
                                icon = Icons.Default.Audiotrack,
                                isSelected = selectedType == ConfigDownloadType.AUDIO,
                                onClick = { selectedType = ConfigDownloadType.AUDIO },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (hasVideo) {
                            ConfigChip(
                                label = "Video",
                                icon = Icons.Default.Videocam,
                                isSelected = selectedType == ConfigDownloadType.VIDEO,
                                onClick = { selectedType = ConfigDownloadType.VIDEO },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (isMulti) {
                            ConfigChip(
                                label = "All (${post.mediaItems.size})",
                                icon = Icons.Default.PhotoLibrary,
                                isSelected = selectedType == ConfigDownloadType.CAROUSEL,
                                onClick = { selectedType = ConfigDownloadType.CAROUSEL },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Section 2: Format preference
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Format preference",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (selectedType) {
                            ConfigDownloadType.AUDIO -> {
                                ConfigChip(
                                    label = "MP3 (320 kbps)",
                                    icon = Icons.Default.Audiotrack,
                                    isSelected = true,
                                    onClick = {},
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ConfigDownloadType.VIDEO -> {
                                val qualityOptions = listOf("1080p", "720p", "Original")
                                qualityOptions.forEach { q ->
                                    ConfigChip(
                                        label = q,
                                        icon = if (q.contains("1080") || q.contains("HD")) Icons.Default.HighQuality else null,
                                        isSelected = selectedQuality == q,
                                        onClick = { selectedQuality = q },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            ConfigDownloadType.CAROUSEL -> {
                                ConfigChip(
                                    label = "Original Quality",
                                    icon = Icons.Default.HighQuality,
                                    isSelected = true,
                                    onClick = {},
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Section 3: Storage Destination
                val destinationFolder = when (selectedType) {
                    ConfigDownloadType.AUDIO -> "Phone Storage/Downloads/Any DL Downloads/Any DL Audio"
                    ConfigDownloadType.VIDEO -> "Phone Storage/Downloads/Any DL Downloads/Any DL Videos"
                    ConfigDownloadType.CAROUSEL -> "Phone Storage/Downloads/Any DL Downloads/Any DL Images"
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Saving to: $destinationFolder",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Bottom Action Buttons: Cancel and Download
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cancel",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (postMetadata != null) {
                    val post = postMetadata!!
                    Button(
                        onClick = {
                            scope.launch {
                                val itemsToDownload = when (selectedType) {
                                    ConfigDownloadType.AUDIO -> {
                                        val videoItem = post.mediaItems.firstOrNull { it.type == MediaType.VIDEO }
                                        if (videoItem != null) {
                                            val baseName = videoItem.filename?.substringBeforeLast(".") ?: "AnyDL_${post.id}_audio"
                                            listOf(
                                                videoItem.copy(
                                                    type = MediaType.AUDIO,
                                                    qualityLabel = "Audio Track",
                                                    filename = "$baseName.mp3"
                                                )
                                            )
                                        } else {
                                            post.mediaItems
                                        }
                                    }
                                    ConfigDownloadType.VIDEO -> {
                                        listOfNotNull(post.mediaItems.firstOrNull { it.type == MediaType.VIDEO } ?: post.mediaItems.firstOrNull())
                                    }
                                    ConfigDownloadType.CAROUSEL -> {
                                        post.mediaItems
                                    }
                                }

                                val result = repository.enqueueDownload(post, itemsToDownload)
                                when (result) {
                                    is EnqueueResult.AlreadyDownloaded -> {
                                        Toast.makeText(context, "Already downloaded! Check notification to open.", Toast.LENGTH_SHORT).show()
                                    }
                                    is EnqueueResult.Enqueued -> {
                                        Toast.makeText(context, "Download started! Check status bar.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Download",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigChip(
    label: String,
    icon: ImageVector? = null,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    val contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
