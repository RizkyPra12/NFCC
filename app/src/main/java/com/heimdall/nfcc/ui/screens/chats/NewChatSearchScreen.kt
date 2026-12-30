package com.heimdall.nfcc.ui.screens.chats

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.model.Chat

@Composable
fun NewChatSearchScreen(
    currentUid: String,
    currentUsername: String,
    onBack: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onOpenJoinGroup: () -> Unit,
    onOpenSavedNotes: () -> Unit,
    onOpenChat: (Chat) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var directoryUsers by remember { mutableStateOf<List<DirectoryUser>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Live stream from real RTDB `registeredUsers` node
    DisposableEffect(currentUid) {
        if (currentUid.isBlank()) {
            isLoading = false
            return@DisposableEffect onDispose {}
        }
        val ref = FirebaseRepository.rootRef.child("registeredUsers")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                directoryUsers = parseDirectoryUsers(snapshot, currentUid)
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val filteredUsers = remember(directoryUsers, query) {
        val q = query.trim().removePrefix("@").lowercase(IndonesianLocale)
        if (q.isEmpty()) directoryUsers
        else directoryUsers.filter { user ->
            user.username.lowercase(IndonesianLocale).contains(q) ||
                user.displayName.lowercase(IndonesianLocale).contains(q) ||
                user.uid.lowercase(IndonesianLocale).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Expressive top search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Cari @username",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" }
                        )
                    }
                }
            }

            IconButton(onClick = onOpenJoinGroup) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = "Gabung dengan Kode Undangan",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (query.isBlank()) {
                item(key = "action_new_group") {
                    QuickActionCard(
                        icon = Icons.Rounded.GroupAdd,
                        title = "Chat Grup Baru",
                        subtitle = "Buat grup dengan anggota komunitas",
                        highlighted = true,
                        onClick = onOpenNewGroup
                    )
                }

                item(key = "action_join_group") {
                    QuickActionCard(
                        icon = Icons.Rounded.Key,
                        title = "Gabung dengan Kode Undangan",
                        subtitle = "Masukkan kode grup 4 karakter",
                        highlighted = false,
                        onClick = onOpenJoinGroup
                    )
                }

                item(key = "action_saved_notes") {
                    QuickActionCard(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "Catatan Tersimpan",
                        subtitle = "Simpan pesan, tautan, dan catatan pribadi",
                        highlighted = false,
                        onClick = onOpenSavedNotes
                    )
                }
            }

            item(key = "directory_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (query.isBlank()) "Anggota Komunitas" else "Hasil Pencarian",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!isLoading) {
                        Text(
                            text = "${filteredUsers.size} anggota",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                filteredUsers.isEmpty() -> {
                    item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp, horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (query.isNotBlank()) {
                                        "Tidak ada anggota yang cocok dengan \"$query\""
                                    } else {
                                        "Belum ada anggota lain yang terdaftar"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                else -> {
                    items(filteredUsers, key = { it.uid }) { user ->
                        DirectoryUserRow(
                            user = user,
                            onClick = {
                                onOpenChat(
                                    Chat(
                                        chatId = dmChatIdFor(currentUid, user.uid),
                                        sender = "@${user.username}",
                                        isSelfChat = false,
                                        recipientUid = user.uid,
                                        recipientUsername = user.username,
                                        isOnline = user.onlineStatus
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val bg = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val iconTint = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val titleColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = bg,
        border = if (!highlighted) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = subtitleColor
            )
        }
    }
}

@Composable
private fun DirectoryUserRow(
    user: DirectoryUser,
    onClick: () -> Unit
) {
    val cardBg = MaterialTheme.colorScheme.surfaceContainerLow
    val showSecondaryName = user.displayName.isNotBlank() &&
        !user.displayName.equals(user.username, ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpressiveChatAvatar(
                title = user.displayName.ifBlank { user.username },
                size = 48.dp,
                isOnline = user.onlineStatus,
                containerBorderColor = cardBg
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "@${user.username}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showSecondaryName) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (user.onlineStatus) {
                    Text(
                        text = "Aktif sekarang",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun JoinGroupInviteDialog(
    currentUid: String,
    currentUsername: String,
    onDismiss: () -> Unit,
    onJoined: (Chat) -> Unit
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var isJoining by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val canJoin = code.length == 4 && !isJoining
    val cleanMe = currentUsername.trim().removePrefix("@").ifBlank { "user" }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Gabung Chat Grup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Masukkan kode undangan alfanumerik 4 karakter yang dibagikan oleh admin grup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { input ->
                        code = input.filter { it.isLetterOrDigit() }.take(4)
                        errorText = null
                    },
                    placeholder = { Text("cth. 8mP4") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Batal",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetCode = code.trim()
                    if (targetCode.length != 4 || currentUid.isBlank()) return@Button
                    isJoining = true
                    errorText = null
                    val root = FirebaseRepository.rootRef

                    fun joinGroupFromSnapshot(groupIdKey: String, match: DataSnapshot) {
                        val kickedUntil = match.child("kickedUsers").child(currentUid).child("kickedUntil")
                            .getValue(Long::class.java) ?: 0L
                        val nowMs = System.currentTimeMillis()
                        if (kickedUntil > nowMs) {
                            isJoining = false
                            val remainingMins = ((kickedUntil - nowMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                            errorText = "Kamu dikeluarkan sementara dari grup ini. Coba lagi dalam $remainingMins menit."
                            return
                        }

                        val groupId = match.child("chatId").getValue(String::class.java)
                            ?.takeIf { it.isNotBlank() }
                            ?: match.child("groupId").getValue(String::class.java)?.takeIf { it.isNotBlank() }
                            ?: match.key?.takeIf { it.isNotBlank() }
                            ?: groupIdKey
                        val groupName = match.child("name").getValue(String::class.java).orEmpty()
                            .ifBlank { "Grup Chat" }
                        val groupDesc = match.child("description").getValue(String::class.java).orEmpty()
                        val groupCode = match.child("inviteCode").getValue(String::class.java).orEmpty()
                            .ifBlank { targetCode }
                        val now = FirebaseRepository.serverNowMs()

                        val memberKeys = match.child("members").children.mapNotNull { m ->
                            val key = m.key.orEmpty()
                            if (key.isBlank() || (m.value as? Boolean) == false) null else key
                        }.toMutableSet()
                        memberKeys.add(currentUid)

                        root.child("groupChats").child(groupId).updateChildren(
                            mapOf(
                                "members/$currentUid" to true,
                                "memberUsernames/$currentUid" to cleanMe,
                                "roles/$currentUid" to "MEMBER",
                                "memberCount" to memberKeys.size,
                                "updatedAt" to now
                            )
                        )
                        root.child("userChats").child(currentUid).child(groupId).updateChildren(
                            mapOf(
                                "chatId" to groupId,
                                "sender" to groupName,
                                "message" to "Bergabung ke grup",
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
                                "groupDescription" to groupDesc,
                                "groupInviteCode" to groupCode
                            )
                        )
                        isJoining = false
                        Toast.makeText(context, "Berhasil bergabung ke $groupName", Toast.LENGTH_SHORT).show()
                        onJoined(
                            Chat(
                                chatId = groupId,
                                sender = groupName,
                                isGroup = true,
                                groupName = groupName,
                                groupDescription = groupDesc,
                                groupInviteCode = groupCode
                            )
                        )
                    }

                    fun fallbackScanGroupChats() {
                        root.child("groupChats")
                            .get()
                            .addOnSuccessListener { snap ->
                                val match = snap.children.firstOrNull { child ->
                                    val ic = child.child("inviteCode").getValue(String::class.java).orEmpty()
                                    ic.equals(targetCode, ignoreCase = true)
                                }
                                if (match == null) {
                                    isJoining = false
                                    errorText = "Kode undangan tidak ditemukan."
                                    return@addOnSuccessListener
                                }
                                joinGroupFromSnapshot(match.key.orEmpty(), match)
                            }
                            .addOnFailureListener {
                                isJoining = false
                                errorText = "Gagal memeriksa kode. Coba lagi."
                            }
                    }

                    root.child("groupInviteCodes").child(targetCode)
                        .get()
                        .addOnSuccessListener { codeSnap ->
                            val mappedGroupId = codeSnap.getValue(String::class.java)?.trim().orEmpty()
                            if (mappedGroupId.isNotBlank()) {
                                root.child("groupChats").child(mappedGroupId)
                                    .get()
                                    .addOnSuccessListener { groupSnap ->
                                        if (!groupSnap.exists()) {
                                            fallbackScanGroupChats()
                                        } else {
                                            joinGroupFromSnapshot(mappedGroupId, groupSnap)
                                        }
                                    }
                                    .addOnFailureListener {
                                        isJoining = false
                                        errorText = "Gagal memuat data grup. Coba lagi."
                                    }
                            } else {
                                fallbackScanGroupChats()
                            }
                        }
                        .addOnFailureListener {
                            fallbackScanGroupChats()
                        }
                },
                enabled = canJoin,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (isJoining) "..." else "Gabung", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
