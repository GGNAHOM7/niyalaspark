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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.SavedIdea
import com.example.data.WHAT_IF_TWIST_STYLES
import com.example.data.WhatIfPair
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
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.SuccessMint

@Composable
fun WhatIfScreen(
    state: AiState<SavedIdea>,
    pairState: AiState<WhatIfPair>,
    isPremium: Boolean,
    onGenerateRandomPair: () -> Unit,
    onGenerateInvention: (String, String, String) -> Unit,
    onSaveIdea: (SavedIdea, String) -> Unit,
    onDevelopIdea: (SavedIdea) -> Unit,
    onOpenMembership: () -> Unit,
    onMessage: (String) -> Unit
) {
    var conceptA by remember { mutableStateOf("") }
    var conceptB by remember { mutableStateOf("") }
    var selectedTwist by remember { mutableStateOf("Playful") }
    val effectiveTwist = if (isPremium) selectedTwist else "Playful"
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(pairState) {
        if (pairState is AiState.Success) {
            conceptA = pairState.data.conceptA
            conceptB = pairState.data.conceptB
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
                SparkBannerImage(
                    drawableRes = R.drawable.img_what_if_art,
                    contentDescription = stringResource(R.string.cd_what_if_art),
                    height = 132.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "WHAT IF?",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDBA74)
                        )
                        Text(
                            text = "Fuse two unrelated worlds",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                }
            }

            item {
                PageHeader(
                    eyebrow = "Invention Simulator",
                    title = "Imagine an impossible combo",
                    subtitle = "Enter two unrelated concepts—or let Gemini pick a wild pair for you."
                )
            }

            item {
                SparkCard {
                    OutlinedTextField(
                        value = conceptA,
                        onValueChange = { if (it.length <= 100) conceptA = it },
                        label = { Text("First object or concept") },
                        placeholder = { Text("e.g., Library book") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("what_if_concept_a")
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = conceptB,
                        onValueChange = { if (it.length <= 100) conceptB = it },
                        label = { Text("Second unrelated object or concept") },
                        placeholder = { Text("e.g., Skateboard") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("what_if_concept_b")
                    )
                    Spacer(Modifier.height(14.dp))
                    PremiumModeChipRow(
                        label = "Twist Style",
                        options = WHAT_IF_TWIST_STYLES,
                        selectedOption = effectiveTwist,
                        isPremium = isPremium,
                        onSelect = { selectedTwist = it },
                        onLockedTap = {
                            onMessage("Enable Premium Mode in Membership to unlock this twist style.")
                            onOpenMembership()
                        },
                        testTagPrefix = "what_if_twist_chip"
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onGenerateRandomPair,
                        enabled = pairState !is AiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("what_if_random_pair_button")
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (pairState is AiState.Loading) "Rolling AI combo…" else "Pick Random AI Combination")
                    }
                    Spacer(Modifier.height(10.dp))
                    EmberGradientButton(
                        text = "Generate Invention",
                        icon = Icons.Rounded.AutoAwesome,
                        isLoading = state is AiState.Loading,
                        onClick = { onGenerateInvention(conceptA, conceptB, effectiveTwist) },
                        testTag = "what_if_generate_button"
                    )
                }
            }

            item {
                when (state) {
                    is AiState.Idle -> Unit
                    is AiState.Loading -> AiLoadingCard("Fusing concepts into an invention…")
                    is AiState.Error -> AiErrorCard(
                        message = state.message,
                        onRetry = { onGenerateInvention(conceptA, conceptB, effectiveTwist) }
                    )
                    is AiState.Success -> {
                        val inv = state.data
                        SparkCard(accentBorder = EmberAccent.copy(alpha = 0.55f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TagPill(
                                    text = "${inv.whatIfA.orEmpty()} × ${inv.whatIfB.orEmpty()}".trim(' ', '×'),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                DifficultyBadge(inv.difficulty)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = inv.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = inv.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(14.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                IdeaFieldBlock("How it might work", inv.howItWorks)
                                IdeaFieldBlock("Problem it addresses", inv.problemSolved)
                                BulletSection(
                                    heading = "Potential advantages",
                                    items = inv.advantages.orEmpty(),
                                    accentColor = SuccessMint
                                )
                                BulletSection(
                                    heading = "Possible limitations",
                                    items = inv.limitations.orEmpty(),
                                    accentColor = EmberAccent
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveIdea(inv, "General") },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save")
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(inv.toShareText()))
                                        onMessage("Invention copied to clipboard")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            EmberGradientButton(
                                text = "Build Blueprint in Spark Creator",
                                icon = Icons.Rounded.RocketLaunch,
                                onClick = { onDevelopIdea(inv) }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
