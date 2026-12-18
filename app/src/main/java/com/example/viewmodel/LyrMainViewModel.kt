package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ThemePreferences
import com.example.data.LyrRepository
import com.example.model.ActivityLog
import com.example.model.AgentTask
import com.example.model.AiConfig
import com.example.model.AppNotification
import com.example.model.ApplicationStatus
import com.example.model.Branch
import com.example.model.CustomerDocument
import com.example.model.CustomerInquiry
import com.example.model.FinancingApplication
import com.example.model.PaymentAccount
import com.example.model.Product
import com.example.model.TransactionRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.auth.RegistrationDraft
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LyrMainViewModel(
    private val repository: LyrRepository,
    private val currentUserId: String,
    private val themePreferences: ThemePreferences,
) : ViewModel() {

    private companion object {
        const val TAG = "LyrMainVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Admin-only workspace preview role (null = use user's actual role)
    private val _previewRole = MutableStateFlow<UserRole?>(null)
    val previewRole: StateFlow<UserRole?> = _previewRole.asStateFlow()

    val darkModeOverride: StateFlow<Boolean?> = themePreferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val products: StateFlow<UiState<List<Product>>> =
        repository.observeProducts().toUiStateFlow("products")

    val branches: StateFlow<UiState<List<Branch>>> =
        repository.observeBranches().toUiStateFlow("branches")

    val aiConfig: StateFlow<UiState<AiConfig>> =
        repository.observeAiConfig().toUiStateFlow("AI config")

    val myApplications: StateFlow<UiState<List<FinancingApplication>>> =
        repository.observeMyApplications(currentUserId).toUiStateFlow("my applications")

    val myDocuments: StateFlow<UiState<List<CustomerDocument>>> =
        repository.observeMyDocuments(currentUserId).toUiStateFlow("my documents")

    val myPayments: StateFlow<UiState<List<PaymentAccount>>> =
        repository.observeMyPayments(currentUserId).toUiStateFlow("my payments")

    val myTransactions: StateFlow<UiState<List<TransactionRecord>>> =
        repository.observeMyTransactions(currentUserId).toUiStateFlow("my transactions")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val myInquiries: StateFlow<UiState<List<CustomerInquiry>>> =
        repository.observeMyInquiries(currentUserId).toUiStateFlow("inquiries")

    val myTasks: StateFlow<UiState<List<AgentTask>>> =
        repository.observeMyTasks(currentUserId).toUiStateFlow("tasks")

    // Role-gated streams: only subscribe when the user's verified role authorizes them
    val staffApplications: StateFlow<UiState<List<FinancingApplication>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            when (profile?.parsedRole) {
                UserRole.ADMIN -> repository.observeAllApplications()
                UserRole.EMPLOYEE -> repository.observeEmployeeApplications(currentUserId)
                UserRole.AGENT -> repository.observeAgentApplications(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiStateFlow("staff applications")

    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            if (profile?.parsedRole == UserRole.ADMIN) {
                repository.observeAllUsers()
            } else {
                flowOf(emptyList())
            }
        }.toUiStateFlow("users")

    val staffPayments: StateFlow<UiState<List<PaymentAccount>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            when (profile?.parsedRole) {
                UserRole.ADMIN -> repository.observeAllPayments()
                UserRole.EMPLOYEE -> repository.observeEmployeePayments(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiStateFlow("staff payments")

    val staffTransactions: StateFlow<UiState<List<TransactionRecord>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            when (profile?.parsedRole) {
                UserRole.ADMIN -> repository.observeAllTransactions()
                UserRole.EMPLOYEE -> repository.observeEmployeeTransactions(currentUserId)
                UserRole.AGENT -> repository.observeAgentTransactions(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiStateFlow("staff transactions")

    val staffInquiries: StateFlow<UiState<List<CustomerInquiry>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            when (profile?.parsedRole) {
                UserRole.ADMIN -> repository.observeAllInquiries()
                UserRole.EMPLOYEE -> repository.observeEmployeeInquiries(currentUserId)
                else -> flowOf(emptyList())
            }
        }.toUiStateFlow("staff inquiries")

    val activityLogs: StateFlow<UiState<List<ActivityLog>>> =
        userProfile.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            if (profile != null) {
                repository.observeActivityLogs(
                    userId = currentUserId,
                    isAdmin = profile.parsedRole == UserRole.ADMIN
                )
            } else {
                flowOf(emptyList())
            }
        }.toUiStateFlow("activity logs")

    private var hasInitializedSession = false

    fun initializeSession(
        firebaseUser: FirebaseUser,
        registrationDraft: RegistrationDraft? = null,
    ) {
        if (hasInitializedSession) return
        hasInitializedSession = true
        viewModelScope.launch {
            repository.ensureUserProfile(
                firebaseUser = firebaseUser,
                fullNameOverride = registrationDraft?.fullName,
                mobileNumber = registrationDraft?.mobileNumber.orEmpty(),
                username = registrationDraft?.username.orEmpty(),
                address = registrationDraft?.address.orEmpty(),
                termsAccepted = registrationDraft?.termsAccepted ?: true,
            )
            repository.seedCatalogIfAdmin(firebaseUser)
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setPreviewRole(role: UserRole?) {
        val current = (userProfile.value as? UiState.Success)?.data?.parsedRole
        if (current == UserRole.ADMIN) {
            _previewRole.value = role
        }
    }

    fun setDarkMode(dark: Boolean?) {
        viewModelScope.launch {
            themePreferences.setDarkMode(dark)
        }
    }

    fun updateProfile(
        fullName: String,
        mobileNumber: String,
        username: String,
        address: String,
        birthDate: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateOwnProfile(fullName, mobileNumber, username, address, birthDate)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Profile updated successfully."
                onDone()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    fun submitApplication(
        applicantName: String,
        applicantEmail: String,
        applicantPhone: String,
        applicantAddress: String,
        applicantBirthDate: String,
        product: Product,
        purchaseOption: String,
        downPaymentPhp: Double,
        monthlyAmortizationPhp: Double,
        termMonths: Int,
        documentChecklist: List<String>,
        uploadedDocs: List<Pair<String, String>>,
        onSuccess: (FinancingApplication) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitApplication(
                applicantName = applicantName,
                applicantEmail = applicantEmail,
                applicantPhone = applicantPhone,
                applicantAddress = applicantAddress,
                applicantBirthDate = applicantBirthDate,
                product = product,
                purchaseOption = purchaseOption,
                downPaymentPhp = downPaymentPhp,
                monthlyAmortizationPhp = monthlyAmortizationPhp,
                termMonths = termMonths,
                documentChecklist = documentChecklist,
                uploadedDocs = uploadedDocs,
            )
            _isBusy.value = false
            res.onSuccess { app ->
                onSuccess(app)
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Application submission failed."
            }
        }
    }

    fun cancelApplication(applicationId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelOwnApplication(applicationId)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Application cancelled."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not cancel application."
            }
        }
    }

    fun updateApplicationStatus(
        application: FinancingApplication,
        newStatus: ApplicationStatus,
        remarks: String,
        actorRole: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateApplicationByStaff(application, newStatus, remarks, actorRole)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Application updated to ${newStatus.label}."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update application."
            }
        }
    }

    fun updateAgentNotes(applicationId: String, remarks: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateAgentRemarks(applicationId, remarks)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Follow-up remarks saved."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not save remarks."
            }
        }
    }

    fun recordPayment(payment: PaymentAccount, amountPhp: Double, method: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.recordPayment(payment, amountPhp, method)
            _isBusy.value = false
            res.onSuccess { receipt ->
                _actionMessage.value = "Payment recorded. Official Receipt: $receipt"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Payment recording failed."
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun submitInquiry(customerName: String, subject: String, message: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitInquiry(customerName, subject, message)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Inquiry submitted to LYR branch support."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to send inquiry."
            }
        }
    }

    fun replyToInquiry(inquiryId: String, reply: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.replyToInquiry(inquiryId, reply, status)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Reply sent to customer."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to reply."
            }
        }
    }

    fun createTask(role: String, title: String, relatedRef: String, dueDateLabel: String) {
        viewModelScope.launch {
            val res = repository.createTask(role, title, relatedRef, dueDateLabel)
            res.onSuccess {
                _actionMessage.value = "Task added."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not add task."
            }
        }
    }

    fun toggleTask(task: AgentTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task)
        }
    }

    fun updateUserRole(targetUid: String, role: UserRole, branchId: String, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUserRoleAndStatus(targetUid, role, branchId, active)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Updated user access to ${role.displayName}."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Role update failed."
            }
        }
    }

    fun saveProduct(product: Product) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveProduct(product)
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = "Product '${product.name}' saved."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save product."
            }
        }
    }

    fun updateStock(productId: String, stock: Long) {
        viewModelScope.launch {
            val res = repository.updateProductStock(productId, stock)
            res.onSuccess {
                _actionMessage.value = "Stock updated to $stock."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update stock."
            }
        }
    }

    fun saveBranch(branch: Branch) {
        viewModelScope.launch {
            val res = repository.saveBranch(branch)
            res.onSuccess {
                _actionMessage.value = "Branch '${branch.name}' saved."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save branch."
            }
        }
    }

    fun updateAiConfig(enabled: Boolean, dailyLimit: Long) {
        viewModelScope.launch {
            val res = repository.updateAiConfig(enabled, dailyLimit)
            res.onSuccess {
                _actionMessage.value = "AI Assistant settings updated."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update AI settings."
            }
        }
    }
}
