package com.zenkit.files.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.files.BuildConfig
import com.zenkit.files.R
import com.zenkit.files.domain.CategorySummary
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.StorageStats
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.StorageBar
import com.zenkit.files.ui.components.iconKind
import com.zenkit.files.ui.components.labelRes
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    modifier = Modifier.weight(1f),
                )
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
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
                        .padding(top = 10.dp, bottom = 2.dp),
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
                    onClick = { viewModel.openCategory(category) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "privacy") {
                PrivacyFooter(modifier = Modifier.padding(top = 10.dp))
            }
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Panel)
            .clickable(onClick = onClick),
        shape = FilesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(FilesShapes.Badge)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Storage,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = palette.onAccentSoft,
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
                FilesIcon(
                    kind = FilesIconKind.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.muted.copy(alpha = 0.7f),
                    strokeWidth = 2.dp,
                )
            }
            Spacer(Modifier.height(14.dp))
            if (stats != null) {
                StorageBar(stats)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.home_storage_ratio, (stats.usedRatio * 100f).roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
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
                        .height(8.dp)
                        .clip(FilesShapes.Pill)
                        .background(palette.hairline),
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: HomeCategory,
    summary: CategorySummary?,
    scanning: Boolean,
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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 98.dp)
            .clip(FilesShapes.Card)
            .clickable(onClick = onClick),
        shape = FilesShapes.Card,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(FilesShapes.Badge)
                    .background(tone.background),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = category.iconKind(),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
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
            Spacer(Modifier.height(2.dp))
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PrivacyFooter(modifier: Modifier = Modifier) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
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
            Spacer(Modifier.height(10.dp))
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
