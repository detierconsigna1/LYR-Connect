package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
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
import com.example.model.ProductCategory
import com.example.model.TransactionRecord
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class LyrRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val sessionSeedMutex = Mutex()
    private val profileEnsureMutex = Mutex()

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE & REGISTRATION ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(
        firebaseUser: FirebaseUser,
        fullNameOverride: String? = null,
        mobileNumber: String = "",
        username: String = "",
        address: String = "",
        birthDate: String = "",
        termsAccepted: Boolean = true,
    ): Result<UserProfile> = profileEnsureMutex.withLock {
        val path = "users/${firebaseUser.uid}"
        return@withLock try {
            val docRef = db.collection("users").document(firebaseUser.uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = firebaseUser.uid, userId = firebaseUser.uid)
                return@withLock Result.success(profile)
            }

            val isBootstrappedAdmin =
                firebaseUser.email.equals("detierjhon@gmail.com", ignoreCase = true) &&
                    firebaseUser.isEmailVerified

            val resolvedName = (fullNameOverride?.takeIf { it.isNotBlank() }
                ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "LYR Customer").take(100)

            val resolvedRole = if (isBootstrappedAdmin) UserRole.ADMIN.name else UserRole.CUSTOMER.name

            val payload = mapOf<String, Any?>(
                "userId" to firebaseUser.uid,
                "fullName" to resolvedName,
                "email" to (firebaseUser.email ?: "${firebaseUser.uid}@lyrconnect.ph"),
                "mobileNumber" to mobileNumber.take(30),
                "username" to username.take(50),
                "address" to address.take(250),
                "birthDate" to birthDate.take(20),
                "role" to resolvedRole,
                "branchId" to "branch_davao",
                "active" to true,
                "termsAccepted" to termsAccepted,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null && (it !is String || it.isNotEmpty() || it == resolvedName) }

            // Ensure required string keys are present even if empty optional ones were filtered
            val finalPayload = payload.toMutableMap().apply {
                put("userId", firebaseUser.uid)
                put("fullName", resolvedName)
                put("email", firebaseUser.email ?: "${firebaseUser.uid}@lyrconnect.ph")
                put("role", resolvedRole)
                put("active", true)
                put("termsAccepted", termsAccepted)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(finalPayload).await()

            // Welcome notification for new user
            createNotification(
                targetUserId = firebaseUser.uid,
                title = "Welcome to LYR Connect",
                message = "Your ${UserRole.fromRaw(resolvedRole).displayName} account is active. Browse products or ask LYR AI Assistant anytime.",
                category = "Announcement",
            )

            val created = docRef.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(
                id = firebaseUser.uid,
                userId = firebaseUser.uid,
                fullName = resolvedName,
                email = firebaseUser.email.orEmpty(),
                role = resolvedRole,
                active = true,
                termsAccepted = termsAccepted,
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(
        fullName: String,
        mobileNumber: String,
        username: String,
        address: String,
        birthDate: String,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            require(fullName.trim().length in 2..100) { "Full name must be 2 to 100 characters." }
            path = "users/$uid"
            val updates = mapOf(
                "fullName" to fullName.trim(),
                "mobileNumber" to mobileNumber.trim().take(30),
                "username" to username.trim().take(50),
                "address" to address.trim().take(250),
                "birthDate" to birthDate.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, "users", uid)
        )
    }

    suspend fun updateUserRoleAndStatus(
        targetUserId: String,
        newRole: UserRole,
        branchId: String,
        active: Boolean,
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val actorUid = requireUserId()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "role" to newRole.name,
                    "branchId" to branchId.take(128),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logActivity(
                actorUid = actorUid,
                actorRole = UserRole.ADMIN.name,
                action = "Updated User Role",
                targetType = "user",
                targetId = targetUserId,
                details = "Assigned role ${newRole.name} (active=$active)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BRANCHES & PRODUCTS ---

    fun observeBranches(): Flow<List<Branch>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("branches")
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    list.ifEmpty { sampleBranches() }
                }
                .logFirestoreErrors(OperationType.LIST, "branches", uid)
        )
    }

    fun observeProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (list.isEmpty()) sampleProducts() else list.sortedBy { it.name }
                }
                .logFirestoreErrors(OperationType.LIST, "products", uid)
        )
    }

    suspend fun saveProduct(product: Product): Result<Unit> {
        val docId = product.id.ifBlank { "prod_${System.currentTimeMillis()}" }
        val path = "products/$docId"
        return try {
            val actorUid = requireUserId()
            require(product.name.trim().length in 2..120) { "Product name must be 2–120 characters." }
            require(product.description.trim().length in 5..1000) { "Description must be at least 5 characters." }
            require(product.pricePhp > 0) { "Price must be positive." }
            require(product.stockCount >= 0) { "Stock cannot be negative." }

            val docRef = db.collection("products").document(docId)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "name" to product.name.trim(),
                        "category" to product.category,
                        "description" to product.description.trim(),
                        "pricePhp" to product.pricePhp,
                        "stockCount" to product.stockCount,
                        "lowStockThreshold" to product.lowStockThreshold,
                        "financingEligible" to product.financingEligible,
                        "minDownPaymentPercent" to product.minDownPaymentPercent,
                        "maxTermMonths" to product.maxTermMonths,
                        "imageKey" to product.imageKey,
                        "branchId" to product.branchId.ifBlank { "branch_davao" },
                        "active" to product.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "name" to product.name.trim(),
                        "category" to product.category,
                        "description" to product.description.trim(),
                        "pricePhp" to product.pricePhp,
                        "stockCount" to product.stockCount,
                        "lowStockThreshold" to product.lowStockThreshold,
                        "financingEligible" to product.financingEligible,
                        "minDownPaymentPercent" to product.minDownPaymentPercent,
                        "maxTermMonths" to product.maxTermMonths,
                        "imageKey" to product.imageKey,
                        "branchId" to product.branchId.ifBlank { "branch_davao" },
                        "active" to product.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            logActivity(
                actorUid = actorUid,
                actorRole = "ADMIN",
                action = if (exists) "Updated Product" else "Created Product",
                targetType = "product",
                targetId = docId,
                details = "${product.name} (${product.category})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductStock(productId: String, newStock: Long): Result<Unit> {
        val path = "products/$productId"
        return try {
            val actorUid = requireUserId()
            require(newStock >= 0L) { "Stock cannot be negative." }
            db.collection("products").document(productId).update(
                mapOf(
                    "stockCount" to newStock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logActivity(
                actorUid = actorUid,
                actorRole = "STAFF",
                action = "Updated Stock",
                targetType = "product",
                targetId = productId,
                details = "Stock adjusted to $newStock units"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBranch(branch: Branch): Result<Unit> {
        val docId = branch.id.ifBlank { "branch_${System.currentTimeMillis()}" }
        val path = "branches/$docId"
        return try {
            val actorUid = requireUserId()
            require(branch.name.trim().length in 2..100) { "Branch name is required." }
            val docRef = db.collection("branches").document(docId)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "name" to branch.name.trim(),
                        "city" to branch.city.trim(),
                        "address" to branch.address.trim(),
                        "phone" to branch.phone.trim(),
                        "active" to branch.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "name" to branch.name.trim(),
                        "city" to branch.city.trim(),
                        "address" to branch.address.trim(),
                        "phone" to branch.phone.trim(),
                        "active" to branch.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            logActivity(
                actorUid = actorUid,
                actorRole = "ADMIN",
                action = if (exists) "Updated Branch" else "Created Branch",
                targetType = "branch",
                targetId = docId,
                details = "${branch.name} (${branch.city})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCatalogIfAdmin(user: FirebaseUser) {
        val isAdmin = user.email.equals("detierjhon@gmail.com", ignoreCase = true) && user.isEmailVerified
        if (!isAdmin) return
        sessionSeedMutex.withLock {
            var currentPath = "branches"
            try {
                val existingBranches = db.collection("branches").limit(1).get().await()
                if (existingBranches.isEmpty) {
                    sampleBranches().forEach { branch ->
                        currentPath = "branches/${branch.id}"
                        val branchRef = db.collection("branches").document(branch.id)
                        if (!branchRef.get().await().exists()) {
                            branchRef.set(
                                mapOf(
                                    "name" to branch.name,
                                    "city" to branch.city,
                                    "address" to branch.address,
                                    "phone" to branch.phone,
                                    "active" to true,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                    }
                }

                currentPath = "products"
                val existingProducts = db.collection("products").limit(1).get().await()
                if (existingProducts.isEmpty) {
                    sampleProducts().forEach { product ->
                        currentPath = "products/${product.id}"
                        val productRef = db.collection("products").document(product.id)
                        if (!productRef.get().await().exists()) {
                            productRef.set(
                                mapOf(
                                    "name" to product.name,
                                    "category" to product.category,
                                    "description" to product.description,
                                    "pricePhp" to product.pricePhp,
                                    "stockCount" to product.stockCount,
                                    "lowStockThreshold" to product.lowStockThreshold,
                                    "financingEligible" to product.financingEligible,
                                    "minDownPaymentPercent" to product.minDownPaymentPercent,
                                    "maxTermMonths" to product.maxTermMonths,
                                    "imageKey" to product.imageKey,
                                    "branchId" to product.branchId,
                                    "active" to true,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                    }
                }

                currentPath = "app_config/ai_assistant"
                val aiConfigRef = db.collection("app_config").document("ai_assistant")
                if (!aiConfigRef.get().await().exists()) {
                    aiConfigRef.set(
                        mapOf(
                            "assistantEnabled" to true,
                            "primaryModel" to "gemini-4-hydrogen",
                            "fallbackModel" to "gemini-3.5-flash-lite",
                            "dailyRequestLimit" to 100L,
                            "totalRequests" to 0L,
                            "errorCount" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, currentPath)
            }
        }
    }

    // --- APPLICATIONS & DOCUMENTS ---

    fun observeMyApplications(userId: String): Flow<List<FinancingApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("applications")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancingApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "applications", uid)
        )
    }

    fun observeAgentApplications(agentId: String): Flow<List<FinancingApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("applications")
                .whereEqualTo("assignedAgentId", agentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancingApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "applications", uid)
        )
    }

    fun observeEmployeeApplications(employeeId: String): Flow<List<FinancingApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("applications")
                .whereEqualTo("assignedEmployeeId", employeeId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancingApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "applications", uid)
        )
    }

    fun observeAllApplications(): Flow<List<FinancingApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("applications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancingApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "applications", uid)
        )
    }

    suspend fun submitApplication(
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
        uploadedDocs: List<Pair<String, String>>, // Pair(docType, fileName to previewUri encoded or simple)
    ): Result<FinancingApplication> {
        val appRef = db.collection("applications").document()
        val path = appRef.path
        return try {
            val uid = requireUserId()
            require(applicantName.trim().length in 2..100) { "Full name must be at least 2 characters." }
            require(applicantPhone.trim().length >= 5) { "Valid mobile number is required." }
            require(applicantAddress.trim().length >= 5) { "Complete address is required." }

            val refNum = "LYR-${2026}-${Random.nextInt(1000, 9999)}"
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "referenceNumber" to refNum,
                "applicantName" to applicantName.trim().take(100),
                "applicantEmail" to applicantEmail.trim().take(150),
                "applicantPhone" to applicantPhone.trim().take(30),
                "applicantAddress" to applicantAddress.trim().take(250),
                "applicantBirthDate" to applicantBirthDate.trim().take(20).ifBlank { null },
                "productId" to product.id.ifBlank { "prod_custom" },
                "productName" to product.name.take(120),
                "productPricePhp" to product.pricePhp,
                "purchaseOption" to purchaseOption.take(60),
                "downPaymentPhp" to downPaymentPhp,
                "monthlyAmortizationPhp" to monthlyAmortizationPhp,
                "termMonths" to termMonths,
                "documentChecklist" to documentChecklist.take(10),
                "uploadedDocCount" to uploadedDocs.size,
                "status" to ApplicationStatus.SUBMITTED.label,
                "latestRemarks" to "Application submitted and queued for branch verification.",
                "assignedAgentId" to "",
                "assignedEmployeeId" to "",
                "branchId" to product.branchId.ifBlank { "branch_davao" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            appRef.set(payload).await()

            uploadedDocs.forEach { (docType, fileInfo) ->
                val parts = fileInfo.split("|", limit = 2)
                val fileName = parts.getOrElse(0) { "document.jpg" }
                val previewUri = parts.getOrElse(1) { "" }
                addCustomerDocument(
                    applicationId = appRef.id,
                    docType = docType,
                    fileName = fileName,
                    previewUri = previewUri,
                )
            }

            createNotification(
                targetUserId = uid,
                title = "Application Submitted ($refNum)",
                message = "Your application for ${product.name} ($purchaseOption) has been received.",
                category = "Application",
            )

            logActivity(
                actorUid = uid,
                actorRole = "CUSTOMER",
                action = "Submitted Application",
                targetType = "application",
                targetId = appRef.id,
                details = "$refNum - ${product.name}"
            )

            val saved = FinancingApplication(
                id = appRef.id,
                userId = uid,
                referenceNumber = refNum,
                applicantName = applicantName.trim(),
                applicantEmail = applicantEmail.trim(),
                applicantPhone = applicantPhone.trim(),
                applicantAddress = applicantAddress.trim(),
                applicantBirthDate = applicantBirthDate.trim(),
                productId = product.id,
                productName = product.name,
                productPricePhp = product.pricePhp,
                purchaseOption = purchaseOption,
                downPaymentPhp = downPaymentPhp,
                monthlyAmortizationPhp = monthlyAmortizationPhp,
                termMonths = termMonths.toLong(),
                documentChecklist = documentChecklist,
                uploadedDocCount = uploadedDocs.size.toLong(),
                status = ApplicationStatus.SUBMITTED.label,
                latestRemarks = "Application submitted and queued for branch verification.",
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomerDocument(
        applicationId: String,
        docType: String,
        fileName: String,
        previewUri: String,
    ): Result<Unit> {
        var path = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("documents").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "applicationId" to applicationId,
                "docType" to docType.take(80),
                "fileName" to fileName.take(160),
                "mimeType" to "image/*",
                "previewUri" to previewUri.take(500).ifBlank { null },
                "verificationStatus" to "Pending",
                "remarks" to "Uploaded by customer",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyDocuments(userId: String): Flow<List<CustomerDocument>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("documents")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomerDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/documents", uid)
        )
    }

    suspend fun cancelOwnApplication(applicationId: String): Result<Unit> {
        val path = "applications/$applicationId"
        return try {
            requireUserId()
            db.collection("applications").document(applicationId).update(
                mapOf(
                    "status" to ApplicationStatus.CANCELLED.label,
                    "latestRemarks" to "Cancelled by customer.",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateApplicationByStaff(
        application: FinancingApplication,
        newStatus: ApplicationStatus,
        remarks: String,
        actorRole: String,
    ): Result<Unit> {
        val path = "applications/${application.id}"
        return try {
            val actorUid = requireUserId()
            val cleanRemarks = remarks.trim().ifBlank { "Status updated to ${newStatus.label}" }.take(500)
            db.collection("applications").document(application.id).update(
                mapOf(
                    "status" to newStatus.label,
                    "latestRemarks" to cleanRemarks,
                    "assignedEmployeeId" to application.assignedEmployeeId.ifBlank { actorUid },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // If approved, automatically create an active PaymentAccount using deterministic ID
            if (newStatus == ApplicationStatus.APPROVED) {
                val payRef = db.collection("payments").document("pay_${application.id}")
                if (!payRef.get().await().exists()) {
                    payRef.set(
                        mapOf(
                            "userId" to application.userId,
                            "applicationId" to application.id,
                            "referenceNumber" to application.referenceNumber,
                            "productName" to application.productName,
                            "totalAmountPhp" to application.productPricePhp,
                            "paidAmountPhp" to application.downPaymentPhp,
                            "remainingBalancePhp" to (application.productPricePhp - application.downPaymentPhp).coerceAtLeast(0.0),
                            "nextPaymentDate" to "15th of next month",
                            "paymentScheduleLabel" to application.purchaseOption,
                            "status" to if (application.productPricePhp <= application.downPaymentPhp) "Paid" else "Active",
                            "recordedByUid" to actorUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            createNotification(
                targetUserId = application.userId,
                title = "Application ${newStatus.label} (${application.referenceNumber})",
                message = cleanRemarks,
                category = "Application",
            )

            logActivity(
                actorUid = actorUid,
                actorRole = actorRole,
                action = "Application -> ${newStatus.label}",
                targetType = "application",
                targetId = application.id,
                details = "${application.referenceNumber}: $cleanRemarks"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAgentRemarks(applicationId: String, remarks: String): Result<Unit> {
        val path = "applications/$applicationId"
        return try {
            val actorUid = requireUserId()
            db.collection("applications").document(applicationId).update(
                mapOf(
                    "latestRemarks" to remarks.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logActivity(
                actorUid = actorUid,
                actorRole = "AGENT",
                action = "Agent Follow-up Note",
                targetType = "application",
                targetId = applicationId,
                details = remarks.trim().take(200)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PAYMENTS & TRANSACTIONS ---

    fun observeMyPayments(userId: String): Flow<List<PaymentAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("payments")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt }
                }
                .logFirestoreErrors(OperationType.LIST, "payments", uid)
        )
    }

    fun observeEmployeePayments(employeeId: String): Flow<List<PaymentAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("payments")
                .whereEqualTo("recordedByUid", employeeId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt }
                }
                .logFirestoreErrors(OperationType.LIST, "payments", uid)
        )
    }

    fun observeAllPayments(): Flow<List<PaymentAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt }
                }
                .logFirestoreErrors(OperationType.LIST, "payments", uid)
        )
    }

    suspend fun recordPayment(
        payment: PaymentAccount,
        amountPhp: Double,
        paymentMethod: String,
    ): Result<String> {
        val path = "payments/${payment.id}"
        return try {
            val actorUid = requireUserId()
            require(amountPhp > 0.0) { "Payment amount must be greater than zero." }
            val newPaid = payment.paidAmountPhp + amountPhp
            val newBalance = (payment.totalAmountPhp - newPaid).coerceAtLeast(0.0)
            val newStatus = if (newBalance <= 0.01) "Paid" else "Active"
            val receiptNumber = "OR-${System.currentTimeMillis().toString().takeLast(6)}"

            db.collection("payments").document(payment.id).update(
                mapOf(
                    "paidAmountPhp" to newPaid,
                    "remainingBalancePhp" to newBalance,
                    "status" to newStatus,
                    "recordedByUid" to actorUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val txRef = db.collection("transactions").document()
            txRef.set(
                mapOf(
                    "userId" to payment.userId,
                    "applicationId" to payment.applicationId,
                    "paymentId" to payment.id,
                    "productName" to payment.productName,
                    "amountPhp" to amountPhp,
                    "paymentMethod" to paymentMethod.take(40),
                    "receiptNumber" to receiptNumber,
                    "processedByUid" to actorUid,
                    "agentId" to "",
                    "branchId" to "branch_davao",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            createNotification(
                targetUserId = payment.userId,
                title = "Payment Recorded ($receiptNumber)",
                message = "Payment of ₱${"%,.2f".format(amountPhp)} via $paymentMethod recorded for ${payment.productName}.",
                category = "Payment",
            )

            logActivity(
                actorUid = actorUid,
                actorRole = "STAFF",
                action = "Recorded Payment",
                targetType = "payment",
                targetId = payment.id,
                details = "$receiptNumber - ₱${"%,.2f".format(amountPhp)} ($paymentMethod)"
            )
            Result.success(receiptNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyTransactions(userId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "transactions", uid)
        )
    }

    fun observeAgentTransactions(agentId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .whereEqualTo("agentId", agentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "transactions", uid)
        )
    }

    fun observeEmployeeTransactions(employeeId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .whereEqualTo("processedByUid", employeeId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "transactions", uid)
        )
    }

    fun observeAllTransactions(): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "transactions", uid)
        )
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/notifications", uid)
        )
    }

    suspend fun createNotification(
        targetUserId: String,
        title: String,
        message: String,
        category: String = "Application",
    ): Result<Unit> {
        val path = "users/$targetUserId/notifications"
        return try {
            val docRef = db.collection("users").document(targetUserId).collection("notifications").document()
            docRef.set(
                mapOf(
                    "userId" to targetUserId,
                    "title" to title.take(120),
                    "message" to message.take(400),
                    "category" to category,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(userId).collection("notifications")
                .document(notificationId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- INQUIRIES, TASKS, LOGS, AI CONFIG ---

    fun observeMyInquiries(userId: String): Flow<List<CustomerInquiry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("customer_inquiries")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomerInquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "customer_inquiries", uid)
        )
    }

    fun observeEmployeeInquiries(employeeId: String): Flow<List<CustomerInquiry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("customer_inquiries")
                .whereEqualTo("assignedEmployeeId", employeeId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomerInquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "customer_inquiries", uid)
        )
    }

    fun observeAllInquiries(): Flow<List<CustomerInquiry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("customer_inquiries")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomerInquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .logFirestoreErrors(OperationType.LIST, "customer_inquiries", uid)
        )
    }

    suspend fun submitInquiry(customerName: String, subject: String, message: String): Result<Unit> {
        val ref = db.collection("customer_inquiries").document()
        return try {
            val uid = requireUserId()
            require(subject.trim().length >= 2) { "Subject is required." }
            require(message.trim().length >= 2) { "Message is required." }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "customerName" to customerName.trim().take(100),
                    "subject" to subject.trim().take(120),
                    "message" to message.trim().take(600),
                    "status" to "Open",
                    "assignedEmployeeId" to "",
                    "reply" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun replyToInquiry(inquiryId: String, replyText: String, status: String): Result<Unit> {
        val path = "customer_inquiries/$inquiryId"
        return try {
            val actorUid = requireUserId()
            db.collection("customer_inquiries").document(inquiryId).update(
                mapOf(
                    "reply" to replyText.trim().take(600),
                    "status" to status,
                    "assignedEmployeeId" to actorUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyTasks(ownerId: String): Flow<List<AgentTask>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("agent_tasks")
                .whereEqualTo("ownerUid", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AgentTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.completed }
                }
                .logFirestoreErrors(OperationType.LIST, "agent_tasks", uid)
        )
    }

    suspend fun createTask(role: String, title: String, relatedRef: String, dueDateLabel: String): Result<Unit> {
        val ref = db.collection("agent_tasks").document()
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Task title is required." }
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "assignedRole" to role,
                    "title" to title.trim().take(150),
                    "relatedRef" to relatedRef.trim().take(60),
                    "dueDateLabel" to dueDateLabel.trim().take(40),
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(task: AgentTask): Result<Unit> {
        val path = "agent_tasks/${task.id}"
        return try {
            requireUserId()
            db.collection("agent_tasks").document(task.id).update(
                mapOf(
                    "completed" to !task.completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeActivityLogs(userId: String, isAdmin: Boolean): Flow<List<ActivityLog>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("activity_logs")
        } else {
            db.collection("activity_logs").whereEqualTo("actorUid", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                        .take(50)
                }
                .logFirestoreErrors(OperationType.LIST, "activity_logs", uid)
        )
    }

    suspend fun logActivity(
        actorUid: String,
        actorRole: String,
        action: String,
        targetType: String,
        targetId: String,
        details: String,
    ) {
        try {
            db.collection("activity_logs").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorRole" to actorRole.take(30),
                    "action" to action.take(100),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128).ifBlank { "system" },
                    "details" to details.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "activity_logs")
        }
    }

    fun observeAiConfig(): Flow<AiConfig> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("app_config").document("ai_assistant")
                .snapshots()
                .map { snap ->
                    snap.toObject(AiConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AiConfig(id = "ai_assistant")
                }
                .logFirestoreErrors(OperationType.GET, "app_config/ai_assistant", uid)
        )
    }

    suspend fun updateAiConfig(enabled: Boolean, dailyLimit: Long): Result<Unit> {
        val path = "app_config/ai_assistant"
        return try {
            requireUserId()
            val docRef = db.collection("app_config").document("ai_assistant")
            val limit = dailyLimit.coerceIn(1L, 100000L)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "assistantEnabled" to enabled,
                        "dailyRequestLimit" to limit,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "assistantEnabled" to enabled,
                        "primaryModel" to "gemini-4-hydrogen",
                        "fallbackModel" to "gemini-3.5-flash-lite",
                        "dailyRequestLimit" to limit,
                        "totalRequests" to 0L,
                        "errorCount" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAiTelemetry(success: Boolean) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val docRef = db.collection("app_config").document("ai_assistant")
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "totalRequests" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!success) {
                    updates["errorCount"] = FieldValue.increment(1L)
                }
                docRef.update(updates).await()
            }
            logActivity(
                actorUid = uid,
                actorRole = "AI_USER",
                action = if (success) "LYR AI Query" else "LYR AI Error",
                targetType = "ai_assistant",
                targetId = "ai_assistant",
                details = if (success) "Completed assistant response" else "Assistant invocation failed",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "app_config/ai_assistant")
        }
    }

    companion object {
        fun sampleBranches(): List<Branch> = listOf(
            Branch(
                id = "branch_davao",
                name = "LYR Davao Flagship Hub",
                city = "Davao City",
                address = "J.P. Laurel Ave, Bajada, Davao City",
                phone = "(082) 224-8100",
                active = true,
            ),
            Branch(
                id = "branch_tagum",
                name = "LYR Tagum Retail & Financing",
                city = "Tagum City",
                address = "National Highway, Magugpo Poblacion, Tagum City",
                phone = "(084) 655-4210",
                active = true,
            ),
            Branch(
                id = "branch_gensan",
                name = "LYR General Santos Branch",
                city = "General Santos",
                address = "Santiago Blvd, General Santos City",
                phone = "(083) 552-3390",
                active = true,
            ),
        )

        fun sampleProducts(): List<Product> = listOf(
            Product(
                id = "prod_oled_tv_55",
                name = "VisionPro 55\" 4K OLED Smart TV & Soundbar",
                category = ProductCategory.ELECTRONICS.label,
                description = "Ultra-slim 4K HDR OLED display with Dolby Atmos wireless soundbar, built-in streaming OS, and 2-year LYR warranty.",
                pricePhp = 48990.0,
                stockCount = 14L,
                lowStockThreshold = 4L,
                financingEligible = true,
                minDownPaymentPercent = 20L,
                maxTermMonths = 24L,
                imageKey = "electronics",
                branchId = "branch_davao",
                active = true,
            ),
            Product(
                id = "prod_inverter_ref",
                name = "ArcticSmart 18 cu.ft. Inverter Side-by-Side Fridge",
                category = ProductCategory.APPLIANCES.label,
                description = "Energy-saving twin-inverter cooling compressor, digital door temperature panel, and antimicrobial fresh crisper.",
                pricePhp = 36500.0,
                stockCount = 9L,
                lowStockThreshold = 3L,
                financingEligible = true,
                minDownPaymentPercent = 15L,
                maxTermMonths = 24L,
                imageKey = "appliances",
                branchId = "branch_davao",
                active = true,
            ),
            Product(
                id = "prod_titanium_phone",
                name = "AetherPhone 16 Pro Titanium 256GB",
                category = ProductCategory.MOBILE_PHONES.label,
                description = "Flagship 6.3-inch LTPO OLED smartphone with triple pro camera array, 5G connectivity, and all-day battery.",
                pricePhp = 54990.0,
                stockCount = 3L,
                lowStockThreshold = 5L,
                financingEligible = true,
                minDownPaymentPercent = 25L,
                maxTermMonths = 18L,
                imageKey = "mobile",
                branchId = "branch_tagum",
                active = true,
            ),
            Product(
                id = "prod_washer_dryer",
                name = "EcoWash 9kg Front-Load Washer & Dryer Combo",
                category = ProductCategory.APPLIANCES.label,
                description = "Direct-drive quiet spin motor with steam hygiene cycle and smart load balancing for modern Filipino homes.",
                pricePhp = 29800.0,
                stockCount = 7L,
                lowStockThreshold = 3L,
                financingEligible = true,
                minDownPaymentPercent = 15L,
                maxTermMonths = 12L,
                imageKey = "appliances",
                branchId = "branch_gensan",
                active = true,
            ),
            Product(
                id = "prod_nordic_sofa",
                name = "ManilaLuxe 5-Seater Modular Linen Sofa",
                category = ProductCategory.FURNITURE.label,
                description = "Kiln-dried hardwood frame with stain-resistant woven linen cushions and solid oak legs.",
                pricePhp = 24500.0,
                stockCount = 4L,
                lowStockThreshold = 4L,
                financingEligible = true,
                minDownPaymentPercent = 20L,
                maxTermMonths = 12L,
                imageKey = "furniture",
                branchId = "branch_davao",
                active = true,
            ),
            Product(
                id = "prod_solar_power",
                name = "VoltSafe 1500W Portable Power Station",
                category = ProductCategory.OTHER_PRODUCTS.label,
                description = "LiFePO4 backup power station with pure sine-wave AC outlets and fast solar recharge for home & business continuity.",
                pricePhp = 18900.0,
                stockCount = 18L,
                lowStockThreshold = 5L,
                financingEligible = false,
                minDownPaymentPercent = 0L,
                maxTermMonths = 0L,
                imageKey = "other",
                branchId = "branch_davao",
                active = true,
            ),
        )
    }
}
