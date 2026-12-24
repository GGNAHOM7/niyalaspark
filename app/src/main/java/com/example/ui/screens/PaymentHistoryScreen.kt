package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentTransaction
import com.example.data.formatEtb
import com.example.data.formatPaymentDate
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint

private val HISTORY_FILTERS = listOf("All", "Pending", "Approved", "Rejected", "Expired")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentHistoryScreen(
    transactions: List<PaymentTransaction>,
    onStartPayment: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedTx by remember { mutableStateOf<PaymentTransaction?>(null) }

    val filtered = remember(transactions, selectedFilter) {
        when (selectedFilter) {
            "Pending" -> transactions.filter { it.status in listOf("PENDING", "UNDER_REVIEW", "INITIATING") }
            "Approved" -> transactions.filter { it.status == "APPROVED" }
            "Rejected" -> transactions.filter { it.status == "REJECTED" }
            "Expired" -> transactions.filter { it.status == "EXPIRED" }
            else -> transactions
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 880.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(
                    eyebrow = "Billing History",
                    title = "Payment History",
                    subtitle = "Track all your Payo ETB orders and verification statuses."
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HISTORY_FILTERS.forEach { label ->
                        FilterChip(
                            selected = selectedFilter == label,
                            onClick = { selectedFilter = label },
                            label = { Text(label) },
                            modifier = Modifier.testTag("history_filter_${label.lowercase()}")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    SparkCard {
                        Text(
                            text = if (transactions.isEmpty()) "No payment orders yet."
                            else "No transactions match the \"$selectedFilter\" filter.",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Start a Payo ETB order in Membership to unlock NIYALA SPARK Premium.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onStartPayment) {
                            Text("Go to Payo Checkout")
                        }
                    }
                }
            } else {
                items(filtered, key = { it.displayRef.ifBlank { it.hashCode().toString() } }) { tx ->
                    Surface(
                        onClick = { selectedTx = tx },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SparkCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.planName,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Ref: ${tx.displayRef}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusTag(tx.status)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatPaymentDate(tx.createdAtMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${formatEtb(tx.amount)} (${tx.currency})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    selectedTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { selectedTx = null },
            title = { Text("Transaction Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SummaryRow("Reference", tx.displayRef)
                    SummaryRow("Payo Order ID", tx.payoOrderId ?: "—")
                    SummaryRow("Plan", tx.planName)
                    SummaryRow("Amount", "${formatEtb(tx.amount)} (${tx.currency})")
                    SummaryRow("Provider", tx.provider)
                    SummaryRow("Status", tx.status)
                    SummaryRow("Created", formatPaymentDate(tx.createdAtMs))
                    SummaryRow("Approved", formatPaymentDate(tx.approvedAtMs))
                    SummaryRow("Expires", formatPaymentDate(tx.expiresAtMs))
                    if (!tx.adminNote.isNullOrBlank()) {
                        SummaryRow("Note", tx.adminNote)
                    }
                    if (tx.demoOnly) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Isolated local demo record — does not grant real Premium access.",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmberAccent
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTx = null }) { Text("Close") }
            }
        )
    }
}

@Composable
internal fun StatusTag(status: String) {
    val (bg, fg) = when (status.uppercase()) {
        "APPROVED" -> SuccessMint.copy(alpha = 0.16f) to SuccessMint
        "REJECTED", "FAILED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        "EXPIRED" -> EmberAccent.copy(alpha = 0.18f) to EmberAccent
        "DEMO_ONLY" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    }
    TagPill(text = status.uppercase(), color = bg, contentColor = fg)
}
