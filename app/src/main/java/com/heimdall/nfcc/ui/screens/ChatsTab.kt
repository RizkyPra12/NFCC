package com.heimdall.nfcc.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.ui.screens.chats.ChatThreadScreen
import com.heimdall.nfcc.ui.screens.chats.ChatsListScreen
import com.heimdall.nfcc.ui.screens.chats.ContactInfoScreen
import com.heimdall.nfcc.ui.screens.chats.GroupDetailsScreen
import com.heimdall.nfcc.ui.screens.chats.JoinGroupInviteDialog
import com.heimdall.nfcc.ui.screens.chats.NewChatSearchScreen
import com.heimdall.nfcc.ui.screens.chats.NewGroupScreen
import com.heimdall.nfcc.ui.screens.chats.aiDirectChatFor
import com.heimdall.nfcc.ui.screens.chats.dmChatIdFor
import com.heimdall.nfcc.ui.screens.chats.selfChatFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

private sealed interface ChatsDest {
    val depth: Int

    data object List : ChatsDest {
        override val depth: Int = 0
    }

    data object Search : ChatsDest {
        override val depth: Int = 1
    }

    data object NewGroup : ChatsDest {
        override val depth: Int = 2
    }

    data class Thread(val chat: Chat) : ChatsDest {
        override val depth: Int = 3
    }

    data class ContactInfo(val chat: Chat) : ChatsDest {
        override val depth: Int = 4
    }

    data class GroupDetails(val chat: Chat) : ChatsDest {
        override val depth: Int = 4
    }
}

@Composable
fun ChatsTab(
    initialSenderUid: String? = null,
    initialSenderUsername: String? = null,
    initialIsGroup: Boolean = false,
    initialGroupTitle: String? = null,
    navTrigger: Int = 0,
    onFullScreenChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser = FirebaseAuth.getInstance().currentUser
    val uid = currentUser?.uid.orEmpty()
    val displayUsername = AppMemoryCache.currentUsername
        ?.takeIf { it.isNotBlank() }
        ?: remember(uid) {
            if (uid.isNotBlank()) {
                context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getString("custom_username_$uid", "")
                    .orEmpty()
            } else ""
        }.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: "Pengguna"

    val isConnected by FirebaseRepository.isConnected.collectAsState()
    val sanction by SanctionsManager.currentSanction.collectAsState()
    val isRestricted = sanction?.isMuted() == true || sanction?.isFrozen() == true || sanction?.isBanned() == true

    var rawUserChats by remember(uid) { mutableStateOf(AppMemoryCache.chats) }
    var personalNoteChat by remember(uid) { mutableStateOf<Chat?>(null) }
    val onlineByUid = remember(uid) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val avatarUrlByUid = remember(uid) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    var isLoadingChats by remember(uid) { mutableStateOf(rawUserChats.isEmpty()) }

    var activeDestination by remember { mutableStateOf<ChatsDest>(ChatsDest.List) }
    var newGroupReturnToSearch by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }

    // Notify root shell to hide/show bottom navigation bar
    LaunchedEffect(activeDestination) {
        onFullScreenChanged(activeDestination !is ChatsDest.List)
    }
    DisposableEffect(Unit) {
        onDispose { onFullScreenChanged(false) }
    }

    // Load cached chats first for instant startup rendering
    LaunchedEffect(uid) {
        if (uid.isBlank()) {
            isLoadingChats = false
            return@LaunchedEffect
        }
        val cached = withContext(Dispatchers.IO) {
            try {
                val file = File(ChatDiskCache.getUserCacheDir(context, uid), "chats.json")
                val raw = ChatDiskCache.readPossiblyGzipped(file)
                if (raw.isNotBlank()) ChatDiskCache.decodeChats(JSONArray(raw)) else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (cached.isNotEmpty() && rawUserChats.isEmpty()) {
            rawUserChats = cached
            AppMemoryCache.chats = cached
            isLoadingChats = false
        }
    }

    // Stream live `userChats/<uid>` from RTDB
    DisposableEffect(uid) {
        if (uid.isBlank()) {
            isLoadingChats = false
            return@DisposableEffect onDispose {}
        }
        val ref = FirebaseRepository.rootRef.child("userChats").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = snapshot.children.mapNotNull { child ->
                    try {
                        val chatId = child.child("chatId").getValue(String::class.java)
                            ?.takeIf { it.isNotBlank() } ?: child.key.orEmpty()
                        if (chatId.isBlank()) return@mapNotNull null
                        val isSelfChat = child.child("isSelfChat").getValue(Boolean::class.java)
                            ?: child.child("selfChat").getValue(Boolean::class.java) ?: false
                        val isOnline = child.child("isOnline").getValue(Boolean::class.java)
                            ?: child.child("online").getValue(Boolean::class.java) ?: false
                        val isGroup = child.child("isGroup").getValue(Boolean::class.java)
                            ?: child.child("group").getValue(Boolean::class.java) ?: false
                        Chat(
                            chatId = chatId,
                            sender = child.child("sender").getValue(String::class.java).orEmpty(),
                            message = child.child("message").getValue(String::class.java).orEmpty(),
                            timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L,
                            isSelfChat = isSelfChat,
                            recipientUid = child.child("recipientUid").getValue(String::class.java).orEmpty(),
                            recipientUsername = child.child("recipientUsername").getValue(String::class.java).orEmpty(),
                            lastSenderUid = child.child("lastSenderUid").getValue(String::class.java).orEmpty(),
                            isOnline = isOnline,
                            isGroup = isGroup,
                            groupName = child.child("groupName").getValue(String::class.java).orEmpty(),
                            groupDescription = child.child("groupDescription").getValue(String::class.java).orEmpty(),
                            groupInviteCode = child.child("groupInviteCode").getValue(String::class.java).orEmpty()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp }

                rawUserChats = parsed
                AppMemoryCache.chats = parsed
                isLoadingChats = false
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val file = File(ChatDiskCache.getUserCacheDir(context, uid), "chats.json")
                        ChatDiskCache.writeGzipAtomic(file, ChatDiskCache.encodeChats(parsed).toString())
                    } catch (_: Exception) {
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                isLoadingChats = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    // Observe latest 1 message in `personalNotes/<uid>` so Catatan Tersimpan appears only when non-empty
    DisposableEffect(uid) {
        if (uid.isBlank()) return@DisposableEffect onDispose {}
        val query = FirebaseRepository.rootRef.child("personalNotes").child(uid).limitToLast(1)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val latest = snapshot.children.lastOrNull()
                if (latest == null) {
                    personalNoteChat = null
                    return
                }
                val text = latest.child("text").getValue(String::class.java).orEmpty()
                val mediaCaption = latest.child("mediaCaption").getValue(String::class.java).orEmpty()
                val mediaType = latest.child("mediaType").getValue(String::class.java).orEmpty()
                val gifUrl = latest.child("gifUrl").getValue(String::class.java).orEmpty()
                val preview = when {
                    text.isNotBlank() -> text
                    mediaCaption.isNotBlank() -> mediaCaption
                    gifUrl.isNotBlank() -> "GIF"
                    mediaType.isNotBlank() -> "Media"
                    else -> "Catatan tersimpan"
                }
                val ts = latest.child("timestamp").getValue(Long::class.java) ?: 0L
                personalNoteChat = selfChatFor(uid = uid, lastMessage = preview, timestamp = ts)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        query.addValueEventListener(listener)
        onDispose { query.removeEventListener(listener) }
    }

    // Observe live onlineStatus from `registeredUsers/<peerUid>/onlineStatus` for DM peers
    val dmPeerUids = remember(rawUserChats) {
        rawUserChats.mapNotNull { chat ->
            if (!chat.isGroup && !chat.isSelfChat && chat.recipientUid.isNotBlank()) {
                chat.recipientUid
            } else null
        }.distinct().sorted()
    }
    DisposableEffect(dmPeerUids) {
        if (dmPeerUids.isEmpty()) return@DisposableEffect onDispose {}
        val root = FirebaseRepository.rootRef.child("registeredUsers")
        val listeners = dmPeerUids.flatMap { peerUid ->
            val onlineRef = root.child(peerUid).child("onlineStatus")
            val onlineListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val online = snapshot.getValue(Boolean::class.java) ?: false
                    onlineByUid[peerUid] = online
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            onlineRef.addValueEventListener(onlineListener)

            val avatarRef = root.child(peerUid).child("profilePicThumbUrl")
            val avatarListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val url = snapshot.getValue(String::class.java).orEmpty()
                    if (url.isNotBlank()) {
                        avatarUrlByUid[peerUid] = url
                    } else {
                        avatarUrlByUid.remove(peerUid)
                    }
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            avatarRef.addValueEventListener(avatarListener)

            listOf(onlineRef to onlineListener, avatarRef to avatarListener)
        }
        onDispose {
            listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) }
        }
    }

    // Always pin Catatan Tersimpan at top, followed by real userChats (never inject fake/seed chats)
    val mergedChats = remember(rawUserChats, personalNoteChat, onlineByUid, uid) {
        val regular = ArrayList<Chat>(rawUserChats.size)
        for (chat in rawUserChats) {
            if (!chat.isSelfChat) {
                val liveOnline = if (!chat.isGroup && chat.recipientUid.isNotBlank()) {
                    onlineByUid[chat.recipientUid] ?: chat.isOnline
                } else {
                    chat.isOnline
                }
                regular.add(chat.copy(isOnline = liveOnline))
            }
        }
        regular.sortByDescending { it.timestamp }
        val pinnedSelf = personalNoteChat ?: if (uid.isNotBlank()) selfChatFor(uid) else null
        if (pinnedSelf != null) {
            listOf(pinnedSelf) + regular
        } else {
            regular
        }
    }

    // Handle deep link / notification navigation into a thread
    LaunchedEffect(navTrigger, initialSenderUid) {
        if (uid.isBlank() || initialSenderUid.isNullOrBlank()) return@LaunchedEffect
        val isSelf = !initialIsGroup && initialSenderUid == uid
        val targetChatId = when {
            initialIsGroup -> initialSenderUid
            isSelf -> "self_$uid"
            else -> dmChatIdFor(uid, initialSenderUid)
        }
        val existing = mergedChats.firstOrNull { it.chatId == targetChatId }
        val targetChat = existing ?: if (isSelf) {
            selfChatFor(uid)
        } else {
            Chat(
                chatId = targetChatId,
                sender = if (initialIsGroup) {
                    initialGroupTitle ?: "Grup Obrolan"
                } else {
                    initialSenderUsername ?: initialSenderUid
                },
                isSelfChat = false,
                recipientUid = if (initialIsGroup) "" else initialSenderUid,
                recipientUsername = initialSenderUsername.orEmpty(),
                isGroup = initialIsGroup,
                groupName = if (initialIsGroup) initialGroupTitle.orEmpty() else ""
            )
        }
        activeDestination = ChatsDest.Thread(targetChat)
    }

    fun navigateBack() {
        activeDestination = when (val dest = activeDestination) {
            is ChatsDest.ContactInfo -> ChatsDest.Thread(dest.chat)
            is ChatsDest.GroupDetails -> ChatsDest.Thread(dest.chat)
            is ChatsDest.Thread -> ChatsDest.List
            is ChatsDest.NewGroup -> if (newGroupReturnToSearch) ChatsDest.Search else ChatsDest.List
            is ChatsDest.Search -> ChatsDest.List
            ChatsDest.List -> ChatsDest.List
        }
    }

    BackHandler(enabled = activeDestination !is ChatsDest.List) {
        navigateBack()
    }

    AnimatedContent(
        targetState = activeDestination,
        modifier = Modifier.fillMaxSize(),
        contentKey = { dest ->
            when (dest) {
                is ChatsDest.Thread -> "thread_${dest.chat.chatId}"
                is ChatsDest.GroupDetails -> "group_${dest.chat.chatId}"
                is ChatsDest.ContactInfo -> "contact_${dest.chat.chatId}"
                else -> dest::class.simpleName
            }
        },
        transitionSpec = {
            val isForward = targetState.depth >= initialState.depth
            val slideSpec = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 420f)
            val fadeSpec = spring<Float>(dampingRatio = 1.0f, stiffness = 500f)
            if (isForward) {
                (slideInHorizontally(animationSpec = slideSpec) { it / 3 } + fadeIn(animationSpec = fadeSpec)) togetherWith
                    (slideOutHorizontally(animationSpec = slideSpec) { -it / 5 } + fadeOut(animationSpec = fadeSpec))
            } else {
                (slideInHorizontally(animationSpec = slideSpec) { -it / 4 } + fadeIn(animationSpec = fadeSpec)) togetherWith
                    (slideOutHorizontally(animationSpec = slideSpec) { it / 3 } + fadeOut(animationSpec = fadeSpec))
            }
        },
        label = "chats_tab_navigation"
    ) { dest ->
        when (dest) {
            ChatsDest.List -> {
                ChatsListScreen(
                    uid = uid,
                    chats = mergedChats,
                    avatarUrlByUid = avatarUrlByUid,
                    isLoading = isLoadingChats,
                    isConnected = isConnected,
                    onOpenChat = { chat -> activeDestination = ChatsDest.Thread(chat) },
                    onOpenSearch = { activeDestination = ChatsDest.Search },
                    onOpenSavedNotes = {
                        if (uid.isNotBlank()) {
                            activeDestination = ChatsDest.Thread(personalNoteChat ?: selfChatFor(uid))
                        }
                    },
                    onOpenAiChat = {
                        if (uid.isNotBlank()) {
                            activeDestination = ChatsDest.Thread(aiDirectChatFor(uid))
                        }
                    }
                )
            }

            ChatsDest.Search -> {
                NewChatSearchScreen(
                    currentUid = uid,
                    currentUsername = displayUsername,
                    onBack = { activeDestination = ChatsDest.List },
                    onOpenNewGroup = {
                        if (!isRestricted) {
                            newGroupReturnToSearch = true
                            activeDestination = ChatsDest.NewGroup
                        }
                    },
                    onOpenJoinGroup = { if (!isRestricted) showJoinGroupDialog = true },
                    onOpenSavedNotes = {
                        if (uid.isNotBlank()) {
                            activeDestination = ChatsDest.Thread(personalNoteChat ?: selfChatFor(uid))
                        }
                    },
                    onOpenChat = { chat -> activeDestination = ChatsDest.Thread(chat) }
                )
            }

            ChatsDest.NewGroup -> {
                NewGroupScreen(
                    currentUid = uid,
                    currentUsername = displayUsername,
                    onBack = { navigateBack() },
                    onGroupCreated = { created ->
                        newGroupReturnToSearch = false
                        activeDestination = ChatsDest.Thread(created)
                    }
                )
            }

            is ChatsDest.Thread -> {
                ChatThreadScreen(
                    chat = dest.chat,
                    onBack = { activeDestination = ChatsDest.List },
                    onOpenContactInfo = { contactChat ->
                        activeDestination = ChatsDest.ContactInfo(contactChat)
                    },
                    onOpenGroupDetails = { groupChat ->
                        activeDestination = ChatsDest.GroupDetails(groupChat)
                    }
                )
            }

            is ChatsDest.ContactInfo -> {
                ContactInfoScreen(
                    chat = dest.chat,
                    onBack = { activeDestination = ChatsDest.Thread(dest.chat) },
                    onChatCleared = {
                        activeDestination = ChatsDest.Thread(dest.chat.copy(message = ""))
                    }
                )
            }

            is ChatsDest.GroupDetails -> {
                GroupDetailsScreen(
                    chat = dest.chat,
                    currentUid = uid,
                    currentUsername = displayUsername,
                    onBack = { activeDestination = ChatsDest.Thread(dest.chat) },
                    onGroupUpdated = { name, desc, code ->
                        activeDestination = ChatsDest.GroupDetails(
                            dest.chat.copy(
                                sender = name,
                                groupName = name,
                                groupDescription = desc,
                                groupInviteCode = code
                            )
                        )
                    },
                    onGroupClosed = {
                        activeDestination = ChatsDest.List
                    }
                )
            }
        }
    }

    if (showJoinGroupDialog) {
        JoinGroupInviteDialog(
            currentUid = uid,
            currentUsername = displayUsername,
            onDismiss = { showJoinGroupDialog = false },
            onJoined = { joined ->
                showJoinGroupDialog = false
                activeDestination = ChatsDest.Thread(joined)
            }
        )
    }
}
