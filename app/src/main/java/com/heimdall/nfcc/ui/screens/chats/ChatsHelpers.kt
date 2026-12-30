/**
 * Shared chat utilities, RTDB path builders, Indonesian date/time formatters, and avatar composables.
 * Invariant: direct-message IDs from [dmChatIdFor] are lexicographically sorted so both participants share one thread.
 */
package com.heimdall.nfcc.ui.screens.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.MediaImageLoader
import com.heimdall.nfcc.model.Chat
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val IndonesianLocale: Locale = Locale.forLanguageTag("id-ID")

private val BoldMarkdownRegex = Regex("""\*\*(.+?)\*\*""")
private val InviteCodeRandom = SecureRandom()
private const val INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"

@Composable
fun NetworkAvatarImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = MediaImageLoader.getCachedBitmap(url, maxDim = 256),
        key1 = url
    ) {
        if (url.isBlank()) {
            value = null
            return@produceState
        }
        value = MediaImageLoader.loadBitmap(context, url, maxDim = 256)
    }

    bitmap?.let { img ->
        Image(
            bitmap = img,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

data class DirectoryUser(
    val uid: String,
    val username: String,
    val displayName: String,
    val onlineStatus: Boolean = false
)

fun messagesRefFor(chat: Chat, uid: String): DatabaseReference {
    val root = FirebaseRepository.rootRef
    return when {
        chat.isSelfChat -> root.child("personalNotes").child(uid)
        chat.isGroup -> root.child("groupMessages").child(chat.chatId)
        else -> root.child("directMessages").child(chat.chatId)
    }
}

fun dmChatIdFor(uidA: String, uidB: String): String =
    if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

fun selfChatFor(uid: String, lastMessage: String = "", timestamp: Long = 0L): Chat = Chat(
    chatId = "self_$uid",
    sender = "Catatan Tersimpan",
    message = lastMessage,
    timestamp = timestamp,
    isSelfChat = true,
    recipientUid = uid,
    recipientUsername = "Catatan Tersimpan",
    lastSenderUid = if (lastMessage.isNotBlank()) uid else ""
)

fun aiDirectChatFor(uid: String, lastMessage: String = "", timestamp: Long = 0L): Chat = Chat(
    chatId = "ai_$uid",
    sender = "Heimdall AI",
    message = lastMessage,
    timestamp = timestamp,
    isSelfChat = false,
    recipientUid = "bot_heimdall",
    recipientUsername = "Heimdall AI",
    lastSenderUid = if (lastMessage.isNotBlank()) "bot_heimdall" else ""
)

fun generateInviteCode4(): String = buildString(4) {
    repeat(4) {
        append(INVITE_CODE_ALPHABET[InviteCodeRandom.nextInt(INVITE_CODE_ALPHABET.length)])
    }
}

fun isDarkScheme(color: Color): Boolean = color.luminance() < 0.5f

fun chatDisplayTitle(chat: Chat, context: Context? = null): String {
    if (!chat.isGroup && !chat.isSelfChat && context != null && chat.recipientUid.isNotBlank()) {
        val nick = AppSettingsPrefs.getCustomNickname(context, chat.recipientUid)
        if (!nick.isNullOrBlank()) return nick
    }
    return when {
        chat.isGroup && chat.groupName.isNotBlank() -> chat.groupName
        chat.isSelfChat -> "Catatan Tersimpan"
        chat.recipientUsername.isNotBlank() -> {
            val u = chat.recipientUsername.trim()
            if (u.startsWith("@")) u else "@$u"
        }
        chat.sender.isNotBlank() -> chat.sender
        else -> chat.chatId.take(12).ifBlank { "Chat" }
    }
}

fun singleInitialFor(name: String): String {
    val cleaned = name.trim().removePrefix("@").trim()
    return cleaned.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

fun formatClockTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return SimpleDateFormat("HH:mm", IndonesianLocale).format(Date(timestamp))
}

fun formatConversationTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val now = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val diffDays = (now.timeInMillis - target.timeInMillis) / 86_400_000L

    return when {
        isSameDay(target, now) -> formatClockTime(timestamp)
        isSameDay(target, yesterday) -> "Kemarin"
        diffDays in 0L..6L -> SimpleDateFormat("EEE", IndonesianLocale).format(Date(timestamp))
        target.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
            SimpleDateFormat("d MMM", IndonesianLocale).format(Date(timestamp))
        else -> SimpleDateFormat("dd/MM/yy", IndonesianLocale).format(Date(timestamp))
    }
}

fun formatDateSeparator(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val now = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        isSameDay(target, now) -> "Hari Ini"
        isSameDay(target, yesterday) -> "Kemarin"
        else -> SimpleDateFormat("d MMMM yyyy", IndonesianLocale).format(Date(timestamp))
    }
}

fun formatLastActiveSubtitle(isOnline: Boolean, lastSeenMs: Long): String {
    if (isOnline) return "Aktif sekarang"
    if (lastSeenMs <= 0L) return "Aktif beberapa saat lalu"
    val diffMs = (System.currentTimeMillis() - lastSeenMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        mins < 1L -> "Aktif baru saja"
        mins < 60L -> "Aktif ${mins}m yang lalu"
        hours < 24L -> "Aktif ${hours}j yang lalu"
        else -> "Aktif ${days}h yang lalu"
    }
}

fun renderBoldMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in BoldMarkdownRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(match.groupValues[1])
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun parseDirectoryUsers(
    snapshot: DataSnapshot,
    currentUid: String,
    excludeUids: Set<String> = emptySet()
): List<DirectoryUser> = snapshot.children.mapNotNull { child ->
    val userUid = child.key.orEmpty()
    if (userUid.isBlank() || userUid == currentUid || userUid in excludeUids) return@mapNotNull null

    val basicName = child.child("basicInfo").child("name").getValue(String::class.java)
        ?.trim().orEmpty()
    val rawUsername = child.child("username").getValue(String::class.java)
        ?.trim()?.removePrefix("@").orEmpty()
    val fallbackName = child.child("displayName").getValue(String::class.java)
        ?.trim()
        ?: child.child("name").getValue(String::class.java)?.trim()
        ?: ""

    val resolvedUsername = rawUsername.ifBlank { basicName.ifBlank { fallbackName } }
    if (resolvedUsername.isBlank()) return@mapNotNull null

    val resolvedDisplayName = basicName.ifBlank { fallbackName.ifBlank { resolvedUsername } }
    val online = child.child("onlineStatus").getValue(Boolean::class.java) ?: false

    DirectoryUser(
        uid = userUid,
        username = resolvedUsername,
        displayName = resolvedDisplayName,
        onlineStatus = online
    )
}.sortedWith(
    compareByDescending<DirectoryUser> { it.onlineStatus }
        .thenBy { it.username.lowercase(IndonesianLocale) }
)

@Composable
fun ExpressiveChatAvatar(
    title: String,
    size: Dp = 52.dp,
    isGroup: Boolean = false,
    isSelfChat: Boolean = false,
    isOnline: Boolean = false,
    containerBorderColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    avatarUrl: String? = null
) {
    val avatarBg = when {
        isSelfChat -> MaterialTheme.colorScheme.secondaryContainer
        isGroup -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.primary
    }
    val avatarFg = when {
        isSelfChat -> MaterialTheme.colorScheme.onSecondaryContainer
        isGroup -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onPrimary
    }

    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            when {
                isSelfChat -> Icon(
                    imageVector = Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = avatarFg,
                    modifier = Modifier.size(size * 0.48f)
                )
                isGroup -> Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = avatarFg,
                    modifier = Modifier.size(size * 0.52f)
                )
                else -> Text(
                    text = singleInitialFor(title),
                    color = avatarFg,
                    style = when {
                        size >= 70.dp -> MaterialTheme.typography.headlineMedium
                        size >= 46.dp -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!avatarUrl.isNullOrBlank() && !isSelfChat && !isGroup) {
                NetworkAvatarImage(
                    url = avatarUrl,
                    contentDescription = title,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                )
            }
        }

        if (isOnline && !isGroup && !isSelfChat) {
            OnlinePulseDot(
                borderColor = containerBorderColor,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
fun OnlinePulseDot(
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val dotColor = Color(0xFF4ADE80)

    Box(
        modifier = modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(dotColor)
            .border(2.dp, borderColor, CircleShape)
    )
}
