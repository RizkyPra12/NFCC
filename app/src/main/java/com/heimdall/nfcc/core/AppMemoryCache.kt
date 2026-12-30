package com.heimdall.nfcc.core

import com.heimdall.nfcc.model.Announcement
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppMemoryCache {
    @Volatile
    private var currentUid: String = ""

    private val lock = Any()

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    @Volatile
    var currentUser: User? = null
        private set

    @Volatile
    var currentUsername: String? = null
        private set

    @Volatile
    var isAdmin: Boolean? = null

    @Volatile
    var chats: List<Chat> = emptyList()

    @Volatile
    var announcements: List<Announcement> = emptyList()

    val messagesByChat: MutableMap<String, List<ChatMessage>> = linkedMapOf()
    val usernamesByUid: MutableMap<String, String> = linkedMapOf()

    fun ensureUser(uid: String) {
        if (uid == currentUid) return
        synchronized(lock) {
            if (uid != currentUid) {
                resetLocked()
                currentUid = uid
            }
        }
    }

    fun cacheCurrentUser(uid: String, user: User) {
        ensureUser(uid)
        currentUser = user
        if (user.username.isNotBlank()) {
            currentUsername = user.username
        }
        bumpVersion()
    }

    fun clearOnTrim(aggressive: Boolean) {
        synchronized(lock) {
            if (aggressive) {
                messagesByChat.clear()
                usernamesByUid.clear()
            }
        }
    }

    fun reset() {
        synchronized(lock) {
            resetLocked()
            currentUid = ""
        }
        bumpVersion()
    }

    private fun resetLocked() {
        currentUser = null
        currentUsername = null
        isAdmin = null
        chats = emptyList()
        announcements = emptyList()
        messagesByChat.clear()
        usernamesByUid.clear()
    }

    private fun bumpVersion() {
        _version.value += 1
    }
}
