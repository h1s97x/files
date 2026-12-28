package com.zenkit.files.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.domain.FileSorter
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.ui.components.ClipboardBar
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FileRow
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.ListMetaBar
import com.zenkit.files.ui.components.SelectionBar
import com.zenkit.files.ui.components.SortSheet
import com.zenkit.files.ui.components.iconKind
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.locationSubtitle
import com.zenkit.files.ui.components.staggeredEntrance
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette

@Composable
fun CategoryScreen(
    category: HomeCategory,
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val ui = state.category
    val selecting = state.selecting
    val selected = state.selected
    val clipboard = state.clipboard
    var showSort by remember { mutableStateOf(false) }

    val sorted = remember(ui.entries, state.sort) { FileSorter.sort(ui.entries, state.sort) }
    val label = stringResource(category.labelRes())
    val allSelected = sorted.isNotEmpty() && sorted.all { it.path in selected }
    val subtitle: String? = when {
        ui.scanning && sorted.isEmpty() -> stringResource(R.string.home_category_scanning)
        sorted.isNotEmpty() -> stringResource(
            R.string.category_total_size,
            FileSizeFormat.format(sorted.sumOf { it.size }),
        )
        else -> null
    }

    FilesBackdrop {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = palette.text,
            snackbarHost = { FilesSnackbarHost(snackbarHostState) },
            topBar = {
                AnimatedContent(
                    targetState = selecting,
                    transitionSpec = {
                        fadeIn(tween(durationMillis = 180)) togetherWith fadeOut(tween(durationMillis = 120))
                    },
                    label = "categoryTopBar",
                ) { isSelecting ->
                    if (isSelecting) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeaderIconButton(
                                icon = FilesIconKind.Back,
                                contentDescription = stringResource(R.string.browser_back),
                                onClick = { viewModel.back() },
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (subtitle != null) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                        maxLines = 1,
                                    )
                                }
                            }
                            HeaderIconButton(
                                icon = FilesIconKind.Refresh,
                                contentDescription = stringResource(R.string.home_refresh),
                                onClick = { viewModel.refreshCategory() },
                            )
                        }
                    }
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = selecting || clipboard != null,
                    enter = slideInVertically(tween(durationMillis = 260)) { it / 2 } + fadeIn(tween(durationMillis = 200)),
                    exit = slideOutVertically(tween(durationMillis = 180)) { it / 2 } + fadeOut(tween(durationMillis = 120)),
                ) {
                    if (selecting) {
                        SelectionBar(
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
                    } else if (clipboard != null) {
                        ClipboardBar(
                            clipboard = clipboard,
                            canPaste = false,
                            onPaste = {},
                            onClear = { viewModel.clearClipboard() },
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (sorted.isNotEmpty()) {
                    ListMetaBar(
                        text = stringResource(R.string.browser_count, sorted.size),
                        sort = state.sort,
                        onSortClick = { showSort = true },
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                ) {
                    when {
                        sorted.isEmpty() && (ui.scanning || ui.loading) -> ScanningState()
                        sorted.isEmpty() -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                title = stringResource(R.string.category_empty_title),
                                description = stringResource(R.string.category_empty_desc, label),
                                icon = category.iconKind(),
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            if (ui.truncated) {
                                item(key = "truncated") {
                                    BannerText(
                                        text = stringResource(R.string.category_truncated, StorageScanner.DEFAULT_MAX_FILES),
                                    )
                                }
                            }
                            itemsIndexed(sorted, key = { _, entry -> entry.path }) { index, entry ->
                                FileRow(
                                    entry = entry,
                                    modifier = Modifier
                                        .animateItem()
                                        .staggeredEntrance(index + if (ui.truncated) 1 else 0),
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

@Composable
private fun ScanningState() {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .padding(bottom = 56.dp)
            .staggeredEntrance(0),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(palette.accentSoft.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(40.dp),
                color = palette.accent,
                strokeWidth = 3.dp,
                trackColor = palette.accentSoft,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.category_scanning_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.category_scanning_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BannerText(text: String) {
    val palette = LocalFilesPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Control)
            .background(palette.accentSoft)
            .border(1.dp, palette.onAccentSoft.copy(alpha = 0.12f), FilesShapes.Control)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilesIcon(
            kind = FilesIconKind.Info,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = palette.onAccentSoft,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.onAccentSoft,
            modifier = Modifier.weight(1f),
        )
    }
}
