package com.heimdall.nfcc.ui.screens.chats

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale

private val SHARED_URL_REGEX = Regex("https?://\\S+")

private data class SharedLinkItem(
    val messageId: String,
    val url: String,
    val title: String,
    val timestamp: Long
)

@Composable
fun SharedMediaSection(
    chatId: String,
    myUid: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var allMessages by remember(chatId) {
        mutableStateOf(AppMemoryCache.messagesByChat[chatId].orEmpty())
    }
    LaunchedEffect(chatId, myUid) {
        val clearedTs = AppSettingsPrefs.getChatClearedTimestamp(context, chatId)
        val mem = AppMemoryCache.messagesByChat[chatId].orEmpty()
        if (mem.isNotEmpty()) {
            allMessages = mem.filter { it.timestamp > clearedTs }.sortedByDescending { it.timestamp }
        } else if (myUid.isNotBlank()) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val file = ChatDiskCache.getConversationFile(context, myUid, chatId)
                    val raw = ChatDiskCache.readPossiblyGzipped(file)
                    if (raw.isNotBlank()) ChatDiskCache.decodeMessages(JSONArray(raw))
                    else emptyList()
                }.getOrDefault(emptyList())
            }
            allMessages = loaded.filter { it.timestamp > clearedTs }.sortedByDescending { it.timestamp }
        }
    }

    val mediaItems = remember(allMessages) {
        allMessages.filter {
            (it.mediaType == "IMAGE" || it.mediaType == "VIDEO") && !it.mediaUrl.isNullOrBlank()
        }
    }
    val linkItems = remember(allMessages) {
        buildList {
            allMessages.forEach { msg ->
                val preview = msg.linkPreview
                if (preview != null && preview.url.isNotBlank()) {
                    add(
                        SharedLinkItem(
                            messageId = msg.messageId,
                            url = preview.url,
                            title = preview.title.ifBlank { preview.url },
                            timestamp = msg.timestamp
                        )
                    )
                } else {
                    SHARED_URL_REGEX.findAll(msg.text).forEach { match ->
                        val url = match.value.trimEnd('.', ',', ')', ']')
                        add(
                            SharedLinkItem(
                                messageId = "${msg.messageId}_${match.range.first}",
                                url = url,
                                title = url,
                                timestamp = msg.timestamp
                            )
                        )
                    }
                }
            }
        }
    }

    // Pure unslop-ui U34: hide completely when nothing is shared yet.
    if (mediaItems.isEmpty() && linkItems.isEmpty()) return

    var showFullGallery by remember { mutableStateOf(false) }
    var viewingMedia by remember { mutableStateOf<ChatMessage?>(null) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Media bersama",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = { showFullGallery = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Lihat semua")
                }
            }

            if (mediaItems.isNotEmpty()) {
                val preview = mediaItems.take(6)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    preview.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { msg ->
                                SharedMediaTile(
                                    msg = msg,
                                    onClick = { viewingMedia = msg },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (linkItems.isNotEmpty()) {
                Text(
                    text = "${linkItems.size} tautan tersimpan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showFullGallery) {
        SharedMediaFullDialog(
            mediaItems = mediaItems,
            linkItems = linkItems,
            onOpenMedia = { viewingMedia = it },
            onDismiss = { showFullGallery = false }
        )
    }

    viewingMedia?.let { msg ->
        val url = msg.mediaUrl.orEmpty()
        if (msg.mediaType == "VIDEO") {
            VideoPlayerDialog(
                videoUrl = url,
                caption = msg.mediaCaption,
                onDismiss = { viewingMedia = null }
            )
        } else {
            FullScreenImageDialog(
                imageUrl = url,
                caption = msg.mediaCaption,
                onDismiss = { viewingMedia = null }
            )
        }
    }
}

@Composable
private fun SharedMediaTile(
    msg: ChatMessage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbUrl = if (msg.mediaType == "VIDEO") {
        msg.mediaThumbnailUrl?.takeIf { it.isNotBlank() } ?: msg.mediaUrl.orEmpty()
    } else {
        msg.mediaUrl.orEmpty()
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
    ) {
        ChatInlineNetworkImage(
            url = thumbUrl,
            contentDescription = msg.mediaCaption ?: if (msg.mediaType == "VIDEO") "Video" else "Foto",
            contentScale = ContentScale.Crop,
            maxDim = 360,
            modifier = Modifier.fillMaxSize()
        )
        if (msg.mediaType == "VIDEO") {
            val totalSec = (msg.mediaDurationMs / 1000L).coerceAtLeast(0L)
            val durText = String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    if (totalSec > 0L) {
                        Text(
                            text = durText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedMediaFullDialog(
    mediaItems: List<ChatMessage>,
    linkItems: List<SharedLinkItem>,
    onOpenMedia: (ChatMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (mediaItems.isNotEmpty()) 0 else 1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Tutup")
                        }
                    },
                    title = { Text("Media bersama", fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Media (${mediaItems.size})") }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Tautan (${linkItems.size})") }
                }

                if (selectedTab == 0) {
                    if (mediaItems.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Belum ada media yang di-share.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            gridItems(mediaItems, key = { it.messageId }) { msg ->
                                SharedMediaTile(msg = msg, onClick = { onOpenMedia(msg) })
                            }
                        }
                    }
                } else {
                    if (linkItems.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Belum ada tautan.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(linkItems, key = { it.messageId }) { item ->
                                ListItem(
                                    headlineContent = {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    supportingContent = if (item.title != item.url) {
                                        { Text(item.url, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    } else null,
                                    leadingContent = {
                                        Icon(Icons.Outlined.Link, contentDescription = null)
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
