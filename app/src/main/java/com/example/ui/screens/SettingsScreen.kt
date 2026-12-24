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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.SparkLimits
import com.example.data.UserProfile
import com.example.ui.components.NiyalaBrandLockup
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.components.ThemeStudioSelector
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.VioletPrimary
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    firebaseUser: FirebaseUser?,
    profile: UserProfile?,
    onSelectTheme: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToMembership: () -> Unit,
    onSignOut: () -> Unit,
    isPremium: Boolean = false
) {
    val today = SparkLimits.todayUtcDateKey()
    val tier = if (isPremium) "PREMIUM" else "FREE"
    val currentTheme = profile?.themeMode ?: "DARK"
    val used = if (profile?.dailyAiDate == today) profile.dailyAiCount.toInt() else 0
    val limit = SparkLimits.limitFor(tier)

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
                    eyebrow = "Settings",
                    title = "Preferences & Platform Info",
                    subtitle = "Control your theme, view AI usage, and learn how NIYALA SPARK protects your data."
                )
            }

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
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text("Appearance & Themes", style = MaterialTheme.typography.titleMedium)
                        }
                        if (isPremium) {
                            TagPill(
                                text = "PRO",
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isPremium) "All 4 studio themes are unlocked in Premium Mode."
                        else "Free themes available now. Enable Premium Mode to unlock Obsidian Gold & Aurora Ember.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ThemeStudioSelector(
                        selectedThemeId = currentTheme,
                        isPremium = isPremium,
                        onSelectTheme = onSelectTheme,
                        onRequestPremium = onNavigateToMembership
                    )
                }
            }

            item {
                SparkCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = VioletPrimary)
                        Text("Usage Information", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Plan: ${if (tier == "PREMIUM") "Premium Preview" else "Free"} • $used / $limit AI sparks used today",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Daily limits reset automatically at 00:00 UTC to keep AI generation reliable and fair.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = VioletPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onNavigateToMembership,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Manage Membership Preview")
                    }
                }
            }

            item {
                SparkCard {
                    Text("Account", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Signed in as ${profile?.displayName ?: "Spark Seeker"} (${firebaseUser?.email ?: "Google Auth"})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onNavigateToProfile,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Edit Profile")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sign out")
                        }
                    }
                }
            }

            item {
                SparkCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = VioletPrimary)
                        Text("Privacy & Security", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Your saved ideas, Daily Spark history, and Spark Creator blueprints are stored privately under your Google account ID in Cloud Firestore. Security rules strictly prevent other users from reading or modifying your data. No payment or card details are collected in this app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "All Gemini AI requests run through Firebase AI Logic with App Check verification — no secret API keys are stored in the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SparkCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = EmberAccent)
                        Text("Support", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "If an AI spark fails or times out, check your internet connection and tap Try again. Daily Spark challenges can always be refreshed after the UTC midnight reset.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SparkCard {
                    NiyalaBrandLockup(logoSize = 40.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "An independent creative technology platform built by NIYALA Group to help students, creators, and curious thinkers turn imagination into action.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
