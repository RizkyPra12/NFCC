package com.heimdall.nfcc.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.UserDirectoryCache
import com.heimdall.nfcc.model.Announcement
import com.heimdall.nfcc.ui.screens.chats.NetworkAvatarImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private val AdminShieldCoral = Color(0xFFE06D3E)
private const val FILTER_ALL = "Semua"
private val SUGGESTED_TAGS = listOf("Update", "Pengumuman", "Event", "Maintenance", "Komunitas")

private data class ModerationReport(
    val reportId: String,
    val violationType: String,
    val explanation: String,
    val reportedBy: String,
    val reportedUid: String,
    val reportedUsername: String,
    val status: String,
    val adminNotes: String,
    val evidenceUrl: String,
    val timestamp: Long
) {
    val isPending: Boolean
        get() = status.isBlank() ||
            status.equals("PENDING", ignoreCase = true)

    fun displayStatusLabel(): String = when (status.uppercase(Locale.ROOT)) {
        "", "PENDING" -> "Menunggu"
        "ACTION_TAKEN" -> "Sanksi Telah Diberikan"
        "DISMISSED" -> "Ditutup Tanpa Tindakan"
        else -> status
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnnouncementsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser = FirebaseAuth.getInstance().currentUser
    val uid = currentUser?.uid.orEmpty()
    val isAdmin by FirebaseRepository.isAdmin.collectAsState()
    val indonesianLocale = remember { Locale.forLanguageTag("id-ID") }
    val fullDateFormatter = remember(indonesianLocale) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
    }
    val shortDateFormatter = remember(indonesianLocale) {
        SimpleDateFormat("dd MMM yyyy", indonesianLocale)
    }

    LaunchedEffect(uid) {
        FirebaseRepository.observeIsAdmin(uid)
    }

    var announcements by remember { mutableStateOf(AppMemoryCache.announcements) }
    var isLoading by remember { mutableStateOf(announcements.isEmpty()) }
    var selectedTag by remember { mutableStateOf(FILTER_ALL) }
    var activeSubTag by remember { mutableStateOf(SUGGESTED_TAGS.first()) }
    var tagMenuExpanded by remember { mutableStateOf(false) }
    var activeArticle by remember { mutableStateOf<Announcement?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showAdminReportsSheet by remember { mutableStateOf(false) }

    val splitMenuTags = remember(announcements) {
        val dynamicTags = announcements
            .map { it.tag.trim() }
            .filter { it.isNotEmpty() }
        (SUGGESTED_TAGS + dynamicTags).distinctBy { it.lowercase(Locale.ROOT) }
    }

    val filteredAnnouncements = remember(announcements, selectedTag) {
        if (selectedTag == FILTER_ALL) {
            announcements
        } else {
            announcements.filter { it.tag.trim().equals(selectedTag, ignoreCase = true) }
        }
    }

    LaunchedEffect(uid) {
        if (uid.isBlank() || announcements.isNotEmpty()) return@LaunchedEffect
        val cached = withContext(Dispatchers.IO) {
            try {
                val file = File(ChatDiskCache.getUserCacheDir(context, uid), "announcements.json")
                val raw = ChatDiskCache.readPossiblyGzipped(file)
                if (raw.isNotBlank()) ChatDiskCache.decodeAnnouncements(JSONArray(raw)) else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (cached.isNotEmpty()) {
            announcements = cached
            AppMemoryCache.announcements = cached
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().reference.child("announcements")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = snapshot.children.mapNotNull { child ->
                    try {
                        Announcement(
                            id = child.child("id").getValue(String::class.java)
                                ?.takeIf { it.isNotBlank() } ?: child.key.orEmpty(),
                            title = child.child("title").getValue(String::class.java).orEmpty(),
                            contentMarkdown = child.child("contentMarkdown").getValue(String::class.java).orEmpty(),
                            author = child.child("author").getValue(String::class.java) ?: "Rizky",
                            authorUid = child.child("authorUid").getValue(String::class.java).orEmpty(),
                            tag = child.child("tag").getValue(String::class.java).orEmpty(),
                            timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp }

                announcements = parsed
                AppMemoryCache.announcements = parsed
                isLoading = false
                if (uid.isNotBlank()) {
                    val snapshotCopy = parsed
                    scope.launch(Dispatchers.IO) {
                        try {
                            val file = File(ChatDiskCache.getUserCacheDir(context, uid), "announcements.json")
                            ChatDiskCache.writeGzipAtomic(file, ChatDiskCache.encodeAnnouncements(snapshotCopy).toString())
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = "Info",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    if (isAdmin) {
                        Surface(
                            onClick = { showAdminReportsSheet = true },
                            shape = CircleShape,
                            color = AdminShieldCoral.copy(alpha = 0.14f),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Admin: Laporan Pelanggaran",
                                    tint = AdminShieldCoral,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )

            val isAllSelected = selectedTag.equals(FILTER_ALL, ignoreCase = true)
            val isSubTagSelected = !isAllSelected
            val splitLabel = if (isSubTagSelected) selectedTag else activeSubTag
            val splitButtonColors = ButtonDefaults.buttonColors(
                containerColor = if (isSubTagSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (isSubTagSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            val menuArrowRotation by animateFloatAsState(
                targetValue = if (tagMenuExpanded) 180f else 0f,
                label = "splitTagMenuArrow"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleButton(
                    checked = isAllSelected,
                    onCheckedChange = { selectedTag = FILTER_ALL }
                ) {
                    if (isAllSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    }
                    Text(
                        text = FILTER_ALL,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }

                Box {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = { selectedTag = splitLabel },
                                colors = splitButtonColors
                            ) {
                                if (isSubTagSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                                    )
                                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                }
                                Text(
                                    text = splitLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSubTagSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TrailingButton(
                                checked = tagMenuExpanded,
                                onCheckedChange = { tagMenuExpanded = it },
                                colors = splitButtonColors
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Pilih kategori info",
                                    modifier = Modifier
                                        .size(SplitButtonDefaults.TrailingIconSize)
                                        .graphicsLayer { rotationZ = menuArrowRotation }
                                )
                            }
                        }
                    )

                    DropdownMenu(
                        expanded = tagMenuExpanded,
                        onDismissRequest = { tagMenuExpanded = false }
                    ) {
                        splitMenuTags.forEach { tagItem ->
                            val isItemSelected = selectedTag.equals(tagItem, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tagItem,
                                        fontWeight = if (isItemSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (isItemSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    activeSubTag = tagItem
                                    selectedTag = tagItem
                                    tagMenuExpanded = false
                                }
                            )
                        }
                    }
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

                filteredAnnouncements.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Article,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = if (selectedTag == FILTER_ALL) {
                                        "Feed masih kosong"
                                    } else {
                                        "Belum ada info buat tag \"$selectedTag\""
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                if (selectedTag != FILTER_ALL) {
                                    FilledTonalButton(
                                        onClick = { selectedTag = FILTER_ALL },
                                        shape = CircleShape
                                    ) {
                                        Text("Tampilkan Semua")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 104.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = filteredAnnouncements,
                            key = { it.id.ifBlank { "${it.timestamp}_${it.title}" } }
                        ) { item ->
                            AnnouncementCard(
                                announcement = item,
                                dateLabel = formatIndonesianDate(item.timestamp, shortDateFormatter),
                                onOpenReader = { activeArticle = item }
                            )
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            ExtendedFloatingActionButton(
                onClick = { showCreateSheet = true },
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = "Postingan baru",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 18.dp)
            )
        }
    }

    activeArticle?.let { article ->
        ArticleReaderBottomSheet(
            announcement = article,
            fullDateLabel = if (article.timestamp > 0L) {
                fullDateFormatter.format(Date(article.timestamp))
            } else {
                "Baru saja"
            },
            onDismiss = { activeArticle = null }
        )
    }

    if (showCreateSheet && isAdmin) {
        CreateAnnouncementSheet(
            defaultAuthor = AppMemoryCache.currentUser?.basicInfo?.name?.takeIf { it.isNotBlank() }
                ?: AppMemoryCache.currentUser?.username?.takeIf { it.isNotBlank() }
                ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Pengguna",
            authorUid = uid,
            onDismiss = { showCreateSheet = false },
            onPublished = { showCreateSheet = false }
        )
    }

    if (showAdminReportsSheet && isAdmin) {
        AdminReportsBottomSheet(
            adminUid = uid,
            dateFormatter = fullDateFormatter,
            onDismiss = { showAdminReportsSheet = false }
        )
    }
}

@Composable
private fun AnnouncementCard(
    announcement: Announcement,
    dateLabel: String,
    onOpenReader: () -> Unit
) {
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val authorProfile = announcement.authorUid.takeIf { it.isNotBlank() }?.let { userProfiles[it] }
    val authorName = authorProfile?.username?.takeIf { it.isNotBlank() }
        ?: announcement.author.ifBlank { "Rizky" }
    val authorAvatarUrl = authorProfile?.let { p ->
        p.avatarThumbUrl?.takeIf { it.isNotBlank() } ?: p.avatarUrl?.takeIf { it.isNotBlank() }
    }
    val tag = announcement.tag.trim()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenReader),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tag.isNotEmpty()) {
                    AnnouncementTagPill(tag = tag)
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (dateLabel.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = announcement.title.ifBlank { "Info" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    lineHeight = 24.sp
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (announcement.contentMarkdown.isNotBlank()) {
                Text(
                    text = stripMarkdownSyntax(announcement.contentMarkdown.trim()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuthorAvatarCircle(name = authorName, size = 28.dp, avatarUrl = authorAvatarUrl)
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticleReaderBottomSheet(
    announcement: Announcement,
    fullDateLabel: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
    val authorProfile = announcement.authorUid.takeIf { it.isNotBlank() }?.let { userProfiles[it] }
    val authorName = authorProfile?.username?.takeIf { it.isNotBlank() }
        ?: announcement.author.ifBlank { "Rizky" }
    val authorAvatarUrl = authorProfile?.let { p ->
        p.avatarThumbUrl?.takeIf { it.isNotBlank() } ?: p.avatarUrl?.takeIf { it.isNotBlank() }
    }
    val tag = announcement.tag.trim()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tag.isNotEmpty()) {
                    AnnouncementTagPill(tag = tag)
                } else {
                    AnnouncementTagPill(tag = "Info")
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = announcement.title.ifBlank { "Info" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AuthorAvatarCircle(name = authorName, size = 34.dp, avatarUrl = authorAvatarUrl)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = authorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = fullDateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (announcement.contentMarkdown.isBlank()) {
                    Text(
                        text = "Belum ada detail tambahan buat info ini.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    SimpleMarkdownContent(
                        markdown = announcement.contentMarkdown.trim(),
                        compact = false
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Tutup",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreateAnnouncementSheet(
    defaultAuthor: String,
    authorUid: String,
    onDismiss: () -> Unit,
    onPublished: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("Update") }
    var content by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val canPublish = !isSaving && title.isNotBlank() && content.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Postingan Baru",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    enabled = !isSaving
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expressive segmented pill switcher for Tulis / Pratinjau
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ComposerSegmentButton(
                        label = "Tulis",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    ComposerSegmentButton(
                        label = "Pratinjau",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "composerTabTransition"
                ) { tabIndex ->
                    if (tabIndex == 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                cursorColor = MaterialTheme.colorScheme.primary
                            )

                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it; errorMessage = null },
                                label = { Text("Judul") },
                                placeholder = { Text("Tulis judul info...") },
                                singleLine = true,
                                enabled = !isSaving,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = tag,
                                onValueChange = { tag = it },
                                label = { Text("Tag") },
                                singleLine = true,
                                enabled = !isSaving,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(SUGGESTED_TAGS) { preset ->
                                    val isChosen = tag.trim().equals(preset, ignoreCase = true)
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = { if (!isSaving) tag = preset },
                                        label = {
                                            Text(
                                                text = preset,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        shape = CircleShape
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = content,
                                onValueChange = { content = it; errorMessage = null },
                                label = { Text("Konten (Markdown)") },
                                placeholder = {
                                    Text("Mendukung # Judul, **tebal**, *miring*, - daftar, > kutipan")
                                },
                                minLines = 5,
                                maxLines = 10,
                                enabled = !isSaving,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 140.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (tag.isNotBlank()) {
                                        AnnouncementTagPill(tag = tag.trim())
                                    }
                                    Text(
                                        text = "Oleh $defaultAuthor",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = title.trim().ifBlank { "Tanpa judul" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (title.isNotBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )

                                if (content.isBlank()) {
                                    Text(
                                        text = "Belum ada isi markdown buat preview.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    SimpleMarkdownContent(
                                        markdown = content.trim(),
                                        compact = false
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val cleanContent = content.trim()
                        if (cleanTitle.isBlank()) {
                            errorMessage = "Judul wajib diisi."
                            return@Button
                        }
                        if (cleanContent.isBlank()) {
                            errorMessage = "Isi info wajib diisi."
                            return@Button
                        }
                        isSaving = true
                        val id = "ann_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
                        val payload = mapOf(
                            "id" to id,
                            "title" to cleanTitle,
                            "contentMarkdown" to cleanContent,
                            "author" to defaultAuthor,
                            "authorUid" to authorUid,
                            "tag" to tag.trim().ifBlank { "Update" },
                            "timestamp" to System.currentTimeMillis()
                        )
                        FirebaseDatabase.getInstance().reference
                            .child("announcements")
                            .child(id)
                            .setValue(payload)
                            .addOnSuccessListener {
                                isSaving = false
                                onPublished()
                            }
                            .addOnFailureListener { e ->
                                isSaving = false
                                errorMessage = e.localizedMessage ?: "Gagal menerbitkan info."
                            }
                    },
                    enabled = canPublish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    if (isSaving) {
                        LoadingIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = if (isSaving) "Menerbitkan..." else "Terbitkan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ComposerSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier.height(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AdminReportsBottomSheet(
    adminUid: String,
    dateFormatter: SimpleDateFormat,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var reports by remember { mutableStateOf<List<ModerationReport>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var updatingReportIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun updateReportStatus(report: ModerationReport, newStatus: String, applySanction: Boolean = false) {
        if (report.reportId.isBlank() || report.reportId in updatingReportIds) return
        updatingReportIds = updatingReportIds + report.reportId
        feedbackBanner = null

        val rootRef = FirebaseDatabase.getInstance().reference
        val updates = mutableMapOf<String, Any>(
            "userReports/${report.reportId}/status" to newStatus,
            "userReports/${report.reportId}/resolvedAt" to ServerValue.TIMESTAMP,
            "userReports/${report.reportId}/resolvedBy" to adminUid
        )

        if (applySanction && report.reportedUid.isNotBlank()) {
            val now = System.currentTimeMillis()
            val twentyFourHoursMs = 24L * 60L * 60L * 1000L
            updates["userSanctions/${report.reportedUid}"] = mapOf(
                "targetUid" to report.reportedUid,
                "sanctionType" to "MUTE",
                "reason" to "Laporan #${report.reportId.take(8)}: ${report.violationType}",
                "issuedAt" to now,
                "expiresAt" to (now + twentyFourHoursMs),
                "isActive" to true
            )
        }

        rootRef.updateChildren(updates)
            .addOnSuccessListener {
                updatingReportIds = updatingReportIds - report.reportId
                val statusText = when (newStatus) {
                    "ACTION_TAKEN" -> if (applySanction && report.reportedUid.isNotBlank()) {
                        "ditindak (mute 24 jam)"
                    } else {
                        "ditandai sanksi diberikan"
                    }
                    "DISMISSED" -> "ditutup tanpa tindakan"
                    else -> "dibuka ulang"
                }
                feedbackBanner = true to "Tiket #${report.reportId.take(8)} berhasil $statusText."
            }
            .addOnFailureListener { err ->
                updatingReportIds = updatingReportIds - report.reportId
                feedbackBanner = false to (err.localizedMessage ?: "Gagal update status laporan.")
            }
    }

    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().reference.child("userReports")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = snapshot.children.mapNotNull { child ->
                    try {
                        val key = child.key.orEmpty()
                        ModerationReport(
                            reportId = child.child("reportId").getValue(String::class.java)
                                ?.takeIf { it.isNotBlank() } ?: key,
                            violationType = child.child("violationType").getValue(String::class.java)
                                .orEmpty()
                                .ifBlank { "Pelanggaran" },
                            explanation = child.child("explanation").getValue(String::class.java)
                                .orEmpty(),
                            reportedBy = child.child("reportedBy").getValue(String::class.java)
                                .orEmpty(),
                            reportedUid = child.child("reportedUid").getValue(String::class.java)
                                .orEmpty(),
                            reportedUsername = child.child("reportedUsername").getValue(String::class.java)
                                .orEmpty(),
                            status = child.child("status").getValue(String::class.java)
                                ?.takeIf { it.isNotBlank() } ?: "PENDING",
                            adminNotes = child.child("adminNotes").getValue(String::class.java)
                                .orEmpty(),
                            evidenceUrl = child.child("evidenceUrl").getValue(String::class.java)
                                .orEmpty(),
                            timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp }
                reports = parsed
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val pendingReports = remember(reports) { reports.filter { it.isPending } }
    val visibleReports = if (selectedTab == 0) pendingReports else reports

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AdminShieldCoral.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = AdminShieldCoral,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin: Laporan Pelanggaran",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pendingReports.size} menunggu · ${reports.size} total tiket",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = feedbackBanner != null) {
                feedbackBanner?.let { (isSuccess, message) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSuccess) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSuccess) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                ReportTabItem(
                    label = "Antrean Menunggu\n(${pendingReports.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                ReportTabItem(
                    label = "Semua (${reports.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }

                visibleReports.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedTab == 0) {
                                "Tidak ada laporan menunggu"
                            } else {
                                "Tidak ada laporan"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = visibleReports,
                            key = { it.reportId.ifBlank { it.timestamp.toString() } }
                        ) { report ->
                            val isUpdating = report.reportId in updatingReportIds
                            ModerationReportCard(
                                report = report,
                                dateLabel = if (report.timestamp > 0L) {
                                    dateFormatter.format(Date(report.timestamp))
                                } else {
                                    ""
                                },
                                isUpdating = isUpdating,
                                onApprove = { updateReportStatus(report, "ACTION_TAKEN") },
                                onDismissReport = { updateReportStatus(report, "DISMISSED") },
                                onSanction = {
                                    updateReportStatus(report, "ACTION_TAKEN", applySanction = true)
                                },
                                onReopen = { updateReportStatus(report, "PENDING") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModerationReportCard(
    report: ModerationReport,
    dateLabel: String,
    isUpdating: Boolean,
    onApprove: () -> Unit,
    onDismissReport: () -> Unit,
    onSanction: () -> Unit,
    onReopen: () -> Unit
) {
    val statusColor = when (report.status.uppercase(Locale.ROOT)) {
        "", "PENDING" -> AdminShieldCoral
        "ACTION_TAKEN" -> MaterialTheme.colorScheme.error
        "DISMISSED" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.violationType,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = report.displayStatusLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (report.explanation.isNotBlank()) {
                Text(
                    text = report.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (report.adminNotes.isNotBlank()) {
                Text(
                    text = "Catatan Admin: ${report.adminNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (report.evidenceUrl.isNotBlank()) {
                Text(
                    text = "Bukti: ${report.evidenceUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val userProfiles by UserDirectoryCache.profilesByUid.collectAsState()
            val liveReportedName = report.reportedUid.takeIf { it.isNotBlank() }
                ?.let { userProfiles[it]?.username?.takeIf { u -> u.isNotBlank() } }
                ?: report.reportedUsername
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Tiket #${report.reportId.take(8)}")
                        if (liveReportedName.isNotBlank()) {
                            append(" · @${liveReportedName.removePrefix("@")}")
                        } else if (report.reportedUid.isNotBlank()) {
                            append(" · ${report.reportedUid.take(8)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dateLabel.isNotBlank()) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            if (isUpdating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Lagi update tiket...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (report.isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onApprove,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Setujui",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onDismissReport,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tolak",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onSanction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sanksi",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onReopen,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Buka Ulang",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .height(44.dp)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 18.sp),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(3.dp)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                )
        )
    }
}

@Composable
private fun SimpleMarkdownContent(
    markdown: String,
    compact: Boolean
) {
    val lines = remember(markdown) { markdown.lines() }
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val primaryColor = MaterialTheme.colorScheme.primary
    val bodyStyle = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### "), codeBg),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## "), codeBg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# "), codeBg),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                trimmed.startsWith("> ") -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(primaryColor, CircleShape)
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.removePrefix("> "), codeBg),
                            style = bodyStyle.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = bodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.drop(2), codeBg),
                            style = bodyStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                else -> {
                    Text(
                        text = parseInlineMarkdown(rawLine, codeBg),
                        style = bodyStyle,
                        color = textColor
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(text: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }

            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }

            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }

            else -> {
                append(text[i])
                i++
            }
        }
    }
}

private fun stripMarkdownSyntax(raw: String): String =
    raw.replace(Regex("(?m)^#{1,6}\\s+"), "")
        .replace(Regex("(?m)^>\\s+"), "")
        .replace("**", "")
        .replace("`", "")

@Composable
private fun AuthorAvatarCircle(name: String, size: Dp, avatarUrl: String? = null) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        if (!avatarUrl.isNullOrBlank()) {
            NetworkAvatarImage(
                url = avatarUrl,
                contentDescription = name,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun AnnouncementTagPill(tag: String) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (abs(tag.lowercase(Locale.ROOT).hashCode()) % 3) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = tag.uppercase(Locale.forLanguageTag("id-ID")),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
    }
}

private fun formatIndonesianDate(timestamp: Long, fallback: SimpleDateFormat): String {
    if (timestamp <= 0L) return ""
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 0L -> fallback.format(Date(timestamp))
        diff < 60_000L -> "Baru saja"
        diff < 3_600_000L -> "${diff / 60_000L} mnt lalu"
        diff < 86_400_000L -> "${diff / 3_600_000L} jam lalu"
        diff < 604_800_000L -> "${diff / 86_400_000L} hari lalu"
        else -> fallback.format(Date(timestamp))
    }
}
