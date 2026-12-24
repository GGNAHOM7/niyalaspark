package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyChallengeRecord
import com.example.data.ProjectPlan
import com.example.data.SavedIdea
import com.example.data.SparkLimits
import com.example.data.UserProfile
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.SparkBannerImage
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.EmberSoft
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.VioletSoft

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    ideas: List<SavedIdea>,
    challenges: List<DailyChallengeRecord>,
    plans: List<ProjectPlan>,
    onNavigateToIdeaMachine: () -> Unit,
    onNavigateToWhatIf: () -> Unit,
    onNavigateToDailySpark: () -> Unit,
    onNavigateToIdeaLab: () -> Unit,
    onNavigateToSparkCreator: () -> Unit,
    onNavigateToMembership: () -> Unit,
    isPremium: Boolean = false
) {
    val todayKey = SparkLimits.todayUtcDateKey()
    val todayChallenge = challenges.firstOrNull { it.dateKey == todayKey }
    val tier = if (isPremium) "PREMIUM" else "FREE"
    val dailyUsed = if (profile?.dailyAiDate == todayKey) profile.dailyAiCount.toInt() else 0
    val dailyLimit = SparkLimits.limitFor(tier)
    val usageFraction = (dailyUsed.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Spark Seeker"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SparkBannerImage(
                    drawableRes = R.drawable.img_spark_hero,
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    height = 196.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TagPill(
                                text = if (tier == "PREMIUM") "PREMIUM PREVIEW" else "FREE PLAN",
                                color = if (tier == "PREMIUM") EmberAccent.copy(alpha = 0.25f) else VioletPrimary.copy(alpha = 0.28f),
                                contentColor = if (tier == "PREMIUM") EmberSoft else VioletSoft
                            )
                            Text(
                                text = stringResource(R.string.brand_attribution),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD6DCF5)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.welcome_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.welcome_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD4F2)
                            )
                            Text(
                                text = "Signed in as $displayName",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmberSoft
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmberGradientButton(
                        text = "Open the Idea Machine",
                        onClick = onNavigateToIdeaMachine,
                        icon = Icons.Rounded.Lightbulb,
                        testTag = "dashboard_idea_machine_btn"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateToWhatIf,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("dashboard_what_if_btn")
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("What If?", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onNavigateToSparkCreator,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("dashboard_spark_creator_btn")
                        ) {
                            Icon(
                                Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Creator", maxLines = 1)
                        }
                    }
                }
            }

            // Metrics Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardStatCard(
                        icon = Icons.Rounded.CollectionsBookmark,
                        label = "Saved Ideas",
                        value = ideas.size.toString(),
                        accent = VioletPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToIdeaLab)
                    )
                    DashboardStatCard(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "Challenges Done",
                        value = (profile?.completedChallengesCount ?: challenges.count { it.completed }.toLong()).toString(),
                        accent = EmberAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToDailySpark)
                    )
                }
            }

            // Today's Daily Spark
            item {
                SparkCard(
                    accentBorder = if (todayChallenge?.completed == true) SuccessMint.copy(alpha = 0.5f) else VioletPrimary.copy(alpha = 0.45f)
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
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = EmberAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Today's Daily Spark",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (todayChallenge != null) {
                            DifficultyBadge(todayChallenge.difficulty)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (todayChallenge != null) {
                        Text(
                            text = todayChallenge.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = todayChallenge.instructions,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TagPill(
                                text = if (todayChallenge.completed) "Completed ✓" else "${todayChallenge.durationMinutes} min • ${todayChallenge.category}",
                                color = if (todayChallenge.completed) SuccessMint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (todayChallenge.completed) SuccessMint else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = onNavigateToDailySpark,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (todayChallenge.completed) "View" else "Open")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        Text(
                            text = "No challenge sparked yet today. Generate a fresh, safe 15-minute creative exercise powered by Gemini AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onNavigateToDailySpark,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Get Today's Spark")
                        }
                    }
                }
            }

            // Daily AI Usage Counter
            item {
                SparkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (tier == "PREMIUM") "Premium Preview AI Usage" else "Free AI Usage Today",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$dailyUsed of $dailyLimit daily AI generations used (resets 00:00 UTC)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${(dailyLimit - dailyUsed).coerceAtLeast(0)} left",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { usageFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (usageFraction > 0.85f) EmberAccent else VioletPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (tier == "FREE") {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onNavigateToMembership)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = EmberAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Compare Free & Premium plans",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Creative Activity Summary
            item {
                SparkCard {
                    Text(
                        text = "Creative Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniActivityStat("Ideas AI", (profile?.totalIdeasGenerated ?: 0L).toString())
                        MiniActivityStat("What Ifs", (profile?.totalWhatIfGenerated ?: 0L).toString())
                        MiniActivityStat("Blueprints", plans.size.toString())
                        MiniActivityStat("Badges", (profile?.unlockedAchievements?.size ?: 0).toString())
                    }
                    if (ideas.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Latest saved sparks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        ideas.take(2).forEach { idea ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable(onClick = onNavigateToIdeaLab)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            idea.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${idea.category} • ${idea.collectionName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DifficultyBadge(idea.difficulty)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DashboardStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MiniActivityStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
