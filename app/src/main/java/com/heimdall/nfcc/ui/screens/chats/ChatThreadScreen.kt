package com.heimdall.nfcc.ui.screens.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.heimdall.nfcc.ui.components.MarkdownMathText
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.heimdall.nfcc.core.MediaSaver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import androidx.compose.ui.graphics.luminance
import com.heimdall.nfcc.core.AiClient
import com.heimdall.nfcc.core.AiContextBuilder
import com.heimdall.nfcc.core.AiGenerationManager
import com.heimdall.nfcc.core.AppLockManager
import com.heimdall.nfcc.core.AppLogger
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.core.CloudflareDohClient
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.MediaCompressor
import com.heimdall.nfcc.core.MediaUploadManager
import com.heimdall.nfcc.core.UploadStage
import com.heimdall.nfcc.core.MediaImageLoader
import com.heimdall.nfcc.core.NetworkSecurityHelper
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.core.WebSearchClient
import com.heimdall.nfcc.security.NativeRustBridge
import com.heimdall.nfcc.model.AiModel
import com.heimdall.nfcc.model.AiTier
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.model.LinkPreviewInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

private val URL_REGEX = Regex(
    "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    RegexOption.IGNORE_CASE
)
private val HTTPS_URL_REGEX = Regex(
    "(https://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    RegexOption.IGNORE_CASE
)
private val MENTION_REGEX = Regex(
    "(?<!\\w)@(?:Heimdall\\s+AI\\s+Pro\\s+Plus|Heimdall\\s+AI\\s+Max|Heimdall\\s+AI\\s+Pro|Heimdall\\s+AI|[A-Za-z0-9_.-]+)",
    RegexOption.IGNORE_CASE
)

private val QUICK_REACTIONS = listOf("👍", "❤️", "😮", "😢", "😠")

private data class MentionToken(
    val startIndex: Int,
    val endIndex: Int,
    val query: String
)

private data class AiCardPalette(
    val container: Color,
    val accent: Color,
    val content: Color,
    val quoteBg: Color,
    val codeBg: Color
)

private fun aiCardPaletteFor(model: AiModel, isDark: Boolean): AiCardPalette = when (model) {
    AiModel.STANDARD -> if (isDark) {
        AiCardPalette(
            container = Color(0xFF1C152B),
            accent = Color(0xFFA78BFA),
            content = Color(0xFFF3EEFF),
            quoteBg = Color(0xFFA78BFA).copy(alpha = 0.14f),
            codeBg = Color(0xFF2D2244)
        )
    } else {
        AiCardPalette(
            container = Color(0xFFF3EDFF),
            accent = Color(0xFF6D28D9),
            content = Color(0xFF21163A),
            quoteBg = Color(0xFF6D28D9).copy(alpha = 0.09f),
            codeBg = Color(0xFFE5DBFF)
        )
    }
    AiModel.PRO -> if (isDark) {
        AiCardPalette(
            container = Color(0xFF162033),
            accent = Color(0xFF60A5FA),
            content = Color(0xFFEBF3FF),
            quoteBg = Color(0xFF60A5FA).copy(alpha = 0.14f),
            codeBg = Color(0xFF22314D)
        )
    } else {
        AiCardPalette(
            container = Color(0xFFE8F0FE),
            accent = Color(0xFF2563EB),
            content = Color(0xFF13223D),
            quoteBg = Color(0xFF2563EB).copy(alpha = 0.09f),
            codeBg = Color(0xFFD6E4FC)
        )
    }
    AiModel.PRO_PLUS -> if (isDark) {
        AiCardPalette(
            container = Color(0xFF0F2622),
            accent = Color(0xFF34D399),
            content = Color(0xFFE8FCF5),
            quoteBg = Color(0xFF34D399).copy(alpha = 0.14f),
            codeBg = Color(0xFF183B35)
        )
    } else {
        AiCardPalette(
            container = Color(0xFFE6F7F2),
            accent = Color(0xFF059669),
            content = Color(0xFF0E2B24),
            quoteBg = Color(0xFF059669).copy(alpha = 0.09f),
            codeBg = Color(0xFFCDEEE3)
        )
    }
    AiModel.MAX -> if (isDark) {
        AiCardPalette(
            container = Color(0xFF29131C),
            accent = Color(0xFFF472B6),
            content = Color(0xFFFFEEF5),
            quoteBg = Color(0xFFF472B6).copy(alpha = 0.14f),
            codeBg = Color(0xFF3D1D2A)
        )
    } else {
        AiCardPalette(
            container = Color(0xFFFDE8F0),
            accent = Color(0xFFBE185D),
            content = Color(0xFF361221),
            quoteBg = Color(0xFFBE185D).copy(alpha = 0.09f),
            codeBg = Color(0xFFF8D0E0)
        )
    }
}

private suspend fun fetchOpenGraphPreview(rawUrl: String): LinkPreviewInfo? = withContext(Dispatchers.IO) {
    try {
        val url = URL(rawUrl)
        if (!url.protocol.equals("https", ignoreCase = true)) return@withContext null
        val host = url.host.orEmpty()
        if (NetworkSecurityHelper.isDisallowedHost(host)) return@withContext null

        val (contentType, bytes) = CloudflareDohClient.getBytes(
            rawUrl = rawUrl,
            maxBytes = 64 * 1024,
            headers = mapOf(
                "User-Agent" to "NFCC-LinkPreview/1.0",
                "Accept" to "text/html,application/xhtml+xml"
            ),
            connectTimeoutMs = 6_000,
            readTimeoutMs = 6_000
        ) ?: return@withContext null
        if (contentType.isNotBlank() && !contentType.contains("html", ignoreCase = true)) {
            return@withContext null
        }

        val (title, desc, image) = NativeRustBridge.parseOpenGraphHtml(bytes)
            ?: Triple("", "", "")
        if (title.isBlank() && desc.isBlank()) return@withContext null

        LinkPreviewInfo(
            url = rawUrl,
            domain = host.removePrefix("www."),
            title = title.ifBlank { host.removePrefix("www.") },
            description = desc,
            imageUrl = if (image.startsWith("https://", ignoreCase = true)) image else ""
        )
    } catch (_: Exception) {
        null
    }
}

internal fun messagesNodeForChat(chat: Chat, myUid: String): DatabaseReference = when {
    chat.isSelfChat -> FirebaseRepository.rootRef.child("personalNotes").child(myUid)
    chat.isGroup -> FirebaseRepository.rootRef.child("groupMessages").child(chat.chatId)
    else -> FirebaseRepository.rootRef.child("directMessages").child(chat.chatId)
}

internal fun updateChatPreviewInRtdb(
    chat: Chat,
    myUid: String,
    myUsername: String,
    previewText: String,
    timestamp: Long,
    lastSenderUid: String
) {
    if (chat.isSelfChat) return
    val root = FirebaseRepository.rootRef
    if (chat.isGroup) {
        val groupId = chat.chatId
        if (groupId.isBlank()) return
        val groupPreview = mapOf(
            "message" to previewText,
            "timestamp" to timestamp,
            "lastSenderUid" to lastSenderUid
        )
        root.child("userChats").child(myUid).child(groupId).updateChildren(groupPreview)
        root.child("groupChats").child(groupId).child("lastMessage").setValue(previewText)
    } else {
        val peerUid = chat.recipientUid
        if (peerUid.isBlank()) return
        val peerUsername = chat.recipientUsername.ifBlank { chat.sender }
        val isAiDirectChat = peerUid == "bot_heimdall" || chat.chatId.startsWith("ai_")
        val myChatEntry = mapOf(
            "chatId" to chat.chatId,
            "sender" to myUsername,
            "message" to previewText,
            "timestamp" to timestamp,
            "lastSenderUid" to lastSenderUid,
            "recipientUid" to peerUid,
            "recipientUsername" to peerUsername
        )
        if (isAiDirectChat) {
            root.child("userChats").child(myUid).child(chat.chatId).updateChildren(myChatEntry)
            return
        }
        val peerChatEntry = mapOf(
            "chatId" to chat.chatId,
            "sender" to myUsername,
            "message" to previewText,
            "timestamp" to timestamp,
            "lastSenderUid" to lastSenderUid,
            "recipientUid" to myUid,
            "recipientUsername" to myUsername
        )
        root.child("userChats").child(myUid).child(peerUid).updateChildren(myChatEntry)
        root.child("userChats").child(peerUid).child(myUid).updateChildren(peerChatEntry)
    }
}

private fun parseChatMessageSnapshot(snap: DataSnapshot): ChatMessage? {
    val id = snap.child("messageId").getValue(String::class.java)?.takeIf { it.isNotBlank() }
        ?: snap.key
        ?: return null
    val reactionsMap = buildMap<String, String> {
        snap.child("reactions").children.forEach { child ->
            val k = child.key ?: return@forEach
            val v = child.getValue(String::class.java) ?: return@forEach
            if (v.isNotBlank()) put(k, v)
        }
    }
    val linkPreviewSnap = snap.child("linkPreview")
    val linkPreview = if (linkPreviewSnap.exists()) {
        val url = linkPreviewSnap.child("url").getValue(String::class.java).orEmpty()
        if (url.isNotBlank()) {
            LinkPreviewInfo(
                url = url,
                domain = linkPreviewSnap.child("domain").getValue(String::class.java).orEmpty(),
                title = linkPreviewSnap.child("title").getValue(String::class.java).orEmpty(),
                description = linkPreviewSnap.child("description").getValue(String::class.java).orEmpty(),
                imageUrl = linkPreviewSnap.child("imageUrl").getValue(String::class.java).orEmpty()
            )
        } else null
    } else null

    val pollQuestion = snap.child("pollQuestion").getValue(String::class.java).orEmpty()
    val pollOptions = buildList<String> {
        snap.child("pollOptions").children.forEach { child ->
            child.getValue(String::class.java)?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }
    val pollAllowMultiple = snap.child("pollAllowMultiple").getValue(Boolean::class.java) ?: false
    val pollVotes = buildMap<String, List<Int>> {
        snap.child("pollVotes").children.forEach { voterSnap ->
            val voterUid = voterSnap.key?.takeIf { it.isNotBlank() } ?: return@forEach
            val indices = buildList<Int> {
                voterSnap.children.forEach { optSnap ->
                    val selected = optSnap.getValue(Boolean::class.java) == true
                    val idx = optSnap.key?.toIntOrNull()
                    if (selected && idx != null) add(idx)
                }
            }.sorted()
            if (indices.isNotEmpty()) put(voterUid, indices)
        }
    }
    val aiSources = buildList<String> {
        snap.child("aiSources").children.forEach { child ->
            child.getValue(String::class.java)?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }

    return ChatMessage(
        messageId = id,
        senderId = snap.child("senderId").getValue(String::class.java).orEmpty(),
        senderUsername = snap.child("senderUsername").getValue(String::class.java).orEmpty(),
        text = snap.child("text").getValue(String::class.java).orEmpty(),
        timestamp = snap.child("timestamp").getValue(Long::class.java) ?: 0L,
        isNote = snap.child("isNote").getValue(Boolean::class.java) ?: false,
        status = snap.child("status").getValue(String::class.java) ?: "SENT",
        reactions = reactionsMap,
        repliedToMessageId = snap.child("repliedToMessageId").getValue(String::class.java),
        repliedToMessageText = snap.child("repliedToMessageText").getValue(String::class.java),
        repliedToSenderId = snap.child("repliedToSenderId").getValue(String::class.java),
        repliedToSenderName = snap.child("repliedToSenderName").getValue(String::class.java),
        isEdited = snap.child("isEdited").getValue(Boolean::class.java) ?: false,
        linkPreview = linkPreview,
        isSystemEvent = snap.child("isSystemEvent").getValue(Boolean::class.java) ?: false,
        gifUrl = snap.child("gifUrl").getValue(String::class.java),
        gifPreviewUrl = snap.child("gifPreviewUrl").getValue(String::class.java),
        gifWidth = snap.child("gifWidth").getValue(Int::class.java) ?: 0,
        gifHeight = snap.child("gifHeight").getValue(Int::class.java) ?: 0,
        gifSource = snap.child("gifSource").getValue(String::class.java),
        mediaType = snap.child("mediaType").getValue(String::class.java),
        mediaUrl = snap.child("mediaUrl").getValue(String::class.java),
        mediaThumbnailUrl = snap.child("mediaThumbnailUrl").getValue(String::class.java),
        mediaWidth = snap.child("mediaWidth").getValue(Int::class.java) ?: 0,
        mediaHeight = snap.child("mediaHeight").getValue(Int::class.java) ?: 0,
        mediaSizeBytes = snap.child("mediaSizeBytes").getValue(Long::class.java) ?: 0L,
        mediaDurationMs = snap.child("mediaDurationMs").getValue(Long::class.java) ?: 0L,
        mediaCaption = snap.child("mediaCaption").getValue(String::class.java),
        isPinned = snap.child("isPinned").getValue(Boolean::class.java) ?: false,
        pinnedBy = snap.child("pinnedBy").getValue(String::class.java),
        pinnedAt = snap.child("pinnedAt").getValue(Long::class.java) ?: 0L,
        isForwarded = snap.child("isForwarded").getValue(Boolean::class.java) ?: false,
        pollQuestion = pollQuestion,
        pollOptions = pollOptions,
        pollAllowMultiple = pollAllowMultiple,
        pollVotes = pollVotes,
        aiSources = aiSources
    )
}

private fun findActiveMentionToken(value: TextFieldValue): MentionToken? {
    val cursor = value.selection.start.coerceIn(0, value.text.length)
    val beforeCursor = value.text.substring(0, cursor)
    val atIndex = beforeCursor.lastIndexOf('@')
    if (atIndex < 0) return null
    if (atIndex > 0 && !beforeCursor[atIndex - 1].isWhitespace()) return null
    val query = beforeCursor.substring(atIndex + 1)
    if (query.contains('\n')) return null
    val completedExact = AiModel.entries.any { model ->
        query.startsWith("${model.displayName} ", ignoreCase = true)
    }
    if (completedExact) return null
    if (query.length > 26) return null
    return MentionToken(startIndex = atIndex, endIndex = cursor, query = query)
}

private fun detectTaggedAiModel(text: String): AiModel? {
    val ordered = listOf(AiModel.MAX, AiModel.PRO_PLUS, AiModel.PRO, AiModel.STANDARD)
    return ordered.firstOrNull { model ->
        text.contains("@${model.displayName}", ignoreCase = true)
    }
}

private fun stripAiMention(text: String, model: AiModel): String {
    val regex = Regex("@${Regex.escape(model.displayName)}\\b\\s*", RegexOption.IGNORE_CASE)
    return regex.replace(text, "").trim().ifBlank { text.trim() }
}

private fun copyMessageToClipboard(context: Context, text: String, toastLabel: String = "Pesan disalin") {
    copyTextToClipboard(context, "NFCC Message", text)
    Toast.makeText(context, toastLabel, Toast.LENGTH_SHORT).show()
}

private val MESSAGE_TIME_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
}

private fun formatMessageTime(ts: Long): String {
    if (ts <= 0L) return ""
    return MESSAGE_TIME_FORMATTER.get()?.format(Date(ts)).orEmpty()
}

private fun formatDateDivider(ts: Long): String {
    if (ts <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = ts }
    val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Hari ini"
        sameYear && dayDiff == 1 -> "Kemarin"
        sameYear -> SimpleDateFormat("d MMMM", Locale.forLanguageTag("id-ID")).format(Date(ts))
        else -> SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(ts))
    }
}

private fun isDifferentCalendarDay(ts1: Long, ts2: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
    return c1.get(Calendar.YEAR) != c2.get(Calendar.YEAR) ||
        c1.get(Calendar.DAY_OF_YEAR) != c2.get(Calendar.DAY_OF_YEAR)
}

private fun formatLastSeenStatus(isOnline: Boolean, lastSeenTs: Long): String {
    if (isOnline) return "Online"
    if (lastSeenTs <= 0L) return "Offline"
    val now = System.currentTimeMillis()
    val diffMin = ((now - lastSeenTs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1L -> "Terakhir dilihat baru saja"
        diffMin < 60L -> "Terakhir dilihat $diffMin mnt lalu"
        diffMin < 1440L -> "Terakhir dilihat ${formatMessageTime(lastSeenTs)}"
        else -> "Terakhir dilihat ${SimpleDateFormat("d MMM", Locale.forLanguageTag("id-ID")).format(Date(lastSeenTs))}"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatThreadScreen(
    chat: Chat,
    onBack: () -> Unit,
    onOpenContactInfo: (Chat) -> Unit,
    onOpenGroupDetails: (Chat) -> Unit,
    customMessagesRefPath: String? = null,
    isReadOnly: Boolean = false,
    navigationIcon: ImageVector? = null,
    onSystemBack: () -> Unit = onBack,
    detailsActionIcon: ImageVector = Icons.Outlined.Info,
    detailsActionDescription: String = "Info"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: FirebaseRepository.activeUid }
    val myUsername = remember(myUid, AppMemoryCache.currentUsername) {
        AppMemoryCache.currentUsername?.takeIf { it.isNotBlank() }
            ?: context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
                .getString("custom_username_$myUid", "")
                ?.takeIf { it.isNotBlank() }
            ?: FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Pengguna"
    }
    val hasCustomPath = !customMessagesRefPath.isNullOrBlank()
    val threadMsgRef: DatabaseReference = remember(chat.chatId, myUid, customMessagesRefPath) {
        if (!customMessagesRefPath.isNullOrBlank()) {
            FirebaseRepository.rootRef.child(customMessagesRefPath)
        } else {
            messagesNodeForChat(chat, myUid)
        }
    }

    val sanction by SanctionsManager.currentSanction.collectAsState()
    val isRestricted = sanction?.isMuted() == true || sanction?.isFrozen() == true

    val liveAiPlan by FirebaseRepository.activeAiPlan.collectAsState()
    val activeTier = liveAiPlan?.tier ?: AppSettingsPrefs.getActiveAiPlan(context)?.tier ?: AiTier.FREE

    val initialDraft = remember(chat.chatId) { AppSettingsPrefs.getChatDraft(context, chat.chatId) }
    var composerValue by remember(chat.chatId) {
        mutableStateOf(TextFieldValue(initialDraft, TextRange(initialDraft.length)))
    }

    var messages by remember(chat.chatId) {
        mutableStateOf(AppMemoryCache.messagesByChat[chat.chatId].orEmpty())
    }
    val uploadTasksByChat by MediaUploadManager.tasksByChat.collectAsState()
    val activeUploadTasks = remember(uploadTasksByChat, chat.chatId) {
        uploadTasksByChat[chat.chatId].orEmpty()
    }
    val chatMetaVersion by AppSettingsPrefs.chatMetaVersion.collectAsState()
    val clearedAt = remember(chat.chatId, myUid, chatMetaVersion) {
        if (myUid.isNotBlank() && chat.chatId.isNotBlank()) {
            AppSettingsPrefs.getChatClearedAt(context, myUid, chat.chatId)
        } else 0L
    }
    var pendingDeletedIds by remember(chat.chatId) {
        mutableStateOf<Set<String>>(emptySet())
    }
    val visibleMessages = remember(messages, pendingDeletedIds, clearedAt) {
        messages.filter { msg ->
            msg.messageId !in pendingDeletedIds && (clearedAt <= 0L || msg.timestamp > clearedAt)
        }
    }
    val currentMessages by rememberUpdatedState(messages)
    LaunchedEffect(chat.chatId, myUid) {
        if (myUid.isNotBlank() && chat.chatId.isNotBlank()) {
            val latestTs = currentMessages.maxOfOrNull { it.timestamp } ?: 0L
            AppSettingsPrefs.markChatRead(context, myUid, chat.chatId, maxOf(latestTs, System.currentTimeMillis()))
        }
    }
    DisposableEffect(chat.chatId, myUid) {
        onDispose {
            if (myUid.isNotBlank() && chat.chatId.isNotBlank()) {
                val latestTs = currentMessages.maxOfOrNull { it.timestamp } ?: 0L
                AppSettingsPrefs.markChatRead(context, myUid, chat.chatId, maxOf(latestTs, System.currentTimeMillis()))
            }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDeleteCommit by remember(chat.chatId) { mutableStateOf<(() -> Unit)?>(null) }
    var pendingDeleteJob by remember(chat.chatId) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(chat.chatId) {
        onDispose {
            pendingDeleteCommit?.invoke()
            pendingDeleteCommit = null
        }
    }
    var peerOnline by remember(chat.chatId) { mutableStateOf(chat.isOnline) }
    var peerLastSeen by remember(chat.chatId) { mutableStateOf(0L) }
    var peerAvatarUrl by remember(chat.chatId) { mutableStateOf<String?>(null) }
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val peerProfile = if (!chat.isSelfChat && !chat.isGroup && chat.recipientUid.isNotBlank()) {
        userProfiles[chat.recipientUid]
    } else null
    val resolvedPeerAvatarUrl = peerProfile?.let { p ->
        p.avatarThumbUrl?.takeIf { it.isNotBlank() } ?: p.avatarUrl?.takeIf { it.isNotBlank() }
    } ?: peerAvatarUrl
    fun resolveUserName(uid: String?, fallback: String): String {
        if (uid.isNullOrBlank()) return fallback
        if (uid.startsWith("bot_heimdall")) {
            return UserDirectoryCache.displayName(uid, fallback)
        }
        return userProfiles[uid]?.let { p ->
            p.displayName.takeIf { it.isNotBlank() } ?: p.username.takeIf { it.isNotBlank() }
        } ?: UserDirectoryCache.nicknameOrName(uid, fallback)
    }
    fun resolveUserHandle(uid: String?, fallback: String): String {
        if (uid.isNullOrBlank()) return fallback
        if (uid.startsWith("bot_heimdall")) return ""
        return userProfiles[uid]?.username?.takeIf { it.isNotBlank() }
            ?: UserDirectoryCache.usernameOf(uid, fallback)
    }
    fun resolveUserAvatar(uid: String?): String? {
        if (uid.isNullOrBlank()) return null
        val p = userProfiles[uid] ?: return null
        return p.avatarThumbUrl?.takeIf { it.isNotBlank() } ?: p.avatarUrl?.takeIf { it.isNotBlank() }
    }
    var peerTyping by remember(chat.chatId) { mutableStateOf(false) }
    var typingUsersCount by remember(chat.chatId) { mutableStateOf(0) }
    var lastSendElapsedMs by remember(chat.chatId) { mutableStateOf(0L) }

    var replyingTo by remember(chat.chatId) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(chat.chatId) { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }
    var multiSelectIds by remember(chat.chatId) { mutableStateOf<Set<String>>(emptySet()) }
    val isMultiSelectMode = multiSelectIds.isNotEmpty()

    var pendingExternalUrl by remember { mutableStateOf<String?>(null) }
    val activeAiJobs by AiGenerationManager.activeJobsByChat.collectAsState()
    val activeAiJob = activeAiJobs[chat.chatId]
    val aiThinkingModel = activeAiJob?.model
    val aiThinkingStatus = activeAiJob?.statusText
    val aiApiOnline by AiGenerationManager.isApiOnline.collectAsState()
    var selectedAiModel by remember(chat.chatId) { mutableStateOf<AiModel?>(null) }
    val isDirectAiChat = chat.recipientUid == "bot_heimdall"
    var isBlocked by remember(chat.recipientUid) {
        mutableStateOf(!chat.isSelfChat && !chat.isGroup && AppSettingsPrefs.isUserBlocked(context, chat.recipientUid))
    }

    var showMediaSheet by remember { mutableStateOf(false) }
    var showPollSheet by remember { mutableStateOf(false) }
    var pendingMediaPreview by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    val pendingUploads = remember(chat.chatId) { mutableStateListOf<ChatMessage>() }
    val pendingLocalBitmaps = remember(chat.chatId) { mutableStateMapOf<String, ImageBitmap>() }
    var showGifSheet by remember { mutableStateOf(false) }
    var gifSearchQuery by remember { mutableStateOf("") }
    var groupMemberPairs by remember(chat.chatId) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardTargets by remember { mutableStateOf<List<Chat>>(emptyList()) }
    var isLoadingForwardTargets by remember { mutableStateOf(false) }

    fun triggerAiCompletion(
        model: AiModel,
        userMsgId: String,
        userText: String,
        attachments: List<AiClient.MediaAttachment> = emptyList(),
        autoSelect: Boolean = false,
        repliedContext: String? = null
    ) {
        if (isRestricted) {
            Toast.makeText(context, "Akun sedang dibatasi.", Toast.LENGTH_SHORT).show()
            return
        }
        val currentActiveTier = liveAiPlan?.tier ?: AppSettingsPrefs.getActiveAiPlan(context)?.tier ?: AiTier.FREE
        val resolvedModel = if (autoSelect) {
            val used5h = FirebaseRepository.aiUsage5hMicro.value
            val dailyLimit = currentActiveTier.dailyLimit.toLong().coerceAtLeast(1L)
            val remainingFrac = (1f - (used5h.toFloat() / dailyLimit.toFloat())).coerceIn(0f, 1f)
            AiModel.selectAuto(
                activeTier = currentActiveTier,
                prompt = userText,
                hasPhoto = attachments.any { !it.isVideo },
                hasVideo = attachments.any { it.isVideo },
                remaining5hFraction = remainingFrac
            )
        } else {
            model
        }
        if (currentActiveTier.level < resolvedModel.requiredTier.level) {
            Toast.makeText(
                context,
                "Membutuhkan ${resolvedModel.requiredTier.displayName} untuk menggunakan ${resolvedModel.displayName}",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val rawPrompt = if (autoSelect) userText.trim() else stripAiMention(userText, resolvedModel)
        val rootPrefix = FirebaseRepository.rootRef.toString().trimEnd('/')
        val relThreadPath = customMessagesRefPath?.takeIf { it.isNotBlank() }
            ?: threadMsgRef.toString().removePrefix(rootPrefix).trimStart('/')

        AiGenerationManager.enqueue(
            context = context,
            chat = chat,
            threadRefPath = relThreadPath,
            hasCustomPath = hasCustomPath,
            myUid = myUid,
            myUsername = myUsername,
            peerDisplayTitle = chat.groupName.ifBlank { chat.recipientUsername.ifBlank { chat.sender } },
            model = resolvedModel,
            activeTier = currentActiveTier,
            isDirectAiChat = isDirectAiChat,
            userMsgId = userMsgId,
            userText = userText,
            rawPrompt = rawPrompt,
            recentMessages = messages,
            attachments = attachments,
            repliedContext = repliedContext
        )
    }

    fun uploadEditedMedia(edited: EditedMediaPayload) {
        if (isRestricted) {
            pendingMediaPreview = null
            Toast.makeText(context, "Akun sedang dibatasi.", Toast.LENGTH_SHORT).show()
            return
        }
        pendingMediaPreview = null
        val rootPrefix = FirebaseRepository.rootRef.toString().trimEnd('/')
        val relThreadPath = customMessagesRefPath?.takeIf { it.isNotBlank() }
            ?: threadMsgRef.toString().removePrefix(rootPrefix).trimStart('/')
        MediaUploadManager.enqueue(
            context = context,
            chat = chat,
            threadRefPath = relThreadPath,
            hasCustomPath = hasCustomPath,
            myUid = myUid,
            myUsername = myUsername,
            uri = edited.uri,
            isVideo = edited.isVideo,
            caption = edited.caption,
            width = edited.width,
            height = edited.height,
            editedBitmap = edited.editedBitmap
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showMediaSheet = false
            pendingMediaPreview = uri to false
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showMediaSheet = false
            pendingMediaPreview = uri to true
        }
    }

    val customNickname = remember(chat.recipientUid) {
        if (!chat.isSelfChat && !chat.isGroup) AppSettingsPrefs.getCustomNickname(context, chat.recipientUid) else null
    }
    val displayTitle = remember(chat, customNickname, peerProfile?.username) {
        when {
            chat.isSelfChat -> "Catatan Pribadi"
            chat.isGroup -> chat.groupName.ifBlank { "Grup" }
            !customNickname.isNullOrBlank() -> customNickname
            !peerProfile?.username.isNullOrBlank() -> peerProfile!!.username
            chat.recipientUsername.isNotBlank() -> chat.recipientUsername
            chat.sender.isNotBlank() -> chat.sender
            else -> "Percakapan"
        }
    }

    val listState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && lastVisible < total - 2
        }
    }

    val activeMention by remember(composerValue) {
        derivedStateOf { findActiveMentionToken(composerValue) }
    }
    val mentionCandidates by remember(activeMention) {
        derivedStateOf {
            val token = activeMention ?: return@derivedStateOf emptyList()
            val q = token.query.trim()
            if (q.isEmpty()) {
                AiModel.entries
            } else {
                AiModel.entries.filter { model ->
                    model.displayName.contains(q, ignoreCase = true) ||
                        model.badge.contains(q, ignoreCase = true) ||
                        "heimdall".startsWith(q, ignoreCase = true)
                }
            }
        }
    }

    val allMemberUsernames = remember(chat, groupMemberPairs, userProfiles, myUid, myUsername) {
        when {
            chat.isGroup -> groupMemberPairs
                .filterNot { (memberUid, _) -> memberUid == myUid }
                .mapNotNull { (memberUid, fallbackName) ->
                    val live = userProfiles[memberUid]?.username?.trim()?.removePrefix("@")
                        ?.takeIf { it.isNotBlank() }
                        ?: fallbackName.trim().removePrefix("@")
                    live.takeIf { it.isNotBlank() && !it.equals(myUsername, ignoreCase = true) }
                }
                .distinct()
            !chat.isSelfChat && chat.recipientUid != "bot_heimdall" -> {
                val peerName = userProfiles[chat.recipientUid]?.username?.trim()?.removePrefix("@")
                    ?.takeIf { it.isNotBlank() }
                    ?: chat.recipientUsername.trim().removePrefix("@")
                if (peerName.isNotBlank()) listOf(peerName) else emptyList()
            }
            else -> emptyList()
        }
    }
    val memberMentionCandidates by remember(activeMention, allMemberUsernames) {
        derivedStateOf {
            val token = activeMention ?: return@derivedStateOf emptyList()
            val q = token.query.trim()
            if (q.isEmpty()) {
                allMemberUsernames.take(8)
            } else {
                allMemberUsernames.filter { it.contains(q, ignoreCase = true) }.take(8)
            }
        }
    }

    val pinnedMessage = remember(messages) {
        messages.lastOrNull { it.isPinned }
    }

    var highlightedMessageId by remember(chat.chatId) { mutableStateOf<String?>(null) }
    var highlightJob by remember(chat.chatId) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var isSearchOpen by remember(chat.chatId) { mutableStateOf(false) }
    var searchQuery by remember(chat.chatId) { mutableStateOf("") }
    var debouncedSearchQuery by remember(chat.chatId) { mutableStateOf("") }
    var activeMatchCursor by remember(chat.chatId) { mutableStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchQuery) {
        delay(150L)
        debouncedSearchQuery = searchQuery.trim()
        activeMatchCursor = 0
    }
    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            delay(80L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }
    val searchMatches by remember(visibleMessages, debouncedSearchQuery) {
        derivedStateOf {
            val q = debouncedSearchQuery
            if (q.isEmpty()) emptyList()
            else visibleMessages.mapIndexedNotNull { idx, m ->
                if (m.isSystemEvent) null
                else if (m.text.contains(q, ignoreCase = true) || m.mediaCaption?.contains(q, ignoreCase = true) == true) idx
                else null
            }
        }
    }

    fun jumpToMessage(targetId: String) {
        val idx = visibleMessages.indexOfFirst { it.messageId == targetId }
        if (idx < 0) {
            scope.launch {
                snackbarHostState.showSnackbar("Pesan asli sudah dihapus atau tidak tersedia")
            }
            return
        }
        scope.launch {
            listState.animateScrollToItem(idx, scrollOffset = -120)
            highlightJob?.cancel()
            highlightedMessageId = targetId
            highlightJob = launch {
                delay(900L)
                if (highlightedMessageId == targetId) highlightedMessageId = null
            }
        }
    }

    BackHandler {
        when {
            pendingMediaPreview != null -> pendingMediaPreview = null
            selectedMessageForActions != null -> selectedMessageForActions = null
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            isMultiSelectMode -> multiSelectIds = emptySet()
            editingMessage != null -> {
                editingMessage = null
                composerValue = TextFieldValue("")
            }
            replyingTo != null -> replyingTo = null
            else -> onSystemBack()
        }
    }

    // Load disk cache immediately for instant first paint
    LaunchedEffect(chat.chatId, myUid) {
        if (myUid.isBlank()) return@LaunchedEffect
        val clearedTs = maxOf(
            AppSettingsPrefs.getChatClearedTimestamp(context, chat.chatId),
            AppSettingsPrefs.getChatClearedAt(context, myUid, chat.chatId)
        )
        val cached = withContext(Dispatchers.IO) {
            try {
                val file = ChatDiskCache.getConversationFile(context, myUid, chat.chatId)
                val raw = ChatDiskCache.readPossiblyGzipped(file)
                if (raw.isNotBlank()) {
                    ChatDiskCache.decodeMessages(JSONArray(raw))
                        .filter { it.timestamp > clearedTs }
                        .sortedBy { it.timestamp }
                } else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (cached.isNotEmpty() && messages.isEmpty()) {
            messages = cached
        }
    }

    // Save draft whenever composer changes (debounced + Keystore AES-GCM encrypted)
    LaunchedEffect(composerValue.text, chat.chatId) {
        if (editingMessage == null && chat.chatId.isNotBlank()) {
            delay(400L)
            AppSettingsPrefs.saveChatDraft(context, chat.chatId, composerValue.text)
        }
    }

    // Typing indicator write (debounced)
    LaunchedEffect(composerValue.text, chat.chatId, myUid) {
        if (chat.isSelfChat || myUid.isBlank() || chat.chatId.isBlank()) return@LaunchedEffect
        val typingRef = FirebaseRepository.rootRef
            .child("typingStatus")
            .child(chat.chatId)
            .child(myUid)
        if (composerValue.text.isNotBlank() && editingMessage == null) {
            typingRef.setValue(true)
            delay(3_500L)
            typingRef.setValue(false)
        } else {
            typingRef.setValue(false)
        }
    }

    // Observe messages, peer presence, group member usernames, and typing status from Firebase RTDB
    DisposableEffect(chat.chatId, myUid, customMessagesRefPath) {
        if (myUid.isBlank()) return@DisposableEffect onDispose {}

        val msgRef = threadMsgRef
        val msgListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val clearedTs = maxOf(
            AppSettingsPrefs.getChatClearedTimestamp(context, chat.chatId),
            AppSettingsPrefs.getChatClearedAt(context, myUid, chat.chatId)
        )
                val parsed = buildList {
                    snapshot.children.forEach { child ->
                        parseChatMessageSnapshot(child)?.let { msg ->
                            if (msg.timestamp > clearedTs) add(msg)
                        }
                    }
                }.sortedBy { it.timestamp }
                messages = parsed
                AppMemoryCache.messagesByChat[chat.chatId] = parsed
                scope.launch(Dispatchers.IO) {
                    try {
                        val file = ChatDiskCache.getConversationFile(context, myUid, chat.chatId)
                        ChatDiskCache.writeGzipAtomic(file, ChatDiskCache.encodeMessages(parsed).toString())
                    } catch (_: Exception) {
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        msgRef.addValueEventListener(msgListener)

        var typingRef: DatabaseReference? = null
        var typingListener: ValueEventListener? = null
        if (!chat.isSelfChat && chat.chatId.isNotBlank()) {
            val ref = FirebaseRepository.rootRef.child("typingStatus").child(chat.chatId)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var count = 0
                    snapshot.children.forEach { child ->
                        val uid = child.key ?: return@forEach
                        val isTyping = child.getValue(Boolean::class.java) ?: false
                        if (uid != myUid && isTyping) count++
                    }
                    typingUsersCount = count
                    peerTyping = count > 0
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            ref.addValueEventListener(listener)
            typingRef = ref
            typingListener = listener
        }

        var presenceRef: DatabaseReference? = null
        var presenceListener: ValueEventListener? = null
        if (!chat.isSelfChat && !chat.isGroup && chat.recipientUid.isNotBlank()) {
            val ref = FirebaseRepository.rootRef.child("registeredUsers").child(chat.recipientUid)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    peerOnline = snapshot.child("onlineStatus").getValue(Boolean::class.java) ?: false
                    peerLastSeen = snapshot.child("lastSeenTimestamp").getValue(Long::class.java) ?: 0L
                    peerAvatarUrl = snapshot.child("profilePicThumbUrl").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                        ?: snapshot.child("profilePicUrl").getValue(String::class.java)
                            ?.takeIf { it.isNotBlank() }
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            ref.addValueEventListener(listener)
            presenceRef = ref
            presenceListener = listener
        }

        var groupMembersRef: DatabaseReference? = null
        var groupMembersListener: ValueEventListener? = null
        val sgIdForMentions = if (customMessagesRefPath?.startsWith("superGroupMessages/") == true) {
            customMessagesRefPath.split("/").getOrNull(1)?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val membersNodeRef = when {
            sgIdForMentions != null -> FirebaseRepository.rootRef.child("superGroups").child(sgIdForMentions).child("memberUsernames")
            chat.isGroup && chat.chatId.isNotBlank() && !hasCustomPath ->
                FirebaseRepository.rootRef.child("groupChats").child(chat.chatId).child("memberUsernames")
            else -> null
        }
        if (membersNodeRef != null) {
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val pairs = snapshot.children.mapNotNull { child ->
                        val memberUid = child.key?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val storedName = child.getValue(String::class.java)?.trim()?.removePrefix("@").orEmpty()
                        memberUid to storedName
                    }
                    groupMemberPairs = pairs
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            membersNodeRef.addValueEventListener(listener)
            groupMembersRef = membersNodeRef
            groupMembersListener = listener
        }

        onDispose {
            msgRef.removeEventListener(msgListener)
            if (typingRef != null && typingListener != null) {
                typingRef.removeEventListener(typingListener)
                typingRef.child(myUid).setValue(false)
            }
            if (presenceRef != null && presenceListener != null) {
                presenceRef.removeEventListener(presenceListener)
            }
            if (groupMembersRef != null && groupMembersListener != null) {
                groupMembersRef.removeEventListener(groupMembersListener)
            }
        }
    }

    // Load target chats when opening Forward dialog
    LaunchedEffect(forwardingMessage, myUid) {
        if (forwardingMessage == null || myUid.isBlank()) return@LaunchedEffect
        isLoadingForwardTargets = true
        FirebaseRepository.rootRef.child("userChats").child(myUid).get()
            .addOnSuccessListener { snap ->
                val list = mutableListOf<Chat>()
                list.add(
                    Chat(
                        chatId = "self_$myUid",
                        sender = "Catatan Pribadi",
                        isSelfChat = true,
                        recipientUid = myUid,
                        recipientUsername = myUsername
                    )
                )
                snap.children.forEach { child ->
                    val cId = child.child("chatId").getValue(String::class.java).orEmpty()
                    val isGrp = child.child("isGroup").getValue(Boolean::class.java) ?: false
                    val grpName = child.child("groupName").getValue(String::class.java).orEmpty()
                    val recUid = child.child("recipientUid").getValue(String::class.java)
                        ?: child.key.orEmpty()
                    val recUser = child.child("recipientUsername").getValue(String::class.java)
                        ?: child.child("sender").getValue(String::class.java).orEmpty()
                    val resolvedChatId = when {
                        cId.isNotBlank() -> cId
                        isGrp -> child.key.orEmpty()
                        else -> listOf(myUid, recUid).sorted().joinToString("_")
                    }
                    if (resolvedChatId.isNotBlank()) {
                        list.add(
                            Chat(
                                chatId = resolvedChatId,
                                sender = if (isGrp) grpName else recUser,
                                isGroup = isGrp,
                                groupName = grpName,
                                recipientUid = if (isGrp) "" else recUid,
                                recipientUsername = if (isGrp) "" else recUser
                            )
                        )
                    }
                }
                forwardTargets = list
                isLoadingForwardTargets = false
            }
            .addOnFailureListener {
                forwardTargets = listOf(
                    Chat(
                        chatId = "self_$myUid",
                        sender = "Catatan Pribadi",
                        isSelfChat = true,
                        recipientUid = myUid,
                        recipientUsername = myUsername
                    )
                )
                isLoadingForwardTargets = false
            }
    }

    // Smart near-bottom auto-scroll + unread pill counter (F5)
    var hasInitialScrolled by remember(chat.chatId) { mutableStateOf(false) }
    var lastSeenMsgTs by remember(chat.chatId) { mutableStateOf(0L) }
    var unreadIncomingCount by remember(chat.chatId) { mutableStateOf(0) }
    val isNearBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total == 0 || lastVisible >= total - 2
        }
    }
    LaunchedEffect(isNearBottom) {
        if (isNearBottom) unreadIncomingCount = 0
    }
    LaunchedEffect(visibleMessages.size, activeUploadTasks.size, aiThinkingModel, activeAiJob?.partialText?.length) {
        val targetIndex = visibleMessages.size + activeUploadTasks.size + (if (aiThinkingModel != null) 1 else 0) - 1
        if (targetIndex < 0) return@LaunchedEffect
        val newest = visibleMessages.lastOrNull()
        if (!hasInitialScrolled) {
            listState.scrollToItem(targetIndex)
            hasInitialScrolled = true
            lastSeenMsgTs = newest?.timestamp ?: 0L
            unreadIncomingCount = 0
        } else {
            val newIncoming = visibleMessages.count { it.timestamp > lastSeenMsgTs && it.senderId != myUid }
            val newestIsMine = newest?.timestamp ?: 0L > lastSeenMsgTs && newest?.senderId == myUid
            if (newest != null && newest.timestamp > lastSeenMsgTs) {
                lastSeenMsgTs = newest.timestamp
            }
            if (isNearBottom || newestIsMine || activeUploadTasks.isNotEmpty() || aiThinkingModel != null) {
                listState.animateScrollToItem(targetIndex)
                unreadIncomingCount = 0
            } else if (newIncoming > 0) {
                unreadIncomingCount = (unreadIncomingCount + newIncoming).coerceAtMost(999)
            }
        }
    }

    fun sendOrSaveMessage() {
        val raw = composerValue.text.trim()
        if (raw.isBlank() || myUid.isBlank() || isRestricted) return
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        if (editingMessage == null && nowElapsed - lastSendElapsedMs < 300L) return
        val text = raw.take(4000)
        lastSendElapsedMs = nowElapsed

        val msgRef = threadMsgRef
        val editTarget = editingMessage
        if (editTarget != null) {
            msgRef.child(editTarget.messageId).updateChildren(
                mapOf(
                    "text" to text,
                    "isEdited" to true
                )
            )
            if (!hasCustomPath && messages.lastOrNull()?.messageId == editTarget.messageId) {
                updateChatPreviewInRtdb(
                    chat = chat,
                    myUid = myUid,
                    myUsername = myUsername,
                    previewText = text,
                    timestamp = editTarget.timestamp,
                    lastSenderUid = editTarget.senderId
                )
            }
            editingMessage = null
            composerValue = TextFieldValue("")
            return
        }

        val newRef = msgRef.push()
        val msgId = newRef.key ?: "msg_${System.currentTimeMillis()}"
        val nowTs = FirebaseRepository.serverNowMs()
        val reply = replyingTo

        val payload = buildMap<String, Any> {
            put("messageId", msgId)
            put("senderId", myUid)
            put("senderUsername", myUsername)
            put("text", text)
            put("timestamp", nowTs)
            put("isNote", chat.isSelfChat)
            put("status", "SENT")
            if (reply != null) {
                put("repliedToMessageId", reply.messageId)
                put("repliedToMessageText", reply.text.take(180))
                put("repliedToSenderId", reply.senderId)
                put(
                    "repliedToSenderName",
                    resolveUserName(
                        reply.senderId,
                        reply.senderUsername.ifBlank { if (reply.senderId == myUid) myUsername else displayTitle }
                    )
                )
            }
        }

        newRef.setValue(payload)
        if (!hasCustomPath) {
            updateChatPreviewInRtdb(
                chat = chat,
                myUid = myUid,
                myUsername = myUsername,
                previewText = text,
                timestamp = nowTs,
                lastSenderUid = myUid
            )
        }

        composerValue = TextFieldValue("")
        replyingTo = null
        if (!chat.isSelfChat && chat.chatId.isNotBlank()) {
            FirebaseRepository.rootRef.child("typingStatus").child(chat.chatId).child(myUid).setValue(false)
        }

        // OpenGraph link preview fetcher for first HTTPS URL
        val firstHttpsUrl = HTTPS_URL_REGEX.find(text)?.value
        if (!firstHttpsUrl.isNullOrBlank()) {
            scope.launch {
                val preview = fetchOpenGraphPreview(firstHttpsUrl)
                if (preview != null) {
                    msgRef.child(msgId).child("linkPreview").setValue(
                        mapOf(
                            "url" to preview.url,
                            "domain" to preview.domain,
                            "title" to preview.title,
                            "description" to preview.description,
                            "imageUrl" to preview.imageUrl
                        )
                    )
                }
            }
        }

        val explicitModel = detectTaggedAiModel(text)
        val repliedAiModel = reply?.let { r -> AiModel.entries.firstOrNull { it.botUid == r.senderId } }
        val isDirectAi = chat.recipientUid == "bot_heimdall"
        if (explicitModel != null || repliedAiModel != null || isDirectAi) {
            val targetModel = explicitModel ?: if (isDirectAi) (selectedAiModel ?: AiModel.STANDARD) else (repliedAiModel ?: AiModel.STANDARD)
            val autoSelect = if (isDirectAi) (explicitModel == null && selectedAiModel == null) else (explicitModel == null && repliedAiModel == null)
            val repliedContext = reply?.takeIf { it.text.isNotBlank() }?.let {
                "Membalas ${resolveUserName(it.senderId, it.senderUsername.ifBlank { displayTitle })}: ${it.text.take(600)}"
            }
            val repliedMediaUrl = reply?.mediaUrl?.takeIf { it.isNotBlank() }
            val repliedMediaType = reply?.mediaType?.uppercase()
            if (repliedMediaUrl != null && (repliedMediaType == "IMAGE" || repliedMediaType == "VIDEO")) {
                val isVideo = repliedMediaType == "VIDEO"
                scope.launch {
                    var tooLarge = false
                    val attachment = withContext(Dispatchers.IO) {
                        runCatching {
                            val conn = (URL(repliedMediaUrl).openConnection() as? java.net.HttpURLConnection)
                                ?: return@runCatching null
                            if (conn is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(conn)
                            conn.connectTimeout = 10_000
                            conn.readTimeout = 20_000
                            try {
                                if (isVideo && conn.contentLengthLong > 6_000_000L) {
                                    tooLarge = true
                                    return@runCatching null
                                }
                                val bytes = conn.inputStream.use { stream ->
                                    if (isVideo) {
                                        val buf = ByteArray(8192)
                                        val out = java.io.ByteArrayOutputStream()
                                        var total = 0
                                        while (true) {
                                            val read = stream.read(buf)
                                            if (read <= 0) break
                                            total += read
                                            if (total > 6_000_000) {
                                                tooLarge = true
                                                return@use null
                                            }
                                            out.write(buf, 0, read)
                                        }
                                        out.toByteArray()
                                    } else {
                                        stream.readBytes()
                                    }
                                } ?: return@runCatching null
                                val rawContentType = conn.contentType?.substringBefore(';')?.trim().orEmpty()
                                val mimeType = rawContentType.ifBlank {
                                    if (isVideo) "video/webm" else "image/webp"
                                }
                                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                                AiClient.MediaAttachment(
                                    mimeType = mimeType,
                                    base64Data = b64,
                                    isVideo = isVideo
                                )
                            } finally {
                                conn.disconnect()
                            }
                        }.getOrNull()
                    }
                    if (tooLarge) {
                        Toast.makeText(
                            context,
                            "Video balasan terlalu besar (>6MB) untuk dikirim ke AI",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    triggerAiCompletion(
                        model = targetModel,
                        userMsgId = msgId,
                        userText = text,
                        attachments = listOfNotNull(attachment),
                        autoSelect = autoSelect,
                        repliedContext = repliedContext
                    )
                }
            } else {
                triggerAiCompletion(targetModel, msgId, text, autoSelect = autoSelect, repliedContext = repliedContext)
            }
        }
    }

    fun forwardMessageToChat(source: ChatMessage, targetChat: Chat) {
        if (myUid.isBlank() || isRestricted) return
        val targetRef = messagesNodeForChat(targetChat, myUid)
        val newRef = targetRef.push()
        val msgId = newRef.key ?: "fwd_${System.currentTimeMillis()}"
        val nowTs = FirebaseRepository.serverNowMs()
        val payload = mapOf(
            "messageId" to msgId,
            "senderId" to myUid,
            "senderUsername" to myUsername,
            "text" to source.text,
            "timestamp" to nowTs,
            "isNote" to targetChat.isSelfChat,
            "status" to "SENT",
            "isForwarded" to true
        )
        newRef.setValue(payload)
        updateChatPreviewInRtdb(
            chat = targetChat,
            myUid = myUid,
            myUsername = myUsername,
            previewText = source.text.take(120),
            timestamp = nowTs,
            lastSenderUid = myUid
        )
        val targetName = when {
            targetChat.isSelfChat -> "Catatan Pribadi"
            targetChat.isGroup -> targetChat.groupName.ifBlank { "Grup" }
            else -> targetChat.recipientUsername.ifBlank { targetChat.sender }
        }
        Toast.makeText(context, "Diteruskan ke $targetName", Toast.LENGTH_SHORT).show()
    }

    fun scheduleUndoableDelete(ids: Set<String>, label: String) {
        if (myUid.isBlank() || ids.isEmpty()) return
        // Commit any earlier pending delete immediately so back-to-back deletes never strand a message.
        pendingDeleteJob?.cancel()
        pendingDeleteCommit?.invoke()
        pendingDeleteCommit = null

        val msgRef = threadMsgRef
        val committed = AtomicBoolean(false)
        val snapshotMessages = messages.filterNot { it.messageId in pendingDeletedIds }
        val deletingLatest = snapshotMessages.lastOrNull()?.messageId in ids
        val remainingAfter = snapshotMessages.filterNot { it.messageId in ids }

        val commit: () -> Unit = {
            if (committed.compareAndSet(false, true)) {
                AppLogger.action("Chat", "delete committed count=${ids.size}")
                ids.forEach { msgId -> msgRef.child(msgId).removeValue() }
                if (!hasCustomPath && deletingLatest) {
                    val latest = remainingAfter.lastOrNull()
                    updateChatPreviewInRtdb(
                        chat = chat,
                        myUid = myUid,
                        myUsername = myUsername,
                        previewText = latest?.text.orEmpty(),
                        timestamp = latest?.timestamp ?: FirebaseRepository.serverNowMs(),
                        lastSenderUid = latest?.senderId.orEmpty()
                    )
                }
            }
        }

        pendingDeletedIds = pendingDeletedIds + ids
        pendingDeleteCommit = commit
        pendingDeleteJob = scope.launch {
            var undone = false
            try {
                val res = snackbarHostState.showSnackbar(
                    message = label,
                    actionLabel = "Batalkan",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    undone = true
                    committed.set(true)
                    pendingDeletedIds = pendingDeletedIds - ids
                    AppLogger.action("Chat", "delete undone count=${ids.size}")
                }
            } finally {
                if (pendingDeleteCommit === commit) {
                    pendingDeleteCommit = null
                }
                if (!undone) {
                    commit()
                }
            }
        }
    }

    fun deleteMessage(target: ChatMessage) {
        scheduleUndoableDelete(setOf(target.messageId), "Pesan dihapus")
    }

    fun batchDeleteSelected() {
        if (myUid.isBlank() || multiSelectIds.isEmpty()) return
        val toDelete = multiSelectIds.toSet()
        multiSelectIds = emptySet()
        val label = if (toDelete.size == 1) "Pesan dihapus" else "${toDelete.size} pesan dihapus"
        scheduleUndoableDelete(toDelete, label)
    }

    fun batchCopySelected() {
        val selected = messages.filter { it.messageId in multiSelectIds }
        if (selected.isEmpty()) return
        val combined = selected.joinToString("\n\n") { it.text }
        copyMessageToClipboard(context, combined, "${selected.size} pesan disalin")
        multiSelectIds = emptySet()
    }

    fun toggleReaction(target: ChatMessage, emoji: String) {
        if (myUid.isBlank() || isRestricted) return
        val reactionRef = threadMsgRef
            .child(target.messageId)
            .child("reactions")
            .child(myUid)
        if (target.reactions[myUid] == emoji) {
            reactionRef.removeValue()
        } else {
            reactionRef.setValue(emoji)
        }
    }

    fun togglePin(target: ChatMessage) {
        if (myUid.isBlank() || isRestricted) return
        val ref = threadMsgRef.child(target.messageId)
        if (target.isPinned) {
            ref.updateChildren(mapOf("isPinned" to false, "pinnedBy" to null, "pinnedAt" to 0L))
        } else {
            ref.updateChildren(
                mapOf(
                    "isPinned" to true,
                    "pinnedBy" to myUsername,
                    "pinnedAt" to FirebaseRepository.serverNowMs()
                )
            )
        }
    }

    fun toggleMultiSelect(messageId: String) {
        multiSelectIds = if (messageId in multiSelectIds) {
            multiSelectIds - messageId
        } else {
            multiSelectIds + messageId
        }
    }

    val subtitleText = when {
        chat.isSelfChat -> "Tersimpan pribadi di akunmu"
        isDirectAiChat -> if (aiApiOnline) "Online" else "Offline"
        peerTyping -> if (chat.isGroup && typingUsersCount > 1) "$typingUsersCount orang sedang mengetik..." else "Sedang mengetik..."
        chat.isGroup -> chat.groupDescription.ifBlank { "Ketuk untuk info grup" }
        else -> formatLastSeenStatus(peerOnline, peerLastSeen)
    }

    val isContextOverlayOpen = selectedMessageForActions != null
    var displayedActionMessage by remember { mutableStateOf<ChatMessage?>(null) }
    LaunchedEffect(selectedMessageForActions) {
        if (selectedMessageForActions != null) {
            displayedActionMessage = selectedMessageForActions
        }
    }
    val blurRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isContextOverlayOpen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 7.dp else 0.dp,
        animationSpec = tween(180),
        label = "ctx_blur_radius"
    )
    val backgroundBlurModifier = if (blurRadius > 0.2.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        Modifier
    }
    val themeMode by AppSettingsPrefs.themeMode.collectAsState()
    val isDarkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Single imePadding() on Scaffold + contentWindowInsets = WindowInsets.statusBars
        // bottomBar uses navigationBarsPadding() ONLY (never double imePadding).
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(backgroundBlurModifier)
                .imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    if (isMultiSelectMode) {
                        isSearchOpen = false
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            navigationIcon = {
                                IconButton(onClick = { multiSelectIds = emptySet() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Batal pilih"
                                    )
                                }
                            },
                            title = {
                                Text(
                                    text = "${multiSelectIds.size} dipilih",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            actions = {
                                IconButton(onClick = { batchCopySelected() }) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Salin terpilih"
                                    )
                                }
                                IconButton(onClick = { batchDeleteSelected() }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Hapus terpilih",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        )
                    } else if (isSearchOpen) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            navigationIcon = {
                                IconButton(onClick = {
                                    isSearchOpen = false
                                    searchQuery = ""
                                }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Tutup pencarian"
                                    )
                                }
                            },
                            title = {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                    decorationBox = { inner ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = "Cari di chat",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                )
                            },
                            actions = {
                                if (debouncedSearchQuery.isNotEmpty()) {
                                    Text(
                                        text = if (searchMatches.isEmpty()) "0/0" else "${activeMatchCursor + 1}/${searchMatches.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                IconButton(
                                    enabled = searchMatches.isNotEmpty(),
                                    onClick = {
                                        val next = (activeMatchCursor - 1 + searchMatches.size) % searchMatches.size
                                        activeMatchCursor = next
                                        jumpToMessage(visibleMessages[searchMatches[next]].messageId)
                                    }
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Hasil sebelumnya")
                                }
                                IconButton(
                                    enabled = searchMatches.isNotEmpty(),
                                    onClick = {
                                        val next = (activeMatchCursor + 1) % searchMatches.size
                                        activeMatchCursor = next
                                        jumpToMessage(visibleMessages[searchMatches[next]].messageId)
                                    }
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Hasil berikutnya")
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                    }
                                }
                            }
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(
                                        imageVector = navigationIcon ?: Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Kembali"
                                    )
                                }
                            },
                            title = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (chat.isGroup) onOpenGroupDetails(chat) else onOpenContactInfo(chat)
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when {
                                                chat.isSelfChat -> Icon(
                                                    imageVector = Icons.Rounded.Bookmark,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                chat.isGroup -> Icon(
                                                    imageVector = Icons.Rounded.Groups,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                !resolvedPeerAvatarUrl.isNullOrBlank() -> NetworkAvatarImage(
                                                    url = resolvedPeerAvatarUrl,
                                                    contentDescription = displayTitle,
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                )
                                                else -> Text(
                                                    text = displayTitle.firstOrNull()?.uppercase() ?: "?",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitleText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (peerTyping || peerOnline || (isDirectAiChat && aiApiOnline)) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(onClick = { isSearchOpen = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Cari pesan"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (chat.isGroup) onOpenGroupDetails(chat) else onOpenContactInfo(chat)
                                    }
                                ) {
                                    Icon(
                                        imageVector = detailsActionIcon,
                                        contentDescription = detailsActionDescription
                                    )
                                }
                            }
                        )
                    }

                    // Pinned message bar
                    AnimatedVisibility(
                        visible = pinnedMessage != null && !isMultiSelectMode,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        pinnedMessage?.let { pinned ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val idx = messages.indexOfFirst { it.messageId == pinned.messageId }
                                        if (idx >= 0) {
                                            scope.launch { listState.animateScrollToItem(idx) }
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pesan disematkan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = pinned.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = { togglePin(pinned) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Lepas sematan",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Blocked notice
                    if (isBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Pengguna ini diblokir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                TextButton(
                                    onClick = {
                                        AppSettingsPrefs.setUserBlocked(context, chat.recipientUid, false)
                                        isBlocked = false
                                    }
                                ) {
                                    Text("Buka Blokir", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    if (isDirectAiChat && !isReadOnly) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedAiModel == null,
                                onClick = { selectedAiModel = null },
                                label = { Text("Auto", maxLines = 1) }
                            )
                            AiModel.entries.forEach { m ->
                                val locked = activeTier.level < m.requiredTier.level
                                val shortLabel = when (m) {
                                    AiModel.STANDARD -> "Standard"
                                    AiModel.PRO -> "Pro"
                                    AiModel.PRO_PLUS -> "Pro+"
                                    AiModel.MAX -> "Max"
                                }
                                FilterChip(
                                    selected = selectedAiModel == m,
                                    onClick = {
                                        if (locked) {
                                            Toast.makeText(
                                                context,
                                                "Perlu ${m.requiredTier.displayName} buat pakai ${m.displayName}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            selectedAiModel = m
                                        }
                                    },
                                    label = { Text(shortLabel, maxLines = 1) }
                                )
                            }
                        }
                    }

                    // AnimatedVisibility AI + @member Mention Picker directly above composer
                    AnimatedVisibility(
                        visible = !isReadOnly && activeMention != null && (mentionCandidates.isNotEmpty() || memberMentionCandidates.isNotEmpty()),
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                    ) {
                        AiMentionPickerPopup(
                            models = mentionCandidates,
                            activeTier = activeTier,
                            onSelectModel = { model ->
                                val token = activeMention ?: return@AiMentionPickerPopup
                                if (activeTier.level < model.requiredTier.level) {
                                    Toast.makeText(
                                        context,
                                        "Membutuhkan ${model.requiredTier.displayName} untuk @${model.displayName}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    val insertion = "@${model.displayName} "
                                    val before = composerValue.text.substring(0, token.startIndex)
                                    val after = composerValue.text.substring(token.endIndex)
                                    val newText = before + insertion + after
                                    val newCursor = before.length + insertion.length
                                    composerValue = TextFieldValue(newText, TextRange(newCursor))
                                }
                            },
                            memberCandidates = memberMentionCandidates,
                            onSelectMember = { username ->
                                val token = activeMention ?: return@AiMentionPickerPopup
                                val insertion = "@$username "
                                val before = composerValue.text.substring(0, token.startIndex)
                                val after = composerValue.text.substring(token.endIndex)
                                val newText = before + insertion + after
                                val newCursor = before.length + insertion.length
                                composerValue = TextFieldValue(newText, TextRange(newCursor))
                            }
                        )
                    }

                    // Reply or Edit preview banner
                    AnimatedVisibility(
                        visible = !isReadOnly && (replyingTo != null || editingMessage != null),
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                    ) {
                        val isEdit = editingMessage != null
                        val previewTitle = if (isEdit) {
                            "Mengedit pesan"
                        } else {
                            val r = replyingTo
                            val name = if (r != null) {
                                resolveUserName(r.senderId, r.senderUsername.ifBlank { displayTitle })
                            } else ""
                            "Membalas $name"
                        }
                        val previewBody = if (isEdit) editingMessage?.text.orEmpty() else replyingTo?.text.orEmpty()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = previewTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = previewBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isEdit) {
                                        editingMessage = null
                                        composerValue = TextFieldValue("")
                                    } else {
                                        replyingTo = null
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Batal",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Composer bar: [ + ] [ GIF ] [ Pesan / Catatan ] ( Send )
                    if (isReadOnly) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Hanya admin yang dapat mengirim pesan di channel ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (isRestricted) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Akun kamu sedang dibatasi dan tidak dapat mengirim pesan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = { showMediaSheet = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Kirim Media",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = { showGifSheet = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GifBox,
                                            contentDescription = "Cari GIF",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedTextField(
                                        value = composerValue,
                                        onValueChange = { composerValue = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp, max = 132.dp),
                                        placeholder = {
                                            Text(
                                                text = if (chat.isSelfChat) "Catatan" else "Pesan",
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        maxLines = 5,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedBorderColor = Color.Transparent,
                                            unfocusedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }

                            val canSend = composerValue.text.isNotBlank()
                            FilledIconButton(
                                onClick = { sendOrSaveMessage() },
                                enabled = canSend,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Icon(
                                    imageVector = if (editingMessage != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = if (editingMessage != null) "Simpan" else "Kirim",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (visibleMessages.isEmpty() && activeUploadTasks.isEmpty() && aiThinkingModel == null) {
                    EmptyThreadHint(
                        isSelfChat = chat.isSelfChat,
                        displayTitle = displayTitle,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        itemsIndexed(
                            items = visibleMessages,
                            key = { _, msg -> msg.messageId }
                        ) { index, msg ->
                            val prevMsg = visibleMessages.getOrNull(index - 1)
                            val nextMsg = visibleMessages.getOrNull(index + 1)
                            val showDateDivider = prevMsg == null || isDifferentCalendarDay(prevMsg.timestamp, msg.timestamp)
                            val burstGapMs = 180_000L
                            val isFirstInBurst = prevMsg == null ||
                                prevMsg.isSystemEvent ||
                                showDateDivider ||
                                prevMsg.senderId != msg.senderId ||
                                (msg.timestamp - prevMsg.timestamp) > burstGapMs
                            val isLastInBurst = nextMsg == null ||
                                nextMsg.isSystemEvent ||
                                isDifferentCalendarDay(msg.timestamp, nextMsg.timestamp) ||
                                nextMsg.senderId != msg.senderId ||
                                (nextMsg.timestamp - msg.timestamp) > burstGapMs
                            val aiModel = AiModel.entries.firstOrNull { it.botUid == msg.senderId }
                            val isMine = msg.senderId == myUid
                            val isSelected = msg.messageId in multiSelectIds
                            val resolvedSenderName = resolveUserName(msg.senderId, msg.senderUsername)
                            val resolvedSenderHandle = resolveUserHandle(msg.senderId, msg.senderUsername)
                            val resolvedReplySenderName = resolveUserName(
                                msg.repliedToSenderId,
                                msg.repliedToSenderName.orEmpty()
                            )
                            val senderAvatarUrl = resolveUserAvatar(msg.senderId)
                            val isAiSender = msg.senderId.startsWith("bot_heimdall")
                            val onSenderClick: (() -> Unit)? = if (!isMine && !isAiSender && msg.senderId.isNotBlank()) {
                                {
                                    val senderChat = if (!chat.isGroup && msg.senderId == chat.recipientUid) {
                                        chat
                                    } else {
                                        Chat(
                                            chatId = dmChatIdFor(myUid, msg.senderId),
                                            sender = resolvedSenderName.ifBlank { msg.senderId.take(8) },
                                            recipientUid = msg.senderId,
                                            recipientUsername = resolvedSenderName,
                                            isGroup = false,
                                            isSelfChat = false
                                        )
                                    }
                                    onOpenContactInfo(senderChat)
                                }
                            } else null

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = if (index == 0 || showDateDivider) 0.dp
                                        else if (isFirstInBurst) 8.dp
                                        else 2.dp
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                            ) {
                                if (showDateDivider) {
                                    DateDividerPill(
                                        label = formatDateDivider(msg.timestamp),
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .padding(vertical = 8.dp)
                                    )
                                }

                                if (msg.isSystemEvent) {
                                    SystemEventPill(
                                        text = msg.text,
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .padding(vertical = 4.dp)
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isMultiSelectMode) {
                                            Icon(
                                                imageVector = if (isSelected) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.Checklist
                                                },
                                                contentDescription = null,
                                                tint = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                },
                                                modifier = Modifier
                                                    .padding(start = 4.dp, end = 6.dp)
                                                    .size(20.dp)
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            val rowHighlight by animateColorAsState(
                                                targetValue = if (highlightedMessageId == msg.messageId) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                                } else Color.Transparent,
                                                animationSpec = tween(220),
                                                label = "msg_jump_highlight"
                                            )
                                            SwipeToReplyContainer(
                                                enabled = !isMultiSelectMode && !isReadOnly && !isRestricted,
                                                onReply = {
                                                    editingMessage = null
                                                    replyingTo = msg
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(rowHighlight, RoundedCornerShape(16.dp))
                                            ) {
                                                if (aiModel != null) {
                                                    AiResponseCard(
                                                        message = msg,
                                                        model = aiModel,
                                                        myUid = myUid,
                                                        isDark = isDarkTheme,
                                                        onClick = {
                                                            if (isMultiSelectMode) toggleMultiSelect(msg.messageId)
                                                        },
                                                        onLongPress = {
                                                            if (isMultiSelectMode) {
                                                                toggleMultiSelect(msg.messageId)
                                                            } else {
                                                                selectedMessageForActions = msg
                                                            }
                                                        },
                                                        onCopy = { copyMessageToClipboard(context, msg.text) },
                                                        onLinkClick = { url -> pendingExternalUrl = url },
                                                        onReactionClick = { emoji -> toggleReaction(msg, emoji) }
                                                    )
                                                } else {
                                                    ExpressiveMessageBubble(
                                                        message = msg,
                                                        isMine = isMine,
                                                        showSenderName = !isMine && isFirstInBurst,
                                                        myUid = myUid,
                                                        isFirstInBurst = isFirstInBurst,
                                                        isLastInBurst = isLastInBurst,
                                                        senderAvatarUrl = senderAvatarUrl,
                                                        resolvedSenderName = resolvedSenderName,
                                                        resolvedSenderHandle = resolvedSenderHandle,
                                                        resolvedRepliedToSenderName = resolvedReplySenderName,
                                                        onSenderClick = onSenderClick,
                                                        onClick = {
                                                            if (isMultiSelectMode) toggleMultiSelect(msg.messageId)
                                                        },
                                                        onLongPress = {
                                                            if (isMultiSelectMode) {
                                                                toggleMultiSelect(msg.messageId)
                                                            } else {
                                                                selectedMessageForActions = msg
                                                            }
                                                        },
                                                        onLinkClick = { url -> pendingExternalUrl = url },
                                                        onReactionClick = { emoji -> toggleReaction(msg, emoji) },
                                                        onReplyQuoteClick = { targetId -> jumpToMessage(targetId) },
                                                        onPollVote = if (msg.mediaType == "POLL" && !isReadOnly && !isRestricted && myUid.isNotBlank()) {
                                                            { optIdx ->
                                                                val myVotes = msg.pollVotes[myUid].orEmpty()
                                                                val alreadySelected = optIdx in myVotes
                                                                val voteRef = threadMsgRef.child(msg.messageId).child("pollVotes").child(myUid)
                                                                if (!msg.pollAllowMultiple) {
                                                                    if (alreadySelected) {
                                                                        voteRef.setValue(null)
                                                                    } else {
                                                                        voteRef.setValue(mapOf(optIdx.toString() to true))
                                                                    }
                                                                } else {
                                                                    voteRef.child(optIdx.toString()).setValue(if (alreadySelected) null else true)
                                                                }
                                                            }
                                                        } else null,
                                                        highlightQuery = debouncedSearchQuery.takeIf { isSearchOpen && it.isNotBlank() }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(
                            items = activeUploadTasks,
                            key = { task -> task.tempId }
                        ) { task ->
                            val pendingMsg = ChatMessage(
                                messageId = task.tempId,
                                senderId = myUid,
                                senderUsername = myUsername,
                                text = task.caption.ifBlank { if (task.isVideo) "Video" else "Foto" },
                                timestamp = task.timestamp,
                                isNote = chat.isSelfChat,
                                status = if (task.stage == UploadStage.FAILED) "FAILED" else "UPLOADING",
                                mediaType = if (task.isVideo) "VIDEO" else "IMAGE",
                                mediaWidth = task.width,
                                mediaHeight = task.height,
                                mediaCaption = task.caption.ifBlank { null }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ExpressiveMessageBubble(
                                    message = pendingMsg,
                                    isMine = true,
                                    showSenderName = false,
                                    myUid = myUid,
                                    localPreviewBitmap = task.previewBitmap,
                                    onClick = {},
                                    onLongPress = {},
                                    onLinkClick = { url -> pendingExternalUrl = url },
                                    onReactionClick = {}
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (task.stage == UploadStage.FAILED) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (task.stage == UploadStage.FAILED) {
                                                    task.errorMessage ?: "Upload gagal. Coba lagi, ya."
                                                } else {
                                                    "${task.stage.label}... ${task.progressPct}%"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (task.stage == UploadStage.FAILED) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (task.stage != UploadStage.FAILED) {
                                                androidx.compose.material3.LinearProgressIndicator(
                                                    progress = { task.progressPct / 100f },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    TextButton(
                                                        onClick = { MediaUploadManager.retry(context, task.tempId) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Coba lagi", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    TextButton(
                                                        onClick = { MediaUploadManager.cancel(context, chat.chatId, task.tempId) },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Batal", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                        if (task.stage != UploadStage.FAILED && task.stage != UploadStage.SENDING) {
                                            IconButton(
                                                onClick = { MediaUploadManager.cancel(context, chat.chatId, task.tempId) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Batalin upload",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeAiJob != null) {
                            item(key = "ai_thinking_indicator") {
                                if (activeAiJob.partialText.isNotBlank()) {
                                    val palette = aiCardPaletteFor(activeAiJob.model, isDarkScheme(MaterialTheme.colorScheme.surface))
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = palette.container,
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .padding(top = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = activeAiJob.model.displayName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.accent
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { AiGenerationManager.cancel(chat.chatId) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Hentikan AI",
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = activeAiJob.partialText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.content
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AiThinkingIndicatorCard(
                                            model = activeAiJob.model,
                                            statusOverride = activeAiJob.statusText
                                        )
                                        IconButton(
                                            onClick = { AiGenerationManager.cancel(chat.chatId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hentikan AI",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating scroll-to-bottom / smart new-message pill (F5)
                AnimatedVisibility(
                    visible = showScrollToBottom || unreadIncomingCount > 0,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                ) {
                    val scrollToEnd: () -> Unit = {
                        scope.launch {
                            val idx = visibleMessages.size + activeUploadTasks.size + (if (aiThinkingModel != null) 1 else 0) - 1
                            if (idx >= 0) listState.animateScrollToItem(idx)
                            unreadIncomingCount = 0
                        }
                    }
                    if (unreadIncomingCount > 0) {
                        Surface(
                            onClick = scrollToEnd,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 3.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${if (unreadIncomingCount > 99) "99+" else unreadIncomingCount} pesan baru",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        SmallFloatingActionButton(
                            onClick = scrollToEnd,
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Ke pesan terbaru"
                            )
                        }
                    }
                }
            }
        }

        // Floating blurred message context menu overlay
        AnimatedVisibility(
            visible = isContextOverlayOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            displayedActionMessage?.let { target ->
                val isMine = target.senderId == myUid
                val aiModel = AiModel.entries.firstOrNull { it.botUid == target.senderId }
                val isAi = aiModel != null
                val scrimAlpha = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isSystemInDarkTheme() -> 0.32f
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> 0.16f
                    else -> 0.52f
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { selectedMessageForActions = null }
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        // Floating Emoji Reaction Pill ABOVE the selected bubble
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 10.dp,
                            modifier = Modifier.animateEnterExit(
                                enter = scaleIn(
                                    initialScale = 0.8f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                                ) + slideInVertically { it / 2 } + fadeIn(),
                                exit = scaleOut(targetScale = 0.85f) + fadeOut()
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QUICK_REACTIONS.forEach { emoji ->
                                    val picked = target.reactions[myUid] == emoji
                                    Surface(
                                        shape = CircleShape,
                                        color = if (picked) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                toggleReaction(target, emoji)
                                                selectedMessageForActions = null
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 21.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Floated selected message bubble preview (iOS WhatsApp/iMessage spring scale)
                        Box(
                            modifier = Modifier
                                .animateEnterExit(
                                    enter = scaleIn(
                                        initialScale = 0.92f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                                    ) + fadeIn(),
                                    exit = scaleOut(targetScale = 0.94f) + fadeOut()
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {}
                        ) {
                            if (aiModel != null) {
                                AiResponseCard(
                                    message = target,
                                    model = aiModel,
                                    myUid = myUid,
                                    isDark = isDarkTheme,
                                    onClick = {},
                                    onLongPress = {},
                                    onCopy = {
                                        copyMessageToClipboard(context, target.text)
                                        selectedMessageForActions = null
                                    },
                                    onLinkClick = {},
                                    onReactionClick = {}
                                )
                            } else {
                                ExpressiveMessageBubble(
                                    message = target,
                                    isMine = isMine,
                                    showSenderName = false,
                                    myUid = myUid,
                                    senderAvatarUrl = resolveUserAvatar(target.senderId),
                                    resolvedSenderName = resolveUserName(target.senderId, target.senderUsername),
                                    resolvedRepliedToSenderName = resolveUserName(
                                        target.repliedToSenderId,
                                        target.repliedToSenderName.orEmpty()
                                    ),
                                    onClick = {},
                                    onLongPress = {},
                                    onLinkClick = {},
                                    onReactionClick = {}
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Floating rounded action menu BELOW the selected bubble
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .widthIn(min = 210.dp, max = 260.dp)
                                .animateEnterExit(
                                    enter = slideInVertically(
                                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                    ) { it / 3 } + fadeIn(),
                                    exit = slideOutVertically { it / 4 } + fadeOut()
                                )
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                ContextMenuActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Reply,
                                    label = "Balas",
                                    onClick = {
                                        replyingTo = target
                                        editingMessage = null
                                        selectedMessageForActions = null
                                    }
                                )
                                ContextMenuActionRow(
                                    icon = Icons.Rounded.PushPin,
                                    label = if (target.isPinned) "Lepas Sematan" else "Sematkan",
                                    onClick = {
                                        togglePin(target)
                                        selectedMessageForActions = null
                                    }
                                )
                                ContextMenuActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Forward,
                                    label = "Teruskan",
                                    onClick = {
                                        forwardingMessage = target
                                        selectedMessageForActions = null
                                    }
                                )
                                ContextMenuActionRow(
                                    icon = Icons.Outlined.ContentCopy,
                                    label = "Salin",
                                    onClick = {
                                        copyMessageToClipboard(context, target.text)
                                        selectedMessageForActions = null
                                    }
                                )
                                if (isMine && !isAi) {
                                    ContextMenuActionRow(
                                        icon = Icons.Outlined.Edit,
                                        label = "Edit",
                                        onClick = {
                                            editingMessage = target
                                            replyingTo = null
                                            composerValue = TextFieldValue(target.text, TextRange(target.text.length))
                                            selectedMessageForActions = null
                                        }
                                    )
                                }
                                ContextMenuActionRow(
                                    icon = Icons.Rounded.Checklist,
                                    label = "Pilih Pesan",
                                    onClick = {
                                        multiSelectIds = setOf(target.messageId)
                                        selectedMessageForActions = null
                                    }
                                )
                                if (isMine || chat.isSelfChat || isAi) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                    ContextMenuActionRow(
                                        icon = Icons.Outlined.Delete,
                                        label = "Hapus",
                                        isDestructive = true,
                                        onClick = {
                                            deleteMessage(target)
                                            selectedMessageForActions = null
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

    // Media picker ModalBottomSheet
    if (showMediaSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val canCreatePoll = chat.isGroup || hasCustomPath
        val itemCount = if (canCreatePoll) 3 else 2
        ModalBottomSheet(
            onDismissRequest = { showMediaSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val segColors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                SegmentedListItem(
                    onClick = {
                        AppLockManager.grantTemporaryBypass()
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shapes = ListItemDefaults.segmentedShapes(0, itemCount),
                    colors = segColors,
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    content = { Text("Foto") }
                )
                SegmentedListItem(
                    onClick = {
                        AppLockManager.grantTemporaryBypass()
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shapes = ListItemDefaults.segmentedShapes(1, itemCount),
                    colors = segColors,
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    content = { Text("Video") }
                )
                if (canCreatePoll) {
                    SegmentedListItem(
                        onClick = {
                            showMediaSheet = false
                            showPollSheet = true
                        },
                        shapes = ListItemDefaults.segmentedShapes(2, itemCount),
                        colors = segColors,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Poll,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        content = { Text("Buat Polling") }
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Poll creator ModalBottomSheet
    if (showPollSheet) {
        val pollSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var pollQuestion by remember { mutableStateOf("") }
        val pollOptions = remember { mutableStateListOf("", "") }
        var pollAllowMultiple by remember { mutableStateOf(false) }
        val validOptions = pollOptions.map { it.trim() }.filter { it.isNotEmpty() }
        val canSubmitPoll = pollQuestion.trim().isNotEmpty() && validOptions.size >= 2

        ModalBottomSheet(
            onDismissRequest = { showPollSheet = false },
            sheetState = pollSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Buat Polling",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = pollQuestion,
                    onValueChange = { if (it.length <= 140) pollQuestion = it },
                    label = { Text("Pertanyaan") },
                    supportingText = { Text("${pollQuestion.length}/140") },
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pollOptions.forEachIndexed { idx, optionValue ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = optionValue,
                                onValueChange = { if (it.length <= 80) pollOptions[idx] = it },
                                label = { Text("Opsi ${idx + 1}") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier.weight(1f)
                            )
                            if (pollOptions.size > 2) {
                                IconButton(onClick = { pollOptions.removeAt(idx) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus opsi",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (pollOptions.size < 6) {
                        TextButton(
                            onClick = { pollOptions.add("") },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("+ Tambah opsi")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Izinkan pilih lebih dari satu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pollAllowMultiple,
                        onCheckedChange = { pollAllowMultiple = it }
                    )
                }

                Button(
                    onClick = {
                        if (isRestricted) {
                            Toast.makeText(context, "Akun sedang dibatasi.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val cleanQuestion = pollQuestion.trim().take(140)
                        val cleanOptions = pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(6)
                        if (cleanQuestion.isEmpty() || cleanOptions.size < 2) return@Button
                        val newRef = threadMsgRef.push()
                        val msgId = newRef.key ?: "msg_${System.currentTimeMillis()}"
                        val nowTs = FirebaseRepository.serverNowMs()
                        val payload = mapOf<String, Any>(
                            "messageId" to msgId,
                            "senderId" to myUid,
                            "senderUsername" to myUsername,
                            "text" to "Polling: $cleanQuestion",
                            "timestamp" to nowTs,
                            "isNote" to chat.isSelfChat,
                            "status" to "SENT",
                            "mediaType" to "POLL",
                            "pollQuestion" to cleanQuestion,
                            "pollOptions" to cleanOptions,
                            "pollAllowMultiple" to pollAllowMultiple
                        )
                        newRef.setValue(payload)
                        if (!hasCustomPath) {
                            updateChatPreviewInRtdb(
                                chat = chat,
                                myUid = myUid,
                                myUsername = myUsername,
                                previewText = "Polling: $cleanQuestion",
                                timestamp = nowTs,
                                lastSenderUid = myUid
                            )
                        }
                        showPollSheet = false
                    },
                    enabled = canSubmitPoll,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kirim Polling")
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Cari GIF di GIPHY ModalBottomSheet
    if (showGifSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var gifResults by remember { mutableStateOf<List<AiClient.GiphyGif>>(emptyList()) }
        var isLoadingGifs by remember { mutableStateOf(false) }
        var gifError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(showGifSheet, gifSearchQuery) {
            if (gifSearchQuery.isNotBlank()) delay(300L)
            isLoadingGifs = true
            gifError = null
            val res = AiClient.fetchGifs(gifSearchQuery)
            res.onSuccess { gifResults = it }
                .onFailure { gifError = it.localizedMessage ?: "Gagal memuat GIF" }
            isLoadingGifs = false
        }

        ModalBottomSheet(
            onDismissRequest = { showGifSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "GIF",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = gifSearchQuery,
                    onValueChange = { gifSearchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Cari GIF di GIPHY") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    shape = RoundedCornerShape(16.dp)
                )

                when {
                    isLoadingGifs -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(modifier = Modifier.size(36.dp))
                        }
                    }

                    gifError != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = gifError ?: "Gagal memuat GIF",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    gifResults.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada GIF ditemukan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 200.dp, max = 380.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            gridItems(gifResults, key = { it.id.ifBlank { it.url } }) { gif ->
                                val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                                    initialValue = MediaImageLoader.getCachedBitmap(gif.previewUrl, maxDim = 320),
                                    key1 = gif.previewUrl
                                ) {
                                    value = MediaImageLoader.loadBitmap(context, gif.previewUrl, maxDim = 320)
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (isRestricted) {
                                                Toast.makeText(context, "Akun sedang dibatasi.", Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            val newRef = threadMsgRef.push()
                                            val msgId = newRef.key ?: "msg_${System.currentTimeMillis()}"
                                            val nowTs = FirebaseRepository.serverNowMs()
                                            val payload = mapOf<String, Any>(
                                                "messageId" to msgId,
                                                "senderId" to myUid,
                                                "senderUsername" to myUsername,
                                                "text" to (gif.title.ifBlank { "GIF" }),
                                                "timestamp" to nowTs,
                                                "isNote" to chat.isSelfChat,
                                                "status" to "SENT",
                                                "gifUrl" to gif.url,
                                                "gifPreviewUrl" to gif.previewUrl,
                                                "gifWidth" to gif.width,
                                                "gifHeight" to gif.height,
                                                "gifSource" to "giphy"
                                            )
                                            newRef.setValue(payload)
                                            if (!hasCustomPath) {
                                                updateChatPreviewInRtdb(
                                                    chat = chat,
                                                    myUid = myUid,
                                                    myUsername = myUsername,
                                                    previewText = "GIF",
                                                    timestamp = nowTs,
                                                    lastSenderUid = myUid
                                                )
                                            }
                                            showGifSheet = false
                                        }
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb!!,
                                            contentDescription = gif.title.ifBlank { "GIF" },
                                            contentScale = ContentScale.Crop,
                                            filterQuality = FilterQuality.Medium,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            LoadingIndicator(modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Forwarding target-chat picker dialog
    forwardingMessage?.let { sourceMsg ->
        AlertDialog(
            onDismissRequest = { forwardingMessage = null },
            title = {
                Text(
                    text = "Teruskan Pesan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sourceMsg.text,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (isLoadingForwardTargets) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else if (forwardTargets.isEmpty()) {
                        Text(
                            text = "Belum ada chat tujuan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(forwardTargets, key = { it.chatId }) { target ->
                                val label = when {
                                    target.isSelfChat -> "Catatan Pribadi"
                                    target.isGroup -> target.groupName.ifBlank { "Grup" }
                                    else -> target.recipientUsername.ifBlank { target.sender }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            forwardMessageToChat(sourceMsg, target)
                                            forwardingMessage = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when {
                                                target.isSelfChat -> Icon(
                                                    imageVector = Icons.Rounded.Bookmark,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                target.isGroup -> Icon(
                                                    imageVector = Icons.Rounded.Groups,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                else -> Text(
                                                    text = label.firstOrNull()?.uppercase() ?: "?",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { forwardingMessage = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // WhatsApp-style full-screen media preview & editor before background upload
    pendingMediaPreview?.let { (uri, isVideo) ->
        MediaEditorOverlay(
            uri = uri,
            isVideo = isVideo,
            onDismiss = { pendingMediaPreview = null },
            onSend = { edited -> uploadEditedMedia(edited) }
        )
    }

    // External link confirmation dialog
    pendingExternalUrl?.let { url ->
        val domain = remember(url) {
            try {
                Uri.parse(url).host.orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
        AlertDialog(
            onDismissRequest = { pendingExternalUrl = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Buka Tautan Eksternal?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Buka tautan ini di luar NFCC?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (domain.isNotBlank()) {
                                Text(
                                    text = domain,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingExternalUrl = null
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: Exception) {
                            Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Buka")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExternalUrl = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AiMentionPickerPopup(
    models: List<AiModel>,
    activeTier: AiTier,
    onSelectModel: (AiModel) -> Unit,
    memberCandidates: List<String> = emptyList(),
    onSelectMember: (String) -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            if (memberCandidates.isNotEmpty()) {
                memberCandidates.forEach { username ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMember(username) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = singleInitialFor(username),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "@$username",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (models.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }

            if (models.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sebut Heimdall AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            models.forEach { model ->
                val isLocked = activeTier.level < model.requiredTier.level
                val badgeColor = when (model) {
                    AiModel.MAX -> Color(0xFFDB2777)
                    AiModel.PRO_PLUS -> Color(0xFF059669)
                    AiModel.PRO -> Color(0xFF2563EB)
                    AiModel.STANDARD -> Color(0xFF7C3AED)
                }
                val shortDesc = when (model) {
                    AiModel.STANDARD -> "Qwen 3.8 Flash · Cepat & gratis"
                    AiModel.PRO -> "Gemini Helium · Cerdas & ringkas"
                    AiModel.PRO_PLUS -> "Qwen 4 Max · Analisis mendalam"
                    AiModel.MAX -> "Gemini 4 Neon · Penalaran tertinggi"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectModel(model) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .alpha(if (isLocked) 0.6f else 1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = model.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${model.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = shortDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isLocked) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Terkunci",
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = model.requiredTier.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedGifView(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val drawable by produceState<android.graphics.drawable.Drawable?>(
            initialValue = null,
            key1 = url
        ) {
            value = MediaImageLoader.loadAnimatedDrawable(context, url)
        }
        val active = drawable
        if (active != null) {
            AndroidView(
                factory = { ctx ->
                    android.widget.ImageView(ctx).apply {
                        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                        this.contentDescription = contentDescription
                    }
                },
                update = { iv ->
                    if (iv.drawable !== active) {
                        iv.setImageDrawable(active)
                        if (active is android.graphics.drawable.AnimatedImageDrawable && !active.isRunning) {
                            active.start()
                        }
                    }
                },
                modifier = modifier
            )
            return
        }
    }
    ChatInlineNetworkImage(
        url = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        maxDim = 480,
        modifier = modifier
    )
}

@Composable
internal fun ChatInlineNetworkImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxDim: Int = 720,
    onBitmapDimensions: ((Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val cachedInitial = MediaImageLoader.getCachedBitmap(url, maxDim)
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cachedInitial,
        key1 = url,
        key2 = maxDim
    ) {
        if (url.isBlank()) {
            value = null
            return@produceState
        }
        val loaded = MediaImageLoader.loadBitmap(context, url, maxDim)
        if (loaded != null) {
            onBitmapDimensions?.invoke(loaded.width, loaded.height)
        }
        value = loaded
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            contentScale = contentScale,
            filterQuality = FilterQuality.Medium,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
internal fun FullScreenImageDialog(
    imageUrl: String,
    caption: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by remember(imageUrl) { mutableStateOf(1f) }
    var offsetX by remember(imageUrl) { mutableStateOf(0f) }
    var offsetY by remember(imageUrl) { mutableStateOf(0f) }
    var chromeVisible by remember(imageUrl) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .pointerInput(imageUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        if (newScale > 1.05f) chromeVisible = false
                        if (newScale <= 1.01f) {
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val maxX = (size.width * (newScale - 1f)) / 2f
                            val maxY = (size.height * (newScale - 1f)) / 2f
                            offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                        }
                    }
                }
                .pointerInput(imageUrl) {
                    detectTapGestures(
                        onTap = { chromeVisible = !chromeVisible },
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f; offsetX = 0f; offsetY = 0f; chromeVisible = true
                            } else {
                                scale = 2.5f; chromeVisible = false
                            }
                        }
                    )
                }
        ) {
            ChatInlineNetworkImage(
                url = imageUrl,
                contentDescription = caption ?: "Foto",
                contentScale = ContentScale.Fit,
                maxDim = 1920,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
            )
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    if (scale > 1.05f) {
                        TextButton(onClick = { scale = 1f; offsetX = 0f; offsetY = 0f }) {
                            Text("Reset ${String.format(Locale.US, "%.1f", scale)}x", color = Color.White)
                        }
                    }
                    IconButton(
                        enabled = !isSaving,
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val res = MediaSaver.saveToGallery(context, imageUrl, isVideo = false)
                                isSaving = false
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) "Tersimpan ke galeri" else (res.exceptionOrNull()?.message ?: "Gagal menyimpan media"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = "Simpan ke galeri", tint = Color.White)
                        }
                    }
                    IconButton(onClick = {
                        scope.launch {
                            val res = MediaSaver.shareMedia(context, imageUrl, isVideo = false)
                            if (res.isFailure) {
                                Toast.makeText(context, res.exceptionOrNull()?.message ?: "Gagal membagikan media", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Bagikan media", tint = Color.White)
                    }
                }
            }
            if (!caption.isNullOrBlank() && chromeVisible) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
internal fun VideoPlayerDialog(
    videoUrl: String,
    caption: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by remember(videoUrl) { mutableStateOf(1f) }
    var offsetX by remember(videoUrl) { mutableStateOf(0f) }
    var offsetY by remember(videoUrl) { mutableStateOf(0f) }
    var isSaving by remember { mutableStateOf(false) }
    var localFile by remember(videoUrl) { mutableStateOf<File?>(null) }
    var isResolvingCache by remember(videoUrl) { mutableStateOf(true) }
    LaunchedEffect(videoUrl) {
        isResolvingCache = true
        localFile = withContext(Dispatchers.IO) {
            MediaImageLoader.getOrDownloadFile(context, videoUrl)
        }
        isResolvingCache = false
    }
    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build()
    }
    LaunchedEffect(videoUrl, isResolvingCache, localFile) {
        if (!isResolvingCache) {
            val mediaItem = localFile?.let { MediaItem.fromUri(Uri.fromFile(it)) }
                ?: MediaItem.fromUri(videoUrl)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(videoUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        if (newScale <= 1.01f) {
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val maxX = (size.width * (newScale - 1f)) / 2f
                            val maxY = (size.height * (newScale - 1f)) / 2f
                            offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                        }
                    }
                }
        ) {
            if (isResolvingCache) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                if (scale > 1.05f) {
                    TextButton(onClick = { scale = 1f; offsetX = 0f; offsetY = 0f }) {
                        Text("Reset ${String.format(Locale.US, "%.1f", scale)}x", color = Color.White)
                    }
                }
                IconButton(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        scope.launch {
                            val res = MediaSaver.saveToGallery(context, videoUrl, isVideo = true)
                            isSaving = false
                            Toast.makeText(
                                context,
                                if (res.isSuccess) "Tersimpan ke galeri" else (res.exceptionOrNull()?.message ?: "Gagal menyimpan media"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = "Simpan ke galeri", tint = Color.White)
                    }
                }
                IconButton(onClick = {
                    scope.launch {
                        val res = MediaSaver.shareMedia(context, videoUrl, isVideo = true)
                        if (res.isFailure) {
                            Toast.makeText(context, res.exceptionOrNull()?.message ?: "Gagal membagikan media", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Bagikan media", tint = Color.White)
                }
            }
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 60.dp, top = 20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwipeToReplyContainer(
    enabled: Boolean,
    onReply: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val offset = remember { Animatable(0f) }
    val thresholdPx = with(density) { 56.dp.toPx() }
    val maxPx = with(density) { 76.dp.toPx() }
    val edgeGuardPx = with(density) { 36.dp.toPx() }

    Box(
        modifier = modifier.then(
            if (enabled) Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction("Balas pesan") { onReply(); true })
            } else Modifier
        )
    ) {
        if (offset.value > 2f) {
            val progress = (offset.value / thresholdPx).coerceIn(0f, 1f)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(36.dp)
                    .graphicsLayer {
                        scaleX = 0.6f + 0.4f * progress
                        scaleY = 0.6f + 0.4f * progress
                        alpha = progress
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offset.value }
                .then(
                    if (enabled) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.position.x <= edgeGuardPx) return@awaitEachGesture
                                var crossed = false
                                var dragX = 0f
                                val sl = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    if (over > 0f) {
                                        change.consume()
                                        dragX = over
                                    }
                                }
                                if (sl != null && dragX > 0f) {
                                    horizontalDrag(sl.id) { change ->
                                        val delta = change.position.x - change.previousPosition.x
                                        change.consume()
                                        val raw = offset.value + delta * (if (offset.value >= thresholdPx) 0.35f else 1f)
                                        val clamped = raw.coerceIn(0f, maxPx)
                                        if (!crossed && clamped >= thresholdPx) {
                                            crossed = true
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        }
                                        scope.launch { offset.snapTo(clamped) }
                                    }
                                    if (crossed || offset.value >= thresholdPx) onReply()
                                    scope.launch { offset.animateTo(0f, com.heimdall.nfcc.ui.motion.FastSpatialSpring) }
                                }
                            }
                        }
                    } else Modifier
                )
        ) {
            content()
        }
    }
}

@Composable
private fun SenderAvatarMini(
    senderId: String,
    senderName: String,
    avatarUrl: String?,
    onClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val isBot = senderId.startsWith("bot_heimdall")
    val bitmap by produceState<ImageBitmap?>(
        initialValue = avatarUrl?.takeIf { it.isNotBlank() && !isBot }
            ?.let { MediaImageLoader.getCachedBitmap(it, maxDim = 128) },
        key1 = avatarUrl,
        key2 = isBot
    ) {
        if (isBot || avatarUrl.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = MediaImageLoader.loadBitmap(context, avatarUrl, maxDim = 128)
    }

    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(
                if (isBot) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.secondaryContainer
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        when {
            isBot -> Icon(
                imageVector = Icons.Rounded.SmartToy,
                contentDescription = senderName.ifBlank { "Heimdall AI" },
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp)
            )
            bitmap != null -> Image(
                bitmap = bitmap!!,
                contentDescription = senderName,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
            else -> Text(
                text = singleInitialFor(senderName.ifBlank { "?" }),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    myUid: String,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onLinkClick: (String) -> Unit,
    onReactionClick: (String) -> Unit,
    isFirstInBurst: Boolean = true,
    isLastInBurst: Boolean = true,
    senderAvatarUrl: String? = null,
    resolvedSenderName: String? = null,
    resolvedSenderHandle: String? = null,
    resolvedRepliedToSenderName: String? = null,
    onSenderClick: (() -> Unit)? = null,
    localPreviewBitmap: ImageBitmap? = null,
    onReplyQuoteClick: ((String) -> Unit)? = null,
    onPollVote: ((Int) -> Unit)? = null,
    highlightQuery: String? = null
) {
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var playingVideoUrl by remember { mutableStateOf<String?>(null) }
    val effectiveSenderName = resolvedSenderName?.takeIf { it.isNotBlank() } ?: message.senderUsername
    val effectiveSenderHandle = resolvedSenderHandle?.trim()?.removePrefix("@").orEmpty()
    val effectiveRepliedSenderName = resolvedRepliedToSenderName?.takeIf { it.isNotBlank() }
        ?: message.repliedToSenderName.orEmpty()

    val bubbleShape = if (isMine) {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = if (isFirstInBurst) 20.dp else 8.dp,
            bottomStart = 20.dp,
            bottomEnd = if (isLastInBurst) 6.dp else 8.dp
        )
    } else if (isFirstInBurst) {
        RoundedCornerShape(
            topStart = 4.dp,
            topEnd = 18.dp,
            bottomEnd = 18.dp,
            bottomStart = 18.dp
        )
    } else {
        RoundedCornerShape(
            topStart = 8.dp,
            topEnd = 18.dp,
            bottomStart = if (isLastInBurst) 6.dp else 8.dp,
            bottomEnd = 18.dp
        )
    }
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val metaColor = contentColor.copy(alpha = 0.65f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        if (!isMine) {
            if (isFirstInBurst) {
                SenderAvatarMini(
                    senderId = message.senderId,
                    senderName = effectiveSenderName,
                    avatarUrl = senderAvatarUrl,
                    onClick = onSenderClick
                )
            } else {
                Spacer(Modifier.width(28.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                modifier = Modifier
                    .widthIn(min = 76.dp, max = 308.dp)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongPress
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (message.isForwarded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = null,
                                tint = metaColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Diteruskan",
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = metaColor
                            )
                        }
                    }

                    if (showSenderName && (effectiveSenderName.isNotBlank() || effectiveSenderHandle.isNotBlank())) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = effectiveSenderName.ifBlank { effectiveSenderHandle },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .then(
                                        if (onSenderClick != null) Modifier.clickable(onClick = onSenderClick)
                                        else Modifier
                                    )
                            )
                            if (effectiveSenderHandle.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "@$effectiveSenderHandle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Quoted reply box (clickable -> F2 jump-to-replied)
                    if (!message.repliedToMessageText.isNullOrBlank()) {
                        val replyId = message.repliedToMessageId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = contentColor.copy(alpha = 0.08f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (!replyId.isNullOrBlank() && onReplyQuoteClick != null) {
                                        Modifier
                                            .semantics { contentDescription = "Lompat ke pesan yang dibalas" }
                                            .clickable { onReplyQuoteClick(replyId) }
                                    } else Modifier
                                )
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    if (effectiveRepliedSenderName.isNotBlank()) {
                                        Text(
                                            text = effectiveRepliedSenderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                Text(
                                    text = message.repliedToMessageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.8f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // OpenGraph Link Preview card ABOVE message text (so URL appears below preview)
                message.linkPreview?.let { preview ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = contentColor.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onLinkClick(preview.url) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            if (preview.domain.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = preview.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (preview.title.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preview.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (preview.description.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preview.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Inline GIF, Image, or Video rendering
                val gifDisplayUrl = message.gifPreviewUrl?.takeIf { it.isNotBlank() } ?: message.gifUrl
                val hasGif = !message.gifUrl.isNullOrBlank() && !gifDisplayUrl.isNullOrBlank()
                val isUploading = message.status == "UPLOADING"
                val hasImage = message.mediaType == "IMAGE" && (!message.mediaUrl.isNullOrBlank() || localPreviewBitmap != null || isUploading)
                val hasVideo = message.mediaType == "VIDEO" && (!message.mediaUrl.isNullOrBlank() || isUploading)
                val isPoll = message.mediaType == "POLL" && message.pollOptions.isNotEmpty()
                val captionText = message.mediaCaption?.takeIf { it.isNotBlank() }
                var decodedImgW by remember(message.mediaUrl) { mutableStateOf(0) }
                var decodedImgH by remember(message.mediaUrl) { mutableStateOf(0) }

                if (hasGif) {
                    val gifW = message.gifWidth
                    val gifH = message.gifHeight
                    val gifRatio = if (gifW > 0 && gifH > 0) (gifW.toFloat() / gifH.toFloat()).coerceIn(0.55f, 1.85f) else 1f
                    Box(
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth()
                            .aspectRatio(gifRatio)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AnimatedGifView(
                            url = gifDisplayUrl!!,
                            contentDescription = message.text.ifBlank { "GIF" },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                } else if (hasImage) {
                    val w = when {
                        message.mediaWidth > 0 -> message.mediaWidth
                        localPreviewBitmap != null -> localPreviewBitmap.width
                        else -> decodedImgW
                    }
                    val h = when {
                        message.mediaHeight > 0 -> message.mediaHeight
                        localPreviewBitmap != null -> localPreviewBitmap.height
                        else -> decodedImgH
                    }
                    val ratio = if (w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.55f, 1.85f) else 1f
                    Box(
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isUploading && !message.mediaUrl.isNullOrBlank()) {
                                fullScreenImageUrl = message.mediaUrl
                            }
                    ) {
                        if (localPreviewBitmap != null) {
                            Image(
                                bitmap = localPreviewBitmap,
                                contentDescription = captionText ?: "Foto",
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.Medium,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (!message.mediaUrl.isNullOrBlank()) {
                            ChatInlineNetworkImage(
                                url = message.mediaUrl,
                                contentDescription = captionText ?: "Foto",
                                contentScale = ContentScale.Crop,
                                maxDim = 720,
                                onBitmapDimensions = { bw, bh ->
                                    if (message.mediaWidth == 0 && bw > 0 && bh > 0) {
                                        decodedImgW = bw
                                        decodedImgH = bh
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = captionText ?: "Foto",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        if (isUploading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    if (captionText != null) {
                        Spacer(Modifier.height(4.dp))
                        LinkifiedMessageText(
                            text = captionText,
                            textColor = contentColor,
                            linkColor = MaterialTheme.colorScheme.primary,
                            onLinkClick = onLinkClick
                        )
                    }
                } else if (hasVideo) {
                    val vW = message.mediaWidth
                    val vH = message.mediaHeight
                    val ratio = if (vW > 0 && vH > 0) (vW.toFloat() / vH.toFloat()).coerceIn(0.55f, 1.85f) else 1f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = contentColor.copy(alpha = 0.1f),
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isUploading && !message.mediaUrl.isNullOrBlank()) {
                                playingVideoUrl = message.mediaUrl
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (localPreviewBitmap != null) {
                                Image(
                                    bitmap = localPreviewBitmap,
                                    contentDescription = captionText ?: "Video",
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.Medium,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (!message.mediaThumbnailUrl.isNullOrBlank()) {
                                ChatInlineNetworkImage(
                                    url = message.mediaThumbnailUrl,
                                    contentDescription = captionText ?: "Video",
                                    contentScale = ContentScale.Crop,
                                    maxDim = 480,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isUploading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.4f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LoadingIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Putar video",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }
                            if (message.mediaDurationMs > 0L) {
                                val secs = (message.mediaDurationMs / 1000L).coerceAtLeast(0L)
                                val durText = String.format(Locale.US, "%d:%02d", secs / 60L, secs % 60L)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = durText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (captionText != null) {
                        Spacer(Modifier.height(4.dp))
                        LinkifiedMessageText(
                            text = captionText,
                            textColor = contentColor,
                            linkColor = MaterialTheme.colorScheme.primary,
                            onLinkClick = onLinkClick,
                            highlightQuery = highlightQuery
                        )
                    }
                } else if (isPoll) {
                    PollBubbleContent(
                        message = message,
                        myUid = myUid,
                        contentColor = contentColor,
                        metaColor = metaColor,
                        onVote = onPollVote
                    )
                } else {
                    LinkifiedMessageText(
                        text = message.text,
                        textColor = contentColor,
                        linkColor = MaterialTheme.colorScheme.primary,
                        onLinkClick = onLinkClick,
                        highlightQuery = highlightQuery
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Disematkan",
                            tint = metaColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (message.isEdited) {
                        Text(
                            text = "diedit",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = metaColor
                        )
                    }
                    Text(
                        text = formatMessageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            ReactionChipsRow(
                reactions = message.reactions,
                myUid = myUid,
                onReactionClick = onReactionClick,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        }
    }

    fullScreenImageUrl?.let { url ->
        FullScreenImageDialog(
            imageUrl = url,
            caption = message.mediaCaption,
            onDismiss = { fullScreenImageUrl = null }
        )
    }

    playingVideoUrl?.let { url ->
        VideoPlayerDialog(
            videoUrl = url,
            caption = message.mediaCaption,
            onDismiss = { playingVideoUrl = null }
        )
    }
}

@Composable
private fun PollBubbleContent(
    message: ChatMessage,
    myUid: String,
    contentColor: Color,
    metaColor: Color,
    onVote: ((Int) -> Unit)?
) {
    val totalVoters = remember(message.pollVotes) {
        message.pollVotes.count { it.value.isNotEmpty() }
    }
    val myVotes = remember(message.pollVotes, myUid) {
        message.pollVotes[myUid].orEmpty().toSet()
    }
    val question = message.pollQuestion.ifBlank { message.text.removePrefix("Polling:").trim() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Poll,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (message.pollAllowMultiple) "Polling · Pilih lebih dari satu" else "Polling · Pilih satu",
                style = MaterialTheme.typography.labelSmall,
                color = metaColor
            )
        }

        if (question.isNotBlank()) {
            Text(
                text = question,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }

        message.pollOptions.forEachIndexed { idx, optionLabel ->
            val voteCount = message.pollVotes.values.count { idx in it }
            val fraction = if (totalVoters > 0) (voteCount.toFloat() / totalVoters.toFloat()).coerceIn(0f, 1f) else 0f
            val animatedFraction by animateFloatAsState(
                targetValue = fraction,
                animationSpec = tween(durationMillis = 300),
                label = "poll_bar_$idx"
            )
            val isSelected = idx in myVotes
            val optionShape = RoundedCornerShape(12.dp)

            Surface(
                shape = optionShape,
                color = contentColor.copy(alpha = 0.06f),
                border = if (isSelected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(optionShape)
                    .then(
                        if (onVote != null) Modifier.clickable { onVote(idx) }
                        else Modifier
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .heightIn(min = 38.dp)
                ) {
                    if (animatedFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha = if (isSelected) 0.24f else 0.14f
                                    )
                                )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Dipilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = optionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = contentColor,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$voteCount",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else metaColor
                        )
                    }
                }
            }
        }

        Text(
            text = "$totalVoters suara",
            style = MaterialTheme.typography.labelSmall,
            color = metaColor
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AiResponseCard(
    message: ChatMessage,
    model: AiModel,
    myUid: String,
    isDark: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onCopy: () -> Unit,
    onLinkClick: (String) -> Unit,
    onReactionClick: (String) -> Unit
) {
    val palette = aiCardPaletteFor(model, isDark)

    val isLongText = message.text.length > 420 || message.text.count { it == '\n' } > 8
    var expanded by remember(message.messageId) { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 22.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = cardShape,
            color = palette.container,
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(cardShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongPress
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header: Sparkle + Model Name + Tier Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = model.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Quote box showing the user's prompt
                if (!message.repliedToMessageText.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.quoteBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.accent)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = message.repliedToMessageText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.content.copy(alpha = 0.82f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                val displayedText = if (isLongText && !expanded) {
                    message.text.take(400).trimEnd() + "…"
                } else {
                    message.text
                }

                MarkdownMathText(
                    markdown = displayedText,
                    textColor = palette.content,
                    accentColor = palette.accent,
                    codeBgColor = palette.codeBg,
                    onLinkClick = onLinkClick
                )

                if (isLongText) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { expanded = !expanded }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (expanded) "Sembunyikan" else "Lihat selengkapnya",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (message.aiSources.isNotEmpty()) {
                    val parsedSources = remember(message.aiSources) {
                        message.aiSources.mapNotNull { raw ->
                            val sep = raw.indexOf('|')
                            if (sep <= 0 || sep >= raw.lastIndex) return@mapNotNull null
                            val domain = raw.substring(0, sep).trim()
                            val url = raw.substring(sep + 1).trim()
                            if (domain.isNotEmpty() && url.isNotEmpty()) domain to url else null
                        }
                    }
                    if (parsedSources.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            parsedSources.forEach { (domain, url) ->
                                AssistChip(
                                    onClick = { onLinkClick(url) },
                                    label = {
                                        Text(
                                            text = domain,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        labelColor = palette.accent,
                                        leadingIconContentColor = palette.accent
                                    ),
                                    modifier = Modifier.height(30.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCopy)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Salin",
                            tint = palette.content.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Salin",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.content.copy(alpha = 0.7f)
                        )
                    }

                    Text(
                        text = formatMessageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.content.copy(alpha = 0.65f)
                    )
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            ReactionChipsRow(
                reactions = message.reactions,
                myUid = myUid,
                onReactionClick = onReactionClick,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun AiThinkingIndicatorCard(
    model: AiModel,
    statusOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = when (model) {
        AiModel.MAX -> Color(0xFFEC4899)
        AiModel.PRO_PLUS -> Color(0xFF10B981)
        AiModel.PRO -> Color(0xFF3B82F6)
        AiModel.STANDARD -> Color(0xFF8B5CF6)
    }
    val transition = rememberInfiniteTransition(label = "ai_thinking")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Row(modifier = modifier, horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = accentColor.copy(alpha = 0.14f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .size(16.dp)
                        .alpha(pulse)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusOverride ?: "${model.displayName} sedang berpikir...",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun LinkifiedMessageText(
    text: String,
    textColor: Color,
    linkColor: Color,
    onLinkClick: (String) -> Unit,
    highlightQuery: String? = null
) {
    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer
    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer
    val mentionBlue = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFF60A5FA)
    } else {
        Color(0xFF2563EB)
    }
    var revealedSpoilers by remember(text) { mutableStateOf<Set<Int>>(emptySet()) }
    val annotated = remember(text, textColor, linkColor, mentionBlue, highlightQuery, highlightBg, highlightFg, revealedSpoilers) {
        buildAnnotatedString {
            var i = 0
            var spoilerIndex = 0
            while (i < text.length) {
                if (i + 1 < text.length && text[i] == '|' && text[i + 1] == '|') {
                    val end = text.indexOf("||", i + 2)
                    if (end > i + 2) {
                        val spoilerId = spoilerIndex++
                        val inner = text.substring(i + 2, end)
                        if (spoilerId in revealedSpoilers) {
                            append(inner)
                        } else {
                            withLink(
                                LinkAnnotation.Clickable(
                                    tag = "SPOILER_$spoilerId",
                                    styles = TextLinkStyles(
                                        style = SpanStyle(
                                            background = textColor.copy(alpha = 0.25f),
                                            color = Color.Transparent
                                        )
                                    ),
                                    linkInteractionListener = { revealedSpoilers = revealedSpoilers + spoilerId }
                                )
                            ) {
                                append(inner)
                            }
                        }
                        i = end + 2
                        continue
                    }
                }
                val urlMatch = URL_REGEX.matchAt(text, i)
                if (urlMatch != null) {
                    val url = urlMatch.value
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "URL",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium
                                )
                            ),
                            linkInteractionListener = { onLinkClick(url) }
                        )
                    ) {
                        append(url)
                    }
                    i = urlMatch.range.last + 1
                    continue
                }
                val mentionMatch = MENTION_REGEX.matchAt(text, i)
                if (mentionMatch != null && (i == 0 || !text[i - 1].isLetterOrDigit())) {
                    withStyle(
                        SpanStyle(
                            color = mentionBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(mentionMatch.value)
                    }
                    i = mentionMatch.range.last + 1
                    continue
                }
                append(text[i])
                i++
            }
            val q = highlightQuery?.trim().orEmpty()
            if (q.isNotEmpty()) {
                val lowerText = toAnnotatedString().text.lowercase()
                val lowerQ = q.lowercase()
                var start = 0
                while (start < lowerText.length) {
                    val found = lowerText.indexOf(lowerQ, start)
                    if (found < 0) break
                    addStyle(
                        SpanStyle(background = highlightBg, color = highlightFg),
                        found,
                        (found + lowerQ.length).coerceAtMost(length)
                    )
                    start = found + lowerQ.length
                }
            }
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(color = textColor)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReactionChipsRow(
    reactions: Map<String, String>,
    myUid: String,
    onReactionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val grouped = remember(reactions) {
        reactions.entries.groupBy { it.value }
    }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        grouped.forEach { (emoji, entries) ->
            val reactedByMe = entries.any { it.key == myUid }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (reactedByMe) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onReactionClick(emoji) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = emoji, fontSize = 13.sp)
                    if (entries.size > 1) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = entries.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateDividerPill(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SystemEventPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun EmptyThreadHint(
    isSelfChat: Boolean,
    displayTitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (isSelfChat) "Catatan pribadi" else "Mulai chat",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Sebut @Heimdall AI untuk bertanya.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ContextMenuActionRow(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

