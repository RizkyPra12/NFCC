package com.heimdall.nfcc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.core.AppLockManager
import com.heimdall.nfcc.core.AppLogger
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.model.BasicInfo
import com.heimdall.nfcc.model.User
import com.heimdall.nfcc.main.activities.MainActivity
import com.heimdall.nfcc.ui.motion.DefaultSpatialSpring
import com.heimdall.nfcc.ui.motion.FastSpatialSpring
import com.heimdall.nfcc.ui.motion.topLevelRouteTransition
import com.heimdall.nfcc.ui.screens.AnnouncementsTab
import com.heimdall.nfcc.ui.screens.AppLockScreen
import com.heimdall.nfcc.ui.screens.AuthScreen
import com.heimdall.nfcc.ui.screens.BanScreen
import com.heimdall.nfcc.ui.screens.ChatsTab
import com.heimdall.nfcc.ui.screens.ProfileSetupScreen
import com.heimdall.nfcc.ui.screens.SettingsTab
import com.heimdall.nfcc.ui.screens.SuperGroupsTab
import com.heimdall.nfcc.ui.theme.NFCCTheme
import kotlinx.coroutines.launch

private enum class NfccTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHATS("Chat", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    COMMUNITIES("Komunitas", Icons.Rounded.Groups, Icons.Outlined.Groups),
    UPDATES("Info", Icons.Rounded.Campaign, Icons.Outlined.Campaign),
    PROFILE("Profil", Icons.Rounded.Person, Icons.Outlined.PersonOutline)
}

private enum class RootRoute {
    BAN,
    APP_LOCK,
    AUTH,
    PROFILE_LOADING,
    PROFILE_SETUP,
    MAIN
}

/**
 * Top-level Compose entrypoint governing root routing (`BAN -> APP_LOCK -> AUTH -> PROFILE_LOADING -> PROFILE_SETUP -> MAIN`)
 * and the 4-tab `HorizontalPager` shell (`Chat`, `Komunitas`, `Info`, `Profil`).
 * Ties Firebase auth/profile, sanction, admin, and AI subscription observers to the active session lifecycle.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NFCCAppRoot(
    activity: MainActivity,
    navigateTo: String?,
    senderUid: String?,
    senderUsername: String?,
    isGroup: Boolean,
    groupTitle: String?,
    navTrigger: Int
) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isProfileCheckLoaded by remember { mutableStateOf(false) }
    var needsProfileSetup by remember { mutableStateOf(false) }

    val uid = currentUser?.uid.orEmpty()
    LaunchedEffect(uid) {
        if (uid.isNotBlank()) {
            FirebaseRepository.observeAiSubscription(context, uid)
        } else {
            FirebaseRepository.observeAiSubscription(context, "")
        }
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            currentUser = user
            if (user != null) {
                FirebaseRepository.activeUid = user.uid
                AppMemoryCache.ensureUser(user.uid)
                SanctionsManager.observeUserSanction(user.uid)
                FirebaseRepository.observeIsAdmin(user.uid)
                FirebaseRepository.observeAiUsage(user.uid)
            } else {
                isProfileCheckLoaded = false
                needsProfileSetup = false
                FirebaseRepository.observeIsAdmin("")
                FirebaseRepository.observeAiUsage("")
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val signedInUid = currentUser?.uid
    DisposableEffect(signedInUid) {
        if (signedInUid.isNullOrBlank()) {
            isProfileCheckLoaded = false
            needsProfileSetup = false
            return@DisposableEffect onDispose {}
        }

        isProfileCheckLoaded = false
        val userRef = FirebaseRepository.rootRef
            .child("registeredUsers")
            .child(signedInUid)

        val userListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val username = snapshot.child("username").getValue(String::class.java)?.trim().orEmpty()
                val basicName = snapshot.child("basicInfo").child("name").getValue(String::class.java)?.trim().orEmpty()
                val dob = snapshot.child("basicInfo").child("dateOfBirth").getValue(String::class.java)?.trim().orEmpty()
                val gender = snapshot.child("basicInfo").child("gender").getValue(String::class.java)?.trim().orEmpty()
                val online = snapshot.child("onlineStatus").getValue(Boolean::class.java) ?: false
                val lastSeen = snapshot.child("lastSeenTimestamp").getValue(Long::class.java) ?: 0L
                if (username.isNotBlank() || basicName.isNotBlank()) {
                    AppMemoryCache.cacheCurrentUser(
                        signedInUid,
                        User(
                            userId = signedInUid,
                            basicInfo = BasicInfo(name = basicName, dateOfBirth = dob, gender = gender),
                            username = username,
                            onlineStatus = online,
                            lastSeenTimestamp = lastSeen
                        )
                    )
                }
                needsProfileSetup = username.isBlank()
                isProfileCheckLoaded = true
            }

            override fun onCancelled(error: DatabaseError) {
                needsProfileSetup = false
                isProfileCheckLoaded = true
            }
        }
        userRef.addValueEventListener(userListener)
        onDispose { userRef.removeEventListener(userListener) }
    }

    val isLockEnabled by AppLockManager.isLockEnabled.collectAsState()
    val isUnlocked by AppLockManager.isUnlocked.collectAsState()
    val sanction by SanctionsManager.currentSanction.collectAsState()
    val showLockScreen = isLockEnabled && !isUnlocked

    val activeSanction = sanction
    val rootRoute = when {
        activeSanction?.isBanned() == true -> RootRoute.BAN
        showLockScreen -> RootRoute.APP_LOCK
        currentUser == null -> RootRoute.AUTH
        !isProfileCheckLoaded -> RootRoute.PROFILE_LOADING
        needsProfileSetup -> RootRoute.PROFILE_SETUP
        else -> RootRoute.MAIN
    }

    LaunchedEffect(rootRoute) {
        AppLogger.nav("Root", "route=$rootRoute")
    }

    NFCCTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = rootRoute,
                transitionSpec = { topLevelRouteTransition() },
                label = "nfcc_root_route"
            ) { route ->
                when (route) {
                    RootRoute.BAN -> {
                        if (activeSanction != null) {
                            BanScreen(
                                sanction = activeSanction,
                                onSignedOut = { currentUser = null }
                            )
                        }
                    }

                    RootRoute.APP_LOCK -> {
                        AppLockScreen(
                            activity = activity,
                            onUnlocked = {}
                        )
                    }

                    RootRoute.AUTH -> {
                        AuthScreen(
                            onAuthenticated = { currentUser = auth.currentUser }
                        )
                    }

                    RootRoute.PROFILE_LOADING -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    RootRoute.PROFILE_SETUP -> {
                        ProfileSetupScreen(
                            onProfileComplete = { needsProfileSetup = false }
                        )
                    }

                    RootRoute.MAIN -> {
                        MainPagerShell(
                            navigateTo = navigateTo,
                            senderUid = senderUid,
                            senderUsername = senderUsername,
                            isGroup = isGroup,
                            groupTitle = groupTitle,
                            navTrigger = navTrigger
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainPagerShell(
    navigateTo: String?,
    senderUid: String?,
    senderUsername: String?,
    isGroup: Boolean,
    groupTitle: String?,
    navTrigger: Int
) {
    val pagerState = rememberPagerState(
        initialPage = NfccTab.CHATS.ordinal,
        pageCount = { NfccTab.entries.size }
    )
    val coroutineScope = rememberCoroutineScope()

    var isChatsFullScreen by remember { mutableStateOf(false) }
    var isCommunitiesFullScreen by remember { mutableStateOf(false) }
    var isProfileFullScreen by remember { mutableStateOf(false) }
    val isFullScreenSubpage =
        (pagerState.currentPage == NfccTab.CHATS.ordinal && isChatsFullScreen) ||
            (pagerState.currentPage == NfccTab.COMMUNITIES.ordinal && isCommunitiesFullScreen) ||
            (pagerState.currentPage == NfccTab.PROFILE.ordinal && isProfileFullScreen)

    LaunchedEffect(navTrigger, navigateTo, senderUid) {
        when {
            navigateTo == "updates" -> {
                pagerState.animateScrollToPage(
                    page = NfccTab.UPDATES.ordinal,
                    animationSpec = DefaultSpatialSpring
                )
            }

            !senderUid.isNullOrBlank() -> {
                pagerState.animateScrollToPage(
                    page = NfccTab.CHATS.ordinal,
                    animationSpec = DefaultSpatialSpring
                )
            }
        }
    }

    val bottomBarProgress by animateFloatAsState(
        targetValue = if (isFullScreenSubpage) 1f else 0f,
        animationSpec = DefaultSpatialSpring,
        label = "bottom_bar_slide"
    )
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val bottomBarHeightDp = with(androidx.compose.ui.platform.LocalDensity.current) {
        if (bottomBarHeightPx > 0) bottomBarHeightPx.toDp() else 80.dp
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // HorizontalPager keeps constant size (zero per-frame relayout when entering/exiting chat).
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isFullScreenSubpage,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val tab = NfccTab.entries[page]
            val tabBottomPad = if (
                (tab == NfccTab.CHATS && isChatsFullScreen) ||
                (tab == NfccTab.COMMUNITIES && isCommunitiesFullScreen) ||
                (tab == NfccTab.PROFILE && isProfileFullScreen)
            ) 0.dp else bottomBarHeightDp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = tabBottomPad)
            ) {
                when (tab) {
                    NfccTab.CHATS -> ChatsTab(
                        initialSenderUid = senderUid,
                        initialSenderUsername = senderUsername,
                        initialIsGroup = isGroup,
                        initialGroupTitle = groupTitle,
                        navTrigger = navTrigger,
                        onFullScreenChanged = { isChatsFullScreen = it }
                    )

                    NfccTab.COMMUNITIES -> SuperGroupsTab(
                        onFullScreenChanged = { isCommunitiesFullScreen = it }
                    )

                    NfccTab.UPDATES -> AnnouncementsTab()

                    NfccTab.PROFILE -> SettingsTab(
                        onFullScreenChanged = { isProfileFullScreen = it },
                        isTabVisible = pagerState.settledPage == page
                    )
                }
            }
        }

        // GPU-only translated NavigationBar overlay (never triggers parent relayout).
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomBarHeightPx = it.height }
                .graphicsLayer {
                    translationY = bottomBarProgress * bottomBarHeightPx
                    alpha = (1f - bottomBarProgress * 0.4f).coerceIn(0f, 1f)
                }
        ) {
            NfccTab.entries.forEachIndexed { index, tab ->
                val isSelected = pagerState.currentPage == index
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1f,
                    animationSpec = FastSpatialSpring,
                    label = "nav_icon_scale_${tab.name}"
                )
                NavigationBarItem(
                    selected = isSelected,
                    onClick = {
                        if (pagerState.currentPage != index) {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = DefaultSpatialSpring
                                )
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) {
                                tab.selectedIcon
                            } else {
                                tab.unselectedIcon
                            },
                            contentDescription = tab.label,
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            }
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
