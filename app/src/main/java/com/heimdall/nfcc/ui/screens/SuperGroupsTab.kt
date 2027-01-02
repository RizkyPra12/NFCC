package com.heimdall.nfcc.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.SuperGroup
import com.heimdall.nfcc.model.SuperGroupCategory
import com.heimdall.nfcc.model.SuperGroupChannel
import com.heimdall.nfcc.model.SuperGroupChannelType
import com.heimdall.nfcc.model.SuperGroupJoinSafety
import com.heimdall.nfcc.model.SuperGroupRole
import com.heimdall.nfcc.model.SuperGroupRule
import com.heimdall.nfcc.ui.screens.chats.ChatThreadScreen
import com.heimdall.nfcc.ui.screens.chats.DirectoryUser
import com.heimdall.nfcc.ui.screens.chats.NetworkAvatarImage
import com.heimdall.nfcc.ui.screens.chats.copyTextToClipboard
import com.heimdall.nfcc.ui.screens.chats.generateInviteCode4
import com.heimdall.nfcc.ui.screens.chats.parseDirectoryUsers
import com.heimdall.nfcc.ui.screens.chats.renderBoldMarkdown
import com.heimdall.nfcc.ui.screens.chats.singleInitialFor
import kotlinx.coroutines.launch

private const val PERM_MANAGE_CHANNELS = "MANAGE_CHANNELS"
private const val PERM_MANAGE_ROLES = "MANAGE_ROLES"
private const val PERM_KICK_BAN = "KICK_BAN"
private const val PERM_INVITE = "INVITE"

private val ALL_PERMISSIONS = listOf(
    PERM_MANAGE_CHANNELS to "Kelola Channel",
    PERM_MANAGE_ROLES to "Kelola Peran",
    PERM_KICK_BAN to "Kick / Ban",
    PERM_INVITE to "Undang Anggota"
)

private sealed interface SuperGroupRoute {
    data object Home : SuperGroupRoute
    data object CreateWizard : SuperGroupRoute
    data class Workspace(val groupId: String) : SuperGroupRoute
}

private enum class HomeSegment(val label: String) {
    MINE("Milikmu"),
    EXPLORE("Jelajahi")
}

private enum class WorkspaceView(val label: String) {
    CHAT("Channel"),
    MEMBERS("Anggota"),
    RULES("Aturan"),
    SETTINGS("Pengaturan")
}

private data class SuperGroupMember(
    val uid: String,
    val username: String,
    val roleIds: Set<String>
)

private data class SuperGroupJoinRequest(
    val uid: String,
    val username: String,
    val note: String,
    val timestamp: Long
)

private data class SuperGroupFullData(
    val group: SuperGroup,
    val members: Map<String, Boolean>,
    val memberUsernames: Map<String, String>,
    val memberRoles: Map<String, Set<String>>,
    val bannedUids: Set<String>,
    val joinRequests: List<SuperGroupJoinRequest>
)

private fun memberTopOrder(
    uid: String,
    sg: SuperGroup,
    memberRoles: Map<String, Set<String>>
): Int {
    if (uid == sg.ownerUid) return -1
    val rIds = memberRoles[uid].orEmpty()
    return sg.roles.filter { it.id in rIds }.minOfOrNull { it.order } ?: Int.MAX_VALUE
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SuperGroupsTab(
    onFullScreenChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uid = remember {
        FirebaseAuth.getInstance().currentUser?.uid ?: FirebaseRepository.activeUid
    }
    var username by remember(uid) {
        mutableStateOf(
            AppMemoryCache.currentUsername?.takeIf { it.isNotBlank() }
                ?.removePrefix("@") ?: "user"
        )
    }

    DisposableEffect(uid) {
        if (uid.isBlank()) return@DisposableEffect onDispose {}
        val ref = FirebaseRepository.rootRef.child("registeredUsers").child(uid).child("username")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val value = snapshot.getValue(String::class.java)?.trim()?.removePrefix("@").orEmpty()
                if (value.isNotBlank()) username = value
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    var allGroups by remember { mutableStateOf<List<SuperGroupFullData>>(emptyList()) }
    var myGroupIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoading by remember { mutableStateOf(true) }
    var route by remember { mutableStateOf<SuperGroupRoute>(SuperGroupRoute.Home) }
    var homeSegment by remember { mutableStateOf(HomeSegment.MINE) }
    var searchQuery by remember { mutableStateOf("") }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var previewGroupId by remember { mutableStateOf<String?>(null) }
    val sanction by SanctionsManager.currentSanction.collectAsState()
    val isRestricted = sanction?.isMuted() == true || sanction?.isFrozen() == true || sanction?.isBanned() == true

    LaunchedEffect(route) {
        onFullScreenChanged(route !is SuperGroupRoute.Home)
    }

    DisposableEffect(Unit) {
        val ref = FirebaseRepository.rootRef.child("superGroups")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                allGroups = snapshot.children.mapNotNull { parseSuperGroupFull(it) }
                    .sortedBy { it.group.name.lowercase() }
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    DisposableEffect(uid) {
        if (uid.isBlank()) return@DisposableEffect onDispose {}
        val ref = FirebaseRepository.rootRef.child("userSuperGroups").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                myGroupIds = snapshot.children.mapNotNull { child ->
                    if (child.getValue(Boolean::class.java) != false) child.key else null
                }.toSet()
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    fun isMemberOrOwner(data: SuperGroupFullData): Boolean =
        data.group.ownerUid == uid || data.group.id in myGroupIds || data.members[uid] == true

    fun joinGroupDirectly(data: SuperGroupFullData) {
        if (uid.isBlank()) return
        if (isRestricted) {
            scope.launch { snackbarHostState.showSnackbar("Akun sedang dibatasi.") }
            return
        }
        val sg = data.group
        if (uid in data.bannedUids) {
            scope.launch {
                snackbarHostState.showSnackbar("Kamu diblokir dari komunitas ${sg.name}.")
            }
            return
        }
        if (isMemberOrOwner(data)) {
            previewGroupId = null
            route = SuperGroupRoute.Workspace(sg.id)
            return
        }
        val updates = hashMapOf<String, Any?>(
            "superGroups/${sg.id}/members/$uid" to true,
            "superGroups/${sg.id}/memberUsernames/$uid" to username,
            "superGroups/${sg.id}/memberCount" to (data.members.size + 1),
            "superGroups/${sg.id}/joinRequests/$uid" to null,
            "userSuperGroups/$uid/${sg.id}" to true
        )
        FirebaseRepository.rootRef.updateChildren(updates).addOnSuccessListener {
            previewGroupId = null
            route = SuperGroupRoute.Workspace(sg.id)
        }.addOnFailureListener { e ->
            scope.launch {
                snackbarHostState.showSnackbar("Gagal bergabung: ${e.localizedMessage ?: "terjadi kesalahan"}")
            }
        }
    }

    fun sendJoinRequest(data: SuperGroupFullData, note: String) {
        if (uid.isBlank()) return
        if (isRestricted) {
            scope.launch { snackbarHostState.showSnackbar("Akun sedang dibatasi.") }
            return
        }
        val sg = data.group
        if (uid in data.bannedUids) {
            scope.launch {
                snackbarHostState.showSnackbar("Kamu diblokir dari komunitas ${sg.name}.")
            }
            return
        }
        val payload = mapOf(
            "uid" to uid,
            "username" to username,
            "note" to note.trim(),
            "timestamp" to FirebaseRepository.serverNowMs()
        )
        FirebaseRepository.rootRef
            .child("superGroups")
            .child(sg.id)
            .child("joinRequests")
            .child(uid)
            .setValue(payload)
            .addOnSuccessListener {
                scope.launch {
                    snackbarHostState.showSnackbar("Permintaan bergabung ke ${sg.name} terkirim.")
                }
            }
            .addOnFailureListener { e ->
                scope.launch {
                    snackbarHostState.showSnackbar("Gagal mengirim permintaan: ${e.localizedMessage ?: "terjadi kesalahan"}")
                }
            }
    }

    fun cancelJoinRequest(sgId: String) {
        if (uid.isBlank()) return
        FirebaseRepository.rootRef
            .child("superGroups")
            .child(sgId)
            .child("joinRequests")
            .child(uid)
            .removeValue()
            .addOnSuccessListener {
                scope.launch {
                    snackbarHostState.showSnackbar("Permintaan bergabung dibatalkan.")
                }
            }
    }

    AnimatedContent(
        targetState = route,
        contentKey = { dest ->
            when (dest) {
                is SuperGroupRoute.Workspace -> "ws_${dest.groupId}"
                else -> dest::class.simpleName
            }
        },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "super_group_route"
    ) { currentRoute ->
        when (currentRoute) {
            SuperGroupRoute.Home -> {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (isRestricted) {
                                    scope.launch { snackbarHostState.showSnackbar("Akun sedang dibatasi.") }
                                } else {
                                    route = SuperGroupRoute.CreateWizard
                                }
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text("Buat") },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Komunitas",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { showJoinCodeDialog = true },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Pakai kode",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        ConnectedSegmentRow(
                            options = HomeSegment.entries.map { it to it.label },
                            selected = homeSegment,
                            onSelect = { homeSegment = it }
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari komunitas") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus"
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = CircleShape,
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))

                        val displayed = remember(allGroups, myGroupIds, homeSegment, uid, searchQuery) {
                            val base = when (homeSegment) {
                                HomeSegment.MINE -> allGroups.filter { isMemberOrOwner(it) }
                                HomeSegment.EXPLORE -> allGroups
                                    .filter { it.group.joinSafety != SuperGroupJoinSafety.CLOSE_INVISIBLE }
                                    .sortedWith(
                                        compareByDescending<SuperGroupFullData> {
                                            it.members.size.coerceAtLeast(it.group.memberCount)
                                        }.thenBy { it.group.name.lowercase() }
                                    )
                            }
                            val q = searchQuery.trim().lowercase()
                            if (q.isEmpty()) base else base.filter { item ->
                                item.group.name.lowercase().contains(q) ||
                                    item.group.shortId.lowercase().contains(q) ||
                                    item.group.category.label.lowercase().contains(q) ||
                                    item.group.roleplayTheme.lowercase().contains(q)
                            }
                        }

                        when {
                            isLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ContainedLoadingIndicator()
                                }
                            }

                            displayed.isEmpty() -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Text(
                                            text = if (homeSegment == HomeSegment.MINE) {
                                                "Belum ada komunitas"
                                            } else {
                                                "Tidak ada komunitas"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (searchQuery.isNotBlank()) {
                                            Text(
                                                text = "Coba kata kunci lain.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        FilledTonalButton(
                                            onClick = {
                                                if (homeSegment == HomeSegment.MINE) {
                                                    homeSegment = HomeSegment.EXPLORE
                                                } else {
                                                    route = SuperGroupRoute.CreateWizard
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (homeSegment == HomeSegment.MINE) "Jelajahi" else "Buat Komunitas"
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                val segColors = ListItemDefaults.segmentedColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 96.dp),
                                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                                ) {
                                    itemsIndexed(
                                        items = displayed,
                                        key = { _, item -> item.group.id }
                                    ) { index, item ->
                                        val sg = item.group
                                        val isMember = isMemberOrOwner(item)
                                        val isBanned = uid in item.bannedUids
                                        val hasPendingReq = item.joinRequests.any { it.uid == uid }
                                        val count = item.members.size.coerceAtLeast(sg.memberCount)

                                        SegmentedListItem(
                                            onClick = {
                                                if (homeSegment == HomeSegment.MINE) {
                                                    route = SuperGroupRoute.Workspace(sg.id)
                                                } else {
                                                    previewGroupId = sg.id
                                                }
                                            },
                                            shapes = ListItemDefaults.segmentedShapes(index, displayed.size),
                                            colors = segColors,
                                            leadingContent = {
                                                SuperGroupAvatar(
                                                    shortId = sg.shortId.ifBlank { singleInitialFor(sg.name) }
                                                )
                                            },
                                            supportingContent = {
                                                val categoryText = if (
                                                    sg.category == SuperGroupCategory.ROLEPLAY &&
                                                    sg.roleplayTheme.isNotBlank()
                                                ) {
                                                    "${sg.category.label} · ${sg.roleplayTheme}"
                                                } else {
                                                    sg.category.label
                                                }
                                                Text(
                                                    text = "${sg.shortId} · $categoryText · $count anggota",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            trailingContent = {
                                                when {
                                                    homeSegment == HomeSegment.MINE -> {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    isMember -> {
                                                        JoinSafetyBadge("Anggota", isHighlight = true)
                                                    }
                                                    isBanned -> {
                                                        Text(
                                                            text = "Diblokir",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.error,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                    hasPendingReq -> {
                                                        JoinSafetyBadge("Menunggu")
                                                    }
                                                    else -> {
                                                        JoinSafetyBadge(
                                                            when (sg.joinSafety) {
                                                                SuperGroupJoinSafety.ALLOW_ALL -> "Terbuka"
                                                                SuperGroupJoinSafety.REQUEST_TO_JOIN -> "Perlu izin"
                                                                SuperGroupJoinSafety.CLOSE_VISIBLE -> "Gak buka join"
                                                                SuperGroupJoinSafety.CLOSE_INVISIBLE -> "Privat"
                                                            }
                                                        )
                                                    }
                                                }
                                            },
                                            content = {
                                                Text(
                                                    text = sg.name,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SuperGroupRoute.CreateWizard -> {
                SuperGroupCreateWizard(
                    currentUid = uid,
                    currentUsername = username,
                    onBack = { route = SuperGroupRoute.Home },
                    onCreated = { createdId ->
                        route = SuperGroupRoute.Workspace(createdId)
                    }
                )
            }

            is SuperGroupRoute.Workspace -> {
                val activeData = allGroups.firstOrNull { it.group.id == currentRoute.groupId }
                if (activeData == null) {
                    BackHandler { route = SuperGroupRoute.Home }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ContainedLoadingIndicator()
                            TextButton(onClick = { route = SuperGroupRoute.Home }) {
                                Text("Kembali")
                            }
                        }
                    }
                } else {
                    SuperGroupWorkspaceScreen(
                        data = activeData,
                        currentUid = uid,
                        currentUsername = username,
                        onBack = { route = SuperGroupRoute.Home },
                        onCopy = { label, value ->
                            copyTextToClipboard(context, label, value)
                            scope.launch { snackbarHostState.showSnackbar("$label disalin") }
                        }
                    )
                }
            }
        }
    }

    val previewData = remember(previewGroupId, allGroups) {
        previewGroupId?.let { id -> allGroups.firstOrNull { it.group.id == id } }
    }
    if (previewData != null) {
        CommunityPreviewRulesSheet(
            data = previewData,
            currentUid = uid,
            isMemberOrOwner = isMemberOrOwner(previewData),
            onDismiss = { previewGroupId = null },
            onOpenWorkspace = {
                previewGroupId = null
                route = SuperGroupRoute.Workspace(previewData.group.id)
            },
            onJoin = { joinGroupDirectly(previewData) },
            onRequestJoin = { note -> sendJoinRequest(previewData, note) },
            onCancelRequest = { cancelJoinRequest(previewData.group.id) }
        )
    }

    if (showJoinCodeDialog) {
        JoinByCodeDialog(
            onDismiss = { showJoinCodeDialog = false },
            onJoinCode = { rawCode ->
                val code = rawCode.trim()
                val match = allGroups.firstOrNull {
                    it.group.inviteCode.equals(code, ignoreCase = true) ||
                        it.group.shortId.equals(code, ignoreCase = true)
                }
                showJoinCodeDialog = false
                if (match == null) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Komunitas dengan kode \"$code\" tidak ditemukan.")
                    }
                } else if (isMemberOrOwner(match)) {
                    route = SuperGroupRoute.Workspace(match.group.id)
                } else {
                    previewGroupId = match.group.id
                }
            }
        )
    }
}

// ==================== Mandatory Rules Gate Popup ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommunityPreviewRulesSheet(
    data: SuperGroupFullData,
    currentUid: String,
    isMemberOrOwner: Boolean,
    onDismiss: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onJoin: () -> Unit,
    onRequestJoin: (String) -> Unit,
    onCancelRequest: () -> Unit
) {
    val sg = data.group
    val isBanned = currentUid in data.bannedUids
    val pendingRequest = data.joinRequests.firstOrNull { it.uid == currentUid }
    val count = data.members.size.coerceAtLeast(sg.memberCount)
    val sortedRules = remember(sg.rules) { sg.rules.sortedBy { it.number } }

    val rulesScrollState = rememberScrollState()
    val hasReadToBottom by remember {
        derivedStateOf { !rulesScrollState.canScrollForward }
    }
    var agreeCommunityRules by remember(sg.id) { mutableStateOf(false) }
    var agreePlatformGuidelines by remember(sg.id) { mutableStateOf(false) }
    var introNote by remember(sg.id) { mutableStateOf("") }
    var showGuidelinesDialog by remember { mutableStateOf(false) }

    val canProceed = hasReadToBottom && agreeCommunityRules && agreePlatformGuidelines

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SuperGroupAvatar(
                    shortId = sg.shortId.ifBlank { singleInitialFor(sg.name) },
                    modifier = Modifier.size(52.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sg.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val categoryText = if (
                        sg.category == SuperGroupCategory.ROLEPLAY &&
                        sg.roleplayTheme.isNotBlank()
                    ) {
                        "${sg.category.label} · ${sg.roleplayTheme}"
                    } else {
                        sg.category.label
                    }
                    Text(
                        text = "${sg.shortId} · $categoryText · $count anggota",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            JoinSafetyBadge(text = sg.joinSafety.label)

            if (sg.description.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = renderBoldMarkdown(sg.description),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Scrollable rules box
            SectionLabel("Aturan Komunitas (${sortedRules.size})")
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rulesScrollState)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (sortedRules.isEmpty()) {
                        Text(
                            text = "Belum ada aturan khusus. Ikuti Panduan Komunitas NFCC.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        sortedRules.forEachIndexed { index, rule ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = rule.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (rule.detail.isNotBlank()) {
                                        Text(
                                            text = rule.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when {
                isMemberOrOwner -> {
                    Button(
                        onClick = onOpenWorkspace,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buka Komunitas")
                    }
                }

                isBanned -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Kamu diblokir dari komunitas ini dan tidak dapat bergabung.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                sg.joinSafety == SuperGroupJoinSafety.CLOSE_VISIBLE -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Komunitas ini sedang tidak menerima anggota baru",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                pendingRequest != null -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Permintaan sedang menunggu persetujuan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (pendingRequest.note.isNotBlank()) {
                                Text(
                                    text = "Catatan: ${pendingRequest.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = onCancelRequest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Batalkan Permintaan", color = MaterialTheme.colorScheme.error)
                    }
                }

                else -> {
                    if (!hasReadToBottom) {
                        Text(
                            text = "Gulir daftar aturan sampai bawah untuk melanjutkan.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Checkbox 1: Community rules
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { agreeCommunityRules = !agreeCommunityRules }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = agreeCommunityRules,
                            onCheckedChange = { agreeCommunityRules = it }
                        )
                        Text(
                            text = "Saya menyetujui dan akan mematuhi seluruh aturan komunitas ini",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Checkbox 2: NFCC guidelines
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { agreePlatformGuidelines = !agreePlatformGuidelines }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = agreePlatformGuidelines,
                            onCheckedChange = { agreePlatformGuidelines = it }
                        )
                        Text(
                            text = "Saya menyetujui dan akan mematuhi Panduan Komunitas NFCC",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showGuidelinesDialog = true }) {
                            Text("Lihat")
                        }
                    }

                    if (sg.joinSafety == SuperGroupJoinSafety.REQUEST_TO_JOIN) {
                        OutlinedTextField(
                            value = introNote,
                            onValueChange = { introNote = it.take(200) },
                            label = { Text("Catatan perkenalan (opsional)") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onRequestJoin(introNote) },
                            enabled = canProceed,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kirim Permintaan")
                        }
                    } else {
                        Button(
                            onClick = onJoin,
                            enabled = canProceed,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Gabung")
                        }
                    }
                }
            }
        }
    }

    if (showGuidelinesDialog) {
        NfccGuidelinesDialog(onDismiss = { showGuidelinesDialog = false })
    }
}

@Composable
private fun NfccGuidelinesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Panduan Komunitas NFCC") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("1. Hormati seluruh anggota tanpa pelecehan, ujaran kebencian, atau diskriminasi.")
                Text("2. Dilarang mengirim spam, penipuan, tautan berbahaya, atau konten ilegal.")
                Text("3. Jaga privasi diri sendiri dan orang lain; jangan membagikan data pribadi tanpa izin.")
                Text("4. Ikuti arahan moderator serta aturan khusus masing-masing komunitas.")
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Mengerti") }
        }
    )
}

@Composable
private fun JoinSafetyBadge(
    text: String,
    isHighlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isHighlight) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isHighlight) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ConnectedSegmentRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = selected == value
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(value)
                },
                shapes = shapes,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SuperGroupAvatar(
    shortId: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = shortId.take(3).uppercase().ifBlank { "SG" },
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun JoinByCodeDialog(
    onDismiss: () -> Unit,
    onJoinCode: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung Komunitas") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.take(6) },
                label = { Text("Kode undangan atau Tag komunitas") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoinCode(code) },
                enabled = code.isNotBlank()
            ) {
                Text("Lihat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

// ==================== Creation Wizard ====================

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
private fun SuperGroupCreateWizard(
    currentUid: String,
    currentUsername: String,
    onBack: () -> Unit,
    onCreated: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var category by remember { mutableStateOf(SuperGroupCategory.ORGANIZATION) }
    var joinSafety by remember { mutableStateOf(SuperGroupJoinSafety.ALLOW_ALL) }
    var name by remember { mutableStateOf("") }
    var shortId by remember { mutableStateOf("") }
    var shortIdError by remember { mutableStateOf<String?>(null) }
    var isCheckingShortId by remember { mutableStateOf(false) }
    var roleplayTheme by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    var roles by remember {
        mutableStateOf(
            listOf(
                SuperGroupRole(
                    id = "role_admin",
                    name = "Admin",
                    order = 0,
                    permissions = listOf(
                        PERM_MANAGE_CHANNELS,
                        PERM_MANAGE_ROLES,
                        PERM_KICK_BAN,
                        PERM_INVITE
                    )
                ),
                SuperGroupRole(
                    id = "role_mod",
                    name = "Moderator",
                    order = 1,
                    permissions = listOf(PERM_KICK_BAN, PERM_INVITE)
                )
            )
        )
    }
    var newRoleName by remember { mutableStateOf("") }
    var selectedMembers by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var showMemberPicker by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }

    var rules by remember {
        mutableStateOf(
            listOf(
                SuperGroupRule(
                    id = "rule_1",
                    number = 1,
                    title = "Saling menghormati",
                    detail = "Gunakan bahasa yang sopan dan hargai sesama anggota komunitas."
                )
            )
        )
    }
    var newRuleTitle by remember { mutableStateOf("") }
    var newRuleDetail by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(shortId) {
        val clean = shortId.uppercase()
        if (clean.isEmpty()) {
            shortIdError = null
            isCheckingShortId = false
            return@LaunchedEffect
        }
        isCheckingShortId = true
        FirebaseRepository.rootRef
            .child("superGroupShortIds")
            .child(clean)
            .get()
            .addOnSuccessListener { snap ->
                shortIdError = if (snap.exists()) "Tag komunitas \"$clean\" sudah dipakai" else null
                isCheckingShortId = false
            }
            .addOnFailureListener {
                isCheckingShortId = false
            }
    }

    val canSubmit = name.trim().isNotEmpty() &&
        shortId.length in 1..5 &&
        shortIdError == null &&
        !isCheckingShortId &&
        !isSubmitting

    fun createSuperGroup() {
        if (!canSubmit || currentUid.isBlank()) return
        isSubmitting = true
        submitError = null
        val cleanShortId = shortId.uppercase()
        val sgId = "sg_${FirebaseRepository.generateShortCode(10)}"
        val inviteCode = generateInviteCode4()
        val now = FirebaseRepository.serverNowMs()
        val root = FirebaseRepository.rootRef

        root.child("superGroupShortIds").child(cleanShortId).get()
            .addOnSuccessListener { snap ->
                if (snap.exists()) {
                    shortIdError = "Tag komunitas \"$cleanShortId\" sudah dipakai"
                    isSubmitting = false
                    return@addOnSuccessListener
                }

                val membersMap = mutableMapOf(currentUid to true)
                val memberUsernames = mutableMapOf(currentUid to currentUsername)
                selectedMembers.forEach { m ->
                    membersMap[m.uid] = true
                    memberUsernames[m.uid] = m.username
                }

                val normalizedRoles = roles.mapIndexed { idx, r ->
                    mapOf(
                        "id" to r.id.ifBlank { "role_${idx + 1}" },
                        "name" to r.name,
                        "order" to idx,
                        "permissions" to r.permissions,
                        "colorHex" to r.colorHex
                    )
                }

                val normalizedRules = rules.mapIndexed { idx, rule ->
                    mapOf(
                        "id" to rule.id.ifBlank { "rule_${idx + 1}" },
                        "number" to (idx + 1),
                        "title" to rule.title,
                        "detail" to rule.detail
                    )
                }

                val defaultChannels = listOf(
                    mapOf(
                        "id" to "umum",
                        "name" to "umum",
                        "description" to "Channel diskusi umum",
                        "categoryName" to "Umum",
                        "type" to SuperGroupChannelType.TEXT.name,
                        "allowedRoleIds" to emptyList<String>()
                    )
                )

                val sgPayload = mapOf(
                    "id" to sgId,
                    "name" to name.trim(),
                    "shortId" to cleanShortId,
                    "category" to category.name,
                    "joinSafety" to joinSafety.name,
                    "roleplayTheme" to if (category == SuperGroupCategory.ROLEPLAY) roleplayTheme.trim() else "",
                    "description" to description.trim(),
                    "ownerUid" to currentUid,
                    "inviteCode" to inviteCode,
                    "memberCount" to membersMap.size,
                    "createdAt" to now,
                    "roles" to normalizedRoles,
                    "rules" to normalizedRules,
                    "channels" to defaultChannels,
                    "members" to membersMap,
                    "memberUsernames" to memberUsernames
                )

                val updates = hashMapOf<String, Any>(
                    "superGroups/$sgId" to sgPayload,
                    "superGroupShortIds/$cleanShortId" to sgId,
                    "userSuperGroups/$currentUid/$sgId" to true
                )
                selectedMembers.forEach { m ->
                    updates["userSuperGroups/${m.uid}/$sgId"] = true
                }

                root.updateChildren(updates)
                    .addOnSuccessListener {
                        isSubmitting = false
                        onCreated(sgId)
                    }
                    .addOnFailureListener { e ->
                        isSubmitting = false
                        submitError = "Gagal membuat komunitas: ${e.localizedMessage ?: "terjadi kesalahan"}"
                    }
            }
            .addOnFailureListener { e ->
                isSubmitting = false
                submitError = "Gagal cek Tag komunitas: ${e.localizedMessage ?: "terjadi kesalahan"}"
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Text(
                        text = "Buat Komunitas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    Button(
                        onClick = { createSuperGroup() },
                        enabled = canSubmit,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        if (isSubmitting) {
                            LoadingIndicator(modifier = Modifier.size(18.dp))
                        } else {
                            Text("Buat")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (submitError != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = submitError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Kategori")
                ConnectedSegmentRow(
                    options = SuperGroupCategory.entries.map { it to it.label },
                    selected = category,
                    onSelect = { category = it }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionLabel("Identitas")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nama komunitas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shortId,
                    onValueChange = { input ->
                        shortId = input.filter { it.isLetter() }.take(5).uppercase()
                    },
                    label = { Text("Tag komunitas (maks. 5 huruf, unik)") },
                    singleLine = true,
                    isError = shortIdError != null,
                    supportingText = {
                        when {
                            shortIdError != null -> Text(shortIdError.orEmpty())
                            isCheckingShortId -> Text("Memeriksa ketersediaan...")
                            shortId.isNotEmpty() -> Text("Tersedia · #$shortId")
                            else -> Text("Hanya huruf A-Z, tanpa angka/spasi")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = category == SuperGroupCategory.ROLEPLAY) {
                    OutlinedTextField(
                        value = roleplayTheme,
                        onValueChange = { roleplayTheme = it.take(50) },
                        label = { Text("Tema Roleplay") },
                        placeholder = { Text("Contoh: Cyberpunk, Fantasi, Slice of Life") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Keamanan Bergabung")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SuperGroupJoinSafety.entries.forEach { safety ->
                        FilterChip(
                            selected = joinSafety == safety,
                            onClick = { joinSafety = safety },
                            label = { Text(safety.label) }
                        )
                    }
                }
            }

            Surface(
                onClick = { showAdvancedOptions = !showAdvancedOptions },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Opsi lanjutan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (showAdvancedOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAdvancedOptions) "Tutup opsi lanjutan" else "Buka opsi lanjutan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showAdvancedOptions) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi (mendukung **tebal**)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Peran & Izin (Berurutan)")
                roles.forEachIndexed { index, role ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}. ${role.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = index > 0,
                                    onClick = {
                                        val copy = roles.toMutableList()
                                        val item = copy.removeAt(index)
                                        copy.add(index - 1, item)
                                        roles = copy.mapIndexed { i, r -> r.copy(order = i) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naikkan")
                                }
                                IconButton(
                                    enabled = index < roles.lastIndex,
                                    onClick = {
                                        val copy = roles.toMutableList()
                                        val item = copy.removeAt(index)
                                        copy.add(index + 1, item)
                                        roles = copy.mapIndexed { i, r -> r.copy(order = i) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Turunkan")
                                }
                                IconButton(
                                    onClick = {
                                        roles = roles.filterNot { it.id == role.id }
                                            .mapIndexed { i, r -> r.copy(order = i) }
                                    }
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus peran")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ALL_PERMISSIONS.forEach { (permKey, permLabel) ->
                                    val selected = permKey in role.permissions
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            val updatedPerms = if (selected) {
                                                role.permissions - permKey
                                            } else {
                                                role.permissions + permKey
                                            }
                                            roles = roles.map {
                                                if (it.id == role.id) it.copy(permissions = updatedPerms) else it
                                            }
                                        },
                                        label = { Text(permLabel) }
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newRoleName,
                        onValueChange = { newRoleName = it.take(28) },
                        label = { Text("Nama peran baru") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        enabled = newRoleName.trim().isNotEmpty(),
                        onClick = {
                            val clean = newRoleName.trim()
                            roles = roles + SuperGroupRole(
                                id = "role_${FirebaseRepository.generateShortCode(6)}",
                                name = clean,
                                order = roles.size,
                                permissions = emptyList()
                            )
                            newRoleName = ""
                        }
                    ) {
                        Text("Tambah")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel("Anggota Awal (${selectedMembers.size})")
                    TextButton(onClick = { showMemberPicker = true }) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih")
                    }
                }
                if (selectedMembers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedMembers.forEach { member ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    selectedMembers = selectedMembers.filterNot { it.uid == member.uid }
                                },
                                label = { Text("@${member.username}") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Hapus",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Poin Aturan (${rules.size})")
                rules.forEachIndexed { index, rule ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (rule.detail.isNotBlank()) {
                                    Text(
                                        text = rule.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    rules = rules.filterNot { it.id == rule.id }
                                        .mapIndexed { i, r -> r.copy(number = i + 1) }
                                }
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Hapus aturan")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newRuleTitle,
                    onValueChange = { newRuleTitle = it.take(80) },
                    label = { Text("Judul aturan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newRuleDetail,
                    onValueChange = { newRuleDetail = it.take(240) },
                    label = { Text("Detail aturan (opsional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    enabled = newRuleTitle.trim().isNotEmpty(),
                    onClick = {
                        rules = rules + SuperGroupRule(
                            id = "rule_${FirebaseRepository.generateShortCode(6)}",
                            number = rules.size + 1,
                            title = newRuleTitle.trim(),
                            detail = newRuleDetail.trim()
                        )
                        newRuleTitle = ""
                        newRuleDetail = ""
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Poin Aturan")
                }
            }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showMemberPicker) {
        SuperGroupMemberPickerDialog(
            currentUid = currentUid,
            excludeUids = selectedMembers.map { it.uid }.toSet(),
            onDismiss = { showMemberPicker = false },
            onSelect = { user ->
                selectedMembers = selectedMembers + user
                showMemberPicker = false
            }
        )
    }
}

// ==================== Discord-Style Workspace ====================

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
private fun SuperGroupWorkspaceScreen(
    data: SuperGroupFullData,
    currentUid: String,
    currentUsername: String,
    onBack: () -> Unit,
    onCopy: (String, String) -> Unit
) {
    val sg = data.group
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val isOwner = sg.ownerUid == currentUid
    val myRoleIds = data.memberRoles[currentUid].orEmpty()
    val myTopOrder = remember(sg, data.memberRoles, currentUid) {
        memberTopOrder(currentUid, sg, data.memberRoles)
    }
    val myPermissions = remember(sg.roles, myRoleIds, isOwner) {
        if (isOwner) {
            ALL_PERMISSIONS.map { it.first }.toSet()
        } else {
            sg.roles.filter { it.id in myRoleIds }.flatMap { it.permissions }.toSet()
        }
    }
    val canManageChannels = PERM_MANAGE_CHANNELS in myPermissions
    val canManageRoles = PERM_MANAGE_ROLES in myPermissions
    val canKickBan = PERM_KICK_BAN in myPermissions
    val canInvite = PERM_INVITE in myPermissions
    val isAdminOrOwner = isOwner || canManageChannels || canManageRoles || canKickBan

    val accessibleChannels = remember(sg.channels, myRoleIds, isAdminOrOwner) {
        sg.channels.ifEmpty { listOf(SuperGroupChannel()) }.filter { ch ->
            when (ch.type) {
                SuperGroupChannelType.PRIVATE ->
                    isAdminOrOwner || ch.allowedRoleIds.any { it in myRoleIds }
                else -> true
            }
        }
    }

    var workspaceView by remember { mutableStateOf(WorkspaceView.CHAT) }
    var activeChannelId by remember(sg.id) {
        mutableStateOf(
            accessibleChannels.firstOrNull { it.id.equals("umum", ignoreCase = true) }?.id
                ?: accessibleChannels.firstOrNull()?.id
                ?: "umum"
        )
    }
    val activeChannel = remember(accessibleChannels, activeChannelId) {
        accessibleChannels.firstOrNull { it.id == activeChannelId }
            ?: accessibleChannels.firstOrNull()
            ?: SuperGroupChannel()
    }

    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }
    val groupedChannels = remember(accessibleChannels) {
        accessibleChannels.groupBy { it.categoryName.ifBlank { "Umum" } }
    }

    var showAddChannelDialog by remember { mutableStateOf(false) }
    var showInviteMemberDialog by remember { mutableStateOf(false) }
    var showAddRoleDialog by remember { mutableStateOf(false) }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var roleTargetMember by remember { mutableStateOf<SuperGroupMember?>(null) }
    var moderationTargetMember by remember { mutableStateOf<SuperGroupMember?>(null) }

    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val membersList = remember(data.members, data.memberUsernames, data.memberRoles, sg.ownerUid, userProfiles) {
        data.members.keys.map { mUid ->
            SuperGroupMember(
                uid = mUid,
                username = userProfiles[mUid]?.username?.takeIf { it.isNotBlank() }
                    ?: data.memberUsernames[mUid].orEmpty().ifBlank { mUid.take(8) },
                roleIds = data.memberRoles[mUid].orEmpty()
            )
        }.sortedWith(
            compareBy<SuperGroupMember> { memberTopOrder(it.uid, sg, data.memberRoles) }
                .thenBy { it.username.lowercase() }
        )
    }

    BackHandler {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            workspaceView != WorkspaceView.CHAT -> workspaceView = WorkspaceView.CHAT
            else -> onBack()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Drawer header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke Komunitas"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sg.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${sg.shortId} · ${sg.joinSafety.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (canManageChannels) {
                            IconButton(onClick = { showAddChannelDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah channel")
                            }
                        }
                    }

                    HorizontalDivider()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Collapsible categories & channels
                        groupedChannels.forEach { (categoryName, channelsInCategory) ->
                            val isExpanded = expandedCategories[categoryName] ?: true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { expandedCategories[categoryName] = !isExpanded }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = categoryName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    channelsInCategory.forEach { ch ->
                                        val isSelected = workspaceView == WorkspaceView.CHAT && activeChannel.id == ch.id
                                        val icon = when (ch.type) {
                                            SuperGroupChannelType.TEXT -> Icons.Rounded.Tag
                                            SuperGroupChannelType.ANNOUNCEMENT -> Icons.Rounded.Campaign
                                            SuperGroupChannelType.PRIVATE -> Icons.Rounded.Lock
                                        }
                                        NavigationDrawerItem(
                                            selected = isSelected,
                                            onClick = {
                                                activeChannelId = ch.id
                                                workspaceView = WorkspaceView.CHAT
                                                scope.launch { drawerState.close() }
                                            },
                                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                            label = {
                                                Text(
                                                    text = ch.name,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.height(44.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        NavigationDrawerItem(
                            selected = workspaceView == WorkspaceView.MEMBERS,
                            onClick = {
                                workspaceView = WorkspaceView.MEMBERS
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Outlined.Groups, contentDescription = null) },
                            label = { Text("Anggota") },
                            badge = { Text("${membersList.size}") },
                            modifier = Modifier.height(46.dp)
                        )

                        NavigationDrawerItem(
                            selected = workspaceView == WorkspaceView.RULES,
                            onClick = {
                                workspaceView = WorkspaceView.RULES
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Outlined.Gavel, contentDescription = null) },
                            label = { Text("Aturan") },
                            badge = { Text("${sg.rules.size}") },
                            modifier = Modifier.height(46.dp)
                        )

                        if (isAdminOrOwner) {
                            NavigationDrawerItem(
                                selected = workspaceView == WorkspaceView.SETTINGS,
                                onClick = {
                                    workspaceView = WorkspaceView.SETTINGS
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                label = { Text("Pengaturan") },
                                badge = if (data.joinRequests.isNotEmpty()) {
                                    { Badge { Text("${data.joinRequests.size}") } }
                                } else null,
                                modifier = Modifier.height(46.dp)
                            )
                        }
                    }
                }
            }
        }
    ) {
        when (workspaceView) {
            WorkspaceView.CHAT -> {
                ChatThreadScreen(
                    chat = Chat(
                        chatId = "${sg.id}_${activeChannel.id}",
                        sender = "#${activeChannel.name}",
                        isGroup = true,
                        groupName = "${sg.shortId} · #${activeChannel.name}",
                        groupDescription = activeChannel.description.ifBlank { sg.description },
                        groupInviteCode = sg.inviteCode
                    ),
                    onBack = { scope.launch { drawerState.open() } },
                    onSystemBack = {
                        if (drawerState.isOpen) scope.launch { drawerState.close() } else onBack()
                    },
                    onOpenContactInfo = { workspaceView = WorkspaceView.MEMBERS },
                    onOpenGroupDetails = { workspaceView = WorkspaceView.RULES },
                    customMessagesRefPath = "superGroupMessages/${sg.id}/${activeChannel.id}",
                    isReadOnly = (activeChannel.type == SuperGroupChannelType.ANNOUNCEMENT && !isAdminOrOwner),
                    navigationIcon = Icons.Rounded.Menu,
                    detailsActionIcon = Icons.Outlined.Gavel,
                    detailsActionDescription = "Aturan"
                )
            }

            WorkspaceView.MEMBERS -> {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                                }
                            },
                            title = { Text("Anggota · ${sg.shortId}", fontWeight = FontWeight.Bold) },
                            actions = {
                                if (canInvite) {
                                    IconButton(onClick = { showInviteMemberDialog = true }) {
                                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Undang")
                                    }
                                }
                            }
                        )
                    }
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                    ) {
                        itemsIndexed(membersList, key = { _, m -> m.uid }) { index, member ->
                            val targetTopOrder = memberTopOrder(member.uid, sg, data.memberRoles)
                            val memberIsOwner = member.uid == sg.ownerUid
                            val canActOnTarget = myTopOrder < targetTopOrder && member.uid != currentUid
                            val roleNames = sg.roles
                                .filter { it.id in member.roleIds }
                                .sortedBy { it.order }
                                .map { it.name }
                            val roleSummary = when {
                                memberIsOwner && roleNames.isNotEmpty() ->
                                    "Pemilik · ${roleNames.joinToString(", ")}"
                                memberIsOwner -> "Pemilik"
                                roleNames.isNotEmpty() -> roleNames.joinToString(", ")
                                else -> "Anggota"
                            }

                            val memberAvatarUrl = userProfiles[member.uid]?.let { p ->
                                p.avatarThumbUrl?.takeIf { it.isNotBlank() }
                                    ?: p.avatarUrl?.takeIf { it.isNotBlank() }
                            }

                            SegmentedListItem(
                                onClick = {
                                    if (canManageRoles && canActOnTarget) {
                                        roleTargetMember = member
                                    }
                                },
                                shapes = ListItemDefaults.segmentedShapes(index, membersList.size),
                                colors = segColors,
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = singleInitialFor(member.username),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (!memberAvatarUrl.isNullOrBlank()) {
                                            NetworkAvatarImage(
                                                url = memberAvatarUrl,
                                                contentDescription = member.username,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                            )
                                        }
                                    }
                                },
                                supportingContent = { Text(roleSummary) },
                                trailingContent = {
                                    Row {
                                        if (canManageRoles && canActOnTarget) {
                                            IconButton(onClick = { roleTargetMember = member }) {
                                                Icon(
                                                    Icons.Outlined.AdminPanelSettings,
                                                    contentDescription = "Atur peran"
                                                )
                                            }
                                        }
                                        if (canKickBan && canActOnTarget) {
                                            IconButton(onClick = { moderationTargetMember = member }) {
                                                Icon(
                                                    Icons.Outlined.Gavel,
                                                    contentDescription = "Kick / Ban",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                },
                                content = {
                                    Text(
                                        text = "@${member.username}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            )
                        }
                    }
                }
            }

            WorkspaceView.RULES -> {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                val sortedRules = sg.rules.sortedBy { it.number }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                                }
                            },
                            title = { Text("Aturan · ${sg.shortId}", fontWeight = FontWeight.Bold) },
                            actions = {
                                if (isOwner) {
                                    IconButton(onClick = { showAddRuleDialog = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Tambah aturan")
                                    }
                                }
                            }
                        )
                    }
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (sg.description.isNotBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Tentang",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = renderBoldMarkdown(sg.description),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }

                        if (sortedRules.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Belum ada poin aturan.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                                    sortedRules.forEachIndexed { index, rule ->
                                        SegmentedListItem(
                                            onClick = {},
                                            shapes = ListItemDefaults.segmentedShapes(index, sortedRules.size),
                                            colors = segColors,
                                            leadingContent = {
                                                Text(
                                                    text = "${index + 1}.",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            supportingContent = if (rule.detail.isNotBlank()) {
                                                { Text(rule.detail) }
                                            } else null,
                                            content = {
                                                Text(rule.title, fontWeight = FontWeight.SemiBold)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            WorkspaceView.SETTINGS -> {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                val sortedRoles = sg.roles.sortedBy { it.order }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                                }
                            },
                            title = { Text("Pengaturan", fontWeight = FontWeight.Bold) }
                        )
                    }
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Invite code card
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Kode Undangan",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = sg.inviteCode.ifBlank { "-" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { onCopy("Kode undangan", sg.inviteCode) }) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Salin kode")
                                        }
                                        if (canInvite) {
                                            FilledTonalButton(onClick = { showInviteMemberDialog = true }) {
                                                Text("Undang")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Join Safety switcher
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionLabel("Keamanan Bergabung")
                                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                                    SuperGroupJoinSafety.entries.forEachIndexed { index, safety ->
                                        val selected = sg.joinSafety == safety
                                        SegmentedListItem(
                                            onClick = {
                                                FirebaseRepository.rootRef
                                                    .child("superGroups")
                                                    .child(sg.id)
                                                    .child("joinSafety")
                                                    .setValue(safety.name)
                                            },
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index,
                                                SuperGroupJoinSafety.entries.size
                                            ),
                                            colors = segColors,
                                            trailingContent = if (selected) {
                                                {
                                                    Icon(
                                                        Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            } else null,
                                            content = {
                                                Text(
                                                    text = safety.label,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Pending Join Requests queue
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionLabel("Permintaan Bergabung (${data.joinRequests.size})")
                                if (data.joinRequests.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Tidak ada permintaan yang menunggu.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                                        data.joinRequests.forEachIndexed { index, req ->
                                            val reqProfile = userProfiles[req.uid]
                                            val reqUsername = reqProfile?.username?.takeIf { it.isNotBlank() } ?: req.username
                                            val reqAvatarUrl = reqProfile?.let { p ->
                                                p.avatarThumbUrl?.takeIf { it.isNotBlank() }
                                                    ?: p.avatarUrl?.takeIf { it.isNotBlank() }
                                            }
                                            SegmentedListItem(
                                                onClick = {},
                                                shapes = ListItemDefaults.segmentedShapes(index, data.joinRequests.size),
                                                colors = segColors,
                                                leadingContent = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = singleInitialFor(reqUsername),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (!reqAvatarUrl.isNullOrBlank()) {
                                                            NetworkAvatarImage(
                                                                url = reqAvatarUrl,
                                                                contentDescription = reqUsername,
                                                                modifier = Modifier
                                                                    .size(36.dp)
                                                                    .clip(CircleShape)
                                                            )
                                                        }
                                                    }
                                                },
                                                supportingContent = if (req.note.isNotBlank()) {
                                                    { Text(req.note) }
                                                } else null,
                                                trailingContent = {
                                                    Row {
                                                        IconButton(
                                                            onClick = {
                                                                val updates = hashMapOf<String, Any?>(
                                                                    "superGroups/${sg.id}/members/${req.uid}" to true,
                                                                    "superGroups/${sg.id}/memberUsernames/${req.uid}" to reqUsername,
                                                                    "superGroups/${sg.id}/memberCount" to (data.members.size + 1),
                                                                    "superGroups/${sg.id}/joinRequests/${req.uid}" to null,
                                                                    "userSuperGroups/${req.uid}/${sg.id}" to true
                                                                )
                                                                FirebaseRepository.rootRef.updateChildren(updates)
                                                            }
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.Check,
                                                                contentDescription = "Setujui",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                FirebaseRepository.rootRef
                                                                    .child("superGroups")
                                                                    .child(sg.id)
                                                                    .child("joinRequests")
                                                                    .child(req.uid)
                                                                    .removeValue()
                                                            }
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.Close,
                                                                contentDescription = "Tolak",
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                },
                                                content = {
                                                    Text(
                                                        text = "@$reqUsername",
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Role Manager
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionLabel("Manajer Peran (${sortedRoles.size})")
                                    if (canManageRoles) {
                                        TextButton(onClick = { showAddRoleDialog = true }) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Tambah")
                                        }
                                    }
                                }
                                if (sortedRoles.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                                        sortedRoles.forEachIndexed { index, role ->
                                            val canDeleteRole = canManageRoles && myTopOrder < role.order
                                            SegmentedListItem(
                                                onClick = {},
                                                shapes = ListItemDefaults.segmentedShapes(index, sortedRoles.size),
                                                colors = segColors,
                                                leadingContent = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (role.colorHex != 0L) Color(role.colorHex)
                                                                else MaterialTheme.colorScheme.primary
                                                            )
                                                    )
                                                },
                                                supportingContent = {
                                                    val permNames = role.permissions.mapNotNull { key ->
                                                        ALL_PERMISSIONS.firstOrNull { it.first == key }?.second
                                                    }
                                                    Text(
                                                        text = if (permNames.isEmpty()) "Tanpa izin khusus"
                                                        else permNames.joinToString(" · ")
                                                    )
                                                },
                                                trailingContent = if (canDeleteRole) {
                                                    {
                                                        IconButton(
                                                            onClick = {
                                                                val next = sortedRoles
                                                                    .filterNot { it.id == role.id }
                                                                    .mapIndexed { i, r ->
                                                                        mapOf(
                                                                            "id" to r.id,
                                                                            "name" to r.name,
                                                                            "order" to i,
                                                                            "permissions" to r.permissions,
                                                                            "colorHex" to r.colorHex
                                                                        )
                                                                    }
                                                                FirebaseRepository.rootRef
                                                                    .child("superGroups")
                                                                    .child(sg.id)
                                                                    .child("roles")
                                                                    .setValue(next)
                                                            }
                                                        ) {
                                                            Icon(
                                                                Icons.Outlined.Delete,
                                                                contentDescription = "Hapus peran"
                                                            )
                                                        }
                                                    }
                                                } else null,
                                                content = {
                                                    Text(
                                                        text = "${index + 1}. ${role.name}",
                                                        fontWeight = FontWeight.SemiBold
                                                    )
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
        }
    }

    if (showAddChannelDialog) {
        AddChannelDialog(
            roles = sg.roles.sortedBy { it.order },
            onDismiss = { showAddChannelDialog = false },
            onAdd = { chName, chDesc, chCategory, chType, allowedRoles ->
                val slug = chName.trim().lowercase()
                    .replace(Regex("[^a-z0-9-]"), "-")
                    .replace(Regex("-+"), "-")
                    .trim('-')
                    .ifBlank { "channel-${sg.channels.size + 1}" }
                val updated = sg.channels + SuperGroupChannel(
                    id = slug,
                    name = slug,
                    description = chDesc.trim(),
                    categoryName = chCategory.trim().ifBlank { "Umum" },
                    type = chType,
                    allowedRoleIds = if (chType == SuperGroupChannelType.PRIVATE) allowedRoles else emptyList()
                )
                FirebaseRepository.rootRef
                    .child("superGroups")
                    .child(sg.id)
                    .child("channels")
                    .setValue(
                        updated.map {
                            mapOf(
                                "id" to it.id,
                                "name" to it.name,
                                "description" to it.description,
                                "categoryName" to it.categoryName,
                                "type" to it.type.name,
                                "allowedRoleIds" to it.allowedRoleIds
                            )
                        }
                    )
                showAddChannelDialog = false
            }
        )
    }

    if (showInviteMemberDialog) {
        SuperGroupMemberPickerDialog(
            currentUid = currentUid,
            excludeUids = data.members.keys + data.bannedUids,
            onDismiss = { showInviteMemberDialog = false },
            onSelect = { user ->
                val updates = hashMapOf<String, Any>(
                    "superGroups/${sg.id}/members/${user.uid}" to true,
                    "superGroups/${sg.id}/memberUsernames/${user.uid}" to user.username,
                    "superGroups/${sg.id}/memberCount" to (data.members.size + 1),
                    "userSuperGroups/${user.uid}/${sg.id}" to true
                )
                FirebaseRepository.rootRef.updateChildren(updates)
                showInviteMemberDialog = false
            }
        )
    }

    if (showAddRoleDialog) {
        AddRoleDialog(
            onDismiss = { showAddRoleDialog = false },
            onAdd = { roleName, perms ->
                val next = sg.roles + SuperGroupRole(
                    id = "role_${FirebaseRepository.generateShortCode(6)}",
                    name = roleName.trim(),
                    order = sg.roles.size,
                    permissions = perms
                )
                FirebaseRepository.rootRef
                    .child("superGroups")
                    .child(sg.id)
                    .child("roles")
                    .setValue(
                        next.mapIndexed { i, r ->
                            mapOf(
                                "id" to r.id,
                                "name" to r.name,
                                "order" to i,
                                "permissions" to r.permissions,
                                "colorHex" to r.colorHex
                            )
                        }
                    )
                showAddRoleDialog = false
            }
        )
    }

    if (showAddRuleDialog) {
        AddRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onAdd = { title, detail ->
                val next = sg.rules + SuperGroupRule(
                    id = "rule_${FirebaseRepository.generateShortCode(6)}",
                    number = sg.rules.size + 1,
                    title = title.trim(),
                    detail = detail.trim()
                )
                FirebaseRepository.rootRef
                    .child("superGroups")
                    .child(sg.id)
                    .child("rules")
                    .setValue(
                        next.mapIndexed { i, r ->
                            mapOf(
                                "id" to r.id,
                                "number" to (i + 1),
                                "title" to r.title,
                                "detail" to r.detail
                            )
                        }
                    )
                showAddRuleDialog = false
            }
        )
    }

    roleTargetMember?.let { target ->
        val assignableRoles = sg.roles
            .sortedBy { it.order }
            .filter { myTopOrder < it.order }
        AssignMemberRolesDialog(
            member = target,
            roles = assignableRoles,
            onDismiss = { roleTargetMember = null },
            onSave = { selectedRoleIds ->
                val preservedHigherRoles = target.roleIds.filter { rId ->
                    val roleOrder = sg.roles.firstOrNull { it.id == rId }?.order ?: Int.MAX_VALUE
                    roleOrder <= myTopOrder
                }
                val finalIds = (selectedRoleIds + preservedHigherRoles).toSet()
                val ref = FirebaseRepository.rootRef
                    .child("superGroups")
                    .child(sg.id)
                    .child("memberRoles")
                    .child(target.uid)
                if (finalIds.isEmpty()) {
                    ref.removeValue()
                } else {
                    ref.setValue(finalIds.associateWith { true })
                }
                roleTargetMember = null
            }
        )
    }

    moderationTargetMember?.let { target ->
        KickBanDialog(
            target = target,
            rules = sg.rules.sortedBy { it.number },
            onDismiss = { moderationTargetMember = null },
            onConfirm = { isBan, selectedRuleIds, reason ->
                val now = FirebaseRepository.serverNowMs()
                val logId = "mod_${FirebaseRepository.generateShortCode(8)}"
                val ruleNumbers = sg.rules
                    .filter { it.id in selectedRuleIds }
                    .map { it.number }

                val updates = hashMapOf<String, Any?>(
                    "superGroups/${sg.id}/members/${target.uid}" to null,
                    "superGroups/${sg.id}/memberUsernames/${target.uid}" to null,
                    "superGroups/${sg.id}/memberRoles/${target.uid}" to null,
                    "superGroups/${sg.id}/memberCount" to (data.members.size - 1).coerceAtLeast(1),
                    "userSuperGroups/${target.uid}/${sg.id}" to null,
                    "superGroups/${sg.id}/moderationLogs/$logId" to mapOf(
                        "action" to if (isBan) "BAN" else "KICK",
                        "targetUid" to target.uid,
                        "targetUsername" to target.username,
                        "actorUid" to currentUid,
                        "actorUsername" to currentUsername,
                        "reason" to reason.trim(),
                        "ruleIds" to selectedRuleIds.toList(),
                        "ruleNumbers" to ruleNumbers,
                        "timestamp" to now
                    )
                )
                if (isBan) {
                    updates["superGroups/${sg.id}/bans/${target.uid}"] = mapOf(
                        "targetUid" to target.uid,
                        "targetUsername" to target.username,
                        "bannedBy" to currentUid,
                        "reason" to reason.trim(),
                        "ruleIds" to selectedRuleIds.toList(),
                        "ruleNumbers" to ruleNumbers,
                        "timestamp" to now
                    )
                }
                FirebaseRepository.rootRef.updateChildren(updates)
                moderationTargetMember = null
            }
        )
    }
}

// ==================== Dialogs ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddChannelDialog(
    roles: List<SuperGroupRole>,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, SuperGroupChannelType, List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var categoryName by remember { mutableStateOf("Umum") }
    var type by remember { mutableStateOf(SuperGroupChannelType.TEXT) }
    var allowedRoleIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Channel") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Nama channel") },
                    prefix = { Text("# ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it.take(24) },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(120) },
                    label = { Text("Deskripsi (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SuperGroupChannelType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                if (type == SuperGroupChannelType.PRIVATE && roles.isNotEmpty()) {
                    Text(
                        text = "Peran yang diizinkan:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        roles.forEach { role ->
                            val selected = role.id in allowedRoleIds
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    allowedRoleIds = if (selected) {
                                        allowedRoleIds - role.id
                                    } else {
                                        allowedRoleIds + role.id
                                    }
                                },
                                label = { Text(role.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onAdd(name, description, categoryName, type, allowedRoleIds.toList()) }
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRoleDialog(
    onDismiss: () -> Unit,
    onAdd: (String, List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var perms by remember { mutableStateOf<Set<String>>(emptySet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Peran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(28) },
                    label = { Text("Nama peran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ALL_PERMISSIONS.forEach { (key, label) ->
                        val selected = key in perms
                        FilterChip(
                            selected = selected,
                            onClick = {
                                perms = if (selected) perms - key else perms + key
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onAdd(name, perms.toList()) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AddRuleDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Poin Aturan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Judul aturan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it.take(240) },
                    label = { Text("Detail (opsional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotEmpty(),
                onClick = { onAdd(title, detail) }
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AssignMemberRolesDialog(
    member: SuperGroupMember,
    roles: List<SuperGroupRole>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var selectedIds by remember(member) {
        mutableStateOf(member.roleIds.intersect(roles.map { it.id }.toSet()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Peran @${member.username}") },
        text = {
            if (roles.isEmpty()) {
                Text("Tidak ada peran di bawah peringkatmu yang dapat ditetapkan.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    roles.forEach { role ->
                        val checked = role.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedIds = if (checked) selectedIds - role.id else selectedIds + role.id
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + role.id else selectedIds - role.id
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(role.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedIds) }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun KickBanDialog(
    target: SuperGroupMember,
    rules: List<SuperGroupRule>,
    onDismiss: () -> Unit,
    onConfirm: (isBan: Boolean, ruleIds: Set<String>, reason: String) -> Unit
) {
    var isBan by remember { mutableStateOf(false) }
    var selectedRuleIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reason by remember { mutableStateOf("") }

    val canSubmit = selectedRuleIds.isNotEmpty() && reason.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Moderasi @${target.username}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConnectedSegmentRow(
                    options = listOf(false to "Kick", true to "Ban"),
                    selected = isBan,
                    onSelect = { isBan = it }
                )

                Text(
                    text = "Pilih minimal 1 poin aturan yang dilanggar:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                if (rules.isEmpty()) {
                    Text(
                        text = "Tambahkan poin aturan terlebih dahulu sebelum melakukan Kick/Ban.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rules.forEachIndexed { index, rule ->
                            val checked = rule.id in selectedRuleIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedRuleIds = if (checked) {
                                            selectedRuleIds - rule.id
                                        } else {
                                            selectedRuleIds + rule.id
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedRuleIds = if (isChecked) {
                                            selectedRuleIds + rule.id
                                        } else {
                                            selectedRuleIds - rule.id
                                        }
                                    }
                                )
                                Text(
                                    text = "${index + 1}. ${rule.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Alasan") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                onClick = { onConfirm(isBan, selectedRuleIds, reason) }
            ) {
                Text(if (isBan) "Ban" else "Kick")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SuperGroupMemberPickerDialog(
    currentUid: String,
    excludeUids: Set<String>,
    onDismiss: () -> Unit,
    onSelect: (DirectoryUser) -> Unit
) {
    var users by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        FirebaseRepository.rootRef.child("registeredUsers").get()
            .addOnSuccessListener { snap ->
                users = parseDirectoryUsers(snap, currentUid, excludeUids)
                isLoading = false
            }
            .addOnFailureListener {
                isLoading = false
            }
    }

    val filtered = remember(users, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Anggota") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cari pengguna") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator()
                        }
                    }
                    filtered.isEmpty() -> {
                        Text(
                            text = "Tidak ada pengguna yang cocok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filtered, key = { it.uid }) { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelect(user) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = singleInitialFor(user.username),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${user.username}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (user.displayName != user.username) {
                                            Text(
                                                text = user.displayName,
                                                style = MaterialTheme.typography.bodySmall,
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
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}

// ==================== Firebase Parsing ====================

private fun parseSuperGroupFull(snapshot: DataSnapshot): SuperGroupFullData? {
    val id = snapshot.child("id").getValue(String::class.java)?.takeIf { it.isNotBlank() }
        ?: snapshot.key?.takeIf { it.isNotBlank() }
        ?: return null
    val name = snapshot.child("name").getValue(String::class.java)?.trim().orEmpty()
    if (name.isBlank()) return null

    val shortId = snapshot.child("shortId").getValue(String::class.java)?.trim()?.uppercase().orEmpty()
    val rawCat = snapshot.child("category").getValue(String::class.java)?.trim().orEmpty()
    val category = runCatching { SuperGroupCategory.valueOf(rawCat) }
        .getOrDefault(SuperGroupCategory.ORGANIZATION)
    val rawSafety = snapshot.child("joinSafety").getValue(String::class.java)?.trim().orEmpty()
    val joinSafety = runCatching { SuperGroupJoinSafety.valueOf(rawSafety) }
        .getOrDefault(SuperGroupJoinSafety.ALLOW_ALL)
    val roleplayTheme = snapshot.child("roleplayTheme").getValue(String::class.java)?.trim().orEmpty()
    val description = snapshot.child("description").getValue(String::class.java)?.trim().orEmpty()
    val ownerUid = snapshot.child("ownerUid").getValue(String::class.java)?.trim().orEmpty()
    val inviteCode = snapshot.child("inviteCode").getValue(String::class.java)?.trim().orEmpty()
    val memberCount = snapshot.child("memberCount").getValue(Long::class.java)?.toInt() ?: 1

    val roles = snapshot.child("roles").children.mapIndexedNotNull { idx, child ->
        val rName = child.child("name").getValue(String::class.java)?.trim().orEmpty()
        if (rName.isBlank()) return@mapIndexedNotNull null
        val rId = child.child("id").getValue(String::class.java)?.trim().orEmpty()
            .ifBlank { child.key.orEmpty().ifBlank { "role_${idx + 1}" } }
        val rOrder = child.child("order").getValue(Long::class.java)?.toInt() ?: idx
        val perms = child.child("permissions").children.mapNotNull {
            it.getValue(String::class.java)?.trim()?.takeIf { p -> p.isNotEmpty() }
        }
        val colorHex = child.child("colorHex").getValue(Long::class.java) ?: 0L
        SuperGroupRole(id = rId, name = rName, order = rOrder, permissions = perms, colorHex = colorHex)
    }.sortedBy { it.order }

    val rules = snapshot.child("rules").children.mapIndexedNotNull { idx, child ->
        val title = child.child("title").getValue(String::class.java)?.trim().orEmpty()
        if (title.isBlank()) return@mapIndexedNotNull null
        val ruleId = child.child("id").getValue(String::class.java)?.trim().orEmpty()
            .ifBlank { child.key.orEmpty().ifBlank { "rule_${idx + 1}" } }
        val number = child.child("number").getValue(Long::class.java)?.toInt() ?: (idx + 1)
        val detail = child.child("detail").getValue(String::class.java)?.trim().orEmpty()
        SuperGroupRule(id = ruleId, number = number, title = title, detail = detail)
    }.sortedBy { it.number }

    val channels = snapshot.child("channels").children.mapNotNull { child ->
        val cName = child.child("name").getValue(String::class.java)?.trim().orEmpty()
        if (cName.isBlank()) return@mapNotNull null
        val cId = child.child("id").getValue(String::class.java)?.trim().orEmpty()
            .ifBlank { cName.lowercase() }
        val cDesc = child.child("description").getValue(String::class.java)?.trim().orEmpty()
        val cCategory = child.child("categoryName").getValue(String::class.java)?.trim()
            .orEmpty().ifBlank { "Umum" }
        val rawType = child.child("type").getValue(String::class.java)?.trim().orEmpty()
        val cType = runCatching { SuperGroupChannelType.valueOf(rawType) }
            .getOrDefault(SuperGroupChannelType.TEXT)
        val allowedRoles = child.child("allowedRoleIds").children.mapNotNull {
            it.getValue(String::class.java)?.trim()?.takeIf { r -> r.isNotEmpty() }
        }
        SuperGroupChannel(
            id = cId,
            name = cName,
            description = cDesc,
            categoryName = cCategory,
            type = cType,
            allowedRoleIds = allowedRoles
        )
    }.ifEmpty { listOf(SuperGroupChannel()) }

    val members = snapshot.child("members").children.mapNotNull { child ->
        val mUid = child.key ?: return@mapNotNull null
        val isActive = child.getValue(Boolean::class.java) ?: true
        if (isActive) mUid to true else null
    }.toMap()

    val memberUsernames = snapshot.child("memberUsernames").children.mapNotNull { child ->
        val mUid = child.key ?: return@mapNotNull null
        val mName = child.getValue(String::class.java)?.trim().orEmpty()
        if (mName.isNotBlank()) mUid to mName else null
    }.toMap()

    val memberRoles = snapshot.child("memberRoles").children.mapNotNull { child ->
        val mUid = child.key ?: return@mapNotNull null
        val rIds = child.children.mapNotNull { roleChild ->
            if (roleChild.getValue(Boolean::class.java) != false) roleChild.key else null
        }.toSet()
        if (rIds.isNotEmpty()) mUid to rIds else null
    }.toMap()

    val bannedUids = snapshot.child("bans").children.mapNotNull { it.key }.toSet()

    val joinRequests = snapshot.child("joinRequests").children.mapNotNull { child ->
        val reqUid = child.child("uid").getValue(String::class.java)?.takeIf { it.isNotBlank() }
            ?: child.key?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val reqUsername = child.child("username").getValue(String::class.java)?.trim().orEmpty()
            .ifBlank { reqUid.take(8) }
        val note = child.child("note").getValue(String::class.java)?.trim().orEmpty()
        val ts = child.child("timestamp").getValue(Long::class.java) ?: 0L
        SuperGroupJoinRequest(uid = reqUid, username = reqUsername, note = note, timestamp = ts)
    }.sortedByDescending { it.timestamp }

    return SuperGroupFullData(
        group = SuperGroup(
            id = id,
            name = name,
            shortId = shortId,
            category = category,
            roleplayTheme = roleplayTheme,
            description = description,
            ownerUid = ownerUid,
            inviteCode = inviteCode,
            memberCount = memberCount,
            roles = roles,
            rules = rules,
            channels = channels,
            joinSafety = joinSafety
        ),
        members = members,
        memberUsernames = memberUsernames,
        memberRoles = memberRoles,
        bannedUids = bannedUids,
        joinRequests = joinRequests
    )
}
