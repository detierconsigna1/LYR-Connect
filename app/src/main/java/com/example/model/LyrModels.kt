package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val displayName: String) {
    CUSTOMER("Customer"),
    AGENT("Agent"),
    EMPLOYEE("Employee"),
    ADMIN("Administrator");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class ProductCategory(val label: String) {
    ELECTRONICS("Electronics"),
    APPLIANCES("Appliances"),
    MOBILE_PHONES("Mobile Phones"),
    FURNITURE("Furniture"),
    OTHER_PRODUCTS("Other Products");

    companion object {
        fun fromRaw(raw: String?): ProductCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: OTHER_PRODUCTS
    }
}

enum class ApplicationStatus(val label: String) {
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    ADDITIONAL_REQUIREMENTS_NEEDED("Additional Requirements Needed"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == REJECTED || this == CANCELLED

    companion object {
        fun fromRaw(raw: String?): ApplicationStatus =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: SUBMITTED
    }
}

enum class DocumentVerificationStatus(val label: String) {
    PENDING("Pending"),
    VERIFIED("Verified"),
    INCOMPLETE("Incomplete");

    companion object {
        fun fromRaw(raw: String?): DocumentVerificationStatus =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val username: String = "",
    val address: String = "",
    val birthDate: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val branchId: String = "",
    val active: Boolean = true,
    val termsAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val name: String = "",
    val city: String = "",
    val address: String = "",
    val phone: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = ProductCategory.ELECTRONICS.label,
    val description: String = "",
    val pricePhp: Double = 0.0,
    val stockCount: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val financingEligible: Boolean = true,
    val minDownPaymentPercent: Long = 20L,
    val maxTermMonths: Long = 24L,
    val imageKey: String = "electronics",
    val branchId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isLowStock: Boolean get() = stockCount in 1..lowStockThreshold
    val isOutOfStock: Boolean get() = stockCount <= 0L
}

@Keep
@IgnoreExtraProperties
data class FinancingApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referenceNumber: String = "",
    val applicantName: String = "",
    val applicantEmail: String = "",
    val applicantPhone: String = "",
    val applicantAddress: String = "",
    val applicantBirthDate: String = "",
    val productId: String = "",
    val productName: String = "",
    val productPricePhp: Double = 0.0,
    val purchaseOption: String = "",
    val downPaymentPhp: Double = 0.0,
    val monthlyAmortizationPhp: Double = 0.0,
    val termMonths: Long = 0L,
    val documentChecklist: List<String> = emptyList(),
    val uploadedDocCount: Long = 0L,
    val status: String = ApplicationStatus.SUBMITTED.label,
    val latestRemarks: String = "",
    val assignedAgentId: String = "",
    val assignedEmployeeId: String = "",
    val branchId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: ApplicationStatus get() = ApplicationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class CustomerDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val docType: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val previewUri: String = "",
    val verificationStatus: String = DocumentVerificationStatus.PENDING.label,
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val referenceNumber: String = "",
    val productName: String = "",
    val totalAmountPhp: Double = 0.0,
    val paidAmountPhp: Double = 0.0,
    val remainingBalancePhp: Double = 0.0,
    val nextPaymentDate: String = "",
    val paymentScheduleLabel: String = "",
    val status: String = "Active",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val paymentId: String = "",
    val productName: String = "",
    val amountPhp: Double = 0.0,
    val paymentMethod: String = "Cash",
    val receiptNumber: String = "",
    val processedByUid: String = "",
    val agentId: String = "",
    val branchId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "Application",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomerInquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val subject: String = "",
    val message: String = "",
    val status: String = "Open",
    val assignedEmployeeId: String = "",
    val reply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AgentTask(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val assignedRole: String = "AGENT",
    val title: String = "",
    val relatedRef: String = "",
    val dueDateLabel: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiConfig(
    @DocumentId val id: String = "",
    val assistantEnabled: Boolean = true,
    val primaryModel: String = "gemini-4-hydrogen",
    val fallbackModel: String = "gemini-3.5-flash-lite",
    val dailyRequestLimit: Long = 100L,
    val totalRequests: Long = 0L,
    val errorCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun formatPhp(amount: Double): String {
    val format = NumberFormat.getNumberInstance(Locale("en", "PH")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "₱${format.format(amount)}"
}

fun calculateFinancingTerms(
    pricePhp: Double,
    downPaymentPercent: Long,
    termMonths: Int
): Pair<Double, Double> {
    if (termMonths <= 0) return 0.0 to 0.0
    val downPayment = pricePhp * (downPaymentPercent / 100.0)
    val principal = (pricePhp - downPayment).coerceAtLeast(0.0)
    val monthlyAddOnRate = 0.015 // 1.5% monthly add-on rate
    val totalFinanced = principal * (1.0 + monthlyAddOnRate * termMonths)
    val monthly = totalFinanced / termMonths
    return downPayment to monthly
}
