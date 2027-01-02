package com.heimdall.nfcc.ui.screens.chats

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.core.UserProfileLite
import com.heimdall.nfcc.model.Chat

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatsListScreen(
    uid: String,
    chats: List<Chat>,
    isLoading: Boolean,
    isConnected: Boolean,
    onOpenChat: (Chat) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSavedNotes: () -> Unit,
    onOpenAiChat: () -> Unit = {},
    avatarUrlByUid: Map<String, String> = emptyMap()
) {
    val context = LocalContext.current
    val chatMetaVersion by AppSettingsPrefs.chatMetaVersion.collectAsState()
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val hideMessagePreview = remember(uid) {
        context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("key_hide_message_preview", false)
    }
    val pinnedChatIds = remember(uid, chatMetaVersion) {
        if (uid.isNotBlank()) AppSettingsPrefs.getPinnedChatIds(context, uid) else emptySet()
    }
    val mutedChatIds = remember(uid, chatMetaVersion) {
        if (uid.isNotBlank()) AppSettingsPrefs.getMutedChatIds(context, uid) else emptySet()
    }
    var actionTargetChat by remember { mutableStateOf<Chat?>(null) }
    var confirmClearChat by remember { mutableStateOf<Chat?>(null) }
    val pinnedSelfChat = remember(chats, uid) {
        chats.firstOrNull { it.isSelfChat } ?: if (uid.isNotBlank()) selfChatFor(uid) else null
    }
    val aiChat = remember(chats, uid) {
        chats.firstOrNull { it.chatId == "ai_$uid" } ?: if (uid.isNotBlank()) aiDirectChatFor(uid) else null
    }
    val regularChats = remember(chats, uid, pinnedChatIds) {
        chats.filterNot { it.isSelfChat || it.chatId == "ai_$uid" }
            .sortedByDescending { it.chatId in pinnedChatIds }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Expressive Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Chat",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    AnimatedVisibility(
                        visible = !isConnected,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Offline, lagi nyambungin ulang...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onOpenSearch,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari chat atau anggota",
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingIndicator(
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = 112.dp
                        )
                    ) {
                        if (pinnedSelfChat != null) {
                            item(key = "pinned_self_chat") {
                                Column(modifier = Modifier.animateItem()) {
                                    ExpressiveConversationCard(
                                        chat = pinnedSelfChat,
                                        currentUid = uid,
                                        hidePreview = hideMessagePreview,
                                        onClick = onOpenSavedNotes
                                    )
                                    if (aiChat != null || regularChats.isNotEmpty()) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 76.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }
                        }
                        if (aiChat != null) {
                            item(key = "pinned_heimdall_ai") {
                                Column(modifier = Modifier.animateItem()) {
                                    HeimdallAiDirectRow(
                                        chat = aiChat,
                                        onClick = onOpenAiChat
                                    )
                                    if (regularChats.isNotEmpty()) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 76.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }
                        }
                        if (regularChats.isEmpty()) {
                            item(key = "empty_regular_chats") {
                                EmptyChatsState(
                                    onStartChat = onOpenSearch,
                                    onOpenSavedNotes = onOpenSavedNotes,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 16.dp)
                                )
                            }
                        } else {
                            itemsIndexed(regularChats, key = { _, it -> it.chatId }) { index, chat ->
                                val isPinned = chat.chatId in pinnedChatIds
                                val isMuted = chat.chatId in mutedChatIds
                                val lastReadAt = remember(uid, chat.chatId, chatMetaVersion) {
                                    if (uid.isNotBlank()) AppSettingsPrefs.getChatLastReadAt(context, uid, chat.chatId) else 0L
                                }
                                val isUnread = chat.timestamp > lastReadAt &&
                                    chat.lastSenderUid != uid &&
                                    !chat.isSelfChat
                                val resolvedAvatarUrl = userProfiles[chat.recipientUid]?.let { p ->
                                    p.avatarThumbUrl?.takeIf { it.isNotBlank() }
                                        ?: p.avatarUrl?.takeIf { it.isNotBlank() }
                                } ?: avatarUrlByUid[chat.recipientUid]
                                Column(modifier = Modifier.animateItem()) {
                                    ExpressiveConversationCard(
                                        chat = chat,
                                        currentUid = uid,
                                        hidePreview = hideMessagePreview,
                                        userProfiles = userProfiles,
                                        isPinned = isPinned,
                                        isMuted = isMuted,
                                        isUnread = isUnread,
                                        avatarUrl = resolvedAvatarUrl,
                                        onClick = { onOpenChat(chat) },
                                        onLongClick = { actionTargetChat = chat }
                                    )
                                    if (index < regularChats.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 76.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expressive Extended FAB
        ExtendedFloatingActionButton(
            onClick = onOpenSearch,
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp
            ),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            text = {
                Text(
                    text = "Chat baru",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 18.dp)
        )
    }

    actionTargetChat?.let { target ->
        val isPinned = target.chatId in pinnedChatIds
        val isMuted = target.chatId in mutedChatIds
        val targetTitle = remember(target, context, userProfiles) {
            resolveChatRowTitle(target, context, userProfiles)
        }
        ModalBottomSheet(
            onDismissRequest = { actionTargetChat = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = targetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ListItem(
                    modifier = Modifier.clickable {
                        if (uid.isNotBlank()) {
                            AppSettingsPrefs.togglePinChat(context, uid, target.chatId)
                        }
                        actionTargetChat = null
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(imageVector = Icons.Rounded.PushPin, contentDescription = null)
                    },
                    headlineContent = {
                        Text(if (isPinned) "Lepas pin" else "Pin chat")
                    }
                )
                ListItem(
                    modifier = Modifier.clickable {
                        if (uid.isNotBlank()) {
                            AppSettingsPrefs.toggleMuteChat(context, uid, target.chatId)
                        }
                        actionTargetChat = null
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null
                        )
                    },
                    headlineContent = {
                        Text(if (isMuted) "Nyalakan notif" else "Bisukan notif")
                    }
                )
                ListItem(
                    modifier = Modifier.clickable {
                        actionTargetChat = null
                        confirmClearChat = target
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    headlineContent = {
                        Text(
                            text = "Bersihkan chat",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }
        }
    }

    confirmClearChat?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmClearChat = null },
            title = { Text("Bersihkan chat?") },
            text = { Text("Pesan lama di chat ini bakal disembunyikan dari layar kamu.") },
            dismissButton = {
                TextButton(onClick = { confirmClearChat = null }) {
                    Text("Batal")
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        if (uid.isNotBlank()) {
                            AppSettingsPrefs.setChatClearedAt(context, uid, target.chatId, System.currentTimeMillis())
                        }
                        confirmClearChat = null
                    }
                ) {
                    Text("Bersihkan")
                }
            }
        )
    }
}

@Composable
private fun EmptyChatsState(
    onStartChat: () -> Unit,
    onOpenSavedNotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Belum ada chat",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Masih sepi. Cari member buat mulai ping.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartChat,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mulai Chat",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenSavedNotes,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Catatan Tersimpan",
                            style = MaterialTheme.typography.labelLarge,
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
private fun HeimdallAiDirectRow(
    chat: Chat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeText = remember(chat.timestamp) { formatConversationTimestamp(chat.timestamp) }
    val preview = remember(chat.message) {
        chat.message.ifBlank { "Asisten AI" }
    }

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SmartToy,
                    contentDescription = "Heimdall AI",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(24.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
            }
        },
        supportingContent = {
            Text(
                text = preview,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = if (timeText.isNotEmpty()) {
            {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else null,
        content = {
            Text(
                text = "Heimdall AI",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

private fun resolveChatRowTitle(
    chat: Chat,
    context: Context,
    userProfiles: Map<String, UserProfileLite>
): String {
    if (!chat.isGroup && !chat.isSelfChat && chat.recipientUid.isNotBlank()) {
        val nick = AppSettingsPrefs.getCustomNickname(context, chat.recipientUid)
        if (!nick.isNullOrBlank()) return nick
        val liveUsername = userProfiles[chat.recipientUid]?.username?.trim()
        if (!liveUsername.isNullOrBlank()) {
            return if (liveUsername.startsWith("@")) liveUsername else "@$liveUsername"
        }
    }
    return chatDisplayTitle(chat, context)
}

@Composable
private fun ExpressiveConversationCard(
    chat: Chat,
    currentUid: String,
    hidePreview: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    userProfiles: Map<String, UserProfileLite> = emptyMap(),
    isPinned: Boolean = false,
    isMuted: Boolean = false,
    isUnread: Boolean = false,
    avatarUrl: String? = null,
    onLongClick: (() -> Unit)? = null
) {
    val context = LocalContext.current

    val title = remember(chat, context, userProfiles) { resolveChatRowTitle(chat, context, userProfiles) }
    val timeText = remember(chat.timestamp) { formatConversationTimestamp(chat.timestamp) }
    val lastSenderName = remember(chat.lastSenderUid, userProfiles) {
        if (chat.lastSenderUid.isBlank()) {
            ""
        } else {
            userProfiles[chat.lastSenderUid]?.username?.takeIf { it.isNotBlank() }
                ?: UserDirectoryCache.displayName(chat.lastSenderUid)
        }
    }
    val previewText = remember(chat.message, chat.lastSenderUid, lastSenderName, currentUid, hidePreview, chat.isSelfChat, chat.isGroup) {
        when {
            chat.isSelfChat && (chat.message.isBlank() || chat.message.equals("Catatan tersimpan", ignoreCase = true)) -> null
            hidePreview && chat.message.isNotBlank() -> "Pesan tersembunyi"
            chat.message.isBlank() -> "Ketuk untuk membuka chat"
            chat.lastSenderUid == currentUid && !chat.isSelfChat -> "Kamu: ${chat.message}"
            chat.isGroup && lastSenderName.isNotBlank() -> "$lastSenderName: ${chat.message}"
            else -> chat.message
        }
    }

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            ),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            ExpressiveChatAvatar(
                title = title,
                size = 48.dp,
                isGroup = chat.isGroup,
                isSelfChat = chat.isSelfChat,
                isOnline = chat.isOnline,
                containerBorderColor = MaterialTheme.colorScheme.background,
                avatarUrl = avatarUrl
            )
        },
        trailingContent = if (timeText.isNotEmpty() || isPinned || isMuted || isUnread) {
            {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                    if (isPinned || isMuted || isUnread) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isMuted) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = "Notif dibisukan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Chat di-pin",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (isUnread) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else null,
        supportingContent = if (previewText != null) {
            {
                Text(
                    text = previewText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else null,
        content = {
            Text(
                text = title,
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}
