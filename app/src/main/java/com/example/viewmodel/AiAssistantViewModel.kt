package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LyrRepository
import com.example.model.AiConfig
import com.example.model.FinancingApplication
import com.example.model.PaymentAccount
import com.example.model.Product
import com.example.model.UserProfile
import com.example.model.formatPhp
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class AiChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
)

class AiAssistantViewModel(
    private val repository: LyrRepository,
) : ViewModel() {

    private companion object {
        const val TAG = "LyrAiVM"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val _messages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                isFromUser = false,
                text = "Hello! I am LYR AI Assistant. Ask me about LYR Connect products, financing requirements, installment options, or your application status."
            )
        )
    )
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private var sessionRequestCount = 0

    private val systemPromptText = """
        You are LYR AI Assistant for LYR Connect (a retail and financing management app for LYR Group of Companies, Philippines).
        Follow these strict rules:
        1. Be concise, polite, accurate, and easy to understand for Filipino retail and financing customers. Use Philippine Peso (₱ / PHP).
        2. Only use the verified product catalog, application records, and payment records provided in the prompt context. Never invent prices, stock numbers, or application statuses.
        3. SAFETY & PERMISSIONS: You CANNOT and MUST NOT approve or reject financing applications, modify payment records, change inventory, assign user roles, or make binding financial decisions. If asked to approve/modify anything, clearly explain that only authorized branch employees/administrators can make formal decisions.
        4. If you do not know an answer or the requested information is outside the verified context, clearly state that you do not have that information.
        5. Explain LYR Connect workflows clearly: registration uses Google Sign-In, digital financing takes 5 steps (Personal Info -> Product -> Required Documents -> Review -> Submit), and status starts as Submitted.
    """.trimIndent()

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(
        userText: String,
        profile: UserProfile?,
        products: List<Product>,
        myApplications: List<FinancingApplication>,
        myPayments: List<PaymentAccount>,
        aiConfig: AiConfig,
    ) {
        val trimmed = userText.trim()
        if (trimmed.isBlank() || _isGenerating.value) return

        if (!aiConfig.assistantEnabled) {
            _errorBanner.value = "LYR AI Assistant is currently disabled by an administrator."
            return
        }
        if (sessionRequestCount >= aiConfig.dailyRequestLimit) {
            _errorBanner.value = "Daily assistant request limit reached (${aiConfig.dailyRequestLimit}). Please try again later."
            return
        }

        _errorBanner.value = null
        val userMsg = AiChatMessage(id = "u_${System.currentTimeMillis()}", isFromUser = true, text = trimmed)
        val assistantMsgId = "a_${System.currentTimeMillis() + 1}"
        val streamingPlaceholder = AiChatMessage(
            id = assistantMsgId,
            isFromUser = false,
            text = "",
            isStreaming = true,
        )

        val historySnapshot = _messages.value
            .filter { it.id != "welcome" && !it.isError && it.text.isNotBlank() }
            .takeLast(10)
            .map { msg ->
                content(if (msg.isFromUser) "user" else "model") { text(msg.text) }
            }

        _messages.value = _messages.value + userMsg + streamingPlaceholder
        _isGenerating.value = true
        sessionRequestCount++

        val verifiedContext = buildVerifiedContext(profile, products, myApplications, myPayments)
        val augmentedPrompt = """
            [VERIFIED USER & CATALOG CONTEXT]
            $verifiedContext

            [CUSTOMER QUESTION]
            $trimmed
        """.trimIndent()

        viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(augmentedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            updateAssistantMessage(assistantMsgId, buffer.toString(), isStreaming = true)
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    updateAssistantMessage(assistantMsgId, replyText, isStreaming = false)
                    repository.recordAiTelemetry(success = true)
                } else {
                    markAssistantError(assistantMsgId, "Assistant returned an empty response. Please try again.")
                    repository.recordAiTelemetry(success = false)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Assistant request timed out", e)
                markAssistantError(assistantMsgId, "The request timed out. Please check your connection and try again.")
                repository.recordAiTelemetry(success = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Assistant generation failed", e)
                val msg = e.localizedMessage ?: "Unable to connect to LYR AI Assistant."
                markAssistantError(assistantMsgId, "AI Service Error: $msg")
                repository.recordAiTelemetry(success = false)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    private fun updateAssistantMessage(id: String, text: String, isStreaming: Boolean) {
        _messages.value = _messages.value.map { msg ->
            if (msg.id == id) msg.copy(text = text, isStreaming = isStreaming, isError = false) else msg
        }
    }

    private fun markAssistantError(id: String, errorText: String) {
        _errorBanner.value = errorText
        _messages.value = _messages.value.map { msg ->
            if (msg.id == id) msg.copy(text = errorText, isStreaming = false, isError = true) else msg
        }
    }

    fun clearConversation() {
        _errorBanner.value = null
        _messages.value = listOf(
            AiChatMessage(
                id = "welcome",
                isFromUser = false,
                text = "Conversation cleared. How can I assist you with LYR Connect today?"
            )
        )
    }

    private fun buildVerifiedContext(
        profile: UserProfile?,
        products: List<Product>,
        apps: List<FinancingApplication>,
        payments: List<PaymentAccount>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("User: ${profile?.fullName ?: "Customer"} | Role: ${profile?.parsedRole?.displayName ?: "Customer"}")
        sb.appendLine("Verified Product Catalog:")
        products.take(12).forEach { p ->
            val finInfo = if (p.financingEligible) {
                "Financing up to ${p.maxTermMonths} months, min ${p.minDownPaymentPercent}% down"
            } else {
                "Cash only"
            }
            sb.appendLine("- ${p.name} (${p.category}): ${formatPhp(p.pricePhp)}, Stock: ${p.stockCount}, $finInfo")
        }
        sb.appendLine("User Applications (${apps.size}):")
        apps.take(5).forEach { a ->
            sb.appendLine("- Ref ${a.referenceNumber}: ${a.productName} | ${a.purchaseOption} | Status: ${a.status} | Remarks: ${a.latestRemarks}")
        }
        sb.appendLine("User Payment Accounts (${payments.size}):")
        payments.take(5).forEach { pay ->
            sb.appendLine("- ${pay.productName} (${pay.referenceNumber}): Total ${formatPhp(pay.totalAmountPhp)}, Paid ${formatPhp(pay.paidAmountPhp)}, Remaining ${formatPhp(pay.remainingBalancePhp)}, Next Due: ${pay.nextPaymentDate}, Status: ${pay.status}")
        }
        return sb.toString()
    }
}
