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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.zenkit.files.domain.AnalysisListTarget
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.KindBadge
import com.zenkit.files.ui.components.kind
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.locationSubtitle
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette

@Composable
fun AnalysisListScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val ui = state.analysis
    val target = ui.target
    val title = when (target) {
        is AnalysisListTarget.Kind -> stringResource(target.kind.labelRes())
        else -> stringResource(R.string.analysis_large_title)
    }
    val totalBytes = ui.listEntries.sumOf { it.size.coerceAtLeast(0L) }
    val subtitle = when {
        ui.listEntries.isEmpty() -> null
        target == AnalysisListTarget.Large -> stringResource(R.string.analysis_large_subtitle, ui.listEntries.size)
        else -> stringResource(
            R.string.analysis_list_subtitle,
            ui.listEntries.size,
            FileSizeFormat.format(totalBytes),
        )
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
                            text = title,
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
                    ui.listEntries.isEmpty() && (ui.scanning || ui.loading) -> AnalysisLoadingState()

                    ui.listEntries.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.analysis_list_empty),
                            description = stringResource(R.string.analysis_empty_desc),
                            icon = FilesIconKind.Chart,
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (ui.scanning) {
                            item(key = "scanning") {
                                AnalysisNotice(stringResource(R.string.analysis_scanning))
                            }
                        }
                        if (ui.truncated) {
                            item(key = "truncated") {
                                AnalysisNotice(
                                    stringResource(R.string.analysis_truncated, StorageScanner.DEFAULT_MAX_FILES),
                                )
                            }
                        }
                        itemsIndexed(ui.listEntries, key = { _, entry -> entry.path }) { _, entry ->
                            AnalysisFileRow(
                                root = state.storageRoot,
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

@Composable
internal fun AnalysisFileRow(
    root: String,
    entry: FileEntry,
    onLocate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val location = locationSubtitle(root, entry)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FilesShapes.Row)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Row)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindBadge(kind = entry.kind(), size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${FileSizeFormat.format(entry.size)} · $location",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        AnalysisAction(
            label = stringResource(R.string.analysis_locate),
            color = palette.accentText,
            onClick = onLocate,
        )
        Spacer(Modifier.width(2.dp))
        AnalysisAction(
            label = stringResource(R.string.analysis_delete),
            color = palette.danger,
            onClick = onDelete,
        )
    }
}

@Composable
private fun AnalysisAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(FilesShapes.Pill)
            .pressClickable(
                role = Role.Button,
                pressedScale = 0.94f,
                haptic = false,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}
