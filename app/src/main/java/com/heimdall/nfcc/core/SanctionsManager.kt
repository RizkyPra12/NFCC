package com.heimdall.nfcc.core

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.heimdall.nfcc.model.UserSanction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SanctionsManager {
    private val _currentSanction = MutableStateFlow<UserSanction?>(null)
    val currentSanction: StateFlow<UserSanction?> = _currentSanction.asStateFlow()

    private var activeListener: ValueEventListener? = null
    private var observedUid: String? = null

    fun observeUserSanction(uid: String) {
        if (uid.isBlank()) return
        if (observedUid == uid && activeListener != null) return
        clear()
        observedUid = uid

        val ref = FirebaseDatabase.getInstance()
            .reference
            .child("userSanctions")
            .child(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val sanction = if (snapshot.exists()) {
                    UserSanction(
                        targetUid = uid,
                        sanctionType = snapshot.child("sanctionType").getValue(String::class.java) ?: "",
                        reason = snapshot.child("reason").getValue(String::class.java) ?: "",
                        issuedAt = snapshot.child("issuedAt").getValue(Long::class.java) ?: 0L,
                        expiresAt = snapshot.child("expiresAt").getValue(Long::class.java) ?: 0L,
                        isActive = snapshot.child("isActive").getValue(Boolean::class.java) ?: false
                    )
                } else {
                    null
                }
                _currentSanction.value = sanction
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        activeListener = listener
    }

    fun isBanned(): Boolean = _currentSanction.value?.isBanned() == true
    fun isFrozen(): Boolean = _currentSanction.value?.isFrozen() == true
    fun isMuted(): Boolean = _currentSanction.value?.isMuted() == true

    fun clear() {
        val uid = observedUid
        val listener = activeListener
        if (uid != null && listener != null) {
            try {
                FirebaseDatabase.getInstance()
                    .reference
                    .child("userSanctions")
                    .child(uid)
                    .removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        activeListener = null
        observedUid = null
        _currentSanction.value = null
    }
}
