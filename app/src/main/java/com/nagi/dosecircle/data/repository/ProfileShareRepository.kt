package com.nagi.dosecircle.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.nagi.dosecircle.data.model.UserProfile
import com.nagi.dosecircle.data.model.buildSharedProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Repository responsible for publishing and deleting the opt-in caregiver shared profile
 * under `users/{uid}` in Cloud Firestore.
 *
 * Rules:
 * - When sharing is ON: Writes only the `sharedProfile` field using `SetOptions.mergeFields("sharedProfile")`,
 *   replacing the map as a whole so that cleared fields disappear, while strictly preserving `fcmToken`.
 * - When sharing is OFF: Deletes only the `sharedProfile` field using `FieldValue.delete()`.
 * - Operations are enqueued synchronously into an unbounded FIFO [Channel] and executed sequentially
 *   by a single consumer coroutine, guaranteeing exact invocation-order processing regardless of dispatcher.
 * - Handles offline queued writes and logged-out state safely without crashing.
 */
class ProfileShareRepository(
    private val firestore: FirebaseFirestore? = null,
    private val uidProvider: () -> String? = {
        try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
    },
    private val appScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    private val firestoreWriter: (suspend (uid: String, sharedMap: Map<String, Any>) -> Unit)? = null,
    private val firestoreDeleter: (suspend (uid: String) -> Unit)? = null
) {
    private val operationChannel = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        appScope.launch {
            for (operation in operationChannel) {
                try {
                    operation.invoke()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logW("Profile share operation failed: ${e.message}")
                }
            }
        }
    }

    /**
     * Publishes the user's shared profile map to `users/{uid}`.
     * Uses [SetOptions.mergeFields] with `"sharedProfile"` so the map is replaced as a whole
     * without modifying other user document fields (such as `fcmToken`).
     */
    fun publishSharedProfile(profile: UserProfile, age: Int?) {
        val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: run {
            logD("Cannot publish shared profile: user is logged out or missing UID")
            return
        }

        val sharedMap = buildSharedProfile(profile, age)

        operationChannel.trySend {
            try {
                if (firestoreWriter != null) {
                    firestoreWriter.invoke(uid, sharedMap)
                } else {
                    val db = firestore ?: FirebaseFirestore.getInstance()
                    db.collection("users")
                        .document(uid)
                        .set(mapOf("sharedProfile" to sharedMap), SetOptions.mergeFields("sharedProfile"))
                        .await()
                }
                logD("Successfully published shared profile for $uid")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logW("Failed to publish shared profile for $uid: ${e.message}")
            }
        }
    }

    /**
     * Deletes only the `sharedProfile` field in `users/{uid}` using [FieldValue.delete].
     */
    fun deleteSharedProfile() {
        val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: run {
            logD("Cannot delete shared profile: user is logged out or missing UID")
            return
        }

        operationChannel.trySend {
            try {
                if (firestoreDeleter != null) {
                    firestoreDeleter.invoke(uid)
                } else {
                    val db = firestore ?: FirebaseFirestore.getInstance()
                    db.collection("users")
                        .document(uid)
                        .update("sharedProfile", FieldValue.delete())
                        .await()
                }
                logD("Successfully deleted shared profile for $uid")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logW("Failed to delete shared profile for $uid: ${e.message}")
            }
        }
    }

    private fun logD(msg: String) {
        try {
            Log.d(TAG, msg)
        } catch (_: Throwable) {}
    }

    private fun logW(msg: String) {
        try {
            Log.w(TAG, msg)
        } catch (_: Throwable) {}
    }

    companion object {
        private const val TAG = "ProfileShareRepository"
    }
}

