package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

internal fun filterSimilarCategories(categories: List<String>, query: String): List<String> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return categories

    val prefixMatches = mutableListOf<String>()
    val wordStartMatches = mutableListOf<String>()
    val containsMatches = mutableListOf<String>()
    val fuzzyMatches = mutableListOf<String>()

    for (cat in categories) {
        val lower = cat.lowercase()
        when {
            lower.startsWith(q) -> prefixMatches.add(cat)
            lower.split(' ', '-', '_', '/').any { it.startsWith(q) } -> wordStartMatches.add(cat)
            lower.contains(q) -> containsMatches.add(cat)
            q.length >= 2 && isOrderedSubsequence(q, lower) -> fuzzyMatches.add(cat)
            q.length >= 3 && hasSmallEditDistance(q, lower) -> fuzzyMatches.add(cat)
        }
    }
    return prefixMatches + wordStartMatches + containsMatches + fuzzyMatches
}

private fun isOrderedSubsequence(query: String, target: String): Boolean {
    var qi = 0
    for (ch in target) {
        if (ch == query[qi]) {
            qi++
            if (qi == query.length) return true
        }
    }
    return false
}

private fun hasSmallEditDistance(query: String, target: String): Boolean {
    val maxDist = if (query.length <= 4) 1 else 2
    val prefixSlice = target.take(query.length + 1)
    return levenshteinDistance(query, target) <= maxDist ||
        levenshteinDistance(query, prefixSlice) <= 1
}

private fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length

    var prev = IntArray(b.length + 1) { it }
    var curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
        curr[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            curr[j] = minOf(
                curr[j - 1] + 1,
                prev[j] + 1,
                prev[j - 1] + cost
            )
        }
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return prev[b.length]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySelectorSection(
    availableCategories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onAddNewCategory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleColor = MaterialTheme.colorScheme.onSurface
    val focusManager = LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(selectedCategory) {
        isSearching = false
        searchQuery = ""
    }

    val filteredCategories = remember(availableCategories, searchQuery, isSearching) {
        if (!isSearching || searchQuery.isBlank()) {
            availableCategories
        } else {
            filterSimilarCategories(availableCategories, searchQuery)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FastText(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            TextButton(
                onClick = {
                    expanded = false
                    isSearching = false
                    searchQuery = ""
                    onAddNewCategory()
                },
                modifier = Modifier.testTag("add_custom_category_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add New", style = MaterialTheme.typography.labelLarge)
            }
        }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { shouldExpand ->
                if (shouldExpand) {
                    expanded = true
                    isSearching = true
                    searchQuery = ""
                } else {
                    expanded = false
                    isSearching = false
                    searchQuery = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = if (isSearching) searchQuery else selectedCategory,
                onValueChange = { text ->
                    isSearching = true
                    searchQuery = text
                    if (!expanded) expanded = true
                },
                label = { Text("Category") },
                placeholder = {
                    Text(
                        if (selectedCategory.isNotBlank()) "Search ($selectedCategory)"
                        else "Select or search category..."
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val firstMatch = filteredCategories.firstOrNull()
                        if (firstMatch != null) {
                            onSelectCategory(firstMatch)
                        }
                        expanded = false
                        isSearching = false
                        searchQuery = ""
                        focusManager.clearFocus()
                    }
                ),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSearching && searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    if (!expanded) expanded = true
                                },
                                modifier = Modifier.testTag("clear_category_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    }
                },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("category_dropdown_input")
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = {
                    expanded = false
                    isSearching = false
                    searchQuery = ""
                    focusManager.clearFocus()
                },
                modifier = Modifier.height(240.dp)
            ) {
                if (filteredCategories.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "No matching category",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        enabled = false,
                        onClick = {}
                    )
                } else {
                    filteredCategories.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = cat,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                onSelectCategory(cat)
                                expanded = false
                                isSearching = false
                                searchQuery = ""
                                focusManager.clearFocus()
                            },
                            modifier = Modifier.testTag("category_chip_${cat.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var categoryName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val submit = {
        val trimmed = categoryName.trim().replace(",", " ").trim()
        when {
            trimmed.isBlank() -> errorText = "Please enter a category name."
            trimmed.length < 2 -> errorText = "Name must be at least 2 letters."
            trimmed.length > 24 -> errorText = "Name cannot exceed 24 characters."
            else -> {
                onConfirm(trimmed)
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        ),
        modifier = Modifier
            .padding(16.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        title = {
            Text(
                text = "New Category",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Add a custom category name. It will be saved permanently to your category list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = {
                        categoryName = it
                        errorText = null
                    },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Snacks, Internet, Gift") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("add_category_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                modifier = Modifier.testTag("confirm_add_category_button")
            ) {
                Text("Add Category")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_add_category_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
