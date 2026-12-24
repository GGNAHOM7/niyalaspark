package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class PayoPaymentConfig(
    val provider: String = "PAYO",
    val planId: String = "premium_monthly",
    val planName: String = "NIYALA SPARK Premium (Monthly)",
    val amountEtb: Double = 250.0,
    val currency: String = "ETB",
    val durationDays: Int = 30,
    val displayPriceUsdInfoOnly: String? = "2.50",
    val payoConfigured: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val billingNotice: String =
        "Payo uses Ethiopian bank transfers with receipt verification. Premium is never billed automatically; renew with a new payment link before expiration."
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val transactionId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val planId: String = "premium_monthly",
    val planName: String = "NIYALA SPARK Premium (Monthly)",
    val amount: Double = 250.0,
    val currency: String = "ETB",
    val durationDays: Long = 30L,
    val provider: String = "PAYO",
    val status: String = "PENDING",
    val payoOrderId: String? = null,
    val checkoutUrl: String? = null,
    val adminNote: String? = null,
    val failureReason: String? = null,
    val demoOnly: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val approvedAtMs: Long? = null,
    val expiresAtMs: Long? = null
) {
    val displayRef: String
        get() = transactionId.ifBlank { id }
}

@Keep
@IgnoreExtraProperties
data class MembershipEntitlement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tier: String = "FREE",
    val status: String = "NONE",
    val planId: String = "premium_monthly",
    val provider: String = "PAYO",
    val lastApprovedTransactionId: String? = null,
    val lastPayoOrderId: String? = null,
    val activatedAtMs: Long? = null,
    val renewedAtMs: Long? = null,
    val expiresAtMs: Long? = null,
    val updatedAtMs: Long = 0L
) {
    fun isActivePremium(nowMs: Long = System.currentTimeMillis()): Boolean =
        tier == "PREMIUM" && status == "ACTIVE" && (expiresAtMs ?: 0L) > nowMs

    fun isExpiringSoon(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAtMs ?: return false
        val remaining = exp - nowMs
        return isActivePremium(nowMs) && remaining in 1..(7L * 24L * 60L * 60L * 1000L)
    }
}

data class PaymentStatusResponse(
    val transaction: PaymentTransaction,
    val paymentApproved: Boolean = false,
    val premiumVerified: Boolean = false,
    val entitlement: MembershipEntitlement? = null
)

data class AdminPaymentSummary(
    val approvedCount: Int = 0,
    val pendingCount: Int = 0,
    val rejectedCount: Int = 0,
    val expiredCount: Int = 0,
    val totalVerifiedEtb: Double = 0.0,
    val activePremiumUsers: Int = 0,
    val expiringSoonUsers: Int = 0,
    val transactions: List<PaymentTransaction> = emptyList()
)

fun formatPaymentDate(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US).format(Date(epochMs))
}

fun formatEtb(amount: Double): String =
    String.format(Locale.US, "%.2f ETB", amount).replace(".00 ETB", " ETB")
