package com.zenkit.files.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.domain.FileSorter
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.ui.components.ClipboardBar
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FileRow
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesLoading
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.SearchField
import com.zenkit.files.ui.components.SelectionBar
import com.zenkit.files.ui.components.SortChip
import com.zenkit.files.ui.components.SortSheet
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.locationSubtitle
import com.zenkit.files.ui.theme.LocalFilesPalette

@Composable
fun SearchScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val search = state.search
    val selecting = state.selecting
    val selected = state.selected
    var showSort by remember { mutableStateOf(false) }

    val sorted = remember(search.results, state.sort) { FileSorter.sort(search.results, state.sort) }
    val allSelected = sorted.isNotEmpty() && sorted.all { it.path in selected }
    val error = search.error

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            ) {
                if (selecting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HeaderIconButton(
                            icon = FilesIconKind.Close,
                            contentDescription = stringResource(R.string.selection_exit),
                            onClick = { viewModel.clearSelection() },
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.selection_count, selected.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                            modifier = Modifier.weight(1f),
                        )
                        HeaderIconButton(
                            icon = FilesIconKind.Check,
                            contentDescription = stringResource(if (allSelected) R.string.selection_none else R.string.selection_all),
                            onClick = {
                                if (allSelected) viewModel.clearSelection() else viewModel.selectAll()
                            },
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HeaderIconButton(
                            icon = FilesIconKind.Back,
                            contentDescription = stringResource(R.string.browser_back),
                            onClick = { viewModel.back() },
                        )
                        Spacer(Modifier.width(8.dp))
                        SearchField(
                            value = search.query,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            hint = stringResource(R.string.search_hint),
                            clearDescription = stringResource(R.string.search_clear),
                            onClear = { viewModel.setSearchQuery("") },
                            requestFocus = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        bottomBar = {
            val clip = state.clipboard
            if (selecting) {
                SelectionBar(
                    count = selected.size,
                    single = selected.size == 1,
                    onCopy = { viewModel.copySelection() },
                    onCut = { viewModel.cutSelection() },
                    onRename = { viewModel.requestRenameSelected() },
                    onDetails = { viewModel.showDetailsSelected() },
                    onDelete = { viewModel.requestDeleteSelected() },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else if (clip != null) {
                ClipboardBar(
                    clipboard = clip,
                    canPaste = false,
                    onPaste = {},
                    onClear = { viewModel.clearClipboard() },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                search.query.isBlank() -> EmptyState(
                    title = stringResource(R.string.search_idle_title),
                    description = stringResource(R.string.search_idle_desc),
                    icon = FilesIconKind.Search,
                )
                error != null -> EmptyState(
                    title = stringResource(R.string.search_error_title),
                    description = stringResource(error.labelRes()),
                    icon = FilesIconKind.Warning,
                )
                sorted.isEmpty() && (search.searching || !search.ran) -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FilesLoading()
                    Text(
                        text = stringResource(R.string.search_searching),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
                sorted.isEmpty() && search.ran -> EmptyState(
                    title = stringResource(R.string.search_empty_title),
                    description = stringResource(R.string.search_empty_desc),
                    icon = FilesIconKind.Search,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp),
                ) {
                    item(key = "summary") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.search_result_count, sorted.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.text,
                                )
                                if (search.truncated) {
                                    Text(
                                        text = stringResource(R.string.search_truncated, StorageScanner.DEFAULT_MAX_RESULTS),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                    )
                                }
                            }
                            if (search.searching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    color = palette.accent,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                SortChip(spec = state.sort, onClick = { showSort = true })
                            }
                        }
                    }
                    items(sorted, key = { it.path }) { entry ->
                        FileRow(
                            entry = entry,
                            selecting = selecting,
                            selected = entry.path in selected,
                            subtitleOverride = locationSubtitle(state.storageRoot, entry),
                            onClick = {
                                when {
                                    selecting -> viewModel.toggleSelect(entry.path)
                                    entry.isDirectory -> viewModel.openDirectory(entry.path)
                                    else -> viewModel.showDetails(entry)
                                }
                            },
                            onLongClick = {
                                if (selecting) viewModel.toggleSelect(entry.path) else viewModel.enterSelection(entry.path)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSort) {
        SortSheet(
            current = state.sort,
            onSelect = { viewModel.setSort(it) },
            onDismiss = { showSort = false },
        )
    }
}
