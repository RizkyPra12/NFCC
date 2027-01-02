package com.heimdall.nfcc

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.heimdall.nfcc.core.AppLogger
import com.heimdall.nfcc.core.AppMemoryCache
import com.heimdall.nfcc.core.AppSettingsPrefs
import com.heimdall.nfcc.core.FirebaseRepository
import com.heimdall.nfcc.core.ResourceSentinel
import com.heimdall.nfcc.core.UserDirectoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NFCCApplication : Application() {

    companion object {
        const val CHANNEL_DIRECT_MESSAGES = "channel_direct_messages"
        const val CHANNEL_COMMUNITY_UPDATES = "channel_community_updates"
        private const val KEY_HIDE_MESSAGE_PREVIEW = "key_hide_message_preview"

        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        lateinit var appContext: Context
            private set
    }

    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var activeNotifUid: String? = null
    private var userChatsRef: DatabaseReference? = null
    private var userChatsListener: ChildEventListener? = null
    private var announcementsRef: DatabaseReference? = null
    private var announcementsListener: ChildEventListener? = null
    private val lastChatTimestamps = mutableMapOf<String, Long>()
    private var listenerStartedAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        AppLogger.init(this)

        // Start connectivity, battery/power-save, and thermal monitoring
        ResourceSentinel.init(this)

        // Enable Firebase RTDB offline persistence before first database usage
        try {
            val database = FirebaseDatabase.getInstance()
            database.setPersistenceEnabled(true)
            database.reference
        } catch (_: Exception) {
        }

        // Hydrate theme & font scale preferences into StateFlows
        AppSettingsPrefs.init(this)

        // Register notification channels
        createNotificationChannels()

        // Lightweight RTDB notification bootstrap when signed in
        initNotificationBootstrap()
    }

    private fun initNotificationBootstrap() {
        try {
            val auth = FirebaseAuth.getInstance()
            auth.currentUser?.uid?.let {
                UserDirectoryCache.start()
                attachNotificationListeners(it)
            }
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val uid = firebaseAuth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    UserDirectoryCache.stop()
                    detachNotificationListeners()
                } else {
                    UserDirectoryCache.start()
                    attachNotificationListeners(uid)
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        } catch (_: Exception) {
        }
    }

    private fun attachNotificationListeners(uid: String) {
        if (activeNotifUid == uid) return
        detachNotificationListeners()
        activeNotifUid = uid
        listenerStartedAtMs = System.currentTimeMillis()
        lastChatTimestamps.clear()

        val root = FirebaseRepository.rootRef

        val chatsRef = root.child("userChats").child(uid)
        val chatsListener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val key = snapshot.key ?: return
                val ts = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L
                lastChatTimestamps[key] = ts
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                val key = snapshot.key ?: return
                val ts = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L
                val prevTs = lastChatTimestamps[key] ?: 0L
                lastChatTimestamps[key] = ts
                if (ts <= prevTs || ts < listenerStartedAtMs - 10_000L) return

                val lastSenderUid = snapshot.child("lastSenderUid").getValue(String::class.java).orEmpty()
                if (lastSenderUid.isBlank() || lastSenderUid == uid) return
                if (FirebaseRepository.isAppInForeground) return
                if (key in AppSettingsPrefs.getMutedChatIds(this@NFCCApplication, uid)) return

                val senderName = snapshot.child("sender").getValue(String::class.java)
                    ?.takeIf { it.isNotBlank() }
                    ?: snapshot.child("recipientUsername").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                    ?: snapshot.child("groupName").getValue(String::class.java)
                        ?.takeIf { it.isNotBlank() }
                    ?: "Pesan Baru"
                val messageText = snapshot.child("message").getValue(String::class.java).orEmpty()
                postDirectMessageNotification(key.hashCode(), senderName, messageText)
            }

            override fun onChildRemoved(snapshot: DataSnapshot) {
                snapshot.key?.let { lastChatTimestamps.remove(it) }
            }

            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }
        chatsRef.addChildEventListener(chatsListener)
        userChatsRef = chatsRef
        userChatsListener = chatsListener

        val annRef = root.child("announcements")
        val annListener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val ts = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L
                if (ts <= listenerStartedAtMs) return
                if (FirebaseRepository.isAppInForeground) return

                val authorUid = snapshot.child("authorUid").getValue(String::class.java).orEmpty()
                if (authorUid == uid) return

                val title = snapshot.child("title").getValue(String::class.java)
                    ?.takeIf { it.isNotBlank() } ?: "Info Komunitas"
                val content = snapshot.child("contentMarkdown").getValue(String::class.java).orEmpty()
                postCommunityUpdateNotification(snapshot.key.hashCode(), title, content)
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }
        annRef.addChildEventListener(annListener)
        announcementsRef = annRef
        announcementsListener = annListener
    }

    private fun detachNotificationListeners() {
        val cRef = userChatsRef
        val cListener = userChatsListener
        if (cRef != null && cListener != null) {
            cRef.removeEventListener(cListener)
        }
        val aRef = announcementsRef
        val aListener = announcementsListener
        if (aRef != null && aListener != null) {
            aRef.removeEventListener(aListener)
        }
        userChatsRef = null
        userChatsListener = null
        announcementsRef = null
        announcementsListener = null
        activeNotifUid = null
        lastChatTimestamps.clear()
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isPreviewHidden(): Boolean {
        return getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HIDE_MESSAGE_PREVIEW, false)
    }

    private fun postDirectMessageNotification(notificationId: Int, senderName: String, messageText: String) {
        if (!canPostNotifications()) return
        val hidePreview = isPreviewHidden()
        val displayTitle = if (hidePreview) "NFCC" else senderName
        val displayBody = if (hidePreview || messageText.isBlank()) "Pesan baru diterima" else messageText

        val notification = NotificationCompat.Builder(this, CHANNEL_DIRECT_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(notificationId, notification)
            AppLogger.notif("DM", "posted id=$notificationId")
        } catch (_: SecurityException) {
            AppLogger.warn("DM", "missing notification permission")
        }
    }

    private fun postCommunityUpdateNotification(notificationId: Int, title: String, content: String) {
        if (!canPostNotifications()) return
        val hidePreview = isPreviewHidden()
        val displayBody = if (hidePreview || content.isBlank()) {
            "Ada pembaruan baru di NFCC"
        } else {
            content.take(140)
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_COMMUNITY_UPDATES)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(notificationId, notification)
            AppLogger.notif("Updates", "posted id=$notificationId")
        } catch (_: SecurityException) {
            AppLogger.warn("Updates", "missing notification permission")
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val directMessages = NotificationChannel(
            CHANNEL_DIRECT_MESSAGES,
            "Pesan Langsung",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableLights(true)
            enableVibration(true)
        }
        val communityUpdates = NotificationChannel(
            CHANNEL_COMMUNITY_UPDATES,
            "Info",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableLights(true)
            enableVibration(true)
        }
        manager.createNotificationChannel(directMessages)
        manager.createNotificationChannel(communityUpdates)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        ResourceSentinel.onLowMemory()
        AppMemoryCache.clearOnTrim(aggressive = true)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_BACKGROUND) {
            ResourceSentinel.onLowMemory()
        }
        when {
            level >= TRIM_MEMORY_BACKGROUND -> AppMemoryCache.clearOnTrim(aggressive = true)
            level >= TRIM_MEMORY_UI_HIDDEN -> AppMemoryCache.clearOnTrim(aggressive = false)
        }
    }
}
