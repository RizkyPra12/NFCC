package com.heimdall.nfcc.core

import android.content.Context
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.model.AiSubscriptionPlan
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.security.NativeCryptoBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/**
 * Central Firebase RTDB gateway managing server time offset, connection/presence `onDisconnect` hooks,
 * and reactive flows for admin status, AI usage (micro-USD), and AI subscriptions.
 * Call [clearSession] on logout to detach all active listeners and cancel presence hooks.
 */
object FirebaseRepository {
    private const val WINDOW_5H_MS = 18_000_000L
    private const val WINDOW_30D_MS = 2_592_000_000L

    val rootRef: DatabaseReference = FirebaseDatabase.getInstance().reference

    @Volatile
    var serverTimeOffsetMs: Long = 0L
        private set

    private val _isConnected = MutableStateFlow(true)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _aiUsage5hMicro = MutableStateFlow(0L)
    val aiUsage5hMicro: StateFlow<Long> = _aiUsage5hMicro.asStateFlow()

    private val _aiUsage30dMicro = MutableStateFlow(0L)
    val aiUsage30dMicro: StateFlow<Long> = _aiUsage30dMicro.asStateFlow()

    private val _activeAiPlan = MutableStateFlow<AiSubscriptionPlan?>(null)
    val activeAiPlan: StateFlow<AiSubscriptionPlan?> = _activeAiPlan.asStateFlow()

    private var adminRef: DatabaseReference? = null
    private var adminListener: ValueEventListener? = null

    private var aiUsageRef: DatabaseReference? = null
    private var aiUsageListener: ValueEventListener? = null

    private var aiSubRef: DatabaseReference? = null
    private var aiSubListener: ValueEventListener? = null

    @Volatile
    var isAppInForeground: Boolean = true
        private set

    @Volatile
    var activeUid: String = ""

    private var presenceRef: DatabaseReference? = null

    init {
        rootRef.child(".info/serverTimeOffset").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                serverTimeOffsetMs = snapshot.getValue(Long::class.java) ?: 0L
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        rootRef.child(".info/connected").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                _isConnected.value = connected
                if (connected && isAppInForeground && activeUid.isNotEmpty()) {
                    markOnlineWithDisconnectHook(activeUid)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })
    }

    fun serverNowMs(): Long = System.currentTimeMillis() + serverTimeOffsetMs

    fun generateShortCode(length: Int = 4): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    fun isPersistableMessage(message: ChatMessage): Boolean {
        if (message.isSystemEvent || message.status == "UPLOADING") return false
        val mediaUrl = message.mediaUrl.orEmpty()
        if (mediaUrl.startsWith("file://", ignoreCase = true) || mediaUrl.startsWith("/")) {
            return false
        }
        return message.text.isNotBlank() ||
            !message.gifUrl.isNullOrBlank() ||
            !message.mediaUrl.isNullOrBlank() ||
            message.pollQuestion.isNotBlank()
    }

    fun setOnlinePresence(online: Boolean) {
        isAppInForeground = online
        val uid = activeUid
        if (uid.isEmpty()) return

        if (online) {
            if (_isConnected.value) {
                markOnlineWithDisconnectHook(uid)
            }
        } else {
            presenceRef?.onDisconnect()?.cancel()
            presenceRef = null
            rootRef.child("registeredUsers").child(uid).updateChildren(
                mapOf(
                    "onlineStatus" to false,
                    "lastSeenTimestamp" to ServerValue.TIMESTAMP
                )
            )
        }
    }

    private fun markOnlineWithDisconnectHook(uid: String) {
        val ref = rootRef.child("registeredUsers").child(uid)
        presenceRef = ref
        val offlineMap = mapOf(
            "onlineStatus" to false,
            "lastSeenTimestamp" to ServerValue.TIMESTAMP
        )
        val onlineMap = mapOf(
            "onlineStatus" to true,
            "lastSeenTimestamp" to ServerValue.TIMESTAMP
        )
        ref.onDisconnect().updateChildren(offlineMap).addOnSuccessListener {
            ref.updateChildren(onlineMap)
        }
    }

    fun verifyGroupCreator(groupId: String, uid: String, callback: (Boolean) -> Unit) {
        rootRef.child("groupChats").child(groupId).child("creatorUid").get()
            .addOnSuccessListener { snap ->
                callback(snap.getValue(String::class.java) == uid)
            }
            .addOnFailureListener {
                callback(false)
            }
    }

    fun observeIsAdmin(uid: String) {
        adminListener?.let { listener ->
            adminRef?.removeEventListener(listener)
        }
        adminListener = null
        adminRef = null

        if (uid.isBlank()) {
            _isAdmin.value = false
            return
        }

        val ref = rootRef.child("admins").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                _isAdmin.value = snapshot.getValue(Boolean::class.java) == true
            }

            override fun onCancelled(error: DatabaseError) {
                _isAdmin.value = false
            }
        }
        adminRef = ref
        adminListener = listener
        ref.addValueEventListener(listener)
    }

    fun observeAiUsage(uid: String) {
        aiUsageListener?.let { listener ->
            aiUsageRef?.removeEventListener(listener)
        }
        aiUsageListener = null
        aiUsageRef = null

        if (uid.isBlank()) {
            _aiUsage5hMicro.value = 0L
            _aiUsage30dMicro.value = 0L
            return
        }

        val ref = rootRef.child("aiUsage").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = serverNowMs()
                val updatedAt = (snapshot.child("updatedAt").value as? Number)?.toLong() ?: 0L
                val start5h = (snapshot.child("window5hStartMs").value as? Number)?.toLong() ?: updatedAt
                val start30d = (snapshot.child("window30dStartMs").value as? Number)?.toLong() ?: updatedAt
                val stored5h = (snapshot.child("usd5hMicro").value as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
                val stored30d = (snapshot.child("usd30dMicro").value as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L

                val expired5h = start5h <= 0L || now - start5h >= WINDOW_5H_MS
                val expired30d = start30d <= 0L || now - start30d >= WINDOW_30D_MS

                _aiUsage5hMicro.value = if (expired5h) 0L else stored5h
                _aiUsage30dMicro.value = if (expired30d) 0L else stored30d

                val resetUpdates = mutableMapOf<String, Any>()
                if (expired5h && stored5h > 0L) {
                    resetUpdates["usd5hMicro"] = 0L
                    resetUpdates["window5hStartMs"] = now
                }
                if (expired30d && stored30d > 0L) {
                    resetUpdates["usd30dMicro"] = 0L
                    resetUpdates["window30dStartMs"] = now
                }
                if (resetUpdates.isNotEmpty()) {
                    ref.updateChildren(resetUpdates)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        aiUsageRef = ref
        aiUsageListener = listener
        ref.addValueEventListener(listener)
    }

    fun observeAiSubscription(context: Context, uid: String) {
        aiSubListener?.let { listener ->
            aiSubRef?.removeEventListener(listener)
        }
        aiSubListener = null
        aiSubRef = null

        val appContext = context.applicationContext
        if (uid.isBlank()) {
            _activeAiPlan.value = null
            return
        }

        val ref = rootRef.child("registeredUsers").child(uid).child("aiSubscription")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    _activeAiPlan.value = null
                    AppSettingsPrefs.clearAiSubscription(appContext)
                    return
                }

                val tierRaw = snapshot.child("tier").getValue(String::class.java)?.trim().orEmpty()
                val expiresAt = (snapshot.child("expiresAt").value as? Number)?.toLong()
                    ?: snapshot.child("expiresAt").getValue(String::class.java)?.toLongOrNull()
                    ?: 0L

                val isExpired = expiresAt != Long.MAX_VALUE && expiresAt <= serverNowMs()
                val plan = if (tierRaw.isNotBlank() && !isExpired) {
                    AiSubscriptionPlan.fromId(tierRaw)
                } else {
                    null
                }

                if (plan != null) {
                    _activeAiPlan.value = plan
                    val subToken = snapshot.child("subscriptionToken").getValue(String::class.java).orEmpty()
                    val sig = NativeCryptoBridge.nativeComputeSubscriptionSig(
                        appContext,
                        plan.id,
                        expiresAt
                    )
                    AppSettingsPrefs.saveAiSubscription(appContext, plan.id, expiresAt, sig, subToken)
                } else {
                    _activeAiPlan.value = null
                    AppSettingsPrefs.clearAiSubscription(appContext)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        aiSubRef = ref
        aiSubListener = listener
        ref.addValueEventListener(listener)
    }

    fun syncAiUsage(uid: String, deltaMicroUsd: Long) {
        if (uid.isBlank() || deltaMicroUsd <= 0L) return

        val ref = rootRef.child("aiUsage").child(uid)
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val now = serverNowMs()
                val updatedAt = (currentData.child("updatedAt").value as? Number)?.toLong() ?: 0L
                val start5h = (currentData.child("window5hStartMs").value as? Number)?.toLong() ?: updatedAt
                val start30d = (currentData.child("window30dStartMs").value as? Number)?.toLong() ?: updatedAt
                val current5h = (currentData.child("usd5hMicro").value as? Number)?.toLong()
                    ?.coerceAtLeast(0L) ?: 0L
                val current30d = (currentData.child("usd30dMicro").value as? Number)?.toLong()
                    ?.coerceAtLeast(0L) ?: 0L

                val next5h: Long
                val next5hStart: Long
                if (start5h <= 0L || now - start5h >= WINDOW_5H_MS) {
                    next5h = deltaMicroUsd
                    next5hStart = now
                } else {
                    next5h = current5h + deltaMicroUsd
                    next5hStart = start5h
                }

                val next30d: Long
                val next30dStart: Long
                if (start30d <= 0L || now - start30d >= WINDOW_30D_MS) {
                    next30d = deltaMicroUsd
                    next30dStart = now
                } else {
                    next30d = current30d + deltaMicroUsd
                    next30dStart = start30d
                }

                currentData.child("meteringUnit").value = "MICRO_USD"
                currentData.child("usd5hMicro").value = next5h
                currentData.child("window5hStartMs").value = next5hStart
                currentData.child("usd30dMicro").value = next30d
                currentData.child("window30dStartMs").value = next30dStart
                currentData.child("updatedAt").value = ServerValue.TIMESTAMP
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (committed && currentData != null) {
                    _aiUsage5hMicro.value =
                        (currentData.child("usd5hMicro").getValue(Long::class.java) ?: 0L)
                            .coerceAtLeast(0L)
                    _aiUsage30dMicro.value =
                        (currentData.child("usd30dMicro").getValue(Long::class.java) ?: 0L)
                            .coerceAtLeast(0L)
                }
            }
        })
    }

    fun clearSession() {
        adminListener?.let { listener ->
            adminRef?.removeEventListener(listener)
        }
        adminListener = null
        adminRef = null
        _isAdmin.value = false

        aiUsageListener?.let { listener ->
            aiUsageRef?.removeEventListener(listener)
        }
        aiUsageListener = null
        aiUsageRef = null
        _aiUsage5hMicro.value = 0L
        _aiUsage30dMicro.value = 0L

        aiSubListener?.let { listener ->
            aiSubRef?.removeEventListener(listener)
        }
        aiSubListener = null
        aiSubRef = null
        _activeAiPlan.value = null

        val uid = activeUid
        activeUid = ""
        if (uid.isNotEmpty()) {
            try {
                rootRef.child("registeredUsers").child(uid).keepSynced(false)
                rootRef.child("userChats").child(uid).keepSynced(false)
                rootRef.child("registeredUsers").child(uid).onDisconnect().cancel()
            } catch (_: Exception) {
            }
        }
        presenceRef = null
    }
}
