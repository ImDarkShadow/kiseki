package com.kiseki.app.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.SearchResult
import com.kiseki.app.ui.components.KisekiCard
import com.kiseki.app.ui.components.KisekiEmptyState
import com.kiseki.app.ui.components.KisekiSectionHeader
import com.kiseki.app.ui.components.KisekiTagChip
import com.kiseki.app.ui.components.KisekiTopHeader
import com.kiseki.app.ui.theme.getFontFamily
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.util.DateUtils
import com.kiseki.app.util.MarkdownFormatter
import com.kiseki.app.util.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(
    initialTag: String? = null,
    viewModel: VaultViewModel,
    onNavigateToDay: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val diaryFont by viewModel.diaryFont.collectAsState()
    val customFont = getFontFamily(diaryFont)
    val recentSearches by viewModel.recentSearches.collectAsState()
    val dataVersion by viewModel.vaultDataVersion.collectAsState()

    var query by remember { mutableStateOf("") }
    var activeTag by remember(initialTag) { mutableStateOf(initialTag?.lowercase()) }
    var allTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(dataVersion) {
        val tags = withContext(Dispatchers.IO) {
            try {
                viewModel.journalRepo.getAllTags()
            } catch (_: Exception) {
                emptyList()
            }
        }
        allTags = tags
    }

    // Debounced search effect
    LaunchedEffect(query, activeTag, dataVersion) {
        val currentTag = activeTag
        if (currentTag != null) {
            isSearching = true
            val results = withContext(Dispatchers.IO) {
                try {
                    viewModel.journalRepo.findByTag(currentTag).map { entry ->
                        SearchResult(
                            entry = entry,
                            snippet = TextUtils.stripTrailingTags(entry.body),
                            rank = 0.0
                        )
                    }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            searchResults = results
            isSearching = false
        } else if (query.trim().length >= 2) {
            isSearching = true
            delay(250) // debounce
            val results = withContext(Dispatchers.IO) {
                try {
                    viewModel.journalRepo.search(query.trim())
                } catch (_: Exception) {
                    emptyList()
                }
            }
            searchResults = results
            isSearching = false
        } else {
            searchResults = emptyList()
            isSearching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        KisekiTopHeader(
            eyebrow = "KISEKI · VAULT",
            title = "Search"
        )

        // Search Bar Input Container
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (activeTag != null) {
                    Box(modifier = Modifier.weight(1f)) {
                        KisekiTagChip(
                            name = activeTag!!,
                            isSelected = true,
                            onRemove = { activeTag = null }
                        )
                    }
                } else {
                    TextField(
                        value = query,
                        onValueChange = {
                            query = it
                            if (activeTag != null) activeTag = null
                        },
                        placeholder = {
                            Text(
                                text = "Search thoughts, tags, memories...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.outline
                                )
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                viewModel.addRecentSearch(query)
                            }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (query.isNotEmpty() || activeTag != null) {
                    IconButton(
                        onClick = {
                            query = ""
                            activeTag = null
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Multilingual note
        Text(
            text = "Supports English, বাংলা, हिन्दी & prefix search (term*)",
            style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.outline,
                fontSize = 11.sp
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
        } else if (activeTag == null && query.trim().length < 2) {
            // Default View: Tags & Recent searches
            if (allTags.isEmpty() && recentSearches.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    KisekiEmptyState(
                        icon = Icons.Default.Search,
                        title = "Search your vault",
                        message = "Enter at least 2 characters to search entries, or tag your memories to filter them here."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    if (allTags.isNotEmpty()) {
                        item {
                            KisekiSectionHeader(
                                title = "Tags in Vault",
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            OptInFlowRow(
                                tags = allTags,
                                onTagClick = { tag ->
                                    activeTag = tag.lowercase()
                                    query = ""
                                    focusManager.clearFocus()
                                }
                            )
                        }
                    }

                    if (recentSearches.isNotEmpty()) {
                        item {
                            KisekiSectionHeader(
                                title = "Recent Searches",
                                actionText = "Clear",
                                onActionClick = { viewModel.clearRecentSearches() }
                            )
                        }

                        items(recentSearches) { term ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        query = term
                                        activeTag = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        } else if (searchResults.isEmpty()) {
            // Empty search results state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                KisekiEmptyState(
                    icon = Icons.Default.Search,
                    title = "No matching memories",
                    message = "Try searching for a different keyword or selecting another tag.",
                    actionText = "Clear search",
                    onActionClick = {
                        query = ""
                        activeTag = null
                    }
                )
            }
        } else {
            // Results list
            Text(
                text = "${TextUtils.pluralize(searchResults.size, "memory", "memories")} found",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.padding(bottom = 10.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                items(searchResults, key = { it.entry.id }) { result ->
                    SearchResultCard(
                        result = result,
                        customFont = customFont,
                        onClick = {
                            if (query.trim().length >= 2) {
                                viewModel.addRecentSearch(query.trim())
                            }
                            onNavigateToDay(result.entry.date)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptInFlowRow(
    tags: List<String>,
    onTagClick: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        tags.forEach { tag ->
            KisekiTagChip(
                name = tag,
                onClick = { onTagClick(tag) }
            )
        }
    }
}

@Composable
private fun SearchResultCard(
    result: SearchResult,
    customFont: androidx.compose.ui.text.font.FontFamily,
    onClick: () -> Unit
) {
    val cleanSnippet = TextUtils.stripTrailingTags(result.snippet)
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outline
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val snippetAnnotated = remember(cleanSnippet, primary, onSurface, onSurfaceVariant, outline, surfaceHigh) {
        val matchedTerms = Regex("<b>(.*?)</b>")
            .findAll(cleanSnippet)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
        val plainMarkdown = cleanSnippet
            .replace("<b>", "")
            .replace("</b>", "")
            .replace(".…", "…")
        val formatted = MarkdownFormatter.formatMarkdownPreview(
            text = plainMarkdown,
            primaryColor = primary,
            onSurfaceVariant = onSurfaceVariant,
            outline = outline,
            surfaceHigh = surfaceHigh
        )
        if (matchedTerms.isEmpty()) {
            formatted
        } else {
            buildAnnotatedString {
                append(formatted)
                matchedTerms.forEach { term ->
                    var searchFrom = 0
                    while (true) {
                        val hit = formatted.text.indexOf(term, searchFrom, ignoreCase = true)
                        if (hit < 0) break
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = onSurface), hit, hit + term.length)
                        searchFrom = hit + term.length
                    }
                }
            }
        }
    }

    KisekiCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = DateUtils.formatLongDate(result.entry.date),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                )
            }

            if (!result.entry.title.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = customFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = snippetAnnotated,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = customFont,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
