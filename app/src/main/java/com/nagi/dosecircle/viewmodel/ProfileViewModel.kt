package com.nagi.dosecircle.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.auth.FirebaseAuth
import com.nagi.dosecircle.DoseCircleApp
import com.nagi.dosecircle.data.model.UserProfile
import com.nagi.dosecircle.data.repository.ProfileRepository
import com.nagi.dosecircle.data.repository.ProfileShareRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ProfileUiState(
    val fullName: String = "",
    val dateOfBirth: String = "",
    val age: Int? = null,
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
    val notes: String = "",
    val isSharingEnabled: Boolean = false,

    val heightError: String? = null,
    val weightError: String? = null,
    val emergencyPhoneError: String? = null,
    val doctorPhoneError: String? = null,
    val dobError: String? = null,

    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
)

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val profileShareRepository: ProfileShareRepository? = null,
    private val firebaseDisplayNameProvider: () -> String? = {
        try {
            FirebaseAuth.getInstance().currentUser?.displayName
        } catch (_: Exception) {
            null
        }
    }
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(isLoading = true))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    /**
     * Loads the saved profile from [ProfileRepository].
     * Pre-fills full name from the Firebase user's display name ONLY when the saved
     * profile full name is empty. Does NOT overwrite an existing saved name.
     */
    fun loadProfile() {
        val saved = profileRepository.getProfile()
        val isSharing = profileRepository.isSharingEnabled()
        val firebaseDisplayName = firebaseDisplayNameProvider()?.trim().orEmpty()
        val initialName = if (saved.fullName.isNotBlank()) {
            saved.fullName
        } else {
            firebaseDisplayName
        }

        val calculatedAge = calculateAge(saved.dateOfBirth)

        _uiState.update {
            it.copy(
                fullName = initialName,
                dateOfBirth = saved.dateOfBirth,
                age = calculatedAge,
                gender = saved.gender,
                bloodGroup = saved.bloodGroup,
                heightCm = saved.heightCm,
                weightKg = saved.weightKg,
                allergies = saved.allergies,
                conditions = saved.conditions,
                emergencyContactName = saved.emergencyContactName,
                emergencyContactPhone = saved.emergencyContactPhone,
                doctorName = saved.doctorName,
                doctorPhone = saved.doctorPhone,
                notes = saved.notes,
                isSharingEnabled = isSharing,
                dobError = null,
                heightError = null,
                weightError = null,
                emergencyPhoneError = null,
                doctorPhoneError = null,
                isLoading = false,
                isSaving = false,
                saveSuccess = false,
                errorMessage = null
            )
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value) }
    }

    fun onDateOfBirthChange(value: String) {
        val calculatedAge = calculateAge(value)
        _uiState.update {
            it.copy(
                dateOfBirth = value,
                age = calculatedAge,
                dobError = validateDateOfBirth(value)
            )
        }
    }

    fun onGenderChange(value: String) {
        _uiState.update { it.copy(gender = value) }
    }

    fun onBloodGroupChange(value: String) {
        _uiState.update { it.copy(bloodGroup = value) }
    }

    fun onHeightChange(value: String) {
        _uiState.update {
            it.copy(
                heightCm = value,
                heightError = validateHeight(value)
            )
        }
    }

    fun onWeightChange(value: String) {
        _uiState.update {
            it.copy(
                weightKg = value,
                weightError = validateWeight(value)
            )
        }
    }

    fun onAllergiesChange(value: String) {
        _uiState.update { it.copy(allergies = value) }
    }

    fun onConditionsChange(value: String) {
        _uiState.update { it.copy(conditions = value) }
    }

    fun onEmergencyContactNameChange(value: String) {
        _uiState.update { it.copy(emergencyContactName = value) }
    }

    fun onEmergencyContactPhoneChange(value: String) {
        _uiState.update {
            it.copy(
                emergencyContactPhone = value,
                emergencyPhoneError = validatePhone(value)
            )
        }
    }

    fun onDoctorNameChange(value: String) {
        _uiState.update { it.copy(doctorName = value) }
    }

    fun onDoctorPhoneChange(value: String) {
        _uiState.update {
            it.copy(
                doctorPhone = value,
                doctorPhoneError = validatePhone(value)
            )
        }
    }

    fun onNotesChange(value: String) {
        _uiState.update { it.copy(notes = value) }
    }

    fun dismissSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }

    /**
     * Toggles caregiver profile sharing ON or OFF.
     * When ON: immediately publishes the current saved profile to Firestore.
     * When OFF: immediately deletes the `sharedProfile` field from Firestore.
     */
    fun onSharingToggle(enabled: Boolean) {
        profileRepository.setSharingEnabled(enabled)
        _uiState.update { it.copy(isSharingEnabled = enabled) }
        if (enabled) {
            val saved = profileRepository.getProfile()
            val currentAge = calculateAge(saved.dateOfBirth)
            profileShareRepository?.publishSharedProfile(saved, currentAge)
        } else {
            profileShareRepository?.deleteSharedProfile()
        }
    }

    /**
     * Validates and saves the profile.
     * Prevents accidental repeated saves while an operation is already in progress.
     * Does not save invalid values.
     */
    fun saveProfile(): Boolean {
        if (_uiState.value.isSaving) return false

        val current = _uiState.value
        val dobErr = validateDateOfBirth(current.dateOfBirth)
        val heightErr = validateHeight(current.heightCm)
        val weightErr = validateWeight(current.weightKg)
        val emergencyPhoneErr = validatePhone(current.emergencyContactPhone)
        val doctorPhoneErr = validatePhone(current.doctorPhone)

        val hasErrors = dobErr != null || heightErr != null || weightErr != null ||
                emergencyPhoneErr != null || doctorPhoneErr != null

        if (hasErrors) {
            _uiState.update {
                it.copy(
                    dobError = dobErr,
                    heightError = heightErr,
                    weightError = weightErr,
                    emergencyPhoneError = emergencyPhoneErr,
                    doctorPhoneError = doctorPhoneErr
                )
            }
            return false
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        val profile = UserProfile(
            fullName = current.fullName.trim(),
            dateOfBirth = current.dateOfBirth.trim(),
            gender = current.gender.trim(),
            bloodGroup = current.bloodGroup.trim(),
            heightCm = current.heightCm.trim(),
            weightKg = current.weightKg.trim(),
            allergies = current.allergies.trim(),
            conditions = current.conditions.trim(),
            emergencyContactName = current.emergencyContactName.trim(),
            emergencyContactPhone = current.emergencyContactPhone.trim(),
            doctorName = current.doctorName.trim(),
            doctorPhone = current.doctorPhone.trim(),
            notes = current.notes.trim()
        )

        val success = profileRepository.saveProfile(profile)
        if (success && profileRepository.isSharingEnabled()) {
            val currentAge = calculateAge(profile.dateOfBirth)
            profileShareRepository?.publishSharedProfile(profile, currentAge)
        }
        _uiState.update {
            it.copy(
                isSaving = false,
                saveSuccess = success,
                errorMessage = if (!success) "Unable to save profile" else null,
                dobError = null,
                heightError = null,
                weightError = null,
                emergencyPhoneError = null,
                doctorPhoneError = null
            )
        }
        return success
    }

    companion object {
        fun validateHeight(heightStr: String): String? {
            val trimmed = heightStr.trim()
            if (trimmed.isEmpty()) return null
            val value = trimmed.toDoubleOrNull()
            return if (value == null || value < 50.0 || value > 250.0) {
                "Height must be between 50 and 250 cm"
            } else {
                null
            }
        }

        fun validateWeight(weightStr: String): String? {
            val trimmed = weightStr.trim()
            if (trimmed.isEmpty()) return null
            val value = trimmed.toDoubleOrNull()
            return if (value == null || value < 2.0 || value > 300.0) {
                "Weight must be between 2 and 300 kg"
            } else {
                null
            }
        }

        fun validatePhone(phoneStr: String): String? {
            val trimmed = phoneStr.trim()
            if (trimmed.isEmpty()) return null
            val allowedPattern = Regex("""^\+?[0-9\s\-()]+$""")
            if (!allowedPattern.matches(trimmed)) {
                return "Phone numbers must contain 7-15 digits"
            }
            val openCount = trimmed.count { it == '(' }
            val closeCount = trimmed.count { it == ')' }
            if (openCount != closeCount || openCount > 1) {
                return "Phone numbers must contain 7-15 digits"
            }
            if (openCount == 1) {
                val openIdx = trimmed.indexOf('(')
                val closeIdx = trimmed.indexOf(')')
                if (openIdx >= closeIdx) {
                    return "Phone numbers must contain 7-15 digits"
                }
                val inside = trimmed.substring(openIdx + 1, closeIdx)
                if (inside.none { it.isDigit() }) {
                    return "Phone numbers must contain 7-15 digits"
                }
            }
            val digits = trimmed.filter { it.isDigit() }
            return if (digits.length !in 7..15) {
                "Phone numbers must contain 7-15 digits"
            } else {
                null
            }
        }

        fun validateDateOfBirth(dobStr: String, today: LocalDate = LocalDate.now()): String? {
            val trimmed = dobStr.trim()
            if (trimmed.isEmpty()) return null
            return try {
                val parsed = LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
                if (parsed.isAfter(today)) {
                    "Date of birth cannot be in the future"
                } else {
                    null
                }
            } catch (_: Exception) {
                "Invalid date format (expected YYYY-MM-DD)"
            }
        }

        fun calculateAge(dobString: String, today: LocalDate = LocalDate.now()): Int? {
            val trimmed = dobString.trim()
            if (trimmed.isEmpty()) return null
            val formatters = listOf(
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US),
                DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US),
                DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US),
                DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US),
                DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)
            )
            for (formatter in formatters) {
                try {
                    val birthDate = LocalDate.parse(trimmed, formatter)
                    if (birthDate.isAfter(today)) return null
                    return Period.between(birthDate, today).years
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
            return null
        }

        fun provideFactory(app: DoseCircleApp): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
                        return ProfileViewModel(
                            profileRepository = app.profileRepository,
                            profileShareRepository = app.profileShareRepository,
                            firebaseDisplayNameProvider = { app.authRepository.currentUser?.displayName }
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
