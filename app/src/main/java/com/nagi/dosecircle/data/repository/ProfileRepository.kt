package com.nagi.dosecircle.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import com.nagi.dosecircle.data.model.UserProfile

/**
 * Account-specific repository for managing user profile details locally
 * using Android SharedPreferences.
 *
 * Each preference key is prefixed with the currently logged-in Firebase UID:
 * e.g., "{uid}_full_name", "{uid}_date_of_birth".
 *
 * Never allows one Firebase account to access another account's profile.
 * If unauthenticated or no profile exists, empty profile values are returned.
 */
class ProfileRepository(
    context: Context? = null,
    private val uidProvider: () -> String? = {
        try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
    },
    sharedPreferences: SharedPreferences? = null
) {
    private val prefs: SharedPreferences = sharedPreferences
        ?: context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ?: throw IllegalArgumentException("Either context or sharedPreferences must be provided")

    /**
     * Loads the profile for the currently authenticated Firebase user.
     * Returns an empty [UserProfile] if no user is signed in, if no profile was saved,
     * or if an error occurs.
     */
    fun getProfile(): UserProfile {
        return try {
            val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: return UserProfile()
            UserProfile(
                fullName = prefs.getString("${uid}_$KEY_FULL_NAME", "") ?: "",
                dateOfBirth = prefs.getString("${uid}_$KEY_DOB", "") ?: "",
                gender = prefs.getString("${uid}_$KEY_GENDER", "") ?: "",
                bloodGroup = prefs.getString("${uid}_$KEY_BLOOD_GROUP", "") ?: "",
                heightCm = prefs.getString("${uid}_$KEY_HEIGHT", "") ?: "",
                weightKg = prefs.getString("${uid}_$KEY_WEIGHT", "") ?: "",
                allergies = prefs.getString("${uid}_$KEY_ALLERGIES", "") ?: "",
                conditions = prefs.getString("${uid}_$KEY_CONDITIONS", "") ?: "",
                emergencyContactName = prefs.getString("${uid}_$KEY_EMERGENCY_NAME", "") ?: "",
                emergencyContactPhone = prefs.getString("${uid}_$KEY_EMERGENCY_PHONE", "") ?: "",
                doctorName = prefs.getString("${uid}_$KEY_DOCTOR_NAME", "") ?: "",
                doctorPhone = prefs.getString("${uid}_$KEY_DOCTOR_PHONE", "") ?: "",
                notes = prefs.getString("${uid}_$KEY_NOTES", "") ?: ""
            )
        } catch (_: Exception) {
            UserProfile()
        }
    }

    /**
     * Saves the given profile for the currently authenticated Firebase user.
     * Returns true if saved successfully, false if unauthenticated or on failure.
     */
    fun saveProfile(profile: UserProfile): Boolean {
        return try {
            val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: return false
            prefs.edit()
                .putString("${uid}_$KEY_FULL_NAME", profile.fullName)
                .putString("${uid}_$KEY_DOB", profile.dateOfBirth)
                .putString("${uid}_$KEY_GENDER", profile.gender)
                .putString("${uid}_$KEY_BLOOD_GROUP", profile.bloodGroup)
                .putString("${uid}_$KEY_HEIGHT", profile.heightCm)
                .putString("${uid}_$KEY_WEIGHT", profile.weightKg)
                .putString("${uid}_$KEY_ALLERGIES", profile.allergies)
                .putString("${uid}_$KEY_CONDITIONS", profile.conditions)
                .putString("${uid}_$KEY_EMERGENCY_NAME", profile.emergencyContactName)
                .putString("${uid}_$KEY_EMERGENCY_PHONE", profile.emergencyContactPhone)
                .putString("${uid}_$KEY_DOCTOR_NAME", profile.doctorName)
                .putString("${uid}_$KEY_DOCTOR_PHONE", profile.doctorPhone)
                .putString("${uid}_$KEY_NOTES", profile.notes)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks if profile sharing with caregivers is enabled for the current account.
     * Defaults to false (OFF) for all users and returns false when unauthenticated.
     */
    fun isSharingEnabled(): Boolean {
        return try {
            val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: return false
            prefs.getBoolean("${uid}_$KEY_SHARE_WITH_CAREGIVERS", false)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Saves the caregiver profile sharing preference for the current account.
     * Isolated per Firebase UID.
     */
    fun setSharingEnabled(enabled: Boolean): Boolean {
        return try {
            val uid = uidProvider()?.takeIf { it.isNotBlank() } ?: return false
            prefs.edit()
                .putBoolean("${uid}_$KEY_SHARE_WITH_CAREGIVERS", enabled)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val PREFS_NAME = "dosecircle_user_profile_prefs"

        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_DOB = "date_of_birth"
        private const val KEY_GENDER = "gender"
        private const val KEY_BLOOD_GROUP = "blood_group"
        private const val KEY_HEIGHT = "height_cm"
        private const val KEY_WEIGHT = "weight_kg"
        private const val KEY_ALLERGIES = "allergies"
        private const val KEY_CONDITIONS = "long_term_conditions"
        private const val KEY_EMERGENCY_NAME = "emergency_contact_name"
        private const val KEY_EMERGENCY_PHONE = "emergency_contact_phone"
        private const val KEY_DOCTOR_NAME = "doctor_name"
        private const val KEY_DOCTOR_PHONE = "doctor_phone"
        private const val KEY_NOTES = "notes"
        private const val KEY_SHARE_WITH_CAREGIVERS = "share_emergency_info"
    }
}
