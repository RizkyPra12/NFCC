package com.heimdall.nfcc.ui.screens.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.model.Chat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val REPORT_CATEGORIES = listOf(
    "Spam atau iklan tidak diinginkan",
    "Pelecehan, intimidasi, atau ujaran kebencian",
    "Konten ilegal atau berbahaya",
    "Penipuan atau penyamaran identitas",
    "Pelanggaran privasi atau lainnya"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContactInfoScreen(
    chat: Chat,
    onBack: () -> Unit,
    onChatCleared: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: FirebaseRepository.activeUid }
    val myUsername = remember {
        AppMemoryCache.currentUsername?.takeIf { it.isNotBlank() }
            ?: FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Pengguna"
    }
    val peerUid = chat.recipientUid
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val livePeerProfile = if (!chat.isSelfChat && peerUid.isNotBlank()) userProfiles[peerUid] else null
    val baseUsername = remember(chat, livePeerProfile?.username) {
        when {
            chat.isSelfChat -> "Catatan Pribadi"
            !livePeerProfile?.username.isNullOrBlank() -> livePeerProfile!!.username
            chat.recipientUsername.isNotBlank() -> chat.recipientUsername
            chat.sender.isNotBlank() -> chat.sender
            else -> "Pengguna"
        }
    }

    var customNickname by remember(peerUid) {
        mutableStateOf(if (!chat.isSelfChat) AppSettingsPrefs.getCustomNickname(context, peerUid).orEmpty() else "")
    }
    var isBlocked by remember(peerUid) {
        mutableStateOf(!chat.isSelfChat && AppSettingsPrefs.isUserBlocked(context, peerUid))
    }
    var isOnline by remember(peerUid) { mutableStateOf(chat.isOnline) }
    var lastSeenTs by remember(peerUid) { mutableStateOf(0L) }
    var fullName by remember(peerUid) { mutableStateOf("") }

    var showNicknameDialog by remember { mutableStateOf(false) }
    var peerAvatarUrl by remember(peerUid) { mutableStateOf<String?>(null) }
    var nicknameInput by remember { mutableStateOf(customNickname) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var selectedReportCategory by remember { mutableStateOf(REPORT_CATEGORIES.first()) }
    var reportDescription by remember { mutableStateOf("") }
    var isSubmittingReport by remember { mutableStateOf(false) }

    // Observe live user profile & online status from RTDB
    DisposableEffect(peerUid, chat.isSelfChat) {
        if (chat.isSelfChat || peerUid.isBlank()) return@DisposableEffect onDispose {}
        val ref = FirebaseRepository.rootRef.child("registeredUsers").child(peerUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                isOnline = snapshot.child("onlineStatus").getValue(Boolean::class.java) ?: false
                lastSeenTs = snapshot.child("lastSeenTimestamp").getValue(Long::class.java) ?: 0L
                fullName = snapshot.child("basicInfo").child("name").getValue(String::class.java).orEmpty()
                peerAvatarUrl = snapshot.child("profilePicUrl").getValue(String::class.java)
                    ?.takeIf { it.isNotBlank() }
                    ?: snapshot.child("profilePicThumbUrl").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val effectiveTitle = customNickname.ifBlank { baseUsername }
    val effectiveAvatarUrl = livePeerProfile?.let { p ->
        p.avatarUrl?.takeIf { it.isNotBlank() } ?: p.avatarThumbUrl?.takeIf { it.isNotBlank() }
    } ?: peerAvatarUrl

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                        text = if (chat.isSelfChat) "Catatan Pribadi" else "Info Kontak",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Profile Surface (no BorderStroke, no decorative pills)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(84.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (chat.isSelfChat) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(38.dp)
                                )
                            } else if (!effectiveAvatarUrl.isNullOrBlank()) {
                                NetworkAvatarImage(
                                    url = effectiveAvatarUrl,
                                    contentDescription = effectiveTitle,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = effectiveTitle.firstOrNull()?.uppercase() ?: "?",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = effectiveTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!chat.isSelfChat) {
                        Spacer(Modifier.height(4.dp))
                        val handleSubtitle = buildString {
                            append("@$baseUsername")
                            if (fullName.isNotBlank() && !fullName.equals(baseUsername, ignoreCase = true)) {
                                append(" · $fullName")
                            }
                        }
                        Text(
                            text = handleSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(10.dp))

                        val statusText = when {
                            isOnline -> "Online sekarang"
                            lastSeenTs > 0L -> "Terakhir dilihat ${
                                SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(lastSeenTs))
                            }"
                            else -> "Offline"
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOnline) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isOnline) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOnline) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (peerUid.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("NFCC UID", peerUid))
                                        Toast.makeText(context, "UID disalin", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ID: ${peerUid.take(14)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Salin UID",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ruang catatan pribadi yang hanya dapat dilihat oleh akunmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SharedMediaSection(
                chatId = chat.chatId,
                myUid = myUid
            )

            // Personalization & History (native M3E SegmentedListItem)
            val segColors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                val hasNickname = !chat.isSelfChat && peerUid.isNotBlank()
                val actionCount = if (hasNickname) 2 else 1
                if (hasNickname) {
                    SegmentedListItem(
                        onClick = {
                            nicknameInput = customNickname
                            showNicknameDialog = true
                        },
                        shapes = ListItemDefaults.segmentedShapes(0, actionCount),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        supportingContent = {
                            Text(customNickname.ifBlank { "Atur nama panggilan lokal" })
                        },
                        content = { Text("Nama Panggilan") }
                    )
                }
                SegmentedListItem(
                    onClick = { showClearDialog = true },
                    shapes = ListItemDefaults.segmentedShapes(if (hasNickname) 1 else 0, actionCount),
                    colors = segColors,
                    leadingContent = {
                        Icon(
                            Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    supportingContent = {
                        Text("Hapus semua pesan di chat ini dari server dan perangkat")
                    },
                    content = {
                        Text(
                            text = "Bersihkan Riwayat Chat",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }

            // Safety & Legal (DM only, native M3E SegmentedListItem)
            if (!chat.isSelfChat && peerUid.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = {
                            val next = !isBlocked
                            AppSettingsPrefs.setUserBlocked(context, peerUid, next)
                            isBlocked = next
                            Toast.makeText(
                                context,
                                if (next) "$effectiveTitle diblokir" else "$effectiveTitle tidak lagi diblokir",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shapes = ListItemDefaults.segmentedShapes(0, 2),
                        colors = segColors,
                        leadingContent = {
                            Icon(
                                Icons.Outlined.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = isBlocked,
                                onCheckedChange = { checked ->
                                    AppSettingsPrefs.setUserBlocked(context, peerUid, checked)
                                    isBlocked = checked
                                    Toast.makeText(
                                        context,
                                        if (checked) "$effectiveTitle diblokir" else "$effectiveTitle tidak lagi diblokir",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        },
                        supportingContent = {
                            Text(if (isBlocked) "Pengguna ini sedang diblokir" else "Sembunyikan interaksi")
                        },
                        content = {
                            Text(
                                text = "Blokir Pengguna",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    )
                    SegmentedListItem(
                        onClick = { showReportSheet = true },
                        shapes = ListItemDefaults.segmentedShapes(1, 2),
                        colors = segColors,
                        leadingContent = {
                            Icon(
                                Icons.Outlined.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        supportingContent = {
                            Text("Kirim tiket laporan ke tim moderasi NFCC")
                        },
                        content = {
                            Text(
                                text = "Laporkan Pengguna",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    )
                }
            }
        }
    }

    // Nickname Dialog
    if (showNicknameDialog) {
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = {
                Text(
                    text = "Atur Nama Panggilan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Nama panggilan hanya terlihat oleh kamu di perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { if (it.length <= 36) nicknameInput = it },
                        singleLine = true,
                        label = { Text("Nama panggilan") },
                        placeholder = { Text(baseUsername) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = nicknameInput.trim()
                        val editor = context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit()
                        if (cleaned.isBlank()) {
                            editor.remove("custom_nick_$peerUid")
                        } else {
                            editor.putString("custom_nick_$peerUid", cleaned)
                        }
                        editor.apply()
                        customNickname = cleaned
                        showNicknameDialog = false
                        Toast.makeText(
                            context,
                            if (cleaned.isBlank()) "Nama panggilan dihapus" else "Nama panggilan disimpan",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Clear History Confirmation Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    text = "Bersihkan Riwayat Chat?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Semua pesan dalam percakapan ini akan dihapus secara permanen dari Firebase dan cache perangkat, termasuk pratinjau pesan terakhir.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        showClearDialog = false
                        if (myUid.isNotBlank()) {
                            val nowTs = FirebaseRepository.serverNowMs()
                            context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
                                .edit()
                                .putLong("chat_cleared_ts_${chat.chatId}", nowTs)
                                .apply()

                            // Clear RTDB messages node
                            messagesNodeForChat(chat, myUid).removeValue()

                            // Clear userChats preview so stale previews NEVER linger
                            updateChatPreviewInRtdb(
                                chat = chat,
                                myUid = myUid,
                                myUsername = myUsername,
                                previewText = "",
                                timestamp = nowTs,
                                lastSenderUid = ""
                            )

                            AppMemoryCache.messagesByChat.remove(chat.chatId)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    try {
                                        ChatDiskCache.getConversationFile(context, myUid, chat.chatId).delete()
                                    } catch (_: Exception) {
                                    }
                                }
                                Toast.makeText(context, "Riwayat chat dibersihkan", Toast.LENGTH_SHORT).show()
                                onChatCleared()
                            }
                        }
                    }
                ) {
                    Text("Bersihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Legal Report ModalBottomSheet
    if (showReportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isSubmittingReport) showReportSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Laporkan @$baseUsername",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pilih alasan laporan. Tiket laporan akan dicatat secara resmi di sistem moderasi NFCC.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column {
                    REPORT_CATEGORIES.forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedReportCategory = category }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedReportCategory == category,
                                onClick = { selectedReportCategory = category }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = category,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reportDescription,
                    onValueChange = { if (it.length <= 500) reportDescription = it },
                    label = { Text("Detail tambahan (opsional)") },
                    placeholder = { Text("Jelaskan kronologi atau bukti singkat...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = !isSubmittingReport,
                        onClick = { showReportSheet = false }
                    ) {
                        Text("Batal")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isSubmittingReport && myUid.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        onClick = {
                            isSubmittingReport = true
                            val reportId = java.util.UUID.randomUUID().toString()
                            val reportRef = FirebaseRepository.rootRef.child("userReports").child(reportId)
                            val payload = mapOf(
                                "reportId" to reportId,
                                "violationType" to selectedReportCategory,
                                "explanation" to reportDescription.trim(),
                                "reportedBy" to "ANONYMOUS",
                                "reportedUid" to peerUid,
                                "reportedUsername" to baseUsername,
                                "status" to "PENDING",
                                "timestamp" to FirebaseRepository.serverNowMs()
                            )
                            reportRef.setValue(payload)
                                .addOnSuccessListener {
                                    val existing = AppSettingsPrefs.getMyReportTickets(context).toMutableList()
                                    if (!existing.contains(reportId)) existing.add(reportId)
                                    context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
                                        .edit()
                                        .putString(AppSettingsPrefs.KEY_MY_REPORT_TICKETS, existing.joinToString(","))
                                        .apply()
                                    isSubmittingReport = false
                                    reportDescription = ""
                                    showReportSheet = false
                                    Toast.makeText(
                                        context,
                                        "Laporan dikirim (ID: ${reportId.take(8)})",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .addOnFailureListener { err ->
                                    isSubmittingReport = false
                                    Toast.makeText(
                                        context,
                                        "Gagal mengirim laporan: ${err.localizedMessage ?: "Coba lagi"}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        }
                    ) {
                        Text(if (isSubmittingReport) "Mengirim..." else "Kirim Laporan")
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
