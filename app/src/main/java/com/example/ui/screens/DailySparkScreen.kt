package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ACHIEVEMENT_CATALOG
import com.example.data.AiState
import com.example.data.CHALLENGE_CATEGORIES
import com.example.data.DailyChallengeRecord
import com.example.data.SparkLimits
import com.example.data.UserProfile
import com.example.ui.components.AiErrorCard
import com.example.ui.components.AiLoadingCard
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.VioletPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailySparkScreen(
    profile: UserProfile?,
    challenges: List<DailyChallengeRecord>,
    aiState: AiState<DailyChallengeRecord>,
    onGenerateToday: (String) -> Unit,
    onCompleteChallenge: (DailyChallengeRecord, String) -> Unit
) {
    val todayKey = SparkLimits.todayUtcDateKey()
    val todayChallenge = challenges.firstOrNull { it.dateKey == todayKey }
    var selectedCategory by remember { mutableStateOf(CHALLENGE_CATEGORIES.first()) }
    var reflectionText by remember(todayChallenge?.id, todayChallenge?.reflection) {
        mutableStateOf(todayChallenge?.reflection.orEmpty())
    }
    val unlockedSet = profile?.unlockedAchievements.orEmpty().toSet()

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
                    eyebrow = "Daily Spark • $todayKey",
                    title = "Your daily creative workout",
                    subtitle = "Safe, age-appropriate challenges you can finish using everyday items."
                )
            }

            if (aiState is AiState.Loading) {
                item { AiLoadingCard("Crafting today's original challenge…") }
            }
            if (aiState is AiState.Error) {
                item {
                    AiErrorCard(
                        message = aiState.message,
                        onRetry = { onGenerateToday(selectedCategory) }
                    )
                }
            }

            item {
                if (todayChallenge != null) {
                    SparkCard(
                        accentBorder = if (todayChallenge.completed) SuccessMint.copy(alpha = 0.6f) else EmberAccent.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TagPill(text = todayChallenge.category)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "${todayChallenge.durationMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DifficultyBadge(todayChallenge.difficulty)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = todayChallenge.title,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = todayChallenge.instructions,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = reflectionText,
                            onValueChange = { if (it.length <= 1000) reflectionText = it },
                            label = { Text("What did you create or discover? (optional)") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_reflection_input")
                        )
                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = { onCompleteChallenge(todayChallenge, reflectionText) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (todayChallenge.completed) SuccessMint else EmberAccent,
                                contentColor = if (todayChallenge.completed) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("complete_challenge_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (todayChallenge.completed) "Completed! Update Reflection" else "Mark Challenge Complete"
                            )
                        }
                    }
                } else {
                    SparkCard {
                        Text("Choose today's challenge focus", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CHALLENGE_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        EmberGradientButton(
                            text = "Generate Today's Daily Spark",
                            icon = Icons.Rounded.Bolt,
                            isLoading = aiState is AiState.Loading,
                            onClick = { onGenerateToday(selectedCategory) },
                            testTag = "generate_daily_spark_button"
                        )
                    }
                }
            }

            // Achievements
            item {
                SparkCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = EmberAccent)
                        Text(
                            "Achievements (${unlockedSet.size}/${ACHIEVEMENT_CATALOG.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ACHIEVEMENT_CATALOG.forEach { badge ->
                            val unlocked = badge.id in unlockedSet
                            Surface(
                                color = if (unlocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (unlocked) EmberAccent.copy(alpha = 0.22f)
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (unlocked) EmberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            badge.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (unlocked) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            badge.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (unlocked) {
                                        TagPill(
                                            text = "Unlocked",
                                            color = SuccessMint.copy(alpha = 0.16f),
                                            contentColor = SuccessMint
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress History
            item {
                Text(
                    "Challenge History",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (challenges.isEmpty()) {
                item {
                    SparkCard {
                        Text(
                            "Your completed and active daily challenges will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(challenges, key = { it.id.ifBlank { it.dateKey } }) { ch ->
                    SparkCard(
                        accentBorder = if (ch.completed) SuccessMint.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                ch.dateKey,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TagPill(
                                text = if (ch.completed) "Completed ✓" else "In progress",
                                color = if (ch.completed) SuccessMint.copy(alpha = 0.16f) else VioletPrimary.copy(alpha = 0.18f),
                                contentColor = if (ch.completed) SuccessMint else MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(ch.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${ch.category} • ${ch.difficulty} • ${ch.durationMinutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!ch.reflection.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Note: ${ch.reflection}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
