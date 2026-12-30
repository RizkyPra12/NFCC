package com.heimdall.nfcc.ui.screens.chats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.model.Chat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    currentUid: String,
    currentUsername: String,
    onBack: () -> Unit,
    onGroupCreated: (Chat) -> Unit
) {
    val cleanMe = currentUsername.trim().removePrefix("@").ifBlank { "user" }

    var groupName by remember { mutableStateOf("") }
    var groupDescription by remember { mutableStateOf("") }
    var descTab by remember { mutableStateOf(0) } // 0 = Tulis, 1 = Pratinjau
    var selectedMembers by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var showMemberPicker by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }

    val canCreate = groupName.trim().isNotEmpty() && selectedMembers.isNotEmpty() && !isCreating
    val totalMembers = 1 + selectedMembers.size

    fun createGroup() {
        if (!canCreate || currentUid.isBlank()) return
        isCreating = true
        val cleanName = groupName.trim()
        val cleanDesc = groupDescription.trim()
        val inviteCode = generateInviteCode4()
        val groupId = "grp_${FirebaseRepository.generateShortCode(10)}"
        val now = FirebaseRepository.serverNowMs()
        val root = FirebaseRepository.rootRef

        val membersMap = mutableMapOf<String, Boolean>(currentUid to true)
        val memberUsernamesMap = mutableMapOf<String, String>(currentUid to cleanMe)
        val rolesMap = mutableMapOf<String, String>(currentUid to "OWNER")
        selectedMembers.forEach { member ->
            membersMap[member.uid] = true
            memberUsernamesMap[member.uid] = member.username
            rolesMap[member.uid] = "MEMBER"
        }

        val summary = mapOf(
            "chatId" to groupId,
            "sender" to cleanName,
            "message" to "Grup dibuat",
            "timestamp" to now,
            "selfChat" to false,
            "isSelfChat" to false,
            "recipientUid" to "",
            "recipientUsername" to "",
            "lastSenderUid" to currentUid,
            "online" to false,
            "isOnline" to false,
            "group" to true,
            "isGroup" to true,
            "groupName" to cleanName,
            "groupDescription" to cleanDesc,
            "groupInviteCode" to inviteCode
        )

        root.child("groupChats").child(groupId).updateChildren(
            mapOf(
                "chatId" to groupId,
                "name" to cleanName,
                "description" to cleanDesc,
                "creatorUid" to currentUid,
                "inviteCode" to inviteCode,
                "joinMode" to "ALWAYS_APPROVE",
                "createdAt" to now,
                "updatedAt" to now,
                "lastMessage" to "Grup dibuat",
                "lastMessageTimestamp" to now,
                "lastSenderUid" to currentUid,
                "lastSenderUsername" to cleanMe,
                "memberCount" to membersMap.size,
                "members" to membersMap,
                "memberUsernames" to memberUsernamesMap,
                "roles" to rolesMap
            )
        )
        root.child("groupInviteCodes").child(inviteCode).setValue(groupId)
        root.child("userChats").child(currentUid).child(groupId).updateChildren(summary)
        selectedMembers.forEach { member ->
            root.child("userChats").child(member.uid).child(groupId).updateChildren(summary)
        }

        isCreating = false
        onGroupCreated(
            Chat(
                chatId = groupId,
                sender = cleanName,
                message = "Grup dibuat",
                timestamp = now,
                lastSenderUid = currentUid,
                isGroup = true,
                groupName = cleanName,
                groupDescription = cleanDesc,
                groupInviteCode = inviteCode
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
    ) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali"
                    )
                }
            },
            title = {
                Text(
                    text = "Grup Baru",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                Button(
                    onClick = { createGroup() },
                    enabled = canCreate,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Text(
                        text = if (isCreating) "..." else "Buat",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Avatar + Group Name card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = singleInitialFor(groupName.ifBlank { "G" }),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        placeholder = { Text("Nama Grup *") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Markdown description card with Tulis / Pratinjau tabs
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Deskripsi Grup (Mendukung Markdown)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Tulis", "Pratinjau").forEachIndexed { index, label ->
                            val active = descTab == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { descTab = index }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    if (descTab == 0) {
                        OutlinedTextField(
                            value = groupDescription,
                            onValueChange = { groupDescription = it },
                            placeholder = {
                                Text("Tulis aturan grup, tujuan, atau panduan dalam format Markdown...")
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp)
                        ) {
                            if (groupDescription.isBlank()) {
                                Text(
                                    text = "Belum ada deskripsi untuk dipratinjau.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = renderBoldMarkdown(groupDescription),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Anggota header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Anggota ($totalMembers total • min. 2)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Admin opsional (minimal 0)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showMemberPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tambah Lagi",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Owner card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ExpressiveChatAvatar(
                        title = cleanMe,
                        size = 46.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Kamu (@$cleanMe)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Pemilik Grup (Kontrol penuh)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Selected members list
            selectedMembers.forEach { member ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ExpressiveChatAvatar(
                            title = member.displayName.ifBlank { member.username },
                            size = 44.dp,
                            isOnline = member.onlineStatus,
                            containerBorderColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${member.username}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (member.displayName.isNotBlank() &&
                                !member.displayName.equals(member.username, ignoreCase = true)
                            ) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { selectedMembers = selectedMembers.filterNot { it.uid == member.uid } }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus anggota",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Minimum members info banner
            if (selectedMembers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Minimal 1 anggota lain diperlukan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Grup memerlukan minimal 2 anggota (termasuk kamu). Ketuk \"Tambah Lagi\" di atas untuk memilih anggota.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showMemberPicker) {
        MemberPickerDialog(
            currentUid = currentUid,
            excludeUids = selectedMembers.map { it.uid }.toSet(),
            onDismiss = { showMemberPicker = false },
            onSelect = { user ->
                if (selectedMembers.none { it.uid == user.uid }) {
                    selectedMembers = selectedMembers + user
                }
                showMemberPicker = false
            }
        )
    }
}

@Composable
fun MemberPickerDialog(
    currentUid: String,
    excludeUids: Set<String>,
    onDismiss: () -> Unit,
    onSelect: (DirectoryUser) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Reads real `registeredUsers` node from Firebase RTDB
    LaunchedEffect(currentUid, excludeUids) {
        FirebaseRepository.rootRef
            .child("registeredUsers")
            .get()
            .addOnSuccessListener { snap ->
                users = parseDirectoryUsers(snap, currentUid, excludeUids)
                isLoading = false
            }
            .addOnFailureListener {
                isLoading = false
            }
    }

    val filtered = remember(users, query) {
        val q = query.trim().removePrefix("@").lowercase(IndonesianLocale)
        if (q.isEmpty()) users
        else users.filter {
            it.username.lowercase(IndonesianLocale).contains(q) ||
                it.displayName.lowercase(IndonesianLocale).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Pilih Anggota",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari @username atau nama...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                    filtered.isEmpty() -> Text(
                        text = "Tidak ada anggota tersedia",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                    else -> LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.uid }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelect(user) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ExpressiveChatAvatar(
                                    title = user.displayName.ifBlank { user.username },
                                    size = 40.dp,
                                    isOnline = user.onlineStatus,
                                    containerBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (user.displayName.isNotBlank() &&
                                        !user.displayName.equals(user.username, ignoreCase = true)
                                    ) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
            TextButton(onClick = onDismiss) {
                Text("Tutup", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
