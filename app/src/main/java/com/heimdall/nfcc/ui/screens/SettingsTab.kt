package com.heimdall.nfcc.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.heimdall.nfcc.core.AiClient
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalUriHandler
import com.heimdall.nfcc.R
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.BuildConfig
import com.heimdall.nfcc.core.AppLockManager
import com.heimdall.nfcc.core.AppLogger
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.ChatDiskCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.MediaCompressor
import com.heimdall.nfcc.core.NetworkSecurityHelper
import com.heimdall.nfcc.core.OtaUpdateManager
import com.heimdall.nfcc.core.ResourceSentinel
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.model.AiTier
import com.heimdall.nfcc.model.BasicInfo
import com.heimdall.nfcc.model.User
import com.heimdall.nfcc.security.NativeCryptoBridge
import com.heimdall.nfcc.ui.components.PolicyDocuments
import com.heimdall.nfcc.ui.components.PolicySheetContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val KEY_HIDE_MESSAGE_PREVIEW = "key_hide_message_preview"
private const val KEY_HIDE_NOTIFICATION_PREVIEW_LEGACY = "key_hide_notif_preview"

private val CardIdBlue = Color(0xFF1967D2)
private val CardIdGreen = Color(0xFF188038)
private val SanctionBadgeGreen = Color(0xFF235D2E)
private val SanctionBadgeText = Color(0xFFB7F2BE)
private val OtaIconBadgeOlive = Color(0xFF5A7F00)

// PolicySheetContent moved to ui/components/PolicyDocuments.kt
private enum class ProfileSubPage(val title: String) {
    NONE("Profil"),
    ACCOUNT("Akun"),
    APPEARANCE("Tampilan"),
    PRIVACY("Privasi & Keamanan"),
    STORAGE("Data & Penyimpanan"),
    ABOUT("Tentang"),
    APP_LOG("App Log")
}

private data class MyReportTicketItem(
    val reportId: String,
    val violationType: String,
    val status: String,
    val reportedUsername: String,
    val timestamp: Long,
    val adminNotes: String
)

private data class OtaUpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val releaseNotes: String,
    val downloadUrl: String,
    val publishedAt: Long = 0L,
    val buildPhase: String = "GA",
    val channel: String = "stable"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsTab(
    onSignedOut: () -> Unit = {},
    onFullScreenChanged: (Boolean) -> Unit = {},
    isTabVisible: Boolean = true
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val showFeedback: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }
    val prefs = remember { context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE) }

    val currentUser = FirebaseAuth.getInstance().currentUser
    val cachedProfile = AppMemoryCache.currentUser
    val uid = currentUser?.uid.orEmpty()

    val themeMode by AppSettingsPrefs.themeMode.collectAsState()
    val fontScale by AppSettingsPrefs.fontScale.collectAsState()
    val sentinelState by ResourceSentinel.state.collectAsState()
    val isLockEnabled by AppLockManager.isLockEnabled.collectAsState()
    val aiUsage5hMicro by FirebaseRepository.aiUsage5hMicro.collectAsState()
    val aiUsage30dMicro by FirebaseRepository.aiUsage30dMicro.collectAsState()
    val liveAiPlan by FirebaseRepository.activeAiPlan.collectAsState()

    var showSetupPinScreen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AppLockManager.isEnabled(context)
    }

    LaunchedEffect(uid) {
        FirebaseRepository.observeAiUsage(uid)
    }

    var customNick by remember(uid) {
        mutableStateOf(AppSettingsPrefs.getCustomNickname(context, uid).orEmpty())
    }
    var customUsername by remember(uid) {
        mutableStateOf(
            if (uid.isNotBlank()) prefs.getString("custom_username_$uid", "").orEmpty() else ""
        )
    }
    var customEmail by remember(uid) {
        mutableStateOf(
            if (uid.isNotBlank()) prefs.getString("custom_email_$uid", "").orEmpty() else ""
        )
    }

    var profilePicUrl by remember(uid) { mutableStateOf<String?>(null) }
    var profilePicThumbUrl by remember(uid) { mutableStateOf<String?>(null) }
    var profilePicVersion by remember(uid) { mutableIntStateOf(0) }
    var isUploadingAvatar by remember { mutableStateOf(false) }

    DisposableEffect(uid) {
        if (uid.isBlank()) {
            onDispose {}
        } else {
            val userRef = FirebaseDatabase.getInstance().reference
                .child("registeredUsers")
                .child(uid)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    profilePicUrl = snapshot.child("profilePicUrl").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                    profilePicThumbUrl = snapshot.child("profilePicThumbUrl").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                    val rtdbName = snapshot.child("basicInfo").child("name").getValue(String::class.java)?.trim().orEmpty()
                    val rtdbUsername = snapshot.child("username").getValue(String::class.java)?.trim().orEmpty()
                    val rtdbEmail = snapshot.child("email").getValue(String::class.java)?.trim().orEmpty()
                    val dob = snapshot.child("basicInfo").child("dateOfBirth").getValue(String::class.java)?.trim().orEmpty()
                    val gender = snapshot.child("basicInfo").child("gender").getValue(String::class.java)?.trim().orEmpty()
                    if (rtdbName.isNotBlank()) {
                        customNick = rtdbName
                        prefs.edit().putString("custom_nick_$uid", rtdbName).apply()
                    }
                    if (rtdbUsername.isNotBlank()) {
                        customUsername = rtdbUsername
                        prefs.edit().putString("custom_username_$uid", rtdbUsername).apply()
                    }
                    if (rtdbEmail.isNotBlank()) {
                        customEmail = rtdbEmail
                        prefs.edit().putString("custom_email_$uid", rtdbEmail).apply()
                    }
                    if (rtdbName.isNotBlank() || rtdbUsername.isNotBlank()) {
                        val existing = AppMemoryCache.currentUser ?: User(userId = uid)
                        AppMemoryCache.cacheCurrentUser(
                            uid,
                            existing.copy(
                                userId = uid,
                                basicInfo = existing.basicInfo.copy(
                                    name = rtdbName.ifBlank { existing.basicInfo.name },
                                    dateOfBirth = dob.ifBlank { existing.basicInfo.dateOfBirth },
                                    gender = gender.ifBlank { existing.basicInfo.gender }
                                ),
                                username = rtdbUsername.ifBlank { existing.username }
                            )
                        )
                    }
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            userRef.addValueEventListener(listener)
            onDispose { userRef.removeEventListener(listener) }
        }
    }

    val profilePicBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = profilePicUrl,
        key2 = profilePicVersion
    ) {
        val url = profilePicUrl
        value = if (url.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                        connectTimeout = 10_000
                        readTimeout = 15_000
                        useCaches = profilePicVersion == 0
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { stream ->
                                BitmapFactory.decodeStream(stream)?.asImageBitmap()
                            }
                        } else {
                            null
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
        }
    }

    val profilePicPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (uid.isBlank()) {
            showFeedback("Akun belum siap")
            return@rememberLauncherForActivityResult
        }
        isUploadingAvatar = true
        scope.launch {
            val uploadResult = runCatching {
                withContext(Dispatchers.IO) {
                    val (pic512, pic128) = MediaCompressor.compressProfilePictureDual(context, uri)
                    val sha512 = NativeCryptoBridge.nativeSha256Hex(pic512)
                    val sha128 = NativeCryptoBridge.nativeSha256Hex(pic128)
                    val presign512 = AiClient.presignS3Upload("512.webp", "image/webp", "profile_pic", payloadSha256 = sha512).getOrThrow()
                    val presign128 = AiClient.presignS3Upload("128.webp", "image/webp", "profile_pic", payloadSha256 = sha128).getOrThrow()
                    AiClient.uploadBytesToPresignedUrl(presign512.uploadUrl, pic512, "image/webp", extraHeaders = presign512.uploadHeaders).getOrThrow()
                    AiClient.uploadBytesToPresignedUrl(presign128.uploadUrl, pic128, "image/webp", extraHeaders = presign128.uploadHeaders).getOrThrow()
                    presign512.publicUrl to presign128.publicUrl
                }
            }
            uploadResult
                .onSuccess { (url512, url128) ->
                    FirebaseDatabase.getInstance().reference
                        .child("registeredUsers")
                        .child(uid)
                        .updateChildren(
                            mapOf(
                                "profilePicUrl" to url512,
                                "profilePicThumbUrl" to url128
                            )
                        )
                        .addOnSuccessListener {
                            profilePicUrl = url512
                            profilePicThumbUrl = url128
                            profilePicVersion += 1
                            isUploadingAvatar = false
                            showFeedback("Foto profil diupdate")
                        }
                        .addOnFailureListener { err ->
                            isUploadingAvatar = false
                            showFeedback("Gagal menyimpan foto profil: ${err.localizedMessage ?: "error"}")
                        }
                }
                .onFailure { err ->
                    isUploadingAvatar = false
                    showFeedback("Gagal upload foto profil: ${err.localizedMessage ?: "error"}")
                }
        }
    }

    val launchProfilePicPicker: () -> Unit = {
        if (!isUploadingAvatar) {
            AppLockManager.grantTemporaryBypass()
            profilePicPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    var subPage by remember { mutableStateOf(ProfileSubPage.NONE) }

    BackHandler(enabled = subPage != ProfileSubPage.NONE && !showSetupPinScreen) {
        subPage = ProfileSubPage.NONE
    }

    LaunchedEffect(showSetupPinScreen, subPage) {
        onFullScreenChanged(showSetupPinScreen || subPage != ProfileSubPage.NONE)
    }

    DisposableEffect(Unit) {
        onDispose { onFullScreenChanged(false) }
    }

    var meteredOverride by remember { mutableStateOf(AppSettingsPrefs.getMeteredOverride(context)) }
    var hidePreview by remember {
        mutableStateOf(
            prefs.getBoolean(
                KEY_HIDE_MESSAGE_PREVIEW,
                prefs.getBoolean(KEY_HIDE_NOTIFICATION_PREVIEW_LEGACY, false)
            )
        )
    }
    val biometricAvailable = remember { AppLockManager.isBiometricAvailable(context) }
    var biometricEnabled by remember { mutableStateOf(AppLockManager.isBiometricEnabled(context)) }
    var autoLockTimeoutMs by remember { mutableLongStateOf(AppLockManager.getAutoLockTimeoutMs(context)) }

    if (showSetupPinScreen) {
        SetupPinScreen(
            onBack = { showSetupPinScreen = false },
            onPinSaved = {
                showSetupPinScreen = false
                biometricEnabled = AppLockManager.isBiometricEnabled(context)
                Toast.makeText(context, "Kunci aplikasi aktif", Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    var cacheBytes by remember { mutableLongStateOf(0L) }
    var isClearingCache by remember { mutableStateOf(false) }
    var activePlanVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) { ChatDiskCache.getCacheSizeBytes(context) }
    }

    // Dialog & Sheet states
    var showIdCardDialog by remember { mutableStateOf(false) }
    var showEditNickDialog by remember { mutableStateOf(false) }
    var showEditUsernameDialog by remember { mutableStateOf(false) }
    var showEditEmailDialog by remember { mutableStateOf(false) }
    var showResetPasswordDialog by remember { mutableStateOf(false) }
    var showRedeemCodeDialog by remember { mutableStateOf(false) }
    var showPricelistSheet by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showReportStatusSheet by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<OtaUpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf<Float?>(null) }
    var updateChannel by remember { mutableStateOf(AppSettingsPrefs.getUpdateChannel(context)) }
    var showUpdateChannelDialog by remember { mutableStateOf(false) }
    var showInsiderWarningDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAppLockManageDialog by remember { mutableStateOf(false) }
    var showAutoLockTimeoutDialog by remember { mutableStateOf(false) }
    var activePolicySheet by remember { mutableStateOf<PolicySheetContent?>(null) }

    val versionCode = remember { OtaUpdateManager.getAppVersionCode(context) }

    val rawUsername = customUsername.ifBlank {
        cachedProfile?.username?.takeIf { it.isNotBlank() } ?: ""
    }
    val displayName = customNick.ifBlank {
        cachedProfile?.basicInfo?.name?.takeIf { it.isNotBlank() }
            ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: rawUsername.removePrefix("@").takeIf { it.isNotBlank() }
            ?: "Pengguna"
    }
    val usernameHandle = if (rawUsername.isNotBlank()) "@${rawUsername.removePrefix("@")}" else ""
    val email = customEmail.ifBlank {
        currentUser?.email?.takeIf { it.isNotBlank() } ?: "Tidak ada email"
    }
    val initialChar = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    val activePlan = liveAiPlan ?: remember(context, activePlanVersion) { AppSettingsPrefs.getActiveAiPlan(context) }
    val activeTier = activePlan?.tier ?: AiTier.FREE
    val isFreeTier = activeTier == AiTier.FREE
    val used5hMicroUsd = aiUsage5hMicro.coerceAtLeast(0L)
    val used30dMicroUsd = aiUsage30dMicro.coerceAtLeast(0L)
    val limit5hMicroUsd = activeTier.dailyLimit.toLong()
    val limit30dMicroUsd = activeTier.monthlyLimit.toLong()
    val remaining5hMicroUsd = (limit5hMicroUsd - used5hMicroUsd).coerceAtLeast(0L)
    val remaining30dMicroUsd = (limit30dMicroUsd - used30dMicroUsd).coerceAtLeast(0L)
    val remaining5hPct = if (limit5hMicroUsd > 0L) {
        ((remaining5hMicroUsd * 100L) / limit5hMicroUsd).toInt().coerceIn(0, 100)
    } else 0
    val remaining30dPct = if (limit30dMicroUsd > 0L) {
        ((remaining30dMicroUsd * 100L) / limit30dMicroUsd).toInt().coerceIn(0, 100)
    } else 0
    val dailyFraction = if (limit5hMicroUsd > 0L) {
        (remaining5hMicroUsd.toFloat() / limit5hMicroUsd.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val tierSummary = remember(activePlan, activeTier) {
        if (activeTier == AiTier.FREE) {
            "Tingkat Gratis · ${activeTier.modelDescription}"
        } else {
            val duration = when {
                activePlan == null -> "Gratis · Harian"
                activePlan.isLifetime -> "Seumur Hidup · Permanen"
                else -> "${activePlan.durationDays} Hari"
            }
            "Tingkat ${activeTier.level} · $duration · ${activeTier.modelDescription}"
        }
    }

    val autoLockTimeoutLabel = remember(autoLockTimeoutMs) {
        when (autoLockTimeoutMs) {
            0L -> "Segera"
            60_000L -> "1 menit"
            300_000L -> "5 menit"
            900_000L -> "15 menit"
            else -> "${(autoLockTimeoutMs / 60_000L).coerceAtLeast(1L)} menit"
        }
    }

    val animatedDailyFraction by animateFloatAsState(
        targetValue = dailyFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "quotaFraction"
    )

    val isDataSaverSwitchOn = meteredOverride == "enabled" ||
        (meteredOverride == "auto" && sentinelState.isMeteredActive)

    if (subPage == ProfileSubPage.APP_LOG && BuildConfig.ENABLE_APP_LOG) {
        AppLogScreen(onBack = { subPage = ProfileSubPage.NONE })
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (subPage != ProfileSubPage.NONE) {
                        IconButton(onClick = { subPage = ProfileSubPage.NONE }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali"
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = subPage.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (subPage == ProfileSubPage.NONE) {
            // Centered Avatar Header (tappable M3E circle with edit badge)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(84.dp)) {
                        Surface(
                            onClick = launchProfilePicPicker,
                            enabled = !isUploadingAvatar,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(80.dp)
                                .align(Alignment.Center)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val avatarBitmap = profilePicBitmap
                                when {
                                    isUploadingAvatar -> {
                                        LoadingIndicator(modifier = Modifier.size(32.dp))
                                    }
                                    avatarBitmap != null -> {
                                        Image(
                                            bitmap = avatarBitmap,
                                            contentDescription = "Foto profil",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = initialChar,
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        FilledTonalIconButton(
                            onClick = launchProfilePicPicker,
                            enabled = !isUploadingAvatar,
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = "Ubah foto profil",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = usernameHandle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Identity Card shortcut (no filler subtitle)
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                SegmentedListItem(
                    onClick = { showIdCardDialog = true },
                    shapes = ListItemDefaults.segmentedShapes(0, 1),
                    colors = segColors,
                    leadingContent = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                    trailingContent = {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    content = { Text("ID Anggota") }
                )
            }

            // 2. Heimdall AI (single flat surface, no card-inside-card, native LinearWavyProgressIndicator)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Heimdall AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!isFreeTier) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = activeTier.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tierSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sisa kuota 5 jam",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$remaining5hPct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearWavyProgressIndicator(
                            progress = { animatedDailyFraction },
                            amplitude = { if (isTabVisible && animatedDailyFraction > 0f) 1f else 0f },
                            waveSpeed = if (isTabVisible && animatedDailyFraction > 0f) 40.dp else 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Sisa kuota 30 hari: $remaining30dPct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FilledTonalButton(
                            onClick = { showRedeemCodeDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Pakai kode tier")
                        }

                        OutlinedButton(
                            onClick = { showPricelistSheet = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Daftar harga")
                        }

                        val uriHandler = LocalUriHandler.current
                        Text(
                            text = "donasi buat dapetin kode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        FilledTonalButton(
                            onClick = {
                                AppLogger.action("Profile", "open_trakteer")
                                runCatching { uriHandler.openUri("https://trakteer.id/empat7") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFBE1E2D),
                                contentColor = Color.White
                            )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_trakteer),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Trakteer")
                        }
                    }
                }
            }

            // 3. Profile Sub-Page Navigation (T9)
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    val navItems = buildList {
                        add(Triple(ProfileSubPage.ACCOUNT, Icons.Outlined.PersonOutline, "Akun"))
                        add(Triple(ProfileSubPage.APPEARANCE, Icons.Outlined.Palette, "Tampilan"))
                        add(Triple(ProfileSubPage.PRIVACY, Icons.Outlined.Shield, "Privasi & Keamanan"))
                        add(Triple(ProfileSubPage.STORAGE, Icons.Outlined.Storage, "Data & Penyimpanan"))
                        add(Triple(ProfileSubPage.ABOUT, Icons.Outlined.Info, "Tentang"))
                        if (BuildConfig.ENABLE_APP_LOG) {
                            add(Triple(ProfileSubPage.APP_LOG, Icons.Outlined.Terminal, "App Log"))
                        }
                    }
                    navItems.forEachIndexed { idx, (target, icon, label) ->
                        SegmentedListItem(
                            onClick = {
                                AppLogger.nav("Profile", "open=${target.name}")
                                subPage = target
                            },
                            shapes = ListItemDefaults.segmentedShapes(idx, navItems.size),
                            colors = segColors,
                            leadingContent = { Icon(icon, contentDescription = null) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            content = { Text(label) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { showSignOutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Logout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            }

            // --- Sub-Page: Akun ---
            if (subPage == ProfileSubPage.ACCOUNT) {
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = { showEditNickDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(0, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        content = { Text("Nama Panggilan") }
                    )
                    SegmentedListItem(
                        onClick = { showEditUsernameDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(1, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.AlternateEmail, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(usernameHandle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        content = { Text("Username") }
                    )
                    SegmentedListItem(
                        onClick = { showEditEmailDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(2, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(email, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        content = { Text("Email") }
                    )
                    SegmentedListItem(
                        onClick = { showResetPasswordDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(3, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text("Reset via email") },
                        content = { Text("Password") }
                    )
                }
            }
            }

            // --- Sub-Page: Tampilan ---
            if (subPage == ProfileSubPage.APPEARANCE) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    PillSegmentRow(
                        options = listOf(
                            "system" to "Sistem",
                            "light" to "Terang",
                            "dark" to "Gelap"
                        ),
                        selectedKey = themeMode,
                        onSelect = { AppSettingsPrefs.setThemeMode(context, it) }
                    )
                    Text(
                        text = "Ukuran Teks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    PillSegmentRow(
                        options = listOf(
                            "small" to "Kecil",
                            "default" to "Bawaan",
                            "large" to "Besar"
                        ),
                        selectedKey = if (fontScale == "xlarge") "large" else fontScale,
                        onSelect = { AppSettingsPrefs.setFontScale(context, it) }
                    )
                }
            }
            }

            // --- Sub-Page: Privasi & Keamanan ---
            if (subPage == ProfileSubPage.PRIVACY) {
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = {
                            if (isLockEnabled) showAppLockManageDialog = true else showSetupPinScreen = true
                        },
                        shapes = ListItemDefaults.segmentedShapes(0, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(if (isLockEnabled) "Aktif" else "Nonaktif") },
                        content = { Text("Kunci Aplikasi") }
                    )
                    SegmentedListItem(
                        onClick = {
                            if (biometricAvailable && isLockEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val next = !biometricEnabled
                                AppLockManager.setBiometricEnabled(context, next)
                                biometricEnabled = AppLockManager.isBiometricEnabled(context)
                            }
                        },
                        shapes = ListItemDefaults.segmentedShapes(1, 4),
                        colors = segColors,
                        enabled = biometricAvailable && isLockEnabled,
                        leadingContent = { Icon(Icons.Outlined.Fingerprint, contentDescription = null) },
                        trailingContent = {
                            Switch(
                                checked = biometricEnabled,
                                enabled = biometricAvailable && isLockEnabled,
                                onCheckedChange = { enabled ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    AppLockManager.setBiometricEnabled(context, enabled)
                                    biometricEnabled = AppLockManager.isBiometricEnabled(context)
                                }
                            )
                        },
                        supportingContent = if (!biometricAvailable) {
                            { Text("Tidak tersedia di perangkat ini") }
                        } else null,
                        content = { Text("Buka Kunci Biometrik") }
                    )
                    SegmentedListItem(
                        onClick = { showAutoLockTimeoutDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(2, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Timer, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(autoLockTimeoutLabel) },
                        content = { Text("Kunci Otomatis") }
                    )
                    SegmentedListItem(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = !hidePreview
                            hidePreview = next
                            prefs.edit()
                                .putBoolean(KEY_HIDE_MESSAGE_PREVIEW, next)
                                .putBoolean(KEY_HIDE_NOTIFICATION_PREVIEW_LEGACY, next)
                                .apply()
                        },
                        shapes = ListItemDefaults.segmentedShapes(3, 4),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.NotificationsNone, contentDescription = null) },
                        trailingContent = {
                            Switch(
                                checked = hidePreview,
                                onCheckedChange = { enabled ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    hidePreview = enabled
                                    prefs.edit()
                                        .putBoolean(KEY_HIDE_MESSAGE_PREVIEW, enabled)
                                        .putBoolean(KEY_HIDE_NOTIFICATION_PREVIEW_LEGACY, enabled)
                                        .apply()
                                }
                            )
                        },
                        content = { Text("Sembunyikan Preview Pesan") }
                    )
                }
            }
            }

            // --- Sub-Page: Data & Penyimpanan ---
            if (subPage == ProfileSubPage.STORAGE) {
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = { showClearCacheDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(0, 2),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.CleaningServices, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(ChatDiskCache.formatByteSize(cacheBytes)) },
                        content = { Text("Bersihin cache") }
                    )
                    SegmentedListItem(
                        onClick = {
                            val next = if (isDataSaverSwitchOn) "auto" else "enabled"
                            meteredOverride = next
                            prefs.edit().putString(AppSettingsPrefs.KEY_METERED_OVERRIDE, next).apply()
                            ResourceSentinel.recomputeState()
                        },
                        shapes = ListItemDefaults.segmentedShapes(1, 2),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Download, contentDescription = null) },
                        trailingContent = {
                            Switch(
                                checked = isDataSaverSwitchOn,
                                onCheckedChange = { enabled ->
                                    val next = if (enabled) "enabled" else "auto"
                                    meteredOverride = next
                                    prefs.edit().putString(AppSettingsPrefs.KEY_METERED_OVERRIDE, next).apply()
                                    ResourceSentinel.recomputeState()
                                }
                            )
                        },
                        supportingContent = { Text(sentinelState.meteredSubtitle) },
                        content = { Text("Mode Hemat Data") }
                    )
                }
            }
            }

            // --- Sub-Page: Tentang ---
            if (subPage == ProfileSubPage.ABOUT) {
            item {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = {
                            if (isCheckingUpdate) return@SegmentedListItem
                            isCheckingUpdate = true
                            val selectedChannel = updateChannel
                            val dbRef = FirebaseDatabase.getInstance().reference

                            fun evaluateUpdate(update: OtaUpdateInfo?) {
                                isCheckingUpdate = false
                                if (update != null &&
                                    OtaUpdateManager.isPhaseAllowedForChannel(update.buildPhase, selectedChannel) &&
                                    update.versionCode > versionCode
                                ) {
                                    availableUpdate = update
                                } else {
                                    showFeedback("Sudah versi terbaru (${OtaUpdateManager.formatVersionBuild(context)})")
                                }
                            }

                            fun checkFallbackUpdate() {
                                dbRef.child("appUpdates").child("latest")
                                    .addListenerForSingleValueEvent(object : ValueEventListener {
                                        override fun onDataChange(snapshot: DataSnapshot) {
                                            evaluateUpdate(parseOtaUpdateSnapshot(snapshot))
                                        }

                                        override fun onCancelled(error: DatabaseError) {
                                            isCheckingUpdate = false
                                            showFeedback("Gagal cek update. Coba lagi bentar.")
                                        }
                                    })
                            }

                            dbRef.child("appConfig").child("updateChannels").child(selectedChannel.key)
                                .addListenerForSingleValueEvent(object : ValueEventListener {
                                    override fun onDataChange(snapshot: DataSnapshot) {
                                        val channelUpdate = parseOtaUpdateSnapshot(snapshot)
                                        if (channelUpdate != null) {
                                            evaluateUpdate(channelUpdate)
                                        } else {
                                            checkFallbackUpdate()
                                        }
                                    }

                                    override fun onCancelled(error: DatabaseError) {
                                        checkFallbackUpdate()
                                    }
                                })
                        },
                        shapes = ListItemDefaults.segmentedShapes(0, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.SystemUpdateAlt, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = {
                            Text(if (isCheckingUpdate) "Ngecek update..." else OtaUpdateManager.formatVersionBuild(context))
                        },
                        content = { Text("Cek Update") }
                    )
                    SegmentedListItem(
                        onClick = { showUpdateChannelDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(1, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text(updateChannel.label) },
                        content = { Text("Channel update") }
                    )
                    SegmentedListItem(
                        onClick = { activePolicySheet = PolicyDocuments.privacyPolicy },
                        shapes = ListItemDefaults.segmentedShapes(2, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Kebijakan Privasi") }
                    )
                    SegmentedListItem(
                        onClick = { activePolicySheet = PolicyDocuments.termsOfService },
                        shapes = ListItemDefaults.segmentedShapes(3, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Ketentuan Layanan") }
                    )
                    SegmentedListItem(
                        onClick = { activePolicySheet = PolicyDocuments.communityGuidelines },
                        shapes = ListItemDefaults.segmentedShapes(4, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Groups, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Panduan Komunitas") }
                    )
                    SegmentedListItem(
                        onClick = { activePolicySheet = PolicyDocuments.childSafetyPolicy },
                        shapes = ListItemDefaults.segmentedShapes(5, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = { Text("13+") },
                        content = { Text("Kebijakan Usia & Keselamatan Anak") }
                    )
                    SegmentedListItem(
                        onClick = { showReportStatusSheet = true },
                        shapes = ListItemDefaults.segmentedShapes(6, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Status Laporan Saya") }
                    )
                    SegmentedListItem(
                        onClick = { activePolicySheet = PolicyDocuments.openSourceLicenses },
                        shapes = ListItemDefaults.segmentedShapes(7, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Lisensi Open Source") }
                    )
                    SegmentedListItem(
                        onClick = { showAboutDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(8, 9),
                        colors = segColors,
                        leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text("Tentang NFCC") }
                    )
                }
            }
            }
        }
    }

    // --- Dialogs & Sheets ---

    if (showIdCardDialog) {
        HeimdallIdCardDialog(
            displayName = displayName,
            usernameHandle = usernameHandle,
            uuid = uid.ifBlank { "J5diakhM0IWbZT6RyfmvZ2kX8Zg1" },
            onDismiss = { showIdCardDialog = false },
            onShare = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "IDENTIFIKASI HEIMDALL\nNama: $displayName\nUsername: $usernameHandle\nUUID: $uid\nStatus: Anggota Tetap"
                    )
                }
                AppLockManager.grantTemporaryBypass()
                context.startActivity(Intent.createChooser(intent, "Bagikan ID Anggota"))
            },
            onSavePdf = {
                scope.launch {
                    val savedFile = withContext(Dispatchers.IO) {
                        generateHeimdallIdPdf(
                            context = context,
                            displayName = displayName,
                            usernameHandle = usernameHandle,
                            uuid = uid.ifBlank { "J5diakhM0IWbZT6RyfmvZ2kX8Zg1" }
                        )
                    }
                    if (savedFile != null) {
                        cacheBytes = ChatDiskCache.getCacheSizeBytes(context)
                        showFeedback("PDF disimpan: ${savedFile.name}")
                    } else {
                        showFeedback("Gagal membuat file PDF")
                    }
                }
            }
        )
    }

    if (showEditNickDialog) {
        ProfileSingleFieldDialog(
            title = "Nama Panggilan",
            initialValue = customNick.ifBlank { displayName },
            onDismiss = { showEditNickDialog = false },
            onSave = { rawValue ->
                val cleaned = rawValue.trim()
                if (cleaned.isNotBlank()) {
                    if (uid.isNotBlank()) {
                        prefs.edit().putString("custom_nick_$uid", cleaned).apply()
                        val existing = AppMemoryCache.currentUser ?: User(userId = uid, username = rawUsername)
                        val updated = existing.copy(
                            basicInfo = existing.basicInfo.copy(name = cleaned)
                        )
                        AppMemoryCache.cacheCurrentUser(uid, updated)
                        FirebaseDatabase.getInstance()
                            .reference
                            .child("registeredUsers")
                            .child(uid)
                            .child("basicInfo")
                            .child("name")
                            .setValue(cleaned)
                            .addOnSuccessListener {
                                showFeedback("Nama panggilan diupdate")
                            }
                            .addOnFailureListener {
                                showFeedback("Disimpan lokal (gagal sinkron server)")
                            }
                    }
                    customNick = cleaned
                }
                showEditNickDialog = false
            }
        )
    }

    if (showEditUsernameDialog) {
        ProfileSingleFieldDialog(
            title = "Nama Pengguna",
            initialValue = rawUsername.removePrefix("@"),
            prefix = "@",
            onDismiss = { showEditUsernameDialog = false },
            onSave = { rawValue ->
                val cleaned = rawValue.trim().removePrefix("@").replace(" ", "")
                if (cleaned.isNotBlank()) {
                    if (uid.isNotBlank()) {
                        prefs.edit().putString("custom_username_$uid", cleaned).apply()
                        val existing = AppMemoryCache.currentUser ?: User(
                            userId = uid,
                            basicInfo = BasicInfo(name = displayName)
                        )
                        val updated = existing.copy(username = cleaned)
                        AppMemoryCache.cacheCurrentUser(uid, updated)
                        FirebaseDatabase.getInstance()
                            .reference
                            .child("registeredUsers")
                            .child(uid)
                            .child("username")
                            .setValue(cleaned)
                            .addOnSuccessListener {
                                showFeedback("Nama pengguna diupdate")
                            }
                            .addOnFailureListener {
                                showFeedback("Disimpan lokal (gagal sinkron server)")
                            }
                    }
                    customUsername = cleaned
                }
                showEditUsernameDialog = false
            }
        )
    }

    if (showEditEmailDialog) {
        ProfileSingleFieldDialog(
            title = "Email",
            initialValue = if (email == "Tidak ada email") "" else email,
            onDismiss = { showEditEmailDialog = false },
            onSave = { rawValue ->
                val cleaned = rawValue.trim()
                if (cleaned.isNotBlank()) {
                    if (uid.isNotBlank()) {
                        prefs.edit().putString("custom_email_$uid", cleaned).apply()
                        val existing = AppMemoryCache.currentUser ?: User(
                            userId = uid,
                            basicInfo = BasicInfo(name = displayName),
                            username = rawUsername
                        )
                        AppMemoryCache.cacheCurrentUser(uid, existing)
                        FirebaseDatabase.getInstance()
                            .reference
                            .child("registeredUsers")
                            .child(uid)
                            .child("email")
                            .setValue(cleaned)
                            .addOnSuccessListener {
                                showFeedback("Email diupdate")
                            }
                            .addOnFailureListener {
                                showFeedback("Disimpan lokal (gagal sinkron server)")
                            }
                    } else {
                        showFeedback("Email diupdate")
                    }
                    customEmail = cleaned
                }
                showEditEmailDialog = false
            }
        )
    }

    if (showResetPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showResetPasswordDialog = false },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Reset Password",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Kirim link reset password ke $email?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { showResetPasswordDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetPasswordDialog = false
                        if (currentUser?.email.isNullOrBlank()) {
                            showFeedback("Email tidak tersedia.")
                        } else {
                            FirebaseAuth.getInstance().sendPasswordResetEmail(currentUser.email!!)
                                .addOnSuccessListener {
                                    showFeedback("Link reset password sudah dikirim.")
                                }
                                .addOnFailureListener { e ->
                                    showFeedback(e.localizedMessage ?: "Gagal kirim link.")
                                }
                        }
                    }
                ) {
                    Text("Kirim", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showPricelistSheet) {
        AiPricelistSheet(
            onDismiss = { showPricelistSheet = false }
        )
    }

    if (showRedeemCodeDialog) {
        RedeemTierCodeDialog(
            onDismiss = { showRedeemCodeDialog = false },
            onRedeem = { code ->
                showRedeemCodeDialog = false
                val codeHash = NativeCryptoBridge.nativeSha256Hex(code.toByteArray(Charsets.UTF_8))
                val redeemedRef = FirebaseRepository.rootRef.child("redeemedCodes").child(codeHash)
                val localPrefs = context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
                val localRedeemed = localPrefs.getStringSet(AppSettingsPrefs.KEY_REDEEMED_CODES_SET, emptySet()).orEmpty()

                if (codeHash in localRedeemed) {
                    showFeedback("Kode sudah pernah ditukarkan pada perangkat ini.")
                    return@RedeemTierCodeDialog
                }

                redeemedRef.get()
                    .addOnSuccessListener { snapshot ->
                        if (snapshot.exists()) {
                            localPrefs.edit()
                                .putStringSet(AppSettingsPrefs.KEY_REDEEMED_CODES_SET, localRedeemed + codeHash)
                                .apply()
                            showFeedback("Kode sudah pernah ditukarkan.")
                        } else {
                            scope.launch {
                                val res = AiClient.redeemCode(code)
                                res.onSuccess { redeemed ->
                                    val now = FirebaseRepository.serverNowMs()
                                    redeemedRef.setValue(
                                        mapOf(
                                            "uid" to uid,
                                            "planId" to redeemed.planId,
                                            "redeemedAt" to now
                                        )
                                    )
                                    if (uid.isNotBlank()) {
                                        FirebaseRepository.rootRef
                                            .child("registeredUsers")
                                            .child(uid)
                                            .child("aiSubscription")
                                            .setValue(
                                                buildMap<String, Any> {
                                                    put("tier", redeemed.planId)
                                                    put("expiresAt", redeemed.expiresAt)
                                                    put("codeHash", redeemed.codeHash)
                                                    if (redeemed.subscriptionToken.isNotBlank()) {
                                                        put("subscriptionToken", redeemed.subscriptionToken)
                                                    }
                                                }
                                            )
                                    }
                                    val sig = NativeCryptoBridge.nativeComputeSubscriptionSig(
                                        context,
                                        redeemed.planId,
                                        redeemed.expiresAt
                                    )
                                    AppSettingsPrefs.saveAiSubscription(
                                        context,
                                        redeemed.planId,
                                        redeemed.expiresAt,
                                        sig,
                                        redeemed.subscriptionToken
                                    )
                                    localPrefs.edit()
                                        .putStringSet(AppSettingsPrefs.KEY_REDEEMED_CODES_SET, localRedeemed + redeemed.codeHash)
                                        .apply()
                                    activePlanVersion++
                                    val activatedPlanLabel = com.heimdall.nfcc.model.AiSubscriptionPlan.fromId(redeemed.planId)?.displayLabel
                                        ?: redeemed.tier
                                    showFeedback("$activatedPlanLabel aktif.")
                                }.onFailure { err ->
                                    showFeedback(err.localizedMessage ?: "Kode tidak valid.")
                                }
                            }
                        }
                    }
                    .addOnFailureListener {
                        showFeedback("Gagal cek status kode. Coba lagi.")
                    }
            }
        )
    }

    if (showClearCacheDialog) {
        val sizeText = ChatDiskCache.formatByteSize(cacheBytes)
        AlertDialog(
            onDismissRequest = { if (!isClearingCache) showClearCacheDialog = false },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Hapus Cache\nSementara",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Hapus $sizeText cache sementara, file sementara, dan paket update yang sudah di-download? Pesan dan akun kamu tidak akan terhapus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearCacheDialog = false },
                    enabled = !isClearingCache
                ) {
                    Text("Batal", color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isClearingCache = true
                        scope.launch {
                            val remaining = withContext(Dispatchers.IO) {
                                try {
                                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                } catch (_: Exception) {
                                }
                                ChatDiskCache.getCacheSizeBytes(context)
                            }
                            cacheBytes = remaining
                            isClearingCache = false
                            showClearCacheDialog = false
                            showFeedback("Cache sementara telah dibersihkan.")
                        }
                    },
                    enabled = !isClearingCache,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isClearingCache) "Membersihkan..." else "Bersihin")
                }
            }
        )
    }

    if (showAppLockManageDialog) {
        AlertDialog(
            onDismissRequest = { showAppLockManageDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Kelola Kunci Aplikasi",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "PIN 4 digit aktif dengan kunci otomatis: $autoLockTimeoutLabel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAppLockManageDialog = false
                            showSetupPinScreen = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Password,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ubah PIN", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAppLockManageDialog = false
                            AppLockManager.lockNow()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kunci Sekarang", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showAppLockManageDialog = false
                            AppLockManager.disableLock(context)
                            biometricEnabled = false
                            showFeedback("Kunci aplikasi dinonaktifkan")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Nonaktifkan Kunci",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppLockManageDialog = false }) {
                    Text("Tutup", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showAutoLockTimeoutDialog) {
        val timeoutOptions = listOf(
            0L to "Segera",
            60_000L to "1 menit",
            300_000L to "5 menit",
            900_000L to "15 menit"
        )
        AlertDialog(
            onDismissRequest = { showAutoLockTimeoutDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Kunci Otomatis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    timeoutOptions.forEachIndexed { index, (ms, label) ->
                        val isSelected = autoLockTimeoutMs == ms
                        SegmentedListItem(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                AppLockManager.setAutoLockTimeoutMs(context, ms)
                                autoLockTimeoutMs = ms
                                showAutoLockTimeoutDialog = false
                                Toast.makeText(
                                    context,
                                    "Kunci otomatis diatur ke $label",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shapes = ListItemDefaults.segmentedShapes(index, timeoutOptions.size),
                            colors = segColors,
                            trailingContent = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Terpilih",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else null,
                            content = { Text(label) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAutoLockTimeoutDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showReportStatusSheet) {
        ReportStatusBottomSheet(
            uid = uid,
            localTicketIds = AppSettingsPrefs.getMyReportTickets(context),
            onDismiss = { showReportStatusSheet = false }
        )
    }

    availableUpdate?.let { updateInfo ->
        OtaUpdateAvailableSheet(
            update = updateInfo,
            isDownloading = isDownloadingUpdate,
            downloadProgress = updateDownloadProgress,
            onDismiss = {
                if (!isDownloadingUpdate) {
                    availableUpdate = null
                    updateDownloadProgress = null
                }
            },
            onDownload = {
                if (isDownloadingUpdate) return@OtaUpdateAvailableSheet
                if (!OtaUpdateManager.isSafeHttpsUrl(updateInfo.downloadUrl)) {
                    Toast.makeText(
                        context,
                        "Link download belum tersedia.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@OtaUpdateAvailableSheet
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    Toast.makeText(
                        context,
                        "Izinkan pemasangan aplikasi dari sumber tidak dikenal.",
                        Toast.LENGTH_LONG
                    ).show()
                    try {
                        val settingsIntent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(settingsIntent)
                    } catch (_: Exception) {
                        Toast.makeText(
                            context,
                            "Tidak dapat membuka pengaturan izin pemasangan.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@OtaUpdateAvailableSheet
                }

                isDownloadingUpdate = true
                updateDownloadProgress = 0f
                scope.launch {
                    val resultFile = downloadOtaApk(
                        context = context,
                        initialUrl = updateInfo.downloadUrl,
                        versionName = updateInfo.versionName,
                        onProgress = { progress -> updateDownloadProgress = progress }
                    )
                    isDownloadingUpdate = false
                    updateDownloadProgress = null
                    if (resultFile != null) {
                        availableUpdate = null
                        cacheBytes = ChatDiskCache.getCacheSizeBytes(context)
                        try {
                            val apkUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                resultFile
                            )
                            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(apkUri, "application/vnd.android.package-archive")
                                addFlags(
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                )
                            }
                            context.startActivity(installIntent)
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "Gagal buka APK installer.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        Toast.makeText(
                            context,
                            "Download atau verifikasi APK update gagal. Coba lagi.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    if (showUpdateChannelDialog) {
        val channels = listOf(
            Triple(
                OtaUpdateManager.UpdateChannel.STABLE,
                "Stable",
                "Rilis stabil dan teruji"
            ),
            Triple(
                OtaUpdateManager.UpdateChannel.INSIDER,
                "Insider",
                "Akses awal build Beta dan Pre-release"
            )
        )
        AlertDialog(
            onDismissRequest = { showUpdateChannelDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Channel update",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val segColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    channels.forEachIndexed { index, (channel, label, desc) ->
                        val isSelected = updateChannel == channel
                        SegmentedListItem(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (channel == updateChannel) {
                                    showUpdateChannelDialog = false
                                } else if (channel == OtaUpdateManager.UpdateChannel.INSIDER) {
                                    showUpdateChannelDialog = false
                                    showInsiderWarningDialog = true
                                } else {
                                    AppSettingsPrefs.setUpdateChannel(context, channel)
                                    updateChannel = channel
                                    showUpdateChannelDialog = false
                                    showFeedback("Channel update diubah ke ${channel.label}")
                                }
                            },
                            shapes = ListItemDefaults.segmentedShapes(index, channels.size),
                            colors = segColors,
                            trailingContent = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Terpilih",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else null,
                            supportingContent = { Text(desc) },
                            content = { Text(label) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUpdateChannelDialog = false }) {
                    Text("Tutup", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showInsiderWarningDialog) {
        AlertDialog(
            onDismissRequest = { showInsiderWarningDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Pindah ke channel Insider?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Build Insider itu versi Beta/Pre-release dan belum stabil. Mungkin ada bug, crash, atau fitur yang berubah. Kalau nemu bug, DM @gresser ya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { showInsiderWarningDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppSettingsPrefs.setUpdateChannel(
                            context,
                            OtaUpdateManager.UpdateChannel.INSIDER
                        )
                        updateChannel = OtaUpdateManager.UpdateChannel.INSIDER
                        showInsiderWarningDialog = false
                        showFeedback("Channel update diubah ke Insider")
                    }
                ) {
                    Text(
                        text = "Tetap pindah",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "NFCC",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "NF Community Center\nHeimdall Technology\nVersi ${OtaUpdateManager.formatVersionBuild(context)}\nLisensi: GNU AGPL-3.0",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(
                        text = "OK",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Logout dari NFCC?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Cache lokal dan pengaturan kunci aplikasi pada perangkat ini akan dibersihkan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Batal") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        SanctionsManager.clear()
                        FirebaseAuth.getInstance().signOut()
                        AppSettingsPrefs.clearAllUserDataOnLogout(context)
                        FirebaseRepository.clearSession()
                        onSignedOut()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Logout")
                }
            }
        )
    }

    activePolicySheet?.let { policy ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activePolicySheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = policy.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { activePolicySheet = null }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup"
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = policy.body,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeimdallIdCardDialog(
    displayName: String,
    usernameHandle: String,
    uuid: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onSavePdf: () -> Unit
) {
    val issuedDate = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "IDENTIFIKASI HEIMDALL",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )

                // White Official PDF Preview Card
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "IDENTIFIKASI HEIMDALL",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1C1E)
                        )
                        Text(
                            text = "NF COMMUNITY CENTER · KREDENSIAL ANGGOTA RESMI",
                            fontSize = 9.sp,
                            color = Color(0xFF6B7280)
                        )
                        HorizontalDivider(color = Color(0xFFE5E7EB), modifier = Modifier.padding(vertical = 2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                IdCardField("NAMA PENGGUNA", usernameHandle, CardIdBlue)
                                IdCardField("NAMA ANGGOTA", displayName, Color(0xFF111827))
                                IdCardField("TANGGAL DITERBITKAN", issuedDate, Color(0xFF111827))
                                IdCardField("UUID", uuid, Color(0xFF374151), maxLines = 1)
                                IdCardField("BERLAKU HINGGA", "Anggota Tetap", CardIdGreen)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF9FAFB),
                                    border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                                ) {
                                    StylizedQrCode(
                                        seed = "$uuid|$usernameHandle",
                                        modifier = Modifier
                                            .size(84.dp)
                                            .padding(6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "PINDAI UNTUK VERIFIKASI",
                                    fontSize = 9.sp,
                                    color = Color(0xFF6B7280)
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFFE5E7EB), modifier = Modifier.padding(top = 2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("TERENKRIPSI AMAN", fontSize = 9.sp, color = Color(0xFF9CA3AF))
                            Text("HEIMDALL TECHNOLOGIES", fontSize = 9.sp, color = Color(0xFF9CA3AF))
                        }
                    }
                }

                Text(
                    text = "Pratinjau Resmi PDF dengan Kode QR",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onSavePdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun IdCardField(
    label: String,
    value: String,
    valueColor: Color,
    maxLines: Int = 2
) {
    Column {
        Text(
            text = label,
            fontSize = 9.sp,
            color = Color(0xFF6B7280),
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            fontSize = 8.5.sp,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StylizedQrCode(seed: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val grid = 21
        val cell = size.width / grid
        val ink = Color(0xFF111827)

        fun drawFinder(startX: Int, startY: Int) {
            for (y in 0 until 7) {
                for (x in 0 until 7) {
                    val border = x == 0 || x == 6 || y == 0 || y == 6
                    val center = x in 2..4 && y in 2..4
                    if (border || center) {
                        drawRect(
                            color = ink,
                            topLeft = Offset((startX + x) * cell, (startY + y) * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(grid - 7, 0)
        drawFinder(0, grid - 7)

        val hashSeed = abs(seed.hashCode())
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                val inTopLeft = x < 8 && y < 8
                val inTopRight = x >= grid - 8 && y < 8
                val inBottomLeft = x < 8 && y >= grid - 8
                if (inTopLeft || inTopRight || inBottomLeft) continue

                val mix = (hashSeed xor (x * 73856093) xor (y * 19349663) xor ((x + y) * 83492791))
                if ((mix and 3) == 0 || (mix and 7) == 5) {
                    drawRect(
                        color = ink,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }
    }
}

@Composable
private fun RedeemTierCodeDialog(
    onDismiss: () -> Unit,
    onRedeem: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    val isReady = code.length == 8 || code.length == 12

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Pakai kode tier",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tempel redeem code 12 karakter (atau 8 karakter lama) buat aktifin Tier Heimdall AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 12) code = it.filterNot { ch -> ch.isWhitespace() } },
                    placeholder = { Text("Kode 12 Karakter") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${code.length}/12 karakter",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = {
            Button(
                onClick = { onRedeem(code) },
                enabled = isReady,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Tukarkan")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PillSegmentRow(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (key, label) ->
            val selected = selectedKey == key
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(key)
                },
                shapes = shapes,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProfileSingleFieldDialog(
    title: String,
    initialValue: String,
    prefix: String? = null,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var inputValue by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            OutlinedTextField(
                value = inputValue,
                onValueChange = { next ->
                    inputValue = if (prefix == "@") next.removePrefix("@") else next
                },
                prefix = prefix?.let { p ->
                    {
                        Text(
                            text = p,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.outline,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            )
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
            TextButton(onClick = { onSave(inputValue) }) {
                Text(
                    text = "Simpan",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReportStatusBottomSheet(
    uid: String,
    localTicketIds: List<String>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")) }
    var tickets by remember { mutableStateOf<List<MyReportTicketItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    DisposableEffect(uid, localTicketIds) {
        val localSet = localTicketIds.toSet()
        val ref = FirebaseDatabase.getInstance().reference.child("userReports")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = snapshot.children.mapNotNull { child ->
                    try {
                        val key = child.key.orEmpty()
                        val reportId = child.child("reportId").getValue(String::class.java)
                            ?.takeIf { it.isNotBlank() } ?: key
                        val reportedBy = child.child("reportedBy").getValue(String::class.java).orEmpty()
                        val matchesUser = (uid.isNotBlank() && reportedBy == uid) ||
                            localSet.contains(reportId) ||
                            localSet.contains(key)
                        if (!matchesUser) return@mapNotNull null

                        MyReportTicketItem(
                            reportId = reportId,
                            violationType = (child.child("violationType").getValue(String::class.java)
                                ?: "LAPORAN").uppercase(Locale.forLanguageTag("id-ID")),
                            status = child.child("status").getValue(String::class.java)
                                ?.takeIf { it.isNotBlank() } ?: "PENDING",
                            reportedUsername = (child.child("reportedUsername").getValue(String::class.java)
                                ?: "anonim").removePrefix("@"),
                            timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L,
                            adminNotes = child.child("adminNotes").getValue(String::class.java).orEmpty()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp }

                val foundIds = parsed.map { it.reportId }.toSet()
                val fallbackLocal = localTicketIds.filterNot { foundIds.contains(it) }.map { id ->
                    MyReportTicketItem(
                        reportId = id,
                        violationType = "LAPORAN",
                        status = "PENDING",
                        reportedUsername = "anonim",
                        timestamp = 0L,
                        adminNotes = ""
                    )
                }

                tickets = parsed + fallbackLocal
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Status Laporan Saya",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pantau status peninjauan laporan anonim kamu",
                            style = MaterialTheme.typography.bodyMedium,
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

                tickets.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Kamu belum punya tiket laporan aktif.\n\nLaporan anonim yang kamu kirim lewat Info Kontak akan menampilkan nomor tiket di sini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        items(tickets, key = { it.reportId.ifBlank { it.timestamp.toString() } }) { item ->
                            ReportTicketCard(item = item, dateFormatter = dateFormatter)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportTicketCard(
    item: MyReportTicketItem,
    dateFormatter: SimpleDateFormat
) {
    val statusUpper = item.status.uppercase(Locale.ROOT)
    val isActionTaken = statusUpper == "ACTION_TAKEN"
    val isDismissed = statusUpper == "DISMISSED"

    val badgeLabel = when {
        isActionTaken -> "Sanksi Telah Diberikan"
        isDismissed -> "Ditutup Tanpa Tindakan"
        else -> "Menunggu"
    }
    val badgeBg = if (isActionTaken) {
        SanctionBadgeGreen
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeFg = if (isActionTaken) {
        SanctionBadgeText
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.violationType.ifBlank { "LAPORAN" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeBg
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    maxLines = 1
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Terlapor: @${item.reportedUsername.ifBlank { "anonim" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.timestamp > 0L) {
                Text(
                    text = "Waktu Laporan: ${dateFormatter.format(Date(item.timestamp))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (item.adminNotes.isNotBlank()) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(vertical = 2.dp)
            )
            Text(
                text = "Catatan Admin: ${item.adminNotes}",
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OtaUpdateAvailableSheet(
    update: OtaUpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Float?,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isMarkdownUrl = remember(update.releaseNotes) {
        OtaUpdateManager.isMarkdownUrl(update.releaseNotes)
    }
    var resolvedNotes by remember(update.releaseNotes) {
        mutableStateOf(if (isMarkdownUrl) "" else update.releaseNotes)
    }
    var isLoadingNotes by remember(update.releaseNotes) {
        mutableStateOf(isMarkdownUrl)
    }

    LaunchedEffect(update.releaseNotes) {
        if (isMarkdownUrl) {
            isLoadingNotes = true
            resolvedNotes = fetchMarkdownReleaseNotes(update.releaseNotes)
                .ifBlank { "Tidak dapat memuat catatan rilis." }
            isLoadingNotes = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OtaIconBadgeOlive,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdateAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Update Tersedia",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val phaseText = OtaUpdateManager.phaseLabel(update.buildPhase)
                        val channelEnum = OtaUpdateManager.UpdateChannel.fromKey(update.channel)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "v${update.versionName.removePrefix("v")} $phaseText",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (channelEnum == OtaUpdateManager.UpdateChannel.INSIDER) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = channelEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (channelEnum == OtaUpdateManager.UpdateChannel.INSIDER) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Build ${update.versionCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Text(
                text = "Yang Baru",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                if (isLoadingNotes) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LoadingIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Memuat catatan rilis...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val notes = resolvedNotes.ifBlank {
                        "Perbaikan stabilitas dan peningkatan keamanan."
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        notes.lines().forEach { rawLine ->
                            val line = rawLine.trimEnd()
                            when {
                                line.isBlank() -> Spacer(modifier = Modifier.height(4.dp))
                                line.startsWith("### ") -> Text(
                                    text = parseInlineMarkdown(line.removePrefix("### ")),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                line.startsWith("## ") -> Text(
                                    text = parseInlineMarkdown(line.removePrefix("## ")),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                line.startsWith("# ") -> Text(
                                    text = parseInlineMarkdown(line.removePrefix("# ")),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                                    val indent = if (line.startsWith("  ")) 16.dp else 0.dp
                                    val bulletText = line.trimStart().drop(2)
                                    Row(
                                        modifier = Modifier.padding(start = indent),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = parseInlineMarkdown(bulletText),
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                else -> Text(
                                    text = parseInlineMarkdown(line),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (isDownloading) {
                val pct = ((downloadProgress ?: 0f).coerceIn(0f, 1f) * 100).toInt()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (downloadProgress != null) {
                        LinearWavyProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = if (downloadProgress != null) {
                            "Download update... $pct%"
                        } else {
                            "Download update..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isDownloading,
                    modifier = Modifier
                        .weight(0.85f)
                        .height(54.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "Nanti",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onDownload,
                    enabled = !isDownloading,
                    modifier = Modifier
                        .weight(1.15f)
                        .height(54.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isDownloading) {
                        LoadingIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isDownloading) "Download..." else "Download & Pasang",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun parseOtaUpdateSnapshot(snapshot: DataSnapshot): OtaUpdateInfo? {
    if (!snapshot.exists()) return null
    val versionCode = snapshot.child("versionCode").getValue(Long::class.java) ?: return null
    val versionName = snapshot.child("versionName").getValue(String::class.java).orEmpty()
    if (versionName.isBlank()) return null
    val releaseNotes = snapshot.child("releaseNotes").getValue(String::class.java).orEmpty()
    val downloadUrl = snapshot.child("downloadUrl").getValue(String::class.java).orEmpty()
    val publishedAt = snapshot.child("publishedAt").getValue(Long::class.java) ?: 0L
    val buildPhase = snapshot.child("buildPhase").getValue(String::class.java)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "GA"
    val channel = snapshot.child("channel").getValue(String::class.java)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "stable"
    return OtaUpdateInfo(
        versionName = versionName,
        versionCode = versionCode,
        releaseNotes = releaseNotes,
        downloadUrl = downloadUrl,
        publishedAt = publishedAt,
        buildPhase = buildPhase,
        channel = channel
    )
}

private suspend fun fetchMarkdownReleaseNotes(rawUrl: String): String = withContext(Dispatchers.IO) {
    if (!OtaUpdateManager.isSafeHttpsUrl(rawUrl)) return@withContext ""
    var conn: HttpURLConnection? = null
    try {
        val url = URL(rawUrl.trim())
        conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/plain, text/markdown, */*")
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext ""
        conn.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                total += read
                if (total > 262_144) break
                out.write(buf, 0, read)
            }
            out.toString(Charsets.UTF_8.name()).trim()
        }
    } catch (_: Exception) {
        ""
    } finally {
        conn?.disconnect()
    }
}

private suspend fun downloadOtaApk(
    context: Context,
    initialUrl: String,
    versionName: String,
    onProgress: (Float?) -> Unit
): File? = withContext(Dispatchers.IO) {
    val updatesDir = File(context.cacheDir, "updates")
    if (!updatesDir.exists() && !updatesDir.mkdirs()) return@withContext null

    val safeTag = OtaUpdateManager.sanitizeVersionTag(versionName)
    val outFile = File(updatesDir, "heimdall_update_$safeTag.apk")
    if (!OtaUpdateManager.isInsideDirectory(outFile, updatesDir)) return@withContext null

    val resolvedUrl = if (initialUrl.contains("mediafire.com", ignoreCase = true)) {
        OtaUpdateManager.resolveMediafireDirectUrl(initialUrl) ?: initialUrl
    } else {
        initialUrl
    }
    if (!OtaUpdateManager.isSafeHttpsUrl(resolvedUrl)) return@withContext null

    var currentUrl = resolvedUrl
    var conn: HttpURLConnection? = null
    try {
        repeat(5) {
            if (!OtaUpdateManager.isSafeHttpsUrl(currentUrl)) return@withContext null
            val url = URL(currentUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
            }
            when (val code = conn!!.responseCode) {
                in 300..399 -> {
                    val location = conn!!.getHeaderField("Location") ?: return@withContext null
                    conn!!.disconnect()
                    currentUrl = URL(url, location).toString()
                }
                HttpURLConnection.HTTP_OK -> {
                    val totalBytes = conn!!.contentLengthLong
                    conn!!.inputStream.use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16_384)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    withContext(Dispatchers.Main) {
                                        onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                    if (!OtaUpdateManager.isValidApkZipMagic(outFile)) {
                        outFile.delete()
                        return@withContext null
                    }
                    return@withContext outFile
                }
                else -> return@withContext null
            }
        }
        null
    } catch (_: Exception) {
        outFile.delete()
        null
    } finally {
        conn?.disconnect()
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readAiUsdUsage(context: Context): Pair<Long, Long> {
    val raw = context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        .getString(AppSettingsPrefs.KEY_AI_USD_LEDGER, null) ?: return 0L to 0L
    return try {
        val obj = JSONObject(raw)
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val monthKey = dayKey.take(7)
        val day = obj.optLong("d_$dayKey", 0L).coerceAtLeast(0L)
        val month = obj.optLong("m_$monthKey", 0L).coerceAtLeast(0L)
        day to month
    } catch (_: Exception) {
        0L to 0L
    }
}

private fun generateHeimdallIdPdf(
    context: Context,
    displayName: String,
    usernameHandle: String,
    uuid: String
): File? {
    return try {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 360, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1A1C1E")
            textSize = 20f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#6B7280")
            textSize = 10f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#6B7280")
            textSize = 9f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#111827")
            textSize = 13f
            isFakeBoldText = true
        }

        val issuedDate = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        canvas.drawText("IDENTIFIKASI HEIMDALL", 36f, 48f, titlePaint)
        canvas.drawText("NF COMMUNITY CENTER · KREDENSIAL ANGGOTA RESMI", 36f, 66f, subtitlePaint)

        canvas.drawText("NAMA PENGGUNA", 36f, 108f, labelPaint)
        canvas.drawText(usernameHandle, 36f, 126f, valuePaint)

        canvas.drawText("NAMA ANGGOTA", 36f, 158f, labelPaint)
        canvas.drawText(displayName, 36f, 176f, valuePaint)

        canvas.drawText("TANGGAL DITERBITKAN", 36f, 208f, labelPaint)
        canvas.drawText(issuedDate, 36f, 226f, valuePaint)

        canvas.drawText("UUID", 36f, 258f, labelPaint)
        canvas.drawText(uuid, 36f, 276f, valuePaint)

        canvas.drawText("STATUS: ANGGOTA TETAP · INFRASTRUKTUR HEIMDALL", 36f, 320f, subtitlePaint)

        doc.finishPage(page)
        val outFile = File(context.cacheDir, "preview_heimdall_id.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    } catch (_: Exception) {
        null
    }
}

private fun parseInlineMarkdown(text: String) = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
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

private enum class PricelistDuration(val label: String) {
    ONE_MONTH("1 Bulan"),
    THREE_MONTHS("3 Bulan"),
    LIFETIME("Seumur Hidup")
}

private data class AiTierPriceEntry(
    val name: String,
    val modelSummary: String,
    val priceOneMonth: String,
    val unitsOneMonth: String,
    val priceThreeMonths: String,
    val unitsThreeMonths: String,
    val priceLifetime: String,
    val unitsLifetime: String
)

private val aiTierPrices = listOf(
    AiTierPriceEntry(
        name = "Gratis",
        modelSummary = "Heimdall AI (Qwen 3.8 Flash)",
        priceOneMonth = "Rp 0",
        unitsOneMonth = "Gratis",
        priceThreeMonths = "Rp 0",
        unitsThreeMonths = "Gratis",
        priceLifetime = "Rp 0",
        unitsLifetime = "Gratis"
    ),
    AiTierPriceEntry(
        name = "Tier 1",
        modelSummary = "+ Pro (Gemini Helium)",
        priceOneMonth = "Rp 20.000",
        unitsOneMonth = "4 Unit",
        priceThreeMonths = "Rp 55.000",
        unitsThreeMonths = "11 Unit",
        priceLifetime = "Rp 300.000",
        unitsLifetime = "60 Unit"
    ),
    AiTierPriceEntry(
        name = "Tier 2",
        modelSummary = "+ Pro Plus (Qwen 4 Max)",
        priceOneMonth = "Rp 45.000",
        unitsOneMonth = "9 Unit",
        priceThreeMonths = "Rp 125.000",
        unitsThreeMonths = "25 Unit",
        priceLifetime = "Rp 675.000",
        unitsLifetime = "135 Unit"
    ),
    AiTierPriceEntry(
        name = "Tier 3",
        modelSummary = "+ Max (Gemini 4 Neon)",
        priceOneMonth = "Rp 100.000",
        unitsOneMonth = "20 Unit",
        priceThreeMonths = "Rp 280.000",
        unitsThreeMonths = "56 Unit",
        priceLifetime = "Rp 1.500.000",
        unitsLifetime = "300 Unit"
    )
)

private val aiComparisonRows = listOf(
    listOf("Model", "Flash", "+Pro", "+Pro+", "+Max"),
    listOf("Kuota 5 Jam", "1x", "5x", "11.7x", "26.7x"),
    listOf("Kuota 30 Hari", "1x", "3.7x", "8.3x", "18.3x"),
    listOf("Max Output", "1.5K", "2K", "2.5K", "3K"),
    listOf("Foto/Video", "Ya", "Ya", "Ya", "Ya"),
    listOf("Web Search & /cek-fakta", "Ya", "Ya", "Ya", "Ya")
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AiPricelistSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    var selectedDuration by remember { mutableStateOf(PricelistDuration.ONE_MONTH) }
    val durations = PricelistDuration.entries

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Daftar Harga Tier AI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "1 Unit Trakteer = Rp 5.000",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                durations.forEachIndexed { index, duration ->
                    val selected = selectedDuration == duration
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        durations.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDuration = duration
                        },
                        shapes = shapes,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = duration.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                aiTierPrices.forEachIndexed { index, tier ->
                    val (price, units) = when (selectedDuration) {
                        PricelistDuration.ONE_MONTH -> tier.priceOneMonth to tier.unitsOneMonth
                        PricelistDuration.THREE_MONTHS -> tier.priceThreeMonths to tier.unitsThreeMonths
                        PricelistDuration.LIFETIME -> tier.priceLifetime to tier.unitsLifetime
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tier.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tier.modelSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = price,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = units,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (index < aiTierPrices.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Perbandingan Tier",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val colWidths = listOf(164.dp, 68.dp, 68.dp, 72.dp, 68.dp)
                    val tableWidth = colWidths.fold(0.dp) { acc, w -> acc + w }
                    val headers = listOf("Fitur", "Gratis", "Tier 1", "Tier 2", "Tier 3")
                    Column(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            headers.forEachIndexed { colIndex, header ->
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = if (colIndex == 0) TextAlign.Start else TextAlign.Center,
                                    modifier = Modifier.width(colWidths[colIndex])
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.width(tableWidth),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        aiComparisonRows.forEachIndexed { rowIndex, row ->
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEachIndexed { colIndex, cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (colIndex == 0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (colIndex == 0) FontWeight.Medium else FontWeight.Normal,
                                        textAlign = if (colIndex == 0) TextAlign.Start else TextAlign.Center,
                                        modifier = Modifier.width(colWidths[colIndex])
                                    )
                                }
                            }
                            if (rowIndex < aiComparisonRows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.width(tableWidth),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Donasi sesuai jumlah unit di Trakteer, lalu DM @heimdall buat dapetin kode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        AppLogger.action("Profile", "open_trakteer_pricelist")
                        runCatching { uriHandler.openUri("https://trakteer.id/empat7") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFBE1E2D),
                        contentColor = Color.White
                    )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_trakteer),
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Trakteer")
                }
            }
        }
    }
}
