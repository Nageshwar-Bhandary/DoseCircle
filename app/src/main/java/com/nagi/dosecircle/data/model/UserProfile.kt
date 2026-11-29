package com.nagi.dosecircle.data.model

/**
 * Account-specific personal profile data for DoseCircle.
 * All fields are stored as Strings in SharedPreferences.
 */
data class UserProfile(
    val fullName: String = "",
    val dateOfBirth: String = "",
    val gender: String = "",
    val bloodGroup: String = "",
    val heightCm: String = "",
    val weightKg: String = "",
    val allergies: String = "",
    val conditions: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val doctorName: String = "",
    val doctorPhone: String = "",
    val notes: String = ""
)

