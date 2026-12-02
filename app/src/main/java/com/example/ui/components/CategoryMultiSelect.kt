package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.example.util.rememberAppStrings
import kotlinx.coroutines.delay

internal const val MAX_JOINED_CATEGORY_LENGTH = 50

internal fun parseCategorySelection(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
}

internal fun joinCategorySelection(
    categories: List<String>,
    maxLength: Int = MAX_JOINED_CATEGORY_LENGTH,
): String {
    return categories
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .joinToString(", ")
        .take(maxLength)
}

internal fun toggleCategorySelection(
    current: List<String>,
    toggled: String,
    maxJoinedLength: Int = MAX_JOINED_CATEGORY_LENGTH,
): Pair<List<String>, Boolean> {
    val clean = toggled.trim()
    if (clean.isEmpty()) return current to true
    val alreadySelected = current.any { it.equals(clean, ignoreCase = true) }
    if (alreadySelected) {
        val next = current.filterNot { it.equals(clean, ignoreCase = true) }
        return next to true
    }
    val next = current + clean
    val joined = joinCategorySelection(next, maxLength = Int.MAX_VALUE)
    return if (joined.length <= maxJoinedLength) {
        next to true
    } else {
        current to false
    }
}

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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategorySelectorSection(
    availableCategories: List<String>,
    selectedCategories: List<String>,
    onUpdateSelectedCategories: (List<String>) -> Unit,
    onAddNewCategory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val titleColor = MaterialTheme.colorScheme.onSurface
    val focusManager = LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var limitWarning by remember { mutableStateOf<String?>(null) }

    val joinedDisplay = remember(selectedCategories) {
        joinCategorySelection(selectedCategories)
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                FastText(
                    text = strings.categoryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor
                )
                if (selectedCategories.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${selectedCategories.size} ${strings.selectedCountSuffix}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            TextButton(
                onClick = {
                    expanded = false
                    isSearching = false
                    searchQuery = ""
                    limitWarning = null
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
                Text(strings.addNewCategory, style = MaterialTheme.typography.labelLarge)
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
                value = if (isSearching) searchQuery else joinedDisplay,
                onValueChange = { text ->
                    isSearching = true
                    searchQuery = text
                    limitWarning = null
                    if (!expanded) expanded = true
                },
                label = { Text(strings.categoryLabel) },
                placeholder = {
                    Text(
                        if (joinedDisplay.isNotBlank()) joinedDisplay
                        else strings.multiCategoryHint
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
                            val (next, ok) = toggleCategorySelection(selectedCategories, firstMatch)
                            if (ok) {
                                onUpdateSelectedCategories(next)
                                limitWarning = null
                            } else {
                                limitWarning = "Max 50 characters allowed for combined categories."
                            }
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
                        if (expanded) {
                            TextButton(
                                onClick = {
                                    expanded = false
                                    isSearching = false
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier.testTag("category_done_button")
                            ) {
                                Text(strings.doneLabel, style = MaterialTheme.typography.labelLarge)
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
                modifier = Modifier.height(260.dp)
            ) {
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.multiCategoryHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strings.doneLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        isSearching = false
                        searchQuery = ""
                        focusManager.clearFocus()
                    }
                )
                HorizontalDivider()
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
                        val isSelected = selectedCategories.any { it.equals(cat, ignoreCase = true) }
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
                                val (next, ok) = toggleCategorySelection(selectedCategories, cat)
                                if (ok) {
                                    onUpdateSelectedCategories(next)
                                    limitWarning = null
                                } else {
                                    limitWarning = "Max 50 characters allowed for combined categories."
                                }
                            },
                            modifier = Modifier.testTag("category_chip_${cat.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }
        }

        if (selectedCategories.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                selectedCategories.forEach { cat ->
                    InputChip(
                        selected = true,
                        onClick = {
                            val next = selectedCategories.filterNot { it.equals(cat, ignoreCase = true) }
                            onUpdateSelectedCategories(next)
                            limitWarning = null
                        },
                        label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove $cat",
                                modifier = Modifier.size(InputChipDefaults.AvatarSize)
                            )
                        },
                        modifier = Modifier.testTag("selected_category_pill_${cat.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        if (limitWarning != null) {
            Text(
                text = limitWarning!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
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
        withFrameNanos { }
        delay(80)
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

    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 460.dp,
        title = {
            Text(
                text = "New Category",
                style = MaterialTheme.typography.titleMedium
            )
        },
        content = {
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
        },
        buttons = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_add_category_button")
            ) {
                Text(rememberAppStrings().cancelLabel)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = submit,
                modifier = Modifier.testTag("confirm_add_category_button")
            ) {
                Text(rememberAppStrings().addNewCategory)
            }
        }
    )
}
