package com.nagi.dosecircle

import android.content.SharedPreferences
import com.nagi.dosecircle.data.model.UserProfile
import com.nagi.dosecircle.data.repository.ProfileRepository
import com.nagi.dosecircle.viewmodel.ProfileViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProfileRepositoryAndViewModelTest {

    private class FakeSharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data

        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (data[key] as? MutableSet<String>) ?: defValues

        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = FakeEditor(data)

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private class FakeEditor(private val target: MutableMap<String, Any?>) : SharedPreferences.Editor {
            private val temp = mutableMapOf<String, Any?>()
            private val removed = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                if (key != null) temp[key] = values
                return this
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                if (key != null) temp[key] = value
                return this
            }

            override fun remove(key: String?): SharedPreferences.Editor {
                if (key != null) removed.add(key)
                return this
            }

            override fun clear(): SharedPreferences.Editor {
                clearAll = true
                return this
            }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) target.clear()
                removed.forEach { target.remove(it) }
                target.putAll(temp)
            }
        }
    }

    @Test
    fun testProfileRepositoryAccountIsolation() {
        val fakePrefs = FakeSharedPreferences()
        var currentUid: String? = "user_A"

        val repo = ProfileRepository(
            uidProvider = { currentUid },
            sharedPreferences = fakePrefs
        )

        val profileA = UserProfile(
            fullName = "Alex Mercer",
            dateOfBirth = "1990-01-01",
            gender = "Male",
            bloodGroup = "O+",
            heightCm = "175",
            weightKg = "70",
            allergies = "Peanuts",
            conditions = "Asthma",
            emergencyContactName = "Dana Mercer",
            emergencyContactPhone = "1234567890",
            doctorName = "Dr. Ragland",
            doctorPhone = "9876543210",
            notes = "Take with water"
        )

        assertTrue(repo.saveProfile(profileA))

        // Switch to user B: profile must be empty
        currentUid = "user_B"
        val profileB = repo.getProfile()
        assertEquals("", profileB.fullName)
        assertEquals("", profileB.dateOfBirth)
        assertEquals("", profileB.heightCm)

        // Switch back to user A: profile must be intact
        currentUid = "user_A"
        val retrievedA = repo.getProfile()
        assertEquals("Alex Mercer", retrievedA.fullName)
        assertEquals("1990-01-01", retrievedA.dateOfBirth)
        assertEquals("Male", retrievedA.gender)
        assertEquals("O+", retrievedA.bloodGroup)
        assertEquals("175", retrievedA.heightCm)
        assertEquals("70", retrievedA.weightKg)
        assertEquals("Peanuts", retrievedA.allergies)
        assertEquals("Asthma", retrievedA.conditions)
        assertEquals("Dana Mercer", retrievedA.emergencyContactName)
        assertEquals("1234567890", retrievedA.emergencyContactPhone)
        assertEquals("Dr. Ragland", retrievedA.doctorName)
        assertEquals("9876543210", retrievedA.doctorPhone)
        assertEquals("Take with water", retrievedA.notes)
    }

    @Test
    fun testUnauthenticatedReturnsEmptyProfile() {
        val fakePrefs = FakeSharedPreferences()
        val repo = ProfileRepository(
            uidProvider = { null },
            sharedPreferences = fakePrefs
        )

        val profile = repo.getProfile()
        assertEquals("", profile.fullName)
        assertFalse(repo.saveProfile(UserProfile(fullName = "Ghost")))
    }

    @Test
    fun testHeightAndWeightValidation() {
        // Height: 50..250
        assertNull(ProfileViewModel.validateHeight(""))
        assertNull(ProfileViewModel.validateHeight("50"))
        assertNull(ProfileViewModel.validateHeight("250"))
        assertNull(ProfileViewModel.validateHeight("175.5"))
        assertNotNull(ProfileViewModel.validateHeight("10"))
        assertNotNull(ProfileViewModel.validateHeight("49.9"))
        assertNotNull(ProfileViewModel.validateHeight("250.1"))
        assertNotNull(ProfileViewModel.validateHeight("abc"))

        // Weight: 2..300
        assertNull(ProfileViewModel.validateWeight(""))
        assertNull(ProfileViewModel.validateWeight("2"))
        assertNull(ProfileViewModel.validateWeight("300"))
        assertNull(ProfileViewModel.validateWeight("65.2"))
        assertNotNull(ProfileViewModel.validateWeight("1"))
        assertNotNull(ProfileViewModel.validateWeight("1.9"))
        assertNotNull(ProfileViewModel.validateWeight("500"))
        assertNotNull(ProfileViewModel.validateWeight("xyz"))
    }

    @Test
    fun testPhoneValidation() {
        // Empty optional values
        assertNull(ProfileViewModel.validatePhone(""))
        assertNull(ProfileViewModel.validatePhone("   "))

        // Valid formatted phone numbers (7 to 15 digits, digits + common formatting symbols)
        assertNull(ProfileViewModel.validatePhone("1234567"))
        assertNull(ProfileViewModel.validatePhone("+1 (555) 019-2834"))
        assertNull(ProfileViewModel.validatePhone("555-019-2834"))
        assertNull(ProfileViewModel.validatePhone("+44 20 7946 0958"))
        assertNull(ProfileViewModel.validatePhone("(123) 456-7890"))
        assertNull(ProfileViewModel.validatePhone("+123456789012345"))
        assertNull(ProfileViewModel.validatePhone("123456789012345"))

        // Invalid length (< 7 or > 15 digits)
        assertNotNull(ProfileViewModel.validatePhone("123"))
        assertNotNull(ProfileViewModel.validatePhone("123456"))
        assertNotNull(ProfileViewModel.validatePhone("1234567890123456"))

        // Invalid phone characters (alphabetic characters and unsupported symbols)
        assertNotNull(ProfileViewModel.validatePhone("123-abc-4567"))
        assertNotNull(ProfileViewModel.validatePhone("phone1234567"))
        assertNotNull(ProfileViewModel.validatePhone("123#456789"))
        assertNotNull(ProfileViewModel.validatePhone("123*456789"))
        assertNotNull(ProfileViewModel.validatePhone("123@456789"))
        assertNotNull(ProfileViewModel.validatePhone("+"))
        assertNotNull(ProfileViewModel.validatePhone("++1234567"))

        // Malformed parentheses
        assertNotNull(ProfileViewModel.validatePhone("(((1234567"))
        assertNotNull(ProfileViewModel.validatePhone("123)456(7890"))
        assertNotNull(ProfileViewModel.validatePhone("(1234567"))
        assertNotNull(ProfileViewModel.validatePhone("1234567)"))
        assertNotNull(ProfileViewModel.validatePhone("((1234567))"))
        assertNotNull(ProfileViewModel.validatePhone("(123) (456) 7890"))
        assertNotNull(ProfileViewModel.validatePhone("() 1234567"))
        assertNotNull(ProfileViewModel.validatePhone(")1234567("))

        // Valid parenthesis formats
        assertNull(ProfileViewModel.validatePhone("(123) 456-7890"))
        assertNull(ProfileViewModel.validatePhone("+1 (555) 019-2834"))
        assertNull(ProfileViewModel.validatePhone("+44 (0) 20 7946 0958"))
        assertNull(ProfileViewModel.validatePhone("123-(456)-7890"))
    }

    @Test
    fun testDateOfBirthValidation() {
        val today = LocalDate.of(2026, 11, 29)

        // Empty DOB allowed
        assertNull(ProfileViewModel.validateDateOfBirth("", today))
        assertNull(ProfileViewModel.validateDateOfBirth("   ", today))

        // Valid DOB (ISO yyyy-MM-dd on or before today)
        assertNull(ProfileViewModel.validateDateOfBirth("1990-05-15", today))
        assertNull(ProfileViewModel.validateDateOfBirth("2000-01-01", today))
        assertNull(ProfileViewModel.validateDateOfBirth("2026-11-29", today))

        // Invalid format
        assertNotNull(ProfileViewModel.validateDateOfBirth("invalid-date", today))
        assertNotNull(ProfileViewModel.validateDateOfBirth("15/05/1990", today))
        assertNotNull(ProfileViewModel.validateDateOfBirth("05-15-1990", today))
        assertNotNull(ProfileViewModel.validateDateOfBirth("2026-02-31", today))

        // Future DOB
        val futureError = ProfileViewModel.validateDateOfBirth("2026-11-30", today)
        assertNotNull(futureError)
        assertEquals("Date of birth cannot be in the future", futureError)

        val farFutureError = ProfileViewModel.validateDateOfBirth("2099-01-01", today)
        assertNotNull(farFutureError)
        assertEquals("Date of birth cannot be in the future", farFutureError)
    }

    @Test
    fun testSaveProfileDobValidation() {
        val fakePrefs = FakeSharedPreferences()
        val repo = ProfileRepository(
            uidProvider = { "user_1" },
            sharedPreferences = fakePrefs
        )
        val viewModel = ProfileViewModel(
            profileRepository = repo,
            firebaseDisplayNameProvider = { "Test User" }
        )

        // 1. Rejects future DOB and does not write invalid data
        viewModel.onDateOfBirthChange("2099-01-01")
        assertFalse(viewModel.saveProfile())
        assertEquals("Date of birth cannot be in the future", viewModel.uiState.value.dobError)
        assertEquals("", repo.getProfile().dateOfBirth)

        // 2. Rejects invalid format DOB
        viewModel.onDateOfBirthChange("15/05/1990")
        assertFalse(viewModel.saveProfile())
        assertEquals("Invalid date format (expected YYYY-MM-DD)", viewModel.uiState.value.dobError)
        assertEquals("", repo.getProfile().dateOfBirth)

        // 3. Allows empty DOB
        viewModel.onDateOfBirthChange("")
        assertTrue(viewModel.saveProfile())
        assertNull(viewModel.uiState.value.dobError)
        assertEquals("", repo.getProfile().dateOfBirth)

        // 4. Allows valid DOB
        viewModel.onDateOfBirthChange("1995-06-20")
        assertTrue(viewModel.saveProfile())
        assertNull(viewModel.uiState.value.dobError)
        assertEquals("1995-06-20", repo.getProfile().dateOfBirth)
    }

    @Test
    fun testCalculateAge() {
        val referenceDate = LocalDate.of(2026, 11, 29)
        assertEquals(36, ProfileViewModel.calculateAge("1990-05-15", referenceDate))
        assertEquals(0, ProfileViewModel.calculateAge("2026-01-01", referenceDate))
        assertNull(ProfileViewModel.calculateAge("2027-01-01", referenceDate)) // future
        assertNull(ProfileViewModel.calculateAge("", referenceDate))
        assertNull(ProfileViewModel.calculateAge("invalid-date", referenceDate))
    }

    @Test
    fun testPreFillNameOnlyWhenEmpty() {
        val fakePrefs = FakeSharedPreferences()
        val repo = ProfileRepository(
            uidProvider = { "user_1" },
            sharedPreferences = fakePrefs
        )

        // Case 1: Empty saved profile -> prefill from Firebase display name
        val vm1 = ProfileViewModel(
            profileRepository = repo,
            firebaseDisplayNameProvider = { "Firebase User" }
        )
        assertEquals("Firebase User", vm1.uiState.value.fullName)

        // Save a custom name
        vm1.onFullNameChange("Saved Name")
        assertTrue(vm1.saveProfile())

        // Case 2: Existing saved name -> do not overwrite with Firebase display name
        val vm2 = ProfileViewModel(
            profileRepository = repo,
            firebaseDisplayNameProvider = { "Different Firebase User" }
        )
        assertEquals("Saved Name", vm2.uiState.value.fullName)
    }

    @Test
    fun testSharingPreferenceDefaultsToFalse() {
        val fakePrefs = FakeSharedPreferences()
        val repo = ProfileRepository(
            uidProvider = { "user_default" },
            sharedPreferences = fakePrefs
        )
        assertFalse(repo.isSharingEnabled())
    }

    @Test
    fun testSharingPreferenceUidIsolation() {
        val fakePrefs = FakeSharedPreferences()
        var currentUid = "user_A"
        val repo = ProfileRepository(
            uidProvider = { currentUid },
            sharedPreferences = fakePrefs
        )

        // User A enables sharing
        assertTrue(repo.setSharingEnabled(true))
        assertTrue(repo.isSharingEnabled())

        // Switch to User B
        currentUid = "user_B"
        assertFalse(repo.isSharingEnabled())

        // Switch back to User A
        currentUid = "user_A"
        assertTrue(repo.isSharingEnabled())
    }

    @Test
    fun testViewModelSharingToggleAndPublishLifecycle() {
        val fakePrefs = FakeSharedPreferences()
        val repo = ProfileRepository(
            uidProvider = { "user_1" },
            sharedPreferences = fakePrefs
        )
        var publishedCount = 0
        var deletedCount = 0
        var lastPublishedMap: Map<String, Any>? = null

        val shareRepo = com.nagi.dosecircle.data.repository.ProfileShareRepository(
            uidProvider = { "user_1" },
            appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            firestoreWriter = { _, map ->
                publishedCount++
                lastPublishedMap = map
            },
            firestoreDeleter = { _ ->
                deletedCount++
            }
        )

        val vm = ProfileViewModel(
            profileRepository = repo,
            profileShareRepository = shareRepo
        )

        assertFalse(vm.uiState.value.isSharingEnabled)

        // Save a valid profile while sharing is OFF
        vm.onFullNameChange("Alice")
        vm.onDateOfBirthChange("1990-01-01")
        vm.onBloodGroupChange("A+")
        assertTrue(vm.saveProfile())
        // Should not publish when sharing is OFF
        assertEquals(0, publishedCount)

        // Toggle sharing ON -> publishes current saved profile
        vm.onSharingToggle(true)
        assertTrue(vm.uiState.value.isSharingEnabled)
        assertTrue(repo.isSharingEnabled())
        assertEquals(1, publishedCount)
        assertEquals("Alice", lastPublishedMap?.get("fullName"))
        assertEquals("A+", lastPublishedMap?.get("bloodGroup"))
        assertEquals(36, lastPublishedMap?.get("age"))

        // Save profile updates while sharing is ON -> publishes updated profile
        vm.onAllergiesChange("Peanuts")
        assertTrue(vm.saveProfile())
        assertEquals(2, publishedCount)
        assertEquals("Peanuts", lastPublishedMap?.get("allergies"))

        // Toggle sharing OFF -> deletes sharedProfile from Firestore
        vm.onSharingToggle(false)
        assertFalse(vm.uiState.value.isSharingEnabled)
        assertFalse(repo.isSharingEnabled())
        assertEquals(1, deletedCount)

        // Subsequent saves while OFF do not publish
        vm.onConditionsChange("Asthma")
        assertTrue(vm.saveProfile())
        assertEquals(2, publishedCount)
    }
}
