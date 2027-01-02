package com.heimdall.nfcc.core

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.model.AiModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserProfileLite(
    val uid: String,
    val username: String,
    val avatarThumbUrl: String? = null,
    val avatarUrl: String? = null,
    val displayName: String = ""
)

object UserDirectoryCache {
    private val _profilesByUid = MutableStateFlow<Map<String, UserProfileLite>>(emptyMap())
    val profilesByUid: StateFlow<Map<String, UserProfileLite>> = _profilesByUid.asStateFlow()

    private val lock = Any()
    private var ref: DatabaseReference? = null
    private var listener: ValueEventListener? = null

    fun start() {
        synchronized(lock) {
            if (listener != null) return
            if (FirebaseAuth.getInstance().currentUser == null) return

            val usersRef = FirebaseRepository.rootRef.child("registeredUsers")
            val valueListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = HashMap<String, UserProfileLite>(snapshot.childrenCount.toInt().coerceAtLeast(16))
                    for (child in snapshot.children) {
                        val uid = child.key?.takeIf { it.isNotBlank() } ?: continue
                        val username = child.child("username").getValue(String::class.java)?.trim().orEmpty()
                        val displayName = child.child("basicInfo").child("name").getValue(String::class.java)
                            ?.trim()?.takeIf { it.isNotEmpty() }
                            ?: child.child("displayName").getValue(String::class.java)
                                ?.trim()?.takeIf { it.isNotEmpty() }
                            ?: username
                        val avatarThumbUrl = child.child("profilePicThumbUrl").getValue(String::class.java)
                            ?.trim()?.takeIf { it.isNotEmpty() }
                        val avatarUrl = child.child("profilePicUrl").getValue(String::class.java)
                            ?.trim()?.takeIf { it.isNotEmpty() }
                        map[uid] = UserProfileLite(
                            uid = uid,
                            username = username,
                            avatarThumbUrl = avatarThumbUrl,
                            avatarUrl = avatarUrl,
                            displayName = displayName
                        )
                    }
                    _profilesByUid.value = map
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            usersRef.addValueEventListener(valueListener)
            ref = usersRef
            listener = valueListener
        }
    }

    fun stop() {
        synchronized(lock) {
            val activeRef = ref
            val activeListener = listener
            if (activeRef != null && activeListener != null) {
                activeRef.removeEventListener(activeListener)
            }
            ref = null
            listener = null
            _profilesByUid.value = emptyMap()
        }
    }

    fun displayName(uid: String?, fallback: String = ""): String {
        if (uid.isNullOrBlank()) return fallback
        if (uid.startsWith("bot_heimdall")) {
            return AiModel.entries.firstOrNull { it.botUid == uid }?.displayName
                ?: fallback.ifBlank { "Heimdall AI" }
        }
        return profilesByUid.value[uid]?.username?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun nicknameOrName(uid: String?, fallback: String = ""): String {
        if (uid.isNullOrBlank()) return fallback
        if (uid.startsWith("bot_heimdall")) {
            return AiModel.entries.firstOrNull { it.botUid == uid }?.displayName
                ?: fallback.ifBlank { "Heimdall AI" }
        }
        val profile = profilesByUid.value[uid]
        return profile?.displayName?.takeIf { it.isNotBlank() }
            ?: profile?.username?.takeIf { it.isNotBlank() }
            ?: fallback
    }

    fun usernameOf(uid: String?, fallback: String = ""): String {
        if (uid.isNullOrBlank()) return fallback
        if (uid.startsWith("bot_heimdall")) return "heimdall_ai"
        return profilesByUid.value[uid]?.username?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun avatarUrl(uid: String?): String? {
        if (uid.isNullOrBlank()) return null
        return profilesByUid.value[uid]?.let {
            it.avatarThumbUrl?.takeIf { u -> u.isNotBlank() }
                ?: it.avatarUrl?.takeIf { u -> u.isNotBlank() }
        }
    }
}
