package com.example.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiState
import com.example.data.MembershipEntitlement
import com.example.data.PaymentTransaction
import com.example.data.PayoPaymentConfig
import com.example.data.formatEtb
import com.example.data.formatPaymentDate
import com.example.ui.components.AiErrorCard
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint

@Composable
fun PaymentCheckoutScreen(
    config: PayoPaymentConfig,
    isBackendConnected: Boolean,
    entitlement: MembershipEntitlement?,
    checkoutState: AiState<PaymentTransaction>,
    latestTransaction: PaymentTransaction?,
    isCheckingStatus: Boolean,
    statusError: String?,
    awaitingBrowserReturn: Boolean,
    onCreatePayoOrder: () -> Unit,
    onRefreshStatus: (String) -> Unit,
    onOpenedPayoBrowser: (String) -> Unit,
    onResetOrder: () -> Unit,
    onCreateDemoRecord: () -> Unit,
    onBackToDashboard: () -> Unit,
    onOpenHistory: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activeTx = (checkoutState as? AiState.Success)?.data ?: latestTransaction
    val isVerifiedActive = entitlement?.isActivePremium() == true

    fun openPayoLink(tx: PaymentTransaction?) {
        val url = tx?.checkoutUrl
        if (url.isNullOrBlank() || !url.startsWith("https://")) {
            onMessage("No valid HTTPS Payo payment link is available yet.")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivity(intent)
            onOpenedPayoBrowser(tx.displayRef)
        }.onFailure {
            onMessage("Could not open your browser for Payo checkout. Install or enable a web browser and try again.")
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PageHeader(
                    eyebrow = "Payo Checkout • ETB",
                    title = when {
                        isVerifiedActive -> "Welcome to NIYALA SPARK Premium!"
                        activeTx?.status == "PENDING" || activeTx?.status == "UNDER_REVIEW" || activeTx?.status == "INITIATING" ->
                            "Waiting for Payment Verification"
                        else -> "Pay Securely with Payo"
                    },
                    subtitle = "Pay via Ethiopian bank transfer, upload your receipt on Payo's hosted page, and unlock Premium after signed webhook verification."
                )
            }

            if (isVerifiedActive && entitlement != null) {
                item {
                    SparkCard(accentBorder = SuccessMint.copy(alpha = 0.7f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessMint)
                            Column {
                                Text(
                                    "Payment successful! Welcome to NIYALA SPARK Premium.",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "Verified active until ${formatPaymentDate(entitlement.expiresAtMs)}. Manual monthly renewal only — no automatic charges.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onBackToDashboard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Return to Dashboard")
                        }
                    }
                }
            }

            // Order Summary Card
            item {
                SparkCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(config.planName, style = MaterialTheme.typography.titleMedium)
                        TagPill(text = "ETB ONLY")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = formatEtb(config.amountEtb),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    )
                    if (!config.displayPriceUsdInfoOnly.isNullOrBlank()) {
                        Text(
                            text = "Approx. $${config.displayPriceUsdInfoOnly} USD (display only — Payo charges in ETB)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    SummaryRow("Duration", "${config.durationDays} days (manual renewal)")
                    SummaryRow("Provider", "Payo (payment.et)")
                    SummaryRow("Method", "Ethiopian bank transfer + receipt")
                    SummaryRow("Billing", "No automatic recurring charge")
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Premium activates only after Payo sends a verified, HMAC-SHA256 signed APPROVED webhook to your secure backend.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Backend Status / Order Action
            item {
                if (!isBackendConnected) {
                    SparkCard(accentBorder = EmberAccent.copy(alpha = 0.65f)) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = EmberAccent)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Payo backend setup required",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "To protect your PAYO_API_KEY, the secret key is never stored inside the Android app. Deploy the included payo-backend/ service to Cloud Run (or Node 20 host) with PAYO_API_KEY and PAYO_WEBHOOK_URL, then set PAYO_BACKEND_BASE_URL in app/build.gradle.kts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Unpaid accounts remain strictly on the FREE plan — no fake checkout or client-side Premium bypass is enabled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmberAccent
                                )
                            }
                        }
                    }
                } else {
                    when (checkoutState) {
                        is AiState.Error -> AiErrorCard(
                            message = checkoutState.message,
                            onRetry = onCreatePayoOrder
                        )
                        else -> Unit
                    }

                    if (!statusError.isNullOrBlank() && activeTx != null) {
                        Spacer(Modifier.height(6.dp))
                        AiErrorCard(
                            message = statusError,
                            onRetry = { onRefreshStatus(activeTx.displayRef) }
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    if (activeTx != null && activeTx.status.uppercase() in setOf("PENDING", "UNDER_REVIEW", "INITIATING") && !activeTx.checkoutUrl.isNullOrBlank()) {
                        EmberGradientButton(
                            text = "PAY WITH PAYO (${formatEtb(activeTx.amount)})",
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = { openPayoLink(activeTx) },
                            testTag = "open_payo_checkout_button"
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onRefreshStatus(activeTx.displayRef) },
                            enabled = !isCheckingStatus,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("refresh_payment_status_button")
                        ) {
                            if (isCheckingStatus) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (isCheckingStatus) "Checking Status..." else "Refresh Payment Status")
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                onResetOrder()
                                onCreatePayoOrder()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Create New Payment Order")
                        }
                    } else {
                        EmberGradientButton(
                            text = if (isVerifiedActive) "Renew with Payo (${formatEtb(config.amountEtb)})"
                            else "Create Payo Order (${formatEtb(config.amountEtb)})",
                            icon = Icons.Rounded.AccountBalance,
                            isLoading = checkoutState is AiState.Loading,
                            onClick = onCreatePayoOrder,
                            testTag = "create_payo_order_button"
                        )
                    }

                    if (config.demoModeEnabled) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onCreateDemoRecord,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Log Isolated Demo Record (Does Not Grant Premium)")
                        }
                    }
                }
            }

            // Latest Transaction Status Card
            if (activeTx != null) {
                item {
                    PaymentStatusCard(
                        transaction = activeTx,
                        isCheckingStatus = isCheckingStatus,
                        awaitingBrowserReturn = awaitingBrowserReturn,
                        onOpenPayoLink = { openPayoLink(activeTx) },
                        onRefreshStatus = { onRefreshStatus(activeTx.displayRef) },
                        onStartNewPayment = {
                            onResetOrder()
                            onCreatePayoOrder()
                        },
                        onReturnDashboard = onBackToDashboard,
                        showPayButton = isBackendConnected && !activeTx.checkoutUrl.isNullOrBlank(),
                        showRefreshButton = isBackendConnected && !activeTx.demoOnly && activeTx.displayRef.isNotBlank()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenHistory,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("History")
                    }
                    OutlinedButton(
                        onClick = onBackToDashboard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dashboard")
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun PaymentStatusCard(
    transaction: PaymentTransaction,
    isCheckingStatus: Boolean = false,
    awaitingBrowserReturn: Boolean = false,
    onOpenPayoLink: () -> Unit,
    onRefreshStatus: () -> Unit = {},
    onStartNewPayment: () -> Unit,
    onReturnDashboard: () -> Unit,
    showPayButton: Boolean,
    showRefreshButton: Boolean = false
) {
    val normalizedStatus = transaction.status.uppercase()
    val (headline, message, icon, tint) = when (normalizedStatus) {
        "APPROVED" -> StatusVisual(
            "Welcome to NIYALA SPARK Premium!",
            "Payment successful! Welcome to NIYALA SPARK Premium.",
            Icons.Rounded.CheckCircle,
            SuccessMint
        )
        "REJECTED" -> StatusVisual(
            "Payment Not Approved",
            "Your payment could not be approved. Please check the payment instructions or contact support (hello@payo.et).",
            Icons.Rounded.Cancel,
            MaterialTheme.colorScheme.error
        )
        "EXPIRED" -> StatusVisual(
            "Payment Link Expired",
            "This payment link has expired. You can create a new payment.",
            Icons.Rounded.Schedule,
            EmberAccent
        )
        "FAILED" -> StatusVisual(
            "Payment Interrupted",
            transaction.failureReason?.ifBlank { null }
                ?: "The payment order could not be completed. Check your connection and start a new payment.",
            Icons.Rounded.Cancel,
            MaterialTheme.colorScheme.error
        )
        "DEMO_ONLY" -> StatusVisual(
            "Isolated Demo Record",
            "This record is for local testing only and cannot activate real Premium access.",
            Icons.Rounded.HourglassTop,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> StatusVisual(
            "Waiting for Payment Verification",
            if (awaitingBrowserReturn) {
                "Welcome back! If your transfer was interrupted, reopen the Payo link or tap Refresh Status after submitting your receipt."
            } else {
                "Your payment is being verified. Premium unlocks automatically once Payo confirms it."
            },
            Icons.Rounded.HourglassTop,
            MaterialTheme.colorScheme.secondary
        )
    }

    SparkCard(accentBorder = tint.copy(alpha = 0.65f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(headline, style = MaterialTheme.typography.titleMedium, color = tint)
                Text(message, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        SummaryRow("Reference", transaction.displayRef)
        if (!transaction.payoOrderId.isNullOrBlank()) {
            SummaryRow("Payo Order", transaction.payoOrderId)
        }
        SummaryRow("Plan", transaction.planName)
        SummaryRow("Amount", "${formatEtb(transaction.amount)} (${transaction.currency})")
        SummaryRow("Date", formatPaymentDate(transaction.createdAtMs))
        SummaryRow("Status", normalizedStatus)
        if (transaction.expiresAtMs != null && normalizedStatus == "APPROVED") {
            SummaryRow("Expires", formatPaymentDate(transaction.expiresAtMs))
        }
        Spacer(Modifier.height(12.dp))
        when {
            normalizedStatus in setOf("PENDING", "UNDER_REVIEW", "INITIATING") && showPayButton -> {
                Button(
                    onClick = onOpenPayoLink,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Open Payo Payment Page")
                }
            }
            normalizedStatus in setOf("REJECTED", "EXPIRED", "FAILED") -> {
                Button(
                    onClick = onStartNewPayment,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Start New Payment")
                }
            }
            else -> {
                OutlinedButton(
                    onClick = onReturnDashboard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Return to Dashboard")
                }
            }
        }
        if (showRefreshButton && normalizedStatus != "APPROVED") {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRefreshStatus,
                enabled = !isCheckingStatus,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("status_card_refresh_button")
            ) {
                if (isCheckingStatus) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (isCheckingStatus) "Refreshing..." else "Refresh Status")
            }
        }
    }
}

private data class StatusVisual(
    val headline: String,
    val message: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: androidx.compose.ui.graphics.Color
)

@Composable
internal fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
