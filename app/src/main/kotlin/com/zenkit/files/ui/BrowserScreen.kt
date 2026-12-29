package com.zenkit.files.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.domain.FileSearch
import com.zenkit.files.domain.FileSorter
import com.zenkit.files.ui.components.AccentPillButton
import com.zenkit.files.ui.components.ClipboardBar
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FileRow
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesLoading
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.ListMetaBar
import com.zenkit.files.ui.components.SearchField
import com.zenkit.files.ui.components.SelectionBar
import com.zenkit.files.ui.components.SortSheet
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.components.sortChipText
import com.zenkit.files.ui.components.staggeredEntrance
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import kotlinx.coroutines.flow.first

@Composable
fun BrowserScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val browser = state.browser
    val selecting = state.selecting
    val selected = state.selected
    val clipboard = state.clipboard
    var showMenu by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }

    val sorted = remember(browser.entries, state.sort) { FileSorter.sort(browser.entries, state.sort) }
    val visible = remember(sorted, browser.query) { FileSearch.filter(sorted, browser.query) }
    val error = browser.error
    val searchActive = browser.query.isNotBlank()
    val allSelected = visible.isNotEmpty() && visible.all { it.path in selected }

    val title = browser.crumbs.lastOrNull()?.name ?: stringResource(R.string.browser_root_name)
    val rootLabel = stringResource(R.string.browser_root_name)
    val relativePath = browser.crumbs.drop(1).joinToString("/") { it.name }
    val locationText = if (relativePath.isEmpty()) {
        stringResource(R.string.browser_root_subtitle)
    } else {
        "$rootLabel/$relativePath"
    }
    val subtitle = if (browser.loading && browser.entries.isEmpty()) {
        stringResource(R.string.browser_loading)
    } else {
        locationText
    }
    val metaText = if (searchActive) {
        stringResource(R.string.browser_count_filtered, visible.size, browser.totalCount)
    } else {
        stringResource(R.string.browser_count, browser.totalCount)
    }

    FilesBackdrop {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = Color.Transparent,
            contentColor = palette.text,
            snackbarHost = { FilesSnackbarHost(snackbarHostState) },
            topBar = {
                AnimatedContent(
                    targetState = selecting,
                    transitionSpec = {
                        fadeIn(tween(durationMillis = 180)) togetherWith fadeOut(tween(durationMillis = 120))
                    },
                    label = "browserTopBar",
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
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!browser.searchMode) {
                                HeaderIconButton(
                                    icon = FilesIconKind.Search,
                                    contentDescription = stringResource(R.string.browser_search_hint),
                                    onClick = { viewModel.toggleBrowserSearch() },
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Box {
                                HeaderIconButton(
                                    icon = FilesIconKind.More,
                                    contentDescription = stringResource(R.string.browser_more),
                                    onClick = { showMenu = true },
                                )
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    shape = FilesShapes.Menu,
                                    containerColor = palette.surfaceHigh,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 12.dp,
                                    border = BorderStroke(1.dp, palette.hairline),
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_new_folder), color = palette.text) },
                                        leadingIcon = {
                                            FilesIcon(FilesIconKind.FolderPlus, null, Modifier.size(19.dp), palette.body, 1.9.dp)
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.requestNewFolder()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_sort), color = palette.text) },
                                        leadingIcon = {
                                            FilesIcon(FilesIconKind.Sort, null, Modifier.size(19.dp), palette.body, 1.9.dp)
                                        },
                                        trailingIcon = {
                                            Text(
                                                text = sortChipText(state.sort),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.muted,
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            showSort = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_select_all), color = palette.text) },
                                        leadingIcon = {
                                            FilesIcon(FilesIconKind.Check, null, Modifier.size(19.dp), palette.body, 1.9.dp)
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.selectAll()
                                        },
                                        enabled = visible.isNotEmpty(),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_refresh), color = palette.text) },
                                        leadingIcon = {
                                            FilesIcon(FilesIconKind.Refresh, null, Modifier.size(19.dp), palette.body, 1.9.dp)
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.refreshBrowser()
                                        },
                                    )
                                }
                            }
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
                            canPaste = state.operation == null,
                            onPaste = { viewModel.paste(browser.dir) },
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
                // 面包屑导航
                val crumbScroll = rememberScrollState()
                LaunchedEffect(browser.crumbs) {
                    val max = snapshotFlow { crumbScroll.maxValue }.first { it > 0 }
                    crumbScroll.animateScrollTo(max)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(crumbScroll)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    browser.crumbs.forEachIndexed { index, crumb ->
                        if (index > 0) {
                            FilesIcon(
                                kind = FilesIconKind.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(12.dp),
                                tint = palette.muted.copy(alpha = 0.55f),
                                strokeWidth = 2.dp,
                            )
                        }
                        val last = index == browser.crumbs.lastIndex
                        val crumbBg by animateColorAsState(
                            targetValue = if (last) palette.accentSoft else palette.surfaceHigh,
                            animationSpec = tween(durationMillis = 200),
                            label = "crumbBg",
                        )
                        val crumbFg by animateColorAsState(
                            targetValue = if (last) palette.onAccentSoft else palette.body,
                            animationSpec = tween(durationMillis = 200),
                            label = "crumbFg",
                        )
                        Box(
                            modifier = Modifier
                                .clip(FilesShapes.Pill)
                                .background(crumbBg)
                                .then(
                                    if (last) {
                                        Modifier
                                    } else {
                                        Modifier
                                            .border(1.dp, palette.hairline, FilesShapes.Pill)
                                            .pressClickable(
                                                role = Role.Button,
                                                pressedScale = 0.93f,
                                                onClick = { viewModel.openDirectory(crumb.path) },
                                            )
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = crumb.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = crumbFg,
                                fontWeight = if (last) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                // 文件夹内搜索
                AnimatedVisibility(
                    visible = browser.searchMode,
                    enter = fadeIn(tween(durationMillis = 200)) + expandVertically(tween(durationMillis = 220)),
                    exit = fadeOut(tween(durationMillis = 120)) + shrinkVertically(tween(durationMillis = 180)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SearchField(
                            value = browser.query,
                            onValueChange = { viewModel.setBrowserQuery(it) },
                            hint = stringResource(R.string.browser_search_hint),
                            clearDescription = stringResource(R.string.browser_clear_search),
                            onClear = { viewModel.clearBrowserQuery() },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.browser_search_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentText,
                            modifier = Modifier
                                .clip(FilesShapes.Pill)
                                .pressClickable(role = Role.Button, pressedScale = 0.92f, onClick = { viewModel.toggleBrowserSearch() })
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                // 排序条：左侧数量 / 右侧排序入口
                if (browser.entries.isNotEmpty() || searchActive) {
                    ListMetaBar(
                        text = metaText,
                        sort = state.sort,
                        onSortClick = { showSort = true },
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        browser.loading && browser.entries.isEmpty() -> FilesLoading()
                        error != null && browser.entries.isEmpty() -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            EmptyState(
                                title = stringResource(R.string.browser_error_title),
                                description = stringResource(error.labelRes()),
                                icon = FilesIconKind.Warning,
                            )
                            AccentPillButton(
                                text = stringResource(R.string.browser_retry),
                                onClick = { viewModel.refreshBrowser() },
                            )
                        }
                        visible.isEmpty() -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (searchActive) {
                                EmptyState(
                                    title = stringResource(R.string.browser_no_match_title),
                                    description = stringResource(R.string.browser_no_match_desc),
                                    icon = FilesIconKind.Search,
                                )
                            } else {
                                EmptyState(
                                    title = stringResource(R.string.browser_empty_title),
                                    description = stringResource(R.string.browser_empty_desc),
                                    icon = FilesIconKind.Folder,
                                )
                                AccentPillButton(
                                    text = stringResource(R.string.menu_new_folder),
                                    onClick = { viewModel.requestNewFolder() },
                                )
                            }
                        }
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            itemsIndexed(visible, key = { _, entry -> entry.path }) { index, entry ->
                                FileRow(
                                    entry = entry,
                                    modifier = Modifier
                                        .animateItem()
                                        .staggeredEntrance(index),
                                    selecting = selecting,
                                    selected = entry.path in selected,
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
