package com.nagi.dosecircle

import com.nagi.dosecircle.data.model.UserProfile
import com.nagi.dosecircle.data.model.buildSharedProfile
import com.nagi.dosecircle.data.model.parseSharedProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedProfileTest {

    private val fullProfile = UserProfile(
        fullName = "Jane Doe",
        dateOfBirth = "1975-06-15",
        gender = "Female",
        bloodGroup = "O+",
        heightCm = "165",
        weightKg = "60",
        allergies = "Penicillin, Peanuts",
        conditions = "Hypertension, Type 2 Diabetes",
        emergencyContactName = "John Doe",
        emergencyContactPhone = "+1 555-123-4567",
        doctorName = "Dr. Smith",
        doctorPhone = "+1 555-987-6543",
        notes = "Private confidential notes that should never leak"
    )

    @Test
    fun buildSharedProfile_mapsAllPermittedFieldsCorrectly() {
        val testTime = 1700000000000L
        val result = buildSharedProfile(fullProfile, age = 48, currentTimeMillis = testTime)

        assertEquals("Jane Doe", result["fullName"])
        assertEquals(48, result["age"])
        assertEquals("O+", result["bloodGroup"])
        assertEquals("Penicillin, Peanuts", result["allergies"])
        assertEquals("Hypertension, Type 2 Diabetes", result["longTermConditions"])
        assertEquals("John Doe", result["emergencyContactName"])
        assertEquals("+1 555-123-4567", result["emergencyContactPhone"])
        assertEquals("Dr. Smith", result["doctorName"])
        assertEquals("+1 555-987-6543", result["doctorPhone"])
        assertEquals(testTime, result["updatedAt"])
    }

    @Test
    fun buildSharedProfile_strictlyExcludesPrivateFields() {
        val result = buildSharedProfile(fullProfile, age = 48)

        // Sensitive and private fields MUST NEVER appear
        assertFalse(result.containsKey("height"))
        assertFalse(result.containsKey("heightCm"))
        assertFalse(result.containsKey("weight"))
        assertFalse(result.containsKey("weightKg"))
        assertFalse(result.containsKey("gender"))
        assertFalse(result.containsKey("dateOfBirth"))
        assertFalse(result.containsKey("dob"))
        assertFalse(result.containsKey("notes"))

        // Ensure no keys other than the 10 permitted keys exist
        val permittedKeys = setOf(
            "fullName",
            "age",
            "bloodGroup",
            "allergies",
            "longTermConditions",
            "emergencyContactName",
            "emergencyContactPhone",
            "doctorName",
            "doctorPhone",
            "updatedAt"
        )
        assertTrue(permittedKeys.containsAll(result.keys))
    }

    @Test
    fun buildSharedProfile_omitsBlankOrEmptyFields() {
        val emptyProfile = UserProfile(
            fullName = "   ",
            dateOfBirth = "1990-01-01",
            gender = "Other",
            bloodGroup = "",
            heightCm = "180",
            weightKg = "75",
            allergies = "   ",
            conditions = "",
            emergencyContactName = "",
            emergencyContactPhone = "   ",
            doctorName = "",
            doctorPhone = "",
            notes = "secret"
        )

        val result = buildSharedProfile(emptyProfile, age = null, currentTimeMillis = 12345L)

        // Only updatedAt should be present
        assertEquals(1, result.size)
        assertTrue(result.containsKey("updatedAt"))
        assertEquals(12345L, result["updatedAt"])
        assertFalse(result.containsKey("fullName"))
        assertFalse(result.containsKey("age"))
        assertFalse(result.containsKey("bloodGroup"))
        assertFalse(result.containsKey("allergies"))
        assertFalse(result.containsKey("longTermConditions"))
    }

    @Test
    fun buildSharedProfile_doesNotMutateInput() {
        val originalSnapshot = fullProfile.copy()
        buildSharedProfile(fullProfile, age = 50)
        assertEquals(originalSnapshot, fullProfile)
    }

    @Test
    fun buildSharedProfile_usesExplicitSuppliedAgeRatherThanCalculatingFromDob() {
        // DOB says 1975 (which would be ~48-51 years old), but age parameter is explicitly 25
        val result = buildSharedProfile(fullProfile, age = 25)
        assertEquals(25, result["age"])

        // If age is null or negative, it is omitted
        val resultNullAge = buildSharedProfile(fullProfile, age = null)
        assertFalse(resultNullAge.containsKey("age"))

        val resultNegAge = buildSharedProfile(fullProfile, age = -1)
        assertFalse(resultNegAge.containsKey("age"))
    }

    @Test
    fun parseSharedProfile_parsesValidMapCorrectly() {
        val map = mapOf<String, Any>(
            "fullName" to "Alice",
            "age" to 65,
            "bloodGroup" to "A+",
            "allergies" to "Dust",
            "longTermConditions" to "Asthma",
            "emergencyContactName" to "Bob",
            "emergencyContactPhone" to "1234567890",
            "doctorName" to "Dr. Who",
            "doctorPhone" to "0987654321",
            "updatedAt" to 1700000000000L,
            // Malicious or accidental private fields injected into Firestore:
            "height" to 170,
            "weight" to 70,
            "gender" to "Female",
            "notes" to "Sneaky private notes"
        )

        val parsed = parseSharedProfile(map)
        assertNotNull(parsed)
        assertEquals("Alice", parsed?.fullName)
        assertEquals(65, parsed?.age)
        assertEquals("A+", parsed?.bloodGroup)
        assertEquals("Dust", parsed?.allergies)
        assertEquals("Asthma", parsed?.longTermConditions)
        assertEquals("Bob", parsed?.emergencyContactName)
        assertEquals("1234567890", parsed?.emergencyContactPhone)
        assertEquals("Dr. Who", parsed?.doctorName)
        assertEquals("0987654321", parsed?.doctorPhone)
        assertEquals(1700000000000L, parsed?.updatedAt)
    }

    @Test
    fun parseSharedProfile_handlesMalformedOrUnexpectedTypesSafely() {
        assertNull(parseSharedProfile(null))
        assertNull(parseSharedProfile("not a map"))
        assertNull(parseSharedProfile(emptyMap<String, Any>()))

        // Wrong types for fields
        val malformedMap = mapOf<String, Any>(
            "fullName" to 12345, // not a String
            "age" to "sixty-five", // not a Number
            "bloodGroup" to listOf("A+"),
            "allergies" to true,
            "emergencyContactPhone" to 9876543210L // Number instead of String
        )

        // Since no displayable fields could be validly parsed, it safely returns null
        val result = parseSharedProfile(malformedMap)
        assertNull(result)
    }
}

