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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.zenkit.files.domain.FileClassifier
import com.zenkit.files.domain.FileTimeFormat
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.TrashItem
import com.zenkit.files.ui.components.EmptyState
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.FilesSnackbarHost
import com.zenkit.files.ui.components.HeaderIconButton
import com.zenkit.files.ui.components.KindBadge
import com.zenkit.files.ui.components.labelRes
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import java.time.ZoneId

@Composable
fun TrashScreen(
    state: FilesUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: FilesViewModel,
) {
    val palette = LocalFilesPalette.current
    val ui = state.trash
    val now = remember(ui.items) { System.currentTimeMillis() }
    val zone = remember { ZoneId.systemDefault() }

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
                            text = stringResource(R.string.trash_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.trash_subtitle, ui.items.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 1,
                        )
                    }
                    HeaderIconButton(
                        icon = FilesIconKind.Refresh,
                        contentDescription = stringResource(R.string.home_refresh),
                        onClick = { viewModel.refreshTrash() },
                    )
                    if (ui.items.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        HeaderIconButton(
                            icon = FilesIconKind.Trash,
                            contentDescription = stringResource(R.string.trash_clear),
                            onClick = { viewModel.requestClearTrash() },
                            tint = palette.danger,
                        )
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when {
                    ui.items.isEmpty() && ui.loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = palette.accent,
                            strokeWidth = 3.dp,
                        )
                    }

                    ui.items.isEmpty() && ui.error != null -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(ui.error.labelRes()),
                            description = stringResource(R.string.trash_empty_desc),
                            icon = FilesIconKind.Warning,
                        )
                    }

                    ui.items.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.trash_empty_title),
                            description = stringResource(R.string.trash_empty_desc),
                            icon = FilesIconKind.Trash,
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        item(key = "actions") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(FilesShapes.Control)
                                    .background(palette.surface)
                                    .border(1.dp, palette.hairline, FilesShapes.Control)
                                    .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.browser_count, ui.items.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.muted,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { viewModel.restoreAllTrash() }) {
                                    Text(
                                        text = stringResource(R.string.trash_restore_all),
                                        color = palette.accentText,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        items(ui.items, key = { it.batchId + "/" + it.id }) { item ->
                            TrashRow(
                                item = item,
                                now = now,
                                zone = zone,
                                onRename = { viewModel.requestTrashRename(item) },
                                onRestore = { viewModel.restoreTrashItem(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashRow(
    item: TrashItem,
    now: Long,
    zone: ZoneId,
    onRename: () -> Unit,
    onRestore: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val name = PathUtils.nameOf(item.originalPath).ifEmpty { item.originalPath }
    val kind = FileClassifier.kindOf(name, item.isDirectory)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FilesShapes.Row)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Row)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindBadge(kind = kind, size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.originalPath,
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.trash_deleted_at, FileTimeFormat.format(item.deletedAt, now, zone)),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.dialog_rename_title),
            style = MaterialTheme.typography.labelMedium,
            color = palette.body,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(FilesShapes.Pill)
                .pressClickable(role = Role.Button, pressedScale = 0.94f, onClick = onRename)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = stringResource(R.string.trash_restore),
            style = MaterialTheme.typography.labelMedium,
            color = palette.accentText,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(FilesShapes.Pill)
                .pressClickable(role = Role.Button, pressedScale = 0.94f, onClick = onRestore)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
