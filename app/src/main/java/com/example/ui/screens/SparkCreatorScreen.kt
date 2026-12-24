package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PdfExporter
import com.example.data.AiState
import com.example.data.CREATOR_BLUEPRINT_DEPTHS
import com.example.data.ProjectPlan
import com.example.data.SavedIdea
import com.example.ui.components.AiErrorCard
import com.example.ui.components.AiLoadingCard
import com.example.ui.components.BulletSection
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmberGradientButton
import com.example.ui.components.PageHeader
import com.example.ui.components.PremiumModeChipRow
import com.example.ui.components.SparkCard
import com.example.ui.theme.EmberAccent
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SparkCreatorScreen(
    ideas: List<SavedIdea>,
    plans: List<ProjectPlan>,
    preselectedIdea: SavedIdea?,
    aiState: AiState<ProjectPlan>,
    isPremium: Boolean,
    onGeneratePlan: (title: String, description: String, extraGoals: String, ideaId: String, blueprintDepth: String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onOpenMembership: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var projectTitle by remember { mutableStateOf("") }
    var projectDescription by remember { mutableStateOf("") }
    var extraGoals by remember { mutableStateOf("") }
    var selectedIdeaId by remember { mutableStateOf("") }
    var selectedDepth by remember { mutableStateOf("Standard Plan") }
    val effectiveDepth = if (isPremium) selectedDepth else "Standard Plan"
    var pendingPdfPlan by remember { mutableStateOf<ProjectPlan?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val plan = pendingPdfPlan
        pendingPdfPlan = null
        if (uri != null && plan != null) {
            scope.launch {
                val res = PdfExporter.exportProjectPlanPdf(context, uri, plan)
                if (res.isSuccess) {
                    onMessage("PDF exported successfully!")
                } else {
                    onMessage(res.exceptionOrNull()?.localizedMessage ?: "PDF export failed.")
                }
            }
        }
    }

    LaunchedEffect(preselectedIdea) {
        if (preselectedIdea != null) {
            projectTitle = preselectedIdea.title
            projectDescription = preselectedIdea.description +
                if (preselectedIdea.howItWorks.isNotBlank()) "\nHow it works: ${preselectedIdea.howItWorks}" else ""
            selectedIdeaId = preselectedIdea.id
        }
    }

    fun triggerExport(plan: ProjectPlan) {
        pendingPdfPlan = plan
        val safeFile = plan.projectTitle.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .ifBlank { "niyala-spark-plan" }
        pdfLauncher.launch("$safeFile.pdf")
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
                    eyebrow = "Spark Creator",
                    title = "Turn an idea into a blueprint",
                    subtitle = "Generate a structured project plan with stages, steps, risks, and downloadable PDF export."
                )
            }

            item {
                SparkCard {
                    if (ideas.isNotEmpty()) {
                        Text("Quick-pick from Idea Lab", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ideas.take(6).forEach { idea ->
                                FilterChip(
                                    selected = selectedIdeaId == idea.id && idea.id.isNotBlank(),
                                    onClick = {
                                        selectedIdeaId = idea.id
                                        projectTitle = idea.title
                                        projectDescription = idea.description
                                    },
                                    label = { Text(idea.title.take(26)) }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = projectTitle,
                        onValueChange = { if (it.length <= 140) projectTitle = it },
                        label = { Text("Idea / Project Title") },
                        placeholder = { Text("Select an idea above or enter your own") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_title_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = projectDescription,
                        onValueChange = { if (it.length <= 1500) projectDescription = it },
                        label = { Text("Idea details & vision") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = extraGoals,
                        onValueChange = { if (it.length <= 500) extraGoals = it },
                        label = { Text("Constraints or goals (optional)") },
                        placeholder = { Text("e.g., 2-week school project, low budget, solo builder") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    PremiumModeChipRow(
                        label = "Blueprint Depth",
                        options = CREATOR_BLUEPRINT_DEPTHS,
                        selectedOption = effectiveDepth,
                        isPremium = isPremium,
                        onSelect = { selectedDepth = it },
                        onLockedTap = {
                            onMessage("Enable Premium Mode in Membership to unlock this blueprint format.")
                            onOpenMembership()
                        },
                        testTagPrefix = "creator_depth_chip"
                    )
                    Spacer(Modifier.height(14.dp))
                    EmberGradientButton(
                        text = "Generate Project Plan",
                        icon = Icons.Rounded.RocketLaunch,
                        isLoading = aiState is AiState.Loading,
                        onClick = {
                            onGeneratePlan(projectTitle, projectDescription, extraGoals, selectedIdeaId, effectiveDepth)
                        },
                        testTag = "generate_plan_button"
                    )
                }
            }

            item {
                when (aiState) {
                    is AiState.Idle -> Unit
                    is AiState.Loading -> AiLoadingCard("Architecting your step-by-step blueprint…")
                    is AiState.Error -> AiErrorCard(
                        message = aiState.message,
                        onRetry = {
                            onGeneratePlan(projectTitle, projectDescription, extraGoals, selectedIdeaId, effectiveDepth)
                        }
                    )
                    is AiState.Success -> {
                        ProjectPlanCard(
                            plan = aiState.data,
                            isHighlighted = true,
                            onExportPdf = { triggerExport(aiState.data) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(aiState.data.toShareText()))
                                onMessage("Project plan copied")
                            },
                            onDelete = if (aiState.data.id.isNotBlank()) ({ onDeletePlan(aiState.data.id) }) else null
                        )
                    }
                }
            }

            item {
                Text(
                    "Saved Blueprints (${plans.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (plans.isEmpty()) {
                item {
                    SparkCard {
                        Text(
                            "Blueprints you create are automatically saved here so you can revisit and export them as PDF anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(plans, key = { it.id.ifBlank { it.projectTitle + it.hashCode() } }) { plan ->
                    ProjectPlanCard(
                        plan = plan,
                        isHighlighted = false,
                        onExportPdf = { triggerExport(plan) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(plan.toShareText()))
                            onMessage("Copied \"${plan.projectTitle}\"")
                        },
                        onDelete = { onDeletePlan(plan.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ProjectPlanCard(
    plan: ProjectPlan,
    isHighlighted: Boolean,
    onExportPdf: () -> Unit,
    onCopy: () -> Unit,
    onDelete: (() -> Unit)?
) {
    SparkCard(
        accentBorder = if (isHighlighted) VioletPrimary.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = plan.projectTitle,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            DifficultyBadge(plan.difficulty)
        }
        Spacer(Modifier.height(8.dp))
        IdeaFieldBlock("Project Goal", plan.goal)
        Spacer(Modifier.height(8.dp))
        Text(
            plan.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BulletSection("Required Resources", plan.resources)
            BulletSection("Development Stages", plan.stages, numbered = true, accentColor = VioletPrimary)
            BulletSection("Step-by-Step Plan", plan.steps, numbered = true, accentColor = EmberAccent)
            BulletSection("Potential Problems", plan.potentialProblems, accentColor = MaterialTheme.colorScheme.error)
            BulletSection("Possible Improvements", plan.improvements, accentColor = VioletPrimary)
            IdeaFieldBlock("Final Project Summary", plan.finalSummary)
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onExportPdf,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_pdf_button")
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = stringResource(R.string.cd_export_pdf),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Download PDF")
            }
            OutlinedButton(
                onClick = onCopy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy")
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete plan",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
