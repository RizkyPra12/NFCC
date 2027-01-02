package com.heimdall.nfcc.ui.screens.chats

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.model.Chat

private data class GroupMemberInfo(
    val uid: String,
    val username: String,
    val role: String = "MEMBER",
    val isOwner: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupDetailsScreen(
    chat: Chat,
    currentUid: String,
    currentUsername: String,
    onBack: () -> Unit,
    onGroupUpdated: (name: String, description: String, inviteCode: String) -> Unit,
    onGroupClosed: () -> Unit
) {
    val context = LocalContext.current
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val groupId = chat.chatId
    val cleanMe = currentUsername.trim().removePrefix("@").ifBlank { "user" }

    var groupName by remember(groupId) { mutableStateOf(chat.groupName.ifBlank { chat.sender }) }
    var groupDescription by remember(groupId) { mutableStateOf(chat.groupDescription) }
    var inviteCode by remember(groupId) { mutableStateOf(chat.groupInviteCode) }
    var joinMode by remember(groupId) { mutableStateOf("ALWAYS_APPROVE") }
    var creatorUid by remember(groupId) { mutableStateOf("") }
    var kickedUsers by remember(groupId) { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var members by remember(groupId) {
        mutableStateOf(
            listOf(GroupMemberInfo(uid = currentUid, username = cleanMe, role = "OWNER", isOwner = true))
        )
    }
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddMemberPicker by remember { mutableStateOf(false) }
    var showCloseGroupDialog by remember { mutableStateOf(false) }
    var showLeaveGroupDialog by remember { mutableStateOf(false) }

    val isOwner = creatorUid.isBlank() || creatorUid == currentUid ||
        members.any { it.uid == currentUid && it.isOwner }

    // Stream live group metadata & members from RTDB `groupChats/<groupId>`
    DisposableEffect(groupId) {
        if (groupId.isBlank()) return@DisposableEffect onDispose {}
        val ref = FirebaseRepository.rootRef.child("groupChats").child(groupId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val n = snapshot.child("name").getValue(String::class.java).orEmpty()
                if (n.isNotBlank()) groupName = n
                groupDescription = snapshot.child("description").getValue(String::class.java).orEmpty()
                val ic = snapshot.child("inviteCode").getValue(String::class.java).orEmpty()
                if (ic.isNotBlank()) inviteCode = ic
                val jm = snapshot.child("joinMode").getValue(String::class.java).orEmpty()
                if (jm.isNotBlank()) joinMode = jm
                val cUid = snapshot.child("creatorUid").getValue(String::class.java).orEmpty()
                if (cUid.isNotBlank()) creatorUid = cUid

                val usernamesSnap = snapshot.child("memberUsernames")
                val rolesSnap = snapshot.child("roles")
                val nowMs = System.currentTimeMillis()
                kickedUsers = snapshot.child("kickedUsers").children.mapNotNull { k ->
                    val kUid = k.key.orEmpty()
                    val until = k.child("kickedUntil").getValue(Long::class.java) ?: 0L
                    if (kUid.isNotBlank() && until > nowMs) kUid to until else null
                }.toMap()

                val parsedMembers = snapshot.child("members").children.mapNotNull { m ->
                    val memberKey = m.key.orEmpty()
                    if ((m.value as? Boolean) == false) return@mapNotNull null

                    val mUid = if (m.hasChildren()) {
                        m.child("uid").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: memberKey
                    } else {
                        memberKey
                    }
                    if (mUid.isBlank()) return@mapNotNull null

                    val mName = usernamesSnap.child(mUid).getValue(String::class.java).orEmpty()
                        .ifBlank {
                            if (m.hasChildren()) m.child("username").getValue(String::class.java).orEmpty() else ""
                        }
                        .trim().removePrefix("@")
                        .ifBlank { if (mUid == currentUid) cleanMe else mUid.take(8) }

                    val rawRole = rolesSnap.child(mUid).getValue(String::class.java).orEmpty()
                        .ifBlank {
                            if (m.hasChildren()) m.child("role").getValue(String::class.java).orEmpty() else ""
                        }
                        .ifBlank { if (mUid == cUid) "OWNER" else "MEMBER" }

                    GroupMemberInfo(
                        uid = mUid,
                        username = mName,
                        role = rawRole,
                        isOwner = mUid == cUid || rawRole.equals("OWNER", ignoreCase = true)
                    )
                }.sortedWith(
                    compareByDescending<GroupMemberInfo> { it.isOwner }
                        .thenBy { it.username.lowercase(IndonesianLocale) }
                )

                if (parsedMembers.isNotEmpty()) {
                    members = parsedMembers
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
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
                    text = "Rincian Grup",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                if (isOwner) {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Grup"
                        )
                    }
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
            // Hero surface (no BorderStroke)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = singleInitialFor(groupName.ifBlank { "G" }),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = groupName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val joinModeLabel = when (joinMode) {
                        "REQUIRE_APPROVAL" -> "Perlu Persetujuan"
                        else -> "Langsung Gabung"
                    }
                    Text(
                        text = "${members.size} anggota · $joinModeLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (groupDescription.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = renderBoldMarkdown(groupDescription),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Kode Undangan surface (no BorderStroke)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Kode Undangan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isOwner) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        val oldCode = inviteCode.trim()
                                        val newCode = generateInviteCode4()
                                        val now = FirebaseRepository.serverNowMs()
                                        inviteCode = newCode
                                        val root = FirebaseRepository.rootRef
                                        if (oldCode.isNotBlank() && oldCode != newCode) {
                                            root.child("groupInviteCodes").child(oldCode).removeValue()
                                        }
                                        root.child("groupInviteCodes").child(newCode).setValue(groupId)
                                        root.child("groupChats").child(groupId).updateChildren(
                                            mapOf(
                                                "inviteCode" to newCode,
                                                "updatedAt" to now
                                            )
                                        )
                                        members.forEach { m ->
                                            root.child("userChats").child(m.uid).child(groupId)
                                                .child("groupInviteCode").setValue(newCode)
                                        }
                                        onGroupUpdated(groupName, groupDescription, newCode)
                                        Toast.makeText(context, "Kode undangan diperbarui", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Buat Ulang",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = inviteCode,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 32.sp,
                                letterSpacing = 4.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    copyTextToClipboard(context, "Kode Undangan", inviteCode)
                                    Toast.makeText(context, "Kode undangan disalin", Toast.LENGTH_SHORT).show()
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin kode"
                                )
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Gabung ke grup $groupName di NFCC dengan kode undangan: $inviteCode"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Bagikan Kode Undangan"))
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Bagikan kode"
                                )
                            }
                        }
                    }
                }
            }

            SharedMediaSection(
                chatId = chat.chatId,
                myUid = currentUid
            )

            // Anggota header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Anggota (${members.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showAddMemberPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Tambah",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Member rows (native M3E SegmentedListItem)
            val segColors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                members.forEachIndexed { index, member ->
                    val isMe = member.uid == currentUid
                    val liveProfile = userProfiles[member.uid]
                    val liveUsername = liveProfile?.username?.takeIf { it.isNotBlank() } ?: member.username
                    val liveAvatarUrl = liveProfile?.let { p ->
                        p.avatarThumbUrl?.takeIf { it.isNotBlank() } ?: p.avatarUrl?.takeIf { it.isNotBlank() }
                    }
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index, members.size),
                        colors = segColors,
                        leadingContent = {
                            ExpressiveChatAvatar(
                                title = liveUsername,
                                size = 40.dp,
                                avatarUrl = liveAvatarUrl
                            )
                        },
                        trailingContent = if (member.isOwner) {
                            {
                                Text(
                                    text = "Pemilik",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else null,
                        content = {
                            Text(
                                text = if (isMe) "Kamu (@$liveUsername)" else "@$liveUsername",
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Danger zone surface (no BorderStroke)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isOwner) {
                        Text(
                            text = "Sebagai pemilik, kamu tidak bisa keluar dari grup. Kamu bisa menutup grup secara permanen sebagai gantinya.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(
                            onClick = { showCloseGroupDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tutup Grup Secara Permanen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Button(
                            onClick = { showLeaveGroupDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Keluar dari Grup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showEditDialog) {
        var draftName by remember { mutableStateOf(groupName) }
        var draftDesc by remember { mutableStateOf(groupDescription) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Edit Rincian Grup", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text("Nama Grup") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftDesc,
                        onValueChange = { draftDesc = it },
                        label = { Text("Deskripsi Grup") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Batal") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedName = draftName.trim().ifBlank { groupName }
                        val updatedDesc = draftDesc.trim()
                        val root = FirebaseRepository.rootRef
                        root.child("groupChats").child(groupId).updateChildren(
                            mapOf("name" to updatedName, "description" to updatedDesc)
                        )
                        members.forEach { member ->
                            root.child("userChats").child(member.uid).child(groupId).updateChildren(
                                mapOf(
                                    "sender" to updatedName,
                                    "groupName" to updatedName,
                                    "groupDescription" to updatedDesc
                                )
                            )
                        }
                        groupName = updatedName
                        groupDescription = updatedDesc
                        onGroupUpdated(updatedName, updatedDesc, inviteCode)
                        showEditDialog = false
                    },
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Simpan") }
            }
        )
    }

    if (showAddMemberPicker) {
        MemberPickerDialog(
            currentUid = currentUid,
            excludeUids = members.map { it.uid }.toSet(),
            onDismiss = { showAddMemberPicker = false },
            onSelect = { user ->
                val now = FirebaseRepository.serverNowMs()
                val root = FirebaseRepository.rootRef
                val newCount = (members.map { it.uid }.toSet() + user.uid).size
                root.child("groupChats").child(groupId).updateChildren(
                    mapOf(
                        "members/${user.uid}" to true,
                        "memberUsernames/${user.uid}" to user.username,
                        "roles/${user.uid}" to "MEMBER",
                        "memberCount" to newCount,
                        "updatedAt" to now
                    )
                )
                root.child("userChats").child(user.uid).child(groupId).updateChildren(
                    mapOf(
                        "chatId" to groupId,
                        "sender" to groupName,
                        "message" to "Ditambahkan ke grup",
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
                        "groupName" to groupName,
                        "groupDescription" to groupDescription,
                        "groupInviteCode" to inviteCode
                    )
                )
                Toast.makeText(context, "@${user.username} ditambahkan", Toast.LENGTH_SHORT).show()
                showAddMemberPicker = false
            }
        )
    }

    if (showCloseGroupDialog) {
        AlertDialog(
            onDismissRequest = { showCloseGroupDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Tutup Grup Secara Permanen?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Grup $groupName dan seluruh riwayatnya akan dihapus secara permanen untuk semua anggota.")
            },
            dismissButton = {
                TextButton(onClick = { showCloseGroupDialog = false }) { Text("Batal") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val root = FirebaseRepository.rootRef
                        val codeToRemove = inviteCode.trim()
                        if (codeToRemove.isNotBlank()) {
                            root.child("groupInviteCodes").child(codeToRemove).removeValue()
                        }
                        members.forEach { member ->
                            root.child("userChats").child(member.uid).child(groupId).removeValue()
                        }
                        root.child("groupMessages").child(groupId).removeValue()
                        root.child("groupChats").child(groupId).removeValue()
                        showCloseGroupDialog = false
                        Toast.makeText(context, "Grup telah ditutup secara permanen", Toast.LENGTH_SHORT).show()
                        onGroupClosed()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Tutup Grup")
                }
            }
        )
    }

    if (showLeaveGroupDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveGroupDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Keluar dari Grup?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Kamu akan keluar dari grup $groupName dan tidak lagi menerima pesan dari grup ini.")
            },
            dismissButton = {
                TextButton(onClick = { showLeaveGroupDialog = false }) { Text("Batal") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val now = FirebaseRepository.serverNowMs()
                        val root = FirebaseRepository.rootRef
                        val newCount = (members.map { it.uid }.toSet() - currentUid).size.coerceAtLeast(0)
                        root.child("groupChats").child(groupId).updateChildren(
                            mapOf(
                                "members/$currentUid" to null,
                                "memberUsernames/$currentUid" to null,
                                "roles/$currentUid" to null,
                                "memberCount" to newCount,
                                "updatedAt" to now
                            )
                        )
                        root.child("userChats").child(currentUid).child(groupId).removeValue()
                        showLeaveGroupDialog = false
                        Toast.makeText(context, "Kamu telah keluar dari grup", Toast.LENGTH_SHORT).show()
                        onGroupClosed()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Keluar")
                }
            }
        )
    }
}
