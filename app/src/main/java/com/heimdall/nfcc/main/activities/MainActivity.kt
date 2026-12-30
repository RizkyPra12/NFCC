package com.heimdall.nfcc.main.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.NFCCApplication
import com.heimdall.nfcc.core.AppLockManager
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.SanctionsManager
import com.heimdall.nfcc.security.NativeCryptoBridge
import com.heimdall.nfcc.ui.NFCCAppRoot

class MainActivity : FragmentActivity() {

    val pendingNavigateTo = mutableStateOf<String?>(null)
    val pendingSenderUid = mutableStateOf<String?>(null)
    val pendingSenderUsername = mutableStateOf<String?>(null)
    val pendingIsGroup = mutableStateOf(false)
    val pendingGroupTitle = mutableStateOf<String?>(null)
    val pendingNavTrigger = mutableIntStateOf(0)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )
        if (AppLockManager.isEnabled(this)) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        val prefs = getSharedPreferences(AppSettingsPrefs.PREFS_NAME, MODE_PRIVATE)
        val themeMode = prefs.getString(AppSettingsPrefs.KEY_THEME_MODE, "system") ?: "system"
        val isSystemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDark = when (themeMode) {
            "dark" -> true
            "light" -> false
            else -> isSystemDark
        }

        val barStyle = if (isDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        handleNavigationIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            NFCCAppRoot(
                activity = this,
                navigateTo = pendingNavigateTo.value,
                senderUid = pendingSenderUid.value,
                senderUsername = pendingSenderUsername.value,
                isGroup = pendingIsGroup.value,
                groupTitle = pendingGroupTitle.value,
                navTrigger = pendingNavTrigger.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        AppLockManager.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        val locked = AppLockManager.evaluateLockOnResume(this)
        if (AppLockManager.isEnabled(this)) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (!locked) {
            syncAuthenticatedUserState()
        }
    }

    override fun onStop() {
        AppLockManager.onAppStopped(this)
        FirebaseRepository.setOnlinePresence(false)
        super.onStop()
    }

    private fun handleNavigationIntent(intent: Intent?) {
        val navigateTo = intent?.getStringExtra("EXTRA_NAVIGATE_TO")
            ?.takeIf { it == "updates" }
        val senderUid = sanitizeIdentifier(intent?.getStringExtra("EXTRA_SENDER_UID"))
        val senderUsername = sanitizeIdentifier(intent?.getStringExtra("EXTRA_SENDER_USERNAME"))
        val isGroup = intent?.getBooleanExtra("EXTRA_IS_GROUP", false) ?: false
        val groupTitle = intent?.getStringExtra("EXTRA_GROUP_TITLE")
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotBlank() }

        if (navigateTo == null && senderUid == null) return

        pendingNavigateTo.value = navigateTo
        pendingSenderUid.value = senderUid
        pendingSenderUsername.value = senderUsername
        pendingIsGroup.value = isGroup
        pendingGroupTitle.value = groupTitle
        pendingNavTrigger.intValue += 1
    }

    private fun syncAuthenticatedUserState() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        FirebaseRepository.activeUid = uid
        SanctionsManager.observeUserSanction(uid)

        FirebaseDatabase.getInstance()
            .reference
            .child("registeredUsers")
            .child(uid)
            .child("aiSubscription")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val tier = snapshot.child("tier").getValue(String::class.java)
                    val expiresAt = snapshot.child("expiresAt").getValue(Long::class.java) ?: 0L
                    val now = FirebaseRepository.serverNowMs()
                    if (tier.isNullOrBlank() || (expiresAt <= now && expiresAt != Long.MAX_VALUE)) {
                        if (AppSettingsPrefs.isAiPremiumActive(this@MainActivity)) {
                            AppSettingsPrefs.clearAiSubscription(this@MainActivity)
                        }
                    } else {
                        val subToken = snapshot.child("subscriptionToken").getValue(String::class.java).orEmpty()
                        val sig = NativeCryptoBridge.nativeComputeSubscriptionSig(
                            NFCCApplication.appContext,
                            tier,
                            expiresAt
                        )
                        AppSettingsPrefs.saveAiSubscription(this@MainActivity, tier, expiresAt, sig, subToken)
                    }
                }

                override fun onCancelled(error: DatabaseError) = Unit
            })

        FirebaseRepository.setOnlinePresence(true)
    }

    companion object {
        private fun sanitizeIdentifier(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.length > 128) return null
            return if (trimmed.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '@' }) {
                trimmed
            } else {
                null
            }
        }
    }
}
