package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.data.LyrRepository
import com.example.model.AiConfig
import com.example.model.Product
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.admin.AdminShell
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.RegistrationDraft
import com.example.ui.customer.CustomerShell
import com.example.ui.customer.DigitalApplicationWizard
import com.example.ui.staff.AgentShell
import com.example.ui.staff.EmployeeShell
import com.example.ui.theme.LyrConnectTheme
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.LyrMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch Intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
            val darkOverride by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = null)
            val isDark = darkOverride ?: androidx.compose.foundation.isSystemInDarkTheme()

            LyrConnectTheme(darkTheme = isDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppContent(themePreferences = themePrefs)
                }
            }
        }
    }
}

@Composable
fun AppContent(
    themePreferences: ThemePreferences,
    auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var pendingDraft by remember { mutableStateOf<RegistrationDraft?>(null) }
    val user = currentUser

    if (user == null) {
        AuthScreen(
            onAuthSuccess = { signedInUser, draft ->
                if (draft != null) pendingDraft = draft
                signedInUser?.let { /* AuthStateListener transitions to authenticated content */ }
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedRoot(
                firebaseUser = user,
                registrationDraft = pendingDraft,
                onClearDraft = { pendingDraft = null },
                themePreferences = themePreferences,
            )
        }
    }
}

@Composable
private fun AuthenticatedRoot(
    firebaseUser: FirebaseUser,
    registrationDraft: RegistrationDraft?,
    onClearDraft: () -> Unit,
    themePreferences: ThemePreferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUserId = firebaseUser.uid

    val mainViewModel: LyrMainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                LyrMainViewModel(LyrRepository(db), currentUserId, themePreferences)
            }
        }
    )

    val aiViewModel: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                AiAssistantViewModel(LyrRepository(db))
            }
        }
    )

    LaunchedEffect(currentUserId, registrationDraft) {
        if (registrationDraft != null) {
            val db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
            LyrRepository(db).ensureUserProfile(
                firebaseUser = firebaseUser,
                fullNameOverride = registrationDraft.fullName,
                mobileNumber = registrationDraft.mobileNumber,
                username = registrationDraft.username,
                address = registrationDraft.address,
                termsAccepted = registrationDraft.termsAccepted,
            )
            onClearDraft()
        }
        mainViewModel.initializeSession(firebaseUser)
    }

    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val productsState by mainViewModel.products.collectAsStateWithLifecycle()
    val branchesState by mainViewModel.branches.collectAsStateWithLifecycle()
    val myAppsState by mainViewModel.myApplications.collectAsStateWithLifecycle()
    val myPaymentsState by mainViewModel.myPayments.collectAsStateWithLifecycle()
    val myTxState by mainViewModel.myTransactions.collectAsStateWithLifecycle()
    val notificationsState by mainViewModel.notifications.collectAsStateWithLifecycle()
    val myInquiriesState by mainViewModel.myInquiries.collectAsStateWithLifecycle()
    val myTasksState by mainViewModel.myTasks.collectAsStateWithLifecycle()
    val staffAppsState by mainViewModel.staffApplications.collectAsStateWithLifecycle()
    val staffPaymentsState by mainViewModel.staffPayments.collectAsStateWithLifecycle()
    val staffTxState by mainViewModel.staffTransactions.collectAsStateWithLifecycle()
    val staffInquiriesState by mainViewModel.staffInquiries.collectAsStateWithLifecycle()
    val allUsersState by mainViewModel.allUsers.collectAsStateWithLifecycle()
    val activityLogsState by mainViewModel.activityLogs.collectAsStateWithLifecycle()
    val aiConfigState by mainViewModel.aiConfig.collectAsStateWithLifecycle()
    val darkModeOverride by mainViewModel.darkModeOverride.collectAsStateWithLifecycle()
    val previewRole by mainViewModel.previewRole.collectAsStateWithLifecycle()
    val actionMessage by mainViewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by mainViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearMessage()
        }
    }

    var showAiScreen by remember { mutableStateOf(false) }
    var wizardRequest by remember { mutableStateOf<Pair<Product, Boolean>?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val products = (productsState as? UiState.Success)?.data ?: LyrRepository.sampleProducts()
    val branches = (branchesState as? UiState.Success)?.data ?: LyrRepository.sampleBranches()
    val myApps = (myAppsState as? UiState.Success)?.data.orEmpty()
    val myPayments = (myPaymentsState as? UiState.Success)?.data.orEmpty()
    val myTx = (myTxState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val myInquiries = (myInquiriesState as? UiState.Success)?.data.orEmpty()
    val myTasks = (myTasksState as? UiState.Success)?.data.orEmpty()
    val staffApps = (staffAppsState as? UiState.Success)?.data.orEmpty()
    val staffPayments = (staffPaymentsState as? UiState.Success)?.data.orEmpty()
    val staffTx = (staffTxState as? UiState.Success)?.data.orEmpty()
    val staffInquiries = (staffInquiriesState as? UiState.Success)?.data.orEmpty()
    val allUsers = (allUsersState as? UiState.Success)?.data.orEmpty()
    val activityLogs = (activityLogsState as? UiState.Success)?.data.orEmpty()
    val aiConfig = (aiConfigState as? UiState.Success)?.data ?: AiConfig()

    val handleSignOut: () -> Unit = {
        signOut(credentialManager, scope)
    }

    if (profileState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val effectiveRole = if (profile?.parsedRole == UserRole.ADMIN && previewRole != null) {
        previewRole!!
    } else {
        profile?.parsedRole ?: UserRole.CUSTOMER
    }

    val adminReturnBanner: (@Composable () -> Unit)? =
        if (profile?.parsedRole == UserRole.ADMIN && previewRole != null && previewRole != UserRole.ADMIN) {
            {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Admin Preview: ${previewRole!!.displayName} Mode",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        TextButton(onClick = { mainViewModel.setPreviewRole(null) }) {
                            Text("Return to Admin")
                        }
                    }
                }
            }
        } else null

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            when {
                showAiScreen -> {
                    BackHandler { showAiScreen = false }
                    AiAssistantScreen(
                        aiViewModel = aiViewModel,
                        profile = profile,
                        products = products,
                        applications = myApps,
                        payments = myPayments,
                        aiConfig = aiConfig,
                        onBack = { showAiScreen = false },
                    )
                }

                wizardRequest != null -> {
                    val (prod, initialFin) = wizardRequest!!
                    DigitalApplicationWizard(
                        product = prod,
                        initialFinancing = initialFin,
                        profile = profile,
                        isBusy = isBusy,
                        onSubmit = { name, email, phone, addr, bdate, option, dp, mo, term, checklist, docs, onDone ->
                            mainViewModel.submitApplication(
                                applicantName = name,
                                applicantEmail = email,
                                applicantPhone = phone,
                                applicantAddress = addr,
                                applicantBirthDate = bdate,
                                product = prod,
                                purchaseOption = option,
                                downPaymentPhp = dp,
                                monthlyAmortizationPhp = mo,
                                termMonths = term,
                                documentChecklist = checklist,
                                uploadedDocs = docs,
                                onSuccess = onDone,
                            )
                        },
                        onClose = { wizardRequest = null },
                    )
                }

                effectiveRole == UserRole.ADMIN -> {
                    AdminShell(
                        profile = profile,
                        users = allUsers,
                        products = products,
                        branches = branches,
                        applications = staffApps,
                        transactions = staffTx,
                        activityLogs = activityLogs,
                        aiConfig = aiConfig,
                        isWideScreen = isWideScreen,
                        darkModeOverride = darkModeOverride,
                        onToggleTheme = mainViewModel::setDarkMode,
                        onSwitchWorkspacePreview = { target ->
                            mainViewModel.setPreviewRole(if (target == UserRole.ADMIN) null else target)
                        },
                        onOpenAiAssistant = { showAiScreen = true },
                        onUpdateUserRole = mainViewModel::updateUserRole,
                        onSaveProduct = mainViewModel::saveProduct,
                        onSaveBranch = mainViewModel::saveBranch,
                        onUpdateApplicationStatus = { app, st, remarks ->
                            mainViewModel.updateApplicationStatus(app, st, remarks, "ADMIN")
                        },
                        onUpdateAiConfig = mainViewModel::updateAiConfig,
                        onSignOut = handleSignOut,
                    )
                }

                effectiveRole == UserRole.EMPLOYEE -> {
                    EmployeeShell(
                        profile = profile,
                        applications = staffApps,
                        products = products,
                        payments = staffPayments,
                        transactions = staffTx,
                        inquiries = staffInquiries,
                        tasks = myTasks,
                        activityLogs = activityLogs,
                        isWideScreen = isWideScreen,
                        onUpdateApplication = { app, st, remarks ->
                            mainViewModel.updateApplicationStatus(app, st, remarks, "EMPLOYEE")
                        },
                        onRecordPayment = mainViewModel::recordPayment,
                        onUpdateStock = mainViewModel::updateStock,
                        onReplyInquiry = mainViewModel::replyToInquiry,
                        onCreateTask = mainViewModel::createTask,
                        onToggleTask = mainViewModel::toggleTask,
                        onSignOut = handleSignOut,
                        adminReturnBanner = adminReturnBanner,
                    )
                }

                effectiveRole == UserRole.AGENT -> {
                    AgentShell(
                        profile = profile,
                        assignedApplications = staffApps,
                        products = products,
                        transactions = staffTx,
                        tasks = myTasks,
                        isWideScreen = isWideScreen,
                        onSaveRemarks = mainViewModel::updateAgentNotes,
                        onCreateTask = mainViewModel::createTask,
                        onToggleTask = mainViewModel::toggleTask,
                        onSignOut = handleSignOut,
                        adminReturnBanner = adminReturnBanner,
                    )
                }

                else -> {
                    CustomerShell(
                        profile = profile,
                        products = products,
                        applications = myApps,
                        payments = myPayments,
                        transactions = myTx,
                        notifications = notifications,
                        inquiries = myInquiries,
                        isWideScreen = isWideScreen,
                        darkModeOverride = darkModeOverride,
                        onToggleTheme = mainViewModel::setDarkMode,
                        onOpenAiAssistant = { showAiScreen = true },
                        onOpenWizard = { prod, fin -> wizardRequest = prod to fin },
                        onCancelApplication = mainViewModel::cancelApplication,
                        onMarkNotificationRead = mainViewModel::markNotificationRead,
                        onSubmitInquiry = mainViewModel::submitInquiry,
                        onUpdateProfile = mainViewModel::updateProfile,
                        onSignOut = handleSignOut,
                        adminReturnBanner = adminReturnBanner,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }
}
