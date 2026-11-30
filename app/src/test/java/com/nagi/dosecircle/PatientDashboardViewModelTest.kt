package com.nagi.dosecircle

import com.nagi.dosecircle.data.model.SharedProfile
import com.nagi.dosecircle.data.repository.PatientDataResult
import com.nagi.dosecircle.data.repository.PatientDoseEvent
import com.nagi.dosecircle.data.repository.PatientMedication
import com.nagi.dosecircle.data.repository.PatientUserInfo
import com.nagi.dosecircle.data.repository.PatientViewRepository
import com.nagi.dosecircle.viewmodel.PatientDashboardViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PatientDashboardViewModelTest {

    private class FakePatientViewRepository(
        var patientResult: PatientDataResult<PatientUserInfo> = PatientDataResult.Success(PatientUserInfo()),
        var medsResult: PatientDataResult<List<PatientMedication>> = PatientDataResult.Success(emptyList()),
        var dosesResult: PatientDataResult<List<PatientDoseEvent>> = PatientDataResult.Success(emptyList())
    ) : PatientViewRepository(firestore = null) {

        override fun observePatient(patientUid: String): Flow<PatientDataResult<PatientUserInfo>> =
            flowOf(patientResult)

        override fun observeMedications(patientUid: String): Flow<PatientDataResult<List<PatientMedication>>> =
            flowOf(medsResult)

        override fun observeRecentDoses(patientUid: String): Flow<PatientDataResult<List<PatientDoseEvent>>> =
            flowOf(dosesResult)
    }

    @Test
    fun testSharedProfileIsExposedInUiState() {
        val sharedProfile = SharedProfile(
            fullName = "John Doe",
            age = 45,
            bloodGroup = "O+",
            allergies = "None",
            longTermConditions = "Hypertension",
            emergencyContactName = "Jane Doe",
            emergencyContactPhone = "555-1234",
            doctorName = "Dr. Smith",
            doctorPhone = "555-9876",
            updatedAt = 123456789L
        )

        val fakeRepo = FakePatientViewRepository(
            patientResult = PatientDataResult.Success(
                PatientUserInfo(
                    displayName = "John",
                    sharedProfile = sharedProfile
                )
            )
        )

        val vm = PatientDashboardViewModel(
            patientUid = "patient_1",
            repository = fakeRepo,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined),
            sharingStarted = SharingStarted.Eagerly
        )

        val state = vm.uiState.value
        assertEquals("John", state.patientName)
        assertNotNull(state.sharedProfile)
        assertEquals("John Doe", state.sharedProfile?.fullName)
        assertEquals(45, state.sharedProfile?.age)
        assertEquals("O+", state.sharedProfile?.bloodGroup)
        assertEquals("None", state.sharedProfile?.allergies)
        assertEquals("Hypertension", state.sharedProfile?.longTermConditions)
        assertEquals("Jane Doe", state.sharedProfile?.emergencyContactName)
        assertEquals("555-1234", state.sharedProfile?.emergencyContactPhone)
        assertEquals("Dr. Smith", state.sharedProfile?.doctorName)
        assertEquals("555-9876", state.sharedProfile?.doctorPhone)
        assertFalse(state.isLoading)
        assertNull(state.accessDeniedMessage)
    }

    @Test
    fun testSharedProfileNullWhenNotShared() {
        val fakeRepo = FakePatientViewRepository(
            patientResult = PatientDataResult.Success(
                PatientUserInfo(
                    displayName = "Bob",
                    sharedProfile = null
                )
            )
        )

        val vm = PatientDashboardViewModel(
            patientUid = "patient_2",
            repository = fakeRepo,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined),
            sharingStarted = SharingStarted.Eagerly
        )

        val state = vm.uiState.value
        assertEquals("Bob", state.patientName)
        assertNull(state.sharedProfile)
        assertFalse(state.isLoading)
        assertNull(state.accessDeniedMessage)
    }

    @Test
    fun testAccessDeniedMessageHandled() {
        val fakeRepo = FakePatientViewRepository(
            patientResult = PatientDataResult.AccessDenied("Caregiver link removed")
        )

        val vm = PatientDashboardViewModel(
            patientUid = "patient_3",
            repository = fakeRepo,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined),
            sharingStarted = SharingStarted.Eagerly
        )

        val state = vm.uiState.value
        assertEquals("Caregiver link removed", state.accessDeniedMessage)
        assertFalse(state.isLoading)
    }
}

