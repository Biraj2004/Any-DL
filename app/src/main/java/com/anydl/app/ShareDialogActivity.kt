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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.anydl.app.core.model.MediaItem
import com.anydl.app.core.model.MediaType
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
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out)
                        } else {
                            @Suppress("DEPRECATION")
                            overridePendingTransition(0, android.R.anim.fade_out)
                        }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, android.R.anim.fade_out)
        }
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

    // Download configuration state: MP4 and Original as default choices for videos/reels
    var selectedType by remember { mutableStateOf(ConfigDownloadType.VIDEO) }
    var selectedQuality by remember { mutableStateOf("Original") }

    // For multi-item posts (carousels/photos): by default unchecked all
    var selectedItemIds by remember { mutableStateOf(emptySet<String>()) }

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
                val isMulti = metadata.mediaItems.size > 1

                // Video (MP4) is default for video posts; Carousel mode if multiple photos
                selectedType = when {
                    isMulti && !hasVideo -> ConfigDownloadType.CAROUSEL
                    hasVideo -> ConfigDownloadType.VIDEO
                    else -> ConfigDownloadType.VIDEO
                }

                // Default quality: Original / highest
                selectedQuality = "Original"

                // Multi-item selective choice: by default unchecked all
                selectedItemIds = emptySet()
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
                            text = "Extracting media streams…",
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

                // Case 1: Multi-Item Carousel (Photos, Videos, or mixed) -> Card-based Selective Picker
                if (isMulti) {
                    val videoCount = post.mediaItems.count { it.type == MediaType.VIDEO }
                    val photoCount = post.mediaItems.count { it.type == MediaType.IMAGE || it.type == MediaType.CAROUSEL }
                    val countBreakdown = when {
                        videoCount > 0 && photoCount > 0 -> "$photoCount Photos • $videoCount Videos"
                        videoCount > 0 -> "$videoCount Videos"
                        else -> "$photoCount Photos"
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Select Media (${selectedItemIds.size}/${post.mediaItems.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = countBreakdown,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = if (selectedItemIds.size == post.mediaItems.size) "Clear All" else "Select All",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    selectedItemIds = if (selectedItemIds.size == post.mediaItems.size) {
                                        emptySet()
                                    } else {
                                        post.mediaItems.map { it.id }.toSet()
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Horizontal card-based selective picker with distinct dimensions for photos and videos
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(post.mediaItems) { index, item ->
                                val isSelected = selectedItemIds.contains(item.id)
                                val thumb = item.previewUrl ?: item.downloadUrl
                                val isVideoItem = item.type == MediaType.VIDEO

                                // Videos occupy a wider card (160dp width vs 115dp for photos) for distinct visual presence
                                val cardWidth = if (isVideoItem) 160.dp else 115.dp

                                Box(
                                    modifier = Modifier
                                        .size(width = cardWidth, height = 150.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            selectedItemIds = if (isSelected) {
                                                selectedItemIds - item.id
                                            } else {
                                                selectedItemIds + item.id
                                            }
                                        }
                                ) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = "Slide ${index + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )

                                    // Video center play badge
                                    if (isVideoItem) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    // Top-left slide counter badge
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Black.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${index + 1}/${post.mediaItems.size}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }

                                    // Top-right selection indicator (Solid white tick with circular background)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.5f))
                                            .border(
                                                width = if (isSelected) 0.dp else 1.5.dp,
                                                color = Color.White.copy(alpha = 0.9f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Bottom-left media type indicator pill
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.Black.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = if (isVideoItem) "VIDEO" else "PHOTO",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }

                                    // Bottom-right quality tag if available
                                    if (!item.qualityLabel.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color.Black.copy(alpha = 0.7f),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = item.qualityLabel,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                } else {
                    // Case 2: Single Media (Video or Photo) -> Download type selection (MP4 default)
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
                                    label = "Audio (MP3)",
                                    icon = Icons.Default.Audiotrack,
                                    isSelected = selectedType == ConfigDownloadType.AUDIO,
                                    onClick = { selectedType = ConfigDownloadType.AUDIO },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (hasVideo) {
                                ConfigChip(
                                    label = "Video (MP4)",
                                    icon = Icons.Default.Videocam,
                                    isSelected = selectedType == ConfigDownloadType.VIDEO,
                                    onClick = { selectedType = ConfigDownloadType.VIDEO },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                ConfigChip(
                                    label = "Photo (Image)",
                                    icon = Icons.Default.HighQuality,
                                    isSelected = true,
                                    onClick = {},
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Format preference section: Default Original Quality / Highest (Right-most)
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
                                if (hasVideo) {
                                    ConfigChip(
                                        label = "720p HD",
                                        icon = null,
                                        isSelected = selectedQuality == "720p",
                                        onClick = { selectedQuality = "720p" },
                                        modifier = Modifier.weight(1f)
                                    )

                                    ConfigChip(
                                        label = "1080p HD",
                                        icon = Icons.Default.HighQuality,
                                        isSelected = selectedQuality == "1080p",
                                        onClick = { selectedQuality = "1080p" },
                                        modifier = Modifier.weight(1f)
                                    )

                                    ConfigChip(
                                        label = "Original",
                                        icon = Icons.Default.HighQuality,
                                        isSelected = selectedQuality == "Original",
                                        onClick = { selectedQuality = "Original" },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    ConfigChip(
                                        label = "Original Quality (HD)",
                                        icon = Icons.Default.HighQuality,
                                        isSelected = true,
                                        onClick = {},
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

                // Storage Destination indicator
                val destinationFolder = when {
                    selectedType == ConfigDownloadType.AUDIO -> "Phone Storage/Downloads/Any DL Downloads/Any DL Audio"
                    hasVideo -> "Phone Storage/Downloads/Any DL Downloads/Any DL Videos"
                    else -> "Phone Storage/Downloads/Any DL Downloads/Any DL Images"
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
                    val isMulti = post.mediaItems.size > 1
                    val hasVideo = post.mediaItems.any { it.type == MediaType.VIDEO }

                    val isDownloadEnabled = if (isMulti) {
                        selectedItemIds.isNotEmpty()
                    } else {
                        true
                    }

                    val downloadButtonText = when {
                        isMulti && selectedItemIds.isEmpty() -> "Select Items"
                        isMulti -> "Download (${selectedItemIds.size})"
                        selectedType == ConfigDownloadType.AUDIO -> "Download Audio"
                        hasVideo -> "Download Video"
                        else -> "Download Photo"
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val itemsToDownload = when {
                                    isMulti -> {
                                        post.mediaItems.filter { selectedItemIds.contains(it.id) }
                                    }
                                    selectedType == ConfigDownloadType.AUDIO -> {
                                        val videoItem = post.mediaItems.firstOrNull { it.type == MediaType.VIDEO }
                                        if (videoItem != null) {
                                            val baseName = videoItem.filename?.substringBeforeLast(".") ?: "AnyDL_${post.id}_audio"
                                            listOf(
                                                videoItem.copy(
                                                    downloadUrl = videoItem.audioUrl ?: videoItem.downloadUrl,
                                                    type = MediaType.AUDIO,
                                                    qualityLabel = "Audio Track",
                                                    filename = "$baseName.m4a"
                                                )
                                            )
                                        } else {
                                            post.mediaItems
                                        }
                                    }
                                    else -> {
                                        listOfNotNull(post.mediaItems.firstOrNull { it.type == MediaType.VIDEO } ?: post.mediaItems.firstOrNull())
                                    }
                                }

                                if (itemsToDownload.isNotEmpty()) {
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
                            }
                        },
                        enabled = isDownloadEnabled,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = downloadButtonText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
