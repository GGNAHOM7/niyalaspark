package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdminPaymentSummary
import com.example.data.AiState
import com.example.data.PaymentTransaction
import com.example.data.formatEtb
import com.example.data.formatPaymentDate
import com.example.ui.components.AiErrorCard
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint

@Composable
fun AdminPaymentsScreen(
    isAuthorizedAdmin: Boolean,
    isBackendConnected: Boolean,
    summaryState: AiState<AdminPaymentSummary>,
    onRefresh: () -> Unit,
    onReviewTransaction: (txId: String, action: String, reason: String) -> Unit
) {
    var reviewTarget by remember { mutableStateOf<PaymentTransaction?>(null) }
    var reviewReason by remember { mutableStateOf("") }
    var reviewAction by remember { mutableStateOf("ADD_REVIEW_NOTE") }

    LaunchedEffect(isAuthorizedAdmin, isBackendConnected) {
        if (isAuthorizedAdmin && isBackendConnected) {
            onRefresh()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 920.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PageHeader(
                    eyebrow = "Admin Only",
                    title = "Payo Payment Management",
                    subtitle = "Server-verified overview of ETB transactions, active Premium members, and auditable review logs."
                )
            }

            if (!isAuthorizedAdmin) {
                item {
                    SparkCard(accentBorder = MaterialTheme.colorScheme.error) {
                        Text("Access Denied", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        Text(
                            "This area is restricted to verified NIYALA Group administrators.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else if (!isBackendConnected) {
                item {
                    SparkCard(accentBorder = EmberAccent) {
                        Text("Backend Not Connected", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Deploy payo-backend/ with ADMIN_EMAILS and PAYO_API_KEY configured, then set PAYO_BACKEND_BASE_URL in app/build.gradle.kts to load live payment analytics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                item {
                    OutlinedButton(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh Metrics")
                    }
                }

                when (summaryState) {
                    is AiState.Idle, is AiState.Loading -> {
                        item {
                            SparkCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    Text("Loading verified payment analytics…")
                                }
                            }
                        }
                    }
                    is AiState.Error -> {
                        item { AiErrorCard(summaryState.message, onRetry = onRefresh) }
                    }
                    is AiState.Success -> {
                        val s = summaryState.data
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AdminKpiCard("Approved", "${s.approvedCount}", SuccessMint, Modifier.weight(1f))
                                AdminKpiCard("Pending", "${s.pendingCount}", EmberAccent, Modifier.weight(1f))
                                AdminKpiCard("Rejected", "${s.rejectedCount}", MaterialTheme.colorScheme.error, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AdminKpiCard("Verified ETB", formatEtb(s.totalVerifiedEtb), SuccessMint, Modifier.weight(1f))
                                AdminKpiCard("Active PRO", "${s.activePremiumUsers}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                AdminKpiCard("Expiring 7d", "${s.expiringSoonUsers}", EmberAccent, Modifier.weight(1f))
                            }
                        }

                        item {
                            Text(
                                "Recent Transactions (${s.transactions.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        items(s.transactions, key = { it.displayRef }) { tx ->
                            SparkCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.displayRef, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            tx.userEmail.ifBlank { tx.userId },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusTag(tx.status)
                                }
                                Spacer(Modifier.height(6.dp))
                                SummaryRow("Amount", formatEtb(tx.amount))
                                SummaryRow("Payo Order", tx.payoOrderId ?: "—")
                                SummaryRow("Created", formatPaymentDate(tx.createdAtMs))
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = {
                                    reviewTarget = tx
                                    reviewReason = ""
                                    reviewAction = "ADD_REVIEW_NOTE"
                                }) {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Review / Audit Note")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    reviewTarget?.let { tx ->
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = { Text("Auditable Review (${tx.displayRef})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Manual unverified approvals are disabled. Record a note, reject, or mark expired with a mandatory audit reason.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ADD_REVIEW_NOTE" to "Note", "MARK_REJECTED" to "Reject", "MARK_EXPIRED" to "Expire").forEach { (id, label) ->
                            OutlinedButton(onClick = { reviewAction = id }) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reviewReason,
                        onValueChange = { if (it.length <= 400) reviewReason = it },
                        label = { Text("Audit reason (min 5 chars)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reviewReason.trim().length >= 5,
                    onClick = {
                        onReviewTransaction(tx.displayRef, reviewAction, reviewReason.trim())
                        reviewTarget = null
                    }
                ) {
                    Text("Save Audit Entry")
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    SparkCard(modifier = modifier, accentBorder = accent.copy(alpha = 0.45f)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
    }
}
