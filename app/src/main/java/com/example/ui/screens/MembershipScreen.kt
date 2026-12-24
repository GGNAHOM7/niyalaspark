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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MembershipEntitlement
import com.example.data.PayoPaymentConfig
import com.example.data.SparkLimits
import com.example.data.UserProfile
import com.example.data.formatEtb
import com.example.data.formatPaymentDate
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.components.ThemeStudioSelector
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.VioletPrimary

@Composable
fun MembershipScreen(
    profile: UserProfile?,
    entitlement: MembershipEntitlement?,
    payoConfig: PayoPaymentConfig,
    onSelectTheme: (String) -> Unit,
    onStartCheckout: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val isPremium = entitlement?.isActivePremium() == true
    val isExpiringSoon = entitlement?.isExpiringSoon() == true
    val currentTheme = profile?.themeMode ?: "DARK"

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
                    eyebrow = "Unlock Your Creativity",
                    title = "Choose Your Premium Plan",
                    subtitle = "Upgrade securely with Payo (Ethiopian bank transfer + receipt verification). Premium activates only after verified webhook confirmation."
                )
            }

            if (isPremium && entitlement != null) {
                item {
                    SparkCard(accentBorder = if (isExpiringSoon) EmberAccent else SuccessMint) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                if (isExpiringSoon) Icons.Rounded.Schedule else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isExpiringSoon) EmberAccent else SuccessMint
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isExpiringSoon) "Premium expiring soon" else "NIYALA SPARK Premium Active",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Verified active until ${formatPaymentDate(entitlement.expiresAtMs)}. Renew manually with Payo to extend 30 more days.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        EmberGradientButton(
                            text = "Renew Monthly Plan (${formatEtb(payoConfig.amountEtb)})",
                            icon = Icons.Rounded.AccountBalance,
                            onClick = onStartCheckout,
                            testTag = "renew_premium_payo_button"
                        )
                    }
                }
            }

            // FREE Plan
            item {
                SparkCard(
                    accentBorder = if (!isPremium) VioletPrimary else MaterialTheme.colorScheme.outlineVariant
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("FREE", style = MaterialTheme.typography.headlineSmall)
                        if (!isPremium) {
                            TagPill(
                                text = "CURRENT PLAN",
                                color = SuccessMint.copy(alpha = 0.16f),
                                contentColor = SuccessMint
                            )
                        }
                    }
                    Text(
                        "0 ETB / month",
                        style = MaterialTheme.typography.headlineLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                    )
                    Text(
                        "Core creative tools for students and beginner builders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    PlanFeatureItem("Basic Idea Machine (${SparkLimits.FREE_DAILY_AI_LIMIT} AI sparks/day)")
                    PlanFeatureItem("Basic What If? invention generator")
                    PlanFeatureItem("Daily Spark challenges & achievements")
                    PlanFeatureItem("Personal Idea Lab with search & filters")
                    PlanFeatureItem("Deep Navy & Clean Light themes")
                }
            }

            // PREMIUM Plan (Payo ETB Checkout)
            item {
                SparkCard(
                    accentBorder = if (isPremium) SuccessMint else EmberAccent.copy(alpha = 0.8f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = EmberAccent)
                            Text("PREMIUM", style = MaterialTheme.typography.headlineSmall)
                        }
                        TagPill(
                            text = if (isPremium) "VERIFIED PRO" else "PAYO • ETB",
                            color = if (isPremium) SuccessMint.copy(alpha = 0.18f) else EmberAccent.copy(alpha = 0.18f),
                            contentColor = if (isPremium) SuccessMint else EmberAccent
                        )
                    }
                    Text(
                        "${formatEtb(payoConfig.amountEtb)} / ${payoConfig.durationDays} days",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (!payoConfig.displayPriceUsdInfoOnly.isNullOrBlank()) {
                        Text(
                            "Approx. $${payoConfig.displayPriceUsdInfoOnly} USD (info only — checkout is ETB via Payo)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PlanFeatureItem("Higher AI limit (${SparkLimits.PREMIUM_PREVIEW_DAILY_AI_LIMIT} AI sparks/day)")
                    PlanFeatureItem("Idea Machine modes: Deep Dive, Moonshot & Low-Budget Hustle")
                    PlanFeatureItem("What If? twist styles: Engineering, Sci-Fi & Eco-Friendly")
                    PlanFeatureItem("Spark Creator depths: Startup Pitch, Weekend Sprint & Science Fair")
                    PlanFeatureItem("Exclusive themes: Obsidian Gold & Aurora Ember")
                    PlanFeatureItem("Ad-free distraction-free workspace & PRO badge")
                    Spacer(Modifier.height(14.dp))
                    EmberGradientButton(
                        text = if (isPremium) "Extend with Payo (${formatEtb(payoConfig.amountEtb)})"
                        else "Pay Securely with Payo (${formatEtb(payoConfig.amountEtb)})",
                        icon = Icons.Rounded.AccountBalance,
                        onClick = onStartCheckout,
                        testTag = "select_premium_plan_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.membership_preview_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Theme Studio Card
            item {
                SparkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text("Theme Studio", style = MaterialTheme.typography.titleMedium)
                        }
                        TagPill(
                            text = if (isPremium) "ALL UNLOCKED" else "2 PRO THEMES",
                            color = if (isPremium) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isPremium) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Personalize NIYALA SPARK with Obsidian Gold or Aurora Ember once your Premium payment is verified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ThemeStudioSelector(
                        selectedThemeId = currentTheme,
                        isPremium = isPremium,
                        onSelectTheme = onSelectTheme,
                        onRequestPremium = onStartCheckout
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenHistory,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("View Payment History")
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PlanFeatureItem(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = VioletPrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
