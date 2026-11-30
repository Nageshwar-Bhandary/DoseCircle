package com.nagi.dosecircle.data.model

import com.google.firebase.Timestamp

/**
 * Public, restricted representation of a patient profile shared with caregivers.
 * Strictly excludes private fields: date of birth, gender, height, weight, notes.
 */
data class SharedProfile(
    val fullName: String = "",
    val age: Int? = null,
    val bloodGroup: String = "",
    val allergies: String = "",
    val longTermConditions: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val doctorName: String = "",
    val doctorPhone: String = "",
    val updatedAt: Long? = null
) {
    fun hasDisplayableInfo(): Boolean =
        fullName.isNotBlank() ||
                age != null ||
                bloodGroup.isNotBlank() ||
                allergies.isNotBlank() ||
                longTermConditions.isNotBlank() ||
                emergencyContactName.isNotBlank() ||
                emergencyContactPhone.isNotBlank() ||
                doctorName.isNotBlank() ||
                doctorPhone.isNotBlank()
}

/**
 * Pure function that maps an active [UserProfile] and explicit [age] into a
 * restricted privacy-allowlisted map for caregiver sharing.
 *
 * Rules:
 * - Only permitted fields: fullName, age, bloodGroup, allergies, longTermConditions,
 *   emergencyContactName, emergencyContactPhone, doctorName, doctorPhone, updatedAt.
 * - Blank or empty fields are excluded.
 * - [updatedAt] is always included.
 * - Height, weight, gender, date of birth, and notes are NEVER included.
 * - Age is supplied as a parameter rather than recalculated from private DOB data.
 * - Input [profile] is never mutated.
 */
fun buildSharedProfile(
    profile: UserProfile,
    age: Int?,
    currentTimeMillis: Long = System.currentTimeMillis()
): Map<String, Any> {
    val map = mutableMapOf<String, Any>()

    val trimmedName = profile.fullName.trim()
    if (trimmedName.isNotEmpty()) {
        map["fullName"] = trimmedName
    }

    if (age != null && age >= 0) {
        map["age"] = age
    }

    val trimmedBloodGroup = profile.bloodGroup.trim()
    if (trimmedBloodGroup.isNotEmpty()) {
        map["bloodGroup"] = trimmedBloodGroup
    }

    val trimmedAllergies = profile.allergies.trim()
    if (trimmedAllergies.isNotEmpty()) {
        map["allergies"] = trimmedAllergies
    }

    val trimmedConditions = profile.conditions.trim()
    if (trimmedConditions.isNotEmpty()) {
        map["longTermConditions"] = trimmedConditions
    }

    val trimmedEmergencyName = profile.emergencyContactName.trim()
    if (trimmedEmergencyName.isNotEmpty()) {
        map["emergencyContactName"] = trimmedEmergencyName
    }

    val trimmedEmergencyPhone = profile.emergencyContactPhone.trim()
    if (trimmedEmergencyPhone.isNotEmpty()) {
        map["emergencyContactPhone"] = trimmedEmergencyPhone
    }

    val trimmedDoctorName = profile.doctorName.trim()
    if (trimmedDoctorName.isNotEmpty()) {
        map["doctorName"] = trimmedDoctorName
    }

    val trimmedDoctorPhone = profile.doctorPhone.trim()
    if (trimmedDoctorPhone.isNotEmpty()) {
        map["doctorPhone"] = trimmedDoctorPhone
    }

    map["updatedAt"] = currentTimeMillis

    return map
}

/**
 * Parses raw Firestore `sharedProfile` field safely.
 * Only expected fields and types are extracted.
 * Invalid, unexpected, or private fields are safely discarded.
 */
fun parseSharedProfile(raw: Any?): SharedProfile? {
    if (raw == null || raw !is Map<*, *>) return null

    val fullName = (raw["fullName"] as? String)?.trim().orEmpty()
    val age = (raw["age"] as? Number)?.toInt()?.takeIf { it >= 0 }
    val bloodGroup = (raw["bloodGroup"] as? String)?.trim().orEmpty()
    val allergies = (raw["allergies"] as? String)?.trim().orEmpty()
    val longTermConditions = (raw["longTermConditions"] as? String)?.trim().orEmpty()
    val emergencyContactName = (raw["emergencyContactName"] as? String)?.trim().orEmpty()
    val emergencyContactPhone = (raw["emergencyContactPhone"] as? String)?.trim().orEmpty()
    val doctorName = (raw["doctorName"] as? String)?.trim().orEmpty()
    val doctorPhone = (raw["doctorPhone"] as? String)?.trim().orEmpty()
    val updatedAt = when (val u = raw["updatedAt"]) {
        is Number -> u.toLong()
        is Timestamp -> u.toDate().time
        else -> null
    }

    val parsed = SharedProfile(
        fullName = fullName,
        age = age,
        bloodGroup = bloodGroup,
        allergies = allergies,
        longTermConditions = longTermConditions,
        emergencyContactName = emergencyContactName,
        emergencyContactPhone = emergencyContactPhone,
        doctorName = doctorName,
        doctorPhone = doctorPhone,
        updatedAt = updatedAt
    )

    return if (parsed.hasDisplayableInfo()) parsed else null
}

