package com.zenkit.files.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.domain.FileKind
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.FolderUsage
import com.zenkit.files.domain.StorageAnalysis
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.domain.TypeUsage
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.iconKind
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import com.zenkit.files.ui.theme.kindTone
import kotlin.math.roundToInt

@Composable
fun StorageAnalysisScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val ui = state.analysis
    val analysis = ui.analysis
    val root = state.storageRoot
    val subtitle = when {
        analysis != null -> stringResource(
            R.string.analysis_total,
            FileSizeFormat.format(analysis.totalBytes),
            analysis.totalFiles,
        )
        ui.scanning || ui.loading -> stringResource(R.string.analysis_scanning)
        else -> null
    }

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
                            text = stringResource(R.string.analysis_title),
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
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HeaderIconButton(
                        icon = FilesIconKind.Refresh,
                        contentDescription = stringResource(R.string.analysis_refresh),
                        onClick = { viewModel.refreshAnalysis() },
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
                    analysis == null && (ui.scanning || ui.loading) -> AnalysisLoadingState()

                    analysis == null || analysis.totalFiles == 0 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.analysis_empty_title),
                            description = stringResource(R.string.analysis_empty_desc),
                            icon = FilesIconKind.Chart,
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (ui.scanning) {
                            item(key = "scanning") {
                                AnalysisNotice(stringResource(R.string.analysis_scanning))
                            }
                        }
                        if (ui.truncated) {
                            item(key = "truncated") {
                                AnalysisNotice(stringResource(R.string.analysis_truncated, StorageScanner.DEFAULT_MAX_FILES))
                            }
                        }
                        item(key = "summary") {
                            AnalysisSummaryCard(analysis = analysis, scanning = ui.scanning)
                        }
                        item(key = "types") {
                            TypeUsageSection(
                                analysis = analysis,
                                onKindClick = viewModel::openAnalysisKind,
                            )
                        }
                        item(key = "folders") {
                            FolderUsageSection(
                                folders = analysis.folders,
                                totalBytes = analysis.totalBytes,
                                onFolderClick = viewModel::openAnalysisFolder,
                            )
                        }
                        if (analysis.largeFiles.isNotEmpty()) {
                            item(key = "large_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 2.dp, top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.analysis_large_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.text,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = stringResource(R.string.analysis_large_more),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(FilesShapes.Pill)
                                            .pressClickable(
                                                role = Role.Button,
                                                pressedScale = 0.94f,
                                                haptic = false,
                                                onClick = { viewModel.openLargeFiles() },
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            items(
                                items = analysis.largeFiles.take(OVERVIEW_LARGE_LIMIT),
                                key = { "large_${it.path}" },
                            ) { entry ->
                                AnalysisFileRow(
                                    root = root,
                                    entry = entry,
                                    onLocate = { viewModel.locateAnalysisEntry(entry) },
                                    onDelete = { viewModel.requestDelete(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val OVERVIEW_LARGE_LIMIT = 8

@Composable
private fun AnalysisSummaryCard(
    analysis: StorageAnalysis,
    scanning: Boolean,
) {
    val palette = LocalFilesPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Panel)
            .background(
                Brush.linearGradient(
                    listOf(palette.accentSoft.copy(alpha = 0.6f), palette.surface),
                ),
            )
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(FilesShapes.Badge)
                .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep))),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.Chart,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = palette.onAccent,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = FileSizeFormat.format(analysis.totalBytes),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.analysis_folder_files, analysis.totalFiles),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
            )
        }
        if (scanning) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = palette.accent,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun TypeUsageSection(
    analysis: StorageAnalysis,
    onKindClick: (FileKind) -> Unit,
) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(
            text = stringResource(R.string.analysis_types_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
        )
        Spacer(Modifier.height(12.dp))
        TypeDonutChart(
            types = analysis.types,
            totalBytes = analysis.totalBytes,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            analysis.types.forEach { usage ->
                TypeUsageRow(
                    usage = usage,
                    totalBytes = analysis.totalBytes,
                    onClick = { onKindClick(usage.kind) },
                )
            }
        }
    }
}

@Composable
private fun TypeDonutChart(
    types: List<TypeUsage>,
    totalBytes: Long,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val slices = types.filter { it.totalBytes > 0L }
    val chartDescription = stringResource(R.string.analysis_chart_desc)
    Box(
        modifier = modifier.size(152.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = chartDescription },
        ) {
            val strokeWidth = 22.dp.toPx()
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            drawArc(
                color = palette.track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = style,
            )
            if (totalBytes > 0L && slices.isNotEmpty()) {
                var startAngle = -90f
                slices.forEach { usage ->
                    val sweep = usage.totalBytes.toFloat() / totalBytes.toFloat() * 360f
                    val gap = if (slices.size > 1) 2f else 0f
                    drawArc(
                        color = kindTone(usage.kind, palette).foreground,
                        startAngle = startAngle,
                        sweepAngle = (sweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = style,
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.analysis_chart_total),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = FileSizeFormat.format(totalBytes),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TypeUsageRow(
    usage: TypeUsage,
    totalBytes: Long,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val tone = kindTone(usage.kind, palette)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Row)
            .pressClickable(
                role = Role.Button,
                pressedScale = 0.97f,
                haptic = false,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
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
                kind = usage.kind.iconKind(),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = tone.foreground,
                strokeWidth = 1.8.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(usage.kind.labelRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.analysis_type_count,
                    usage.count,
                    FileSizeFormat.format(usage.totalBytes),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.analysis_ratio, percentOf(usage.totalBytes, totalBytes)),
            style = MaterialTheme.typography.labelMedium,
            color = palette.body,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(4.dp))
        FilesIcon(
            kind = FilesIconKind.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = palette.muted,
            strokeWidth = 2.2.dp,
        )
    }
}

@Composable
private fun FolderUsageSection(
    folders: List<FolderUsage>,
    totalBytes: Long,
    onFolderClick: (String, Boolean) -> Unit,
) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(
            text = stringResource(R.string.analysis_folders_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
        )
        Spacer(Modifier.height(8.dp))
        if (folders.isEmpty()) {
            Text(
                text = stringResource(R.string.analysis_empty_title),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                folders.forEach { folder ->
                    FolderUsageRow(
                        folder = folder,
                        totalBytes = totalBytes,
                        onClick = { onFolderClick(folder.path, folder.isRoot) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderUsageRow(
    folder: FolderUsage,
    totalBytes: Long,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val label = if (folder.isRoot) {
        stringResource(R.string.analysis_folder_root)
    } else {
        folder.name
    }
    val ratio = if (totalBytes > 0L) {
        (folder.totalBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Row)
            .pressClickable(
                role = Role.Button,
                pressedScale = 0.97f,
                haptic = false,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = FileSizeFormat.format(folder.totalBytes),
                style = MaterialTheme.typography.labelMedium,
                color = palette.text,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.analysis_ratio, percentOf(folder.totalBytes, totalBytes)),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(FilesShapes.Pill)
                .background(palette.track),
        ) {
            if (ratio > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .clip(FilesShapes.Pill)
                        .background(Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep))),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.analysis_folder_files, folder.fileCount),
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
        )
    }
}

@Composable
internal fun AnalysisNotice(text: String) {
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

@Composable
internal fun AnalysisLoadingState() {
    val palette = LocalFilesPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = palette.accent,
                    strokeWidth = 3.dp,
                    trackColor = palette.accentSoft,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.analysis_scanning),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        }
    }
}

internal fun percentOf(value: Long, total: Long): Int {
    if (total <= 0L) return 0
    return ((value.coerceAtLeast(0L).toDouble() / total.toDouble()) * 100.0).roundToInt()
}
