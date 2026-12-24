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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DEFAULT_COLLECTIONS
import com.example.data.DIFFICULTY_LEVELS
import com.example.data.IDEA_CATEGORIES
import com.example.data.SavedIdea
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.SparkCard
import com.example.ui.components.TagPill
import com.example.ui.theme.EmberAccent

@Composable
fun IdeaLabScreen(
    ideas: List<SavedIdea>,
    onAddManualIdea: (SavedIdea) -> Unit,
    onUpdateIdea: (
        ideaId: String,
        title: String,
        description: String,
        category: String,
        problemSolved: String,
        targetUsers: String,
        howItWorks: String,
        difficulty: String,
        collectionName: String,
        favorite: Boolean
    ) -> Unit,
    onToggleFavorite: (SavedIdea) -> Unit,
    onDeleteIdea: (String) -> Unit,
    onDevelopIdea: (SavedIdea) -> Unit,
    onMessage: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedCollection by remember { mutableStateOf("All") }
    var favoritesOnly by remember { mutableStateOf(false) }

    var editingIdea by remember { mutableStateOf<SavedIdea?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletingIdea by remember { mutableStateOf<SavedIdea?>(null) }
    val clipboard = LocalClipboardManager.current

    val allCollections by remember(ideas) {
        derivedStateOf {
            (listOf("All") + DEFAULT_COLLECTIONS + ideas.map { it.collectionName }.filter { it.isNotBlank() }).distinct()
        }
    }

    val filteredIdeas by remember(ideas, searchQuery, selectedCategory, selectedCollection, favoritesOnly) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            ideas.filter { idea ->
                val matchesQuery = q.isEmpty() ||
                    idea.title.lowercase().contains(q) ||
                    idea.description.lowercase().contains(q) ||
                    idea.category.lowercase().contains(q) ||
                    idea.collectionName.lowercase().contains(q)
                val matchesCategory = selectedCategory == "All" || idea.category.equals(selectedCategory, ignoreCase = true)
                val matchesCollection = selectedCollection == "All" || idea.collectionName.equals(selectedCollection, ignoreCase = true)
                val matchesFav = !favoritesOnly || idea.favorite
                matchesQuery && matchesCategory && matchesCollection && matchesFav
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PageHeader(
                            eyebrow = "Idea Lab • ${ideas.size} saved",
                            title = "Your personal library",
                            subtitle = "Organize, edit, favorite, and launch sparks into projects."
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_manual_idea_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search saved ideas, categories, collections…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("idea_lab_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("Favorites") },
                            leadingIcon = {
                                Icon(
                                    if (favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    items(allCollections) { col ->
                        FilterChip(
                            selected = selectedCollection == col,
                            onClick = { selectedCollection = col },
                            label = { Text(if (col == "All") "All collections" else col) }
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == "All",
                            onClick = { selectedCategory = "All" },
                            label = { Text("All categories") }
                        )
                    }
                    items(IDEA_CATEGORIES.filter { it != "Completely random" }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filteredIdeas.isEmpty()) {
                item {
                    SparkCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                if (ideas.isEmpty()) "Your Idea Lab is empty" else "No matching ideas found",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (ideas.isEmpty()) "Save sparks from Idea Machine, What If?, or tap New to jot one down."
                                else "Try clearing your search or switching filters.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredIdeas, key = { it.id.ifBlank { it.title + it.hashCode() } }) { idea ->
                    SparkCard(
                        accentBorder = if (idea.favorite) EmberAccent.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                TagPill(text = idea.collectionName)
                                TagPill(
                                    text = idea.category,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(idea) },
                                modifier = Modifier.testTag("favorite_idea_${idea.id}")
                            ) {
                                Icon(
                                    imageVector = if (idea.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = if (idea.favorite) EmberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                idea.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            DifficultyBadge(idea.difficulty)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            idea.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (idea.problemSolved.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Solves: ${idea.problemSolved}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                IconButton(
                                    onClick = { editingIdea = idea },
                                    modifier = Modifier.testTag("edit_idea_${idea.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.cd_edit),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(idea.toShareText()))
                                        onMessage("Copied \"${idea.title}\"")
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { deletingIdea = idea },
                                    modifier = Modifier.testTag("delete_idea_${idea.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onDevelopIdea(idea) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Develop")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showCreateDialog) {
        IdeaEditorDialog(
            dialogTitle = "New Manual Idea",
            initial = SavedIdea(),
            onDismiss = { showCreateDialog = false },
            onSave = { updated ->
                onAddManualIdea(updated.copy(source = "MANUAL"))
                showCreateDialog = false
            }
        )
    }

    editingIdea?.let { target ->
        IdeaEditorDialog(
            dialogTitle = "Edit Idea",
            initial = target,
            onDismiss = { editingIdea = null },
            onSave = { updated ->
                onUpdateIdea(
                    target.id,
                    updated.title,
                    updated.description,
                    updated.category,
                    updated.problemSolved,
                    updated.targetUsers,
                    updated.howItWorks,
                    updated.difficulty,
                    updated.collectionName,
                    updated.favorite
                )
                editingIdea = null
            }
        )
    }

    deletingIdea?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingIdea = null },
            title = { Text("Delete idea?") },
            text = { Text("Remove \"${target.title}\" permanently from your Idea Lab?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteIdea(target.id)
                    deletingIdea = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingIdea = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeaEditorDialog(
    dialogTitle: String,
    initial: SavedIdea,
    onDismiss: () -> Unit,
    onSave: (SavedIdea) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var problem by remember { mutableStateOf(initial.problemSolved) }
    var targetUsers by remember { mutableStateOf(initial.targetUsers) }
    var howItWorks by remember { mutableStateOf(initial.howItWorks) }
    var category by remember { mutableStateOf(initial.category.ifBlank { "Technology" }) }
    var difficulty by remember { mutableStateOf(initial.difficulty.ifBlank { "Beginner" }) }
    var collectionName by remember { mutableStateOf(initial.collectionName.ifBlank { "General" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 2000) description = it },
                    label = { Text("Description *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = problem,
                    onValueChange = { if (it.length <= 1000) problem = it },
                    label = { Text("Problem it solves") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetUsers,
                    onValueChange = { if (it.length <= 500) targetUsers = it },
                    label = { Text("Who could use it") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = howItWorks,
                    onValueChange = { if (it.length <= 2000) howItWorks = it },
                    label = { Text("How it works") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = collectionName,
                    onValueChange = { if (it.length <= 60) collectionName = it },
                    label = { Text("Collection") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IDEA_CATEGORIES.filter { it != "Completely random" }.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DIFFICULTY_LEVELS.forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            description = description.trim().ifEmpty { title.trim() },
                            problemSolved = problem.trim(),
                            targetUsers = targetUsers.trim(),
                            howItWorks = howItWorks.trim(),
                            category = category,
                            difficulty = difficulty,
                            collectionName = collectionName.trim().ifEmpty { "General" }
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
