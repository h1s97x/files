package com.zenkit.files.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.files.BuildConfig
import com.zenkit.files.R
import com.zenkit.files.domain.CategorySummary
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileClassifier
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.RecentFile
import com.zenkit.files.domain.StorageStats
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.StorageBar
import com.zenkit.files.ui.components.iconKind
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.components.staggeredEntrance
import com.zenkit.files.ui.components.toneKind
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import com.zenkit.files.ui.theme.kindTone
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val home = state.home

    FilesBackdrop {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = palette.text,
            snackbarHost = { FilesSnackbarHost(snackbarHostState) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.text,
                        modifier = Modifier
                            .weight(1f)
                            .staggeredEntrance(0, stepMillis = 0),
                    )
                    HeaderIconButton(
                        icon = FilesIconKind.Settings,
                        contentDescription = stringResource(R.string.home_appearance),
                        onClick = { viewModel.openAppearance() },
                    )
                    Spacer(Modifier.width(8.dp))
                    HeaderIconButton(
                        icon = FilesIconKind.Search,
                        contentDescription = stringResource(R.string.home_search),
                        onClick = { viewModel.openSearch() },
                    )
                    Spacer(Modifier.width(8.dp))
                    HeaderIconButton(
                        icon = FilesIconKind.Refresh,
                        contentDescription = stringResource(R.string.home_refresh),
                        onClick = { viewModel.refreshHome() },
                    )
                }
            },
        ) { padding ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "storage") {
                    StorageCard(
                        stats = home.stats,
                        error = home.statsError,
                        onClick = { viewModel.openRoot() },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "analysis") {
                    AnalysisEntryCard(
                        onClick = { viewModel.openAnalysis() },
                        modifier = Modifier.staggeredEntrance(1),
                    )
                }
                if (state.recent.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "recent") {
                        RecentSection(
                            items = state.recent,
                            root = state.storageRoot,
                            onOpen = viewModel::openRecent,
                            onClear = viewModel::clearRecent,
                            modifier = Modifier.staggeredEntrance(1),
                        )
                    }
                }
                if (state.trashCount > 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "trash") {
                        TrashEntryCard(
                            count = state.trashCount,
                            onClick = { viewModel.openTrash() },
                            modifier = Modifier.staggeredEntrance(1),
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "category_header") {
                    val statusText = when {
                        home.scanning -> stringResource(R.string.home_category_scanning)
                        home.truncated -> stringResource(R.string.home_scan_truncated, home.fileCount)
                        home.indexReady -> stringResource(R.string.home_scan_ready, home.fileCount)
                        else -> null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 2.dp, top = 12.dp, bottom = 2.dp)
                            .staggeredEntrance(1),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_category_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                        )
                        Spacer(Modifier.weight(1f))
                        if (statusText != null) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                items(items = HomeCategory.entries, key = { it.name }) { category ->
                    CategoryCard(
                        category = category,
                        summary = home.summary[category],
                        scanning = home.scanning,
                        index = 2 + category.ordinal,
                        onClick = { viewModel.openCategory(category) },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "privacy") {
                    PrivacyFooter(modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun RecentSection(
    items: List<RecentFile>,
    root: String,
    onOpen: (RecentFile) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val rootLabel = stringResource(R.string.browser_root_name)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.home_recent_title),
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_recent_clear),
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentText,
                modifier = Modifier
                    .clip(FilesShapes.Pill)
                    .pressClickable(role = Role.Button, haptic = false, onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        items.take(5).forEach { file ->
            val kind = FileClassifier.kindOf(file.name, isDirectory = false)
            val tone = kindTone(kind, palette)
            val parent = PathUtils.parent(file.path)
            val rel = if (parent == null) "" else PathUtils.relativeTo(root, parent)
            val location = if (rel.isEmpty()) rootLabel else "$rootLabel/$rel"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(FilesShapes.Row)
                    .pressClickable(role = Role.Button, pressedScale = 0.97f, haptic = false) { onOpen(file) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(FilesShapes.Inner)
                        .background(tone.background),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = kind.iconKind(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = tone.foreground,
                        strokeWidth = 1.8.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = location,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalysisEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .pressClickable(role = Role.Button, pressedScale = 0.97f, haptic = false, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(FilesShapes.Inner)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.Chart,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.onAccentSoft,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_analysis_title),
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
            )
            Text(
                text = stringResource(R.string.home_analysis_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.surfaceHigh.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.muted,
                strokeWidth = 2.2.dp,
            )
        }
    }
}

@Composable
private fun TrashEntryCard(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .pressClickable(role = Role.Button, pressedScale = 0.97f, haptic = false, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(FilesShapes.Inner)
                .background(palette.dangerSoft),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.Trash,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.danger,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_trash_title),
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
            )
            Text(
                text = stringResource(R.string.home_trash_count, count),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.surfaceHigh.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.muted,
                strokeWidth = 2.2.dp,
            )
        }
    }
}

@Composable
private fun StorageCard(
    stats: StorageStats?,
    error: ErrorKind?,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val shape = FilesShapes.Panel
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(0, stepMillis = 0)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        lerp(palette.surface, palette.accentSoft, 0.42f),
                        palette.surface,
                    ),
                ),
            )
            .border(1.dp, palette.hairline, shape)
            .pressClickable(role = Role.Button, pressedScale = 0.985f, haptic = false, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(FilesShapes.Badge)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep))),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = FilesIconKind.Storage,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = palette.onAccent,
                    strokeWidth = 1.9.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_storage_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        stats != null -> stringResource(
                            R.string.home_storage_used,
                            FileSizeFormat.format(stats.usedBytes),
                            FileSizeFormat.format(stats.totalBytes),
                        )
                        error != null -> stringResource(R.string.home_storage_error)
                        else -> stringResource(R.string.home_storage_loading)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (stats == null && error != null) palette.danger else palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceHigh.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = FilesIconKind.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.muted,
                    strokeWidth = 2.2.dp,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        if (stats != null) {
            StorageBar(stats, height = 10.dp, trackColor = palette.track)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(FilesShapes.Pill)
                        .background(palette.accentSoft)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_storage_ratio, (stats.usedRatio * 100f).roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onAccentSoft,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.home_storage_available, FileSizeFormat.format(stats.availableBytes)),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(FilesShapes.Pill)
                    .background(palette.track),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.home_storage_available, "—"),
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
            )
        }
    }
}

@Composable
private fun CategoryCard(
    category: HomeCategory,
    summary: CategorySummary?,
    scanning: Boolean,
    index: Int,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val tone = kindTone(category.toneKind(), palette)
    val countText = when {
        summary != null && summary.count > 0 -> stringResource(
            R.string.home_category_count,
            summary.count,
            FileSizeFormat.format(summary.totalBytes),
        )
        summary != null -> stringResource(R.string.home_category_empty)
        scanning -> stringResource(R.string.home_category_scanning)
        else -> "—"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index)
            .heightIn(min = 108.dp)
            .clip(FilesShapes.Card)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Card)
            .pressClickable(role = Role.Button, pressedScale = 0.94f, haptic = true, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(FilesShapes.Badge)
                .background(
                    Brush.linearGradient(
                        listOf(tone.background, lerp(tone.background, tone.foreground, 0.14f)),
                    ),
                )
                .border(1.dp, tone.foreground.copy(alpha = 0.10f), FilesShapes.Badge),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = category.iconKind(),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = tone.foreground,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(category.labelRes()),
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PrivacyFooter(modifier: Modifier = Modifier) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .staggeredEntrance(8),
        shape = FilesShapes.Panel,
        color = palette.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.onAccentSoft,
                        strokeWidth = 1.9.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_privacy_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_privacy_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.home_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
