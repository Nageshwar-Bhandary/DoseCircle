package com.nagi.dosecircle

import com.nagi.dosecircle.data.model.UserProfile
import com.nagi.dosecircle.data.repository.ProfileShareRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileShareRepositoryTest {

    @Test
    fun testPublishWithLoggedOutUserDoesNotCallWriter() {
        var writerCalled = false
        val repo = ProfileShareRepository(
            uidProvider = { null },
            appScope = CoroutineScope(Dispatchers.Unconfined),
            firestoreWriter = { _, _ -> writerCalled = true }
        )

        repo.publishSharedProfile(UserProfile(fullName = "John"), age = 30)
        assertFalse(writerCalled)
    }

    @Test
    fun testPublishWithBlankUidDoesNotCallWriter() {
        var writerCalled = false
        val repo = ProfileShareRepository(
            uidProvider = { "   " },
            appScope = CoroutineScope(Dispatchers.Unconfined),
            firestoreWriter = { _, _ -> writerCalled = true }
        )

        repo.publishSharedProfile(UserProfile(fullName = "John"), age = 30)
        assertFalse(writerCalled)
    }

    @Test
    fun testDeleteWithLoggedOutUserDoesNotCallDeleter() {
        var deleterCalled = false
        val repo = ProfileShareRepository(
            uidProvider = { null },
            appScope = CoroutineScope(Dispatchers.Unconfined),
            firestoreDeleter = { deleterCalled = true }
        )

        repo.deleteSharedProfile()
        assertFalse(deleterCalled)
    }

    @Test
    fun testPublishCallsWriterWithCorrectUidAndAllowlistedMap() {
        var writtenUid: String? = null
        var writtenMap: Map<String, Any>? = null

        val repo = ProfileShareRepository(
            uidProvider = { "test_patient_123" },
            appScope = CoroutineScope(Dispatchers.Unconfined),
            firestoreWriter = { uid, map ->
                writtenUid = uid
                writtenMap = map
            }
        )

        val profile = UserProfile(
            fullName = "Jane Doe",
            bloodGroup = "O+",
            allergies = "Penicillin",
            conditions = "Hypertension",
            emergencyContactName = "Bob Doe",
            emergencyContactPhone = "555-1234",
            doctorName = "Dr. Smith",
            doctorPhone = "555-5678",
            // Private fields:
            dateOfBirth = "1980-05-10",
            gender = "Female",
            heightCm = "165",
            weightKg = "60",
            notes = "Secret medical history"
        )

        repo.publishSharedProfile(profile, age = 46)

        assertEquals("test_patient_123", writtenUid)
        val map = writtenMap ?: throw AssertionError("Map should not be null")

        // Allowed fields
        assertEquals("Jane Doe", map["fullName"])
        assertEquals(46, map["age"])
        assertEquals("O+", map["bloodGroup"])
        assertEquals("Penicillin", map["allergies"])
        assertEquals("Hypertension", map["longTermConditions"])
        assertEquals("Bob Doe", map["emergencyContactName"])
        assertEquals("555-1234", map["emergencyContactPhone"])
        assertEquals("Dr. Smith", map["doctorName"])
        assertEquals("555-5678", map["doctorPhone"])
        assertTrue(map.containsKey("updatedAt"))

        // Strictly forbidden private fields must never be present
        assertFalse(map.containsKey("dateOfBirth"))
        assertFalse(map.containsKey("gender"))
        assertFalse(map.containsKey("height"))
        assertFalse(map.containsKey("heightCm"))
        assertFalse(map.containsKey("weight"))
        assertFalse(map.containsKey("weightKg"))
        assertFalse(map.containsKey("notes"))
    }

    @Test
    fun testDeleteCallsDeleterWithCorrectUid() {
        var deletedUid: String? = null

        val repo = ProfileShareRepository(
            uidProvider = { "test_patient_123" },
            appScope = CoroutineScope(Dispatchers.Unconfined),
            firestoreDeleter = { uid -> deletedUid = uid }
        )

        repo.deleteSharedProfile()
        assertEquals("test_patient_123", deletedUid)
    }

    @Test
    fun testPublishFollowedImmediatelyByDeleteMaintainsSequentialOrder() = kotlinx.coroutines.runBlocking {
        val executionOrder = mutableListOf<String>()
        val writerStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
        val allowWriterToFinish = kotlinx.coroutines.CompletableDeferred<Unit>()
        val deleteFinished = kotlinx.coroutines.CompletableDeferred<Unit>()

        val repo = ProfileShareRepository(
            uidProvider = { "test_patient_order" },
            // Even when using a multi-threaded dispatcher, operations must remain strictly serialized
            appScope = CoroutineScope(Dispatchers.IO),
            firestoreWriter = { _, _ ->
                synchronized(executionOrder) { executionOrder.add("PUBLISH_START") }
                writerStarted.complete(Unit)
                allowWriterToFinish.await()
                synchronized(executionOrder) { executionOrder.add("PUBLISH_END") }
            },
            firestoreDeleter = { _ ->
                synchronized(executionOrder) { executionOrder.add("DELETE") }
                deleteFinished.complete(Unit)
            }
        )

        // Invoke publish followed immediately by delete
        repo.publishSharedProfile(UserProfile(fullName = "Test User"), age = 30)
        repo.deleteSharedProfile()

        // Deterministically wait for writer to start
        writerStarted.await()

        // Verify that publish started and delete has NOT run while publish is in progress
        synchronized(executionOrder) {
            assertEquals(listOf("PUBLISH_START"), executionOrder)
        }

        // Allow writer to complete
        allowWriterToFinish.complete(Unit)

        // Deterministically wait for deleter to finish
        deleteFinished.await()

        // Verify strictly sequential execution order: publish completed before delete started
        synchronized(executionOrder) {
            assertEquals(listOf("PUBLISH_START", "PUBLISH_END", "DELETE"), executionOrder)
        }
    }
}

