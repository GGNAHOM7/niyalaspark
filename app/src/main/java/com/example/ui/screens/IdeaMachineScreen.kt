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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiState
import com.example.data.DEFAULT_COLLECTIONS
import com.example.data.IDEA_CATEGORIES
import com.example.data.IDEA_INNOVATION_MODES
import com.example.data.SavedIdea
import com.example.ui.components.AiErrorCard
import com.example.ui.components.AiLoadingCard
import com.example.ui.components.BulletSection
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.PageHeader
import com.example.ui.components.PremiumModeChipRow
import com.example.ui.components.SparkBannerImage
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaMachineScreen(
    state: AiState<SavedIdea>,
    isPremium: Boolean,
    onGenerate: (String, String, String) -> Unit,
    onSaveIdea: (SavedIdea, String) -> Unit,
    onDevelopIdea: (SavedIdea) -> Unit,
    onOpenMembership: () -> Unit,
    onMessage: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("Technology") }
    var selectedMode by remember { mutableStateOf("Standard") }
    val effectiveMode = if (isPremium) selectedMode else "Standard"
    var interests by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var chosenCollection by remember { mutableStateOf("General") }
    val clipboard = LocalClipboardManager.current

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
                    drawableRes = R.drawable.img_idea_machine_art,
                    contentDescription = stringResource(R.string.cd_idea_machine_art),
                    height = 132.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "IDEA MACHINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDBA74)
                        )
                        Text(
                            text = "Turn curiosity into a concrete concept",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                }
            }

            item {
                PageHeader(
                    eyebrow = "AI Generator",
                    title = "Pick a spark domain",
                    subtitle = "Choose a category and optionally describe your interests or a problem you noticed."
                )
            }

            item {
                SparkCard {
                    Text("Category", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IDEA_CATEGORIES.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    PremiumModeChipRow(
                        label = "Innovation Mode",
                        options = IDEA_INNOVATION_MODES,
                        selectedOption = effectiveMode,
                        isPremium = isPremium,
                        onSelect = { selectedMode = it },
                        onLockedTap = {
                            onMessage("Enable Premium Mode in Membership to unlock this AI mode.")
                            onOpenMembership()
                        },
                        testTagPrefix = "idea_mode_chip"
                    )

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = interests,
                        onValueChange = { if (it.length <= 500) interests = it },
                        label = { Text("Your interests or what you want to discover") },
                        placeholder = { Text("e.g., music + sustainability, helping classmates study faster...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("idea_interests_input")
                    )

                    Spacer(Modifier.height(14.dp))
                    EmberGradientButton(
                        text = if (state is AiState.Success) "Generate Another Idea" else "Generate Idea",
                        icon = if (state is AiState.Success) Icons.Rounded.Refresh else Icons.Rounded.Lightbulb,
                        isLoading = state is AiState.Loading,
                        onClick = { onGenerate(selectedCategory, interests, effectiveMode) },
                        testTag = "generate_idea_button"
                    )
                }
            }

            item {
                when (state) {
                    is AiState.Idle -> Unit
                    is AiState.Loading -> AiLoadingCard("Refracting a brand-new idea…")
                    is AiState.Error -> AiErrorCard(
                        message = state.message,
                        onRetry = { onGenerate(selectedCategory, interests, effectiveMode) }
                    )
                    is AiState.Success -> {
                        val idea = state.data
                        SparkCard(
                            accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TagPill(text = idea.category)
                                DifficultyBadge(idea.difficulty)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = idea.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = idea.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(14.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                IdeaFieldBlock("Problem it solves", idea.problemSolved)
                                IdeaFieldBlock("Who could use it", idea.targetUsers)
                                IdeaFieldBlock("How it works", idea.howItWorks)
                                BulletSection("Materials or resources", idea.materials)
                                BulletSection("First steps", idea.firstSteps, numbered = true)
                                BulletSection("Possible improvements", idea.improvements, accentColor = MaterialTheme.colorScheme.primary)
                            }

                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showSaveDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_generated_idea_button")
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save")
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(idea.toShareText()))
                                        onMessage("Idea copied to clipboard")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("copy_idea_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            EmberGradientButton(
                                text = "Develop This Idea in Spark Creator",
                                icon = Icons.Rounded.RocketLaunch,
                                onClick = { onDevelopIdea(idea) },
                                testTag = "develop_idea_button"
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showSaveDialog && state is AiState.Success) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save to Idea Lab") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose a collection for \"${state.data.title}\":")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DEFAULT_COLLECTIONS.forEach { col ->
                            FilterChip(
                                selected = chosenCollection == col,
                                onClick = { chosenCollection = col },
                                label = { Text(col) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveIdea(state.data, chosenCollection)
                    showSaveDialog = false
                }) {
                    Text("Save Idea")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun IdeaFieldBlock(label: String, value: String) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
