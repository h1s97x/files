package com.zenkit.files.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.files.R
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ClipboardState
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileClassifier
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileKind
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.FileTimeFormat
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.SizeInfo
import com.zenkit.files.domain.SortField
import com.zenkit.files.domain.SortOrder
import com.zenkit.files.domain.SortSpec
import com.zenkit.files.domain.StorageStats
import com.zenkit.files.ui.NameIssue
import com.zenkit.files.ui.OpKind
import com.zenkit.files.ui.OperationUiState
import com.zenkit.files.ui.Overlay
import com.zenkit.files.ui.theme.FilesPalette
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import com.zenkit.files.ui.theme.kindTone
import java.time.ZoneId

// ---------- 文案映射 ----------

@StringRes
fun ErrorKind.labelRes(): Int = when (this) {
    ErrorKind.NOT_FOUND -> R.string.error_not_found
    ErrorKind.PERMISSION_DENIED -> R.string.error_permission_denied
    ErrorKind.ALREADY_EXISTS -> R.string.error_already_exists
    ErrorKind.INVALID_NAME -> R.string.error_invalid_name
    ErrorKind.NAME_TOO_LONG -> R.string.error_name_too_long
    ErrorKind.ILLEGAL_TARGET -> R.string.error_illegal_target
    ErrorKind.NO_SPACE -> R.string.error_no_space
    ErrorKind.CANCELLED -> R.string.error_cancelled
    ErrorKind.IO_ERROR -> R.string.error_io
}

@StringRes
fun NameError.labelRes(): Int = when (this) {
    NameError.BLANK -> R.string.name_error_blank
    NameError.RESERVED -> R.string.name_error_reserved
    NameError.INVALID_CHAR -> R.string.name_error_invalid_char
    NameError.TOO_LONG -> R.string.name_error_too_long
}

@Composable
fun nameIssueText(issue: NameIssue?): String? {
    if (issue == null) return null
    return when (issue) {
        is NameIssue.Invalid -> stringResource(issue.error.labelRes())
        is NameIssue.Failed -> stringResource(issue.kind.labelRes())
    }
}

@StringRes
fun HomeCategory.labelRes(): Int = when (this) {
    HomeCategory.DOWNLOAD -> R.string.home_category_download
    HomeCategory.IMAGES -> R.string.home_category_images
    HomeCategory.VIDEOS -> R.string.home_category_videos
    HomeCategory.AUDIO -> R.string.home_category_audio
    HomeCategory.DOCUMENTS -> R.string.home_category_documents
    HomeCategory.APPS -> R.string.home_category_apps
}

@StringRes
fun FileKind.labelRes(): Int = when (this) {
    FileKind.FOLDER -> R.string.kind_folder
    FileKind.IMAGE -> R.string.kind_image
    FileKind.VIDEO -> R.string.kind_video
    FileKind.AUDIO -> R.string.kind_audio
    FileKind.DOCUMENT -> R.string.kind_document
    FileKind.ARCHIVE -> R.string.kind_archive
    FileKind.APK -> R.string.kind_apk
    FileKind.OTHER -> R.string.kind_other
}

fun FileKind.iconKind(): FilesIconKind = when (this) {
    FileKind.FOLDER -> FilesIconKind.Folder
    FileKind.IMAGE -> FilesIconKind.Image
    FileKind.VIDEO -> FilesIconKind.Video
    FileKind.AUDIO -> FilesIconKind.Audio
    FileKind.DOCUMENT -> FilesIconKind.Document
    FileKind.ARCHIVE -> FilesIconKind.Archive
    FileKind.APK -> FilesIconKind.Apk
    FileKind.OTHER -> FilesIconKind.File
}

fun HomeCategory.iconKind(): FilesIconKind = when (this) {
    HomeCategory.DOWNLOAD -> FilesIconKind.Download
    HomeCategory.IMAGES -> FilesIconKind.Image
    HomeCategory.VIDEOS -> FilesIconKind.Video
    HomeCategory.AUDIO -> FilesIconKind.Audio
    HomeCategory.DOCUMENTS -> FilesIconKind.Document
    HomeCategory.APPS -> FilesIconKind.Apk
}

fun HomeCategory.toneKind(): FileKind = when (this) {
    HomeCategory.DOWNLOAD -> FileKind.FOLDER
    HomeCategory.IMAGES -> FileKind.IMAGE
    HomeCategory.VIDEOS -> FileKind.VIDEO
    HomeCategory.AUDIO -> FileKind.AUDIO
    HomeCategory.DOCUMENTS -> FileKind.DOCUMENT
    HomeCategory.APPS -> FileKind.APK
}

fun FileEntry.kind(): FileKind = FileClassifier.kindOf(this)

// ---------- 小部件 ----------

@Composable
fun HeaderIconButton(
    icon: FilesIconKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalFilesPalette.current.text,
    background: Color = LocalFilesPalette.current.surface,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        FilesIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint,
            strokeWidth = 2.dp,
        )
    }
}

@Composable
fun KindBadge(
    kind: FileKind,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val palette = LocalFilesPalette.current
    val tone = kindTone(kind, palette)
    Box(
        modifier = modifier
            .size(size)
            .clip(FilesShapes.Badge)
            .background(tone.background),
        contentAlignment = Alignment.Center,
    ) {
        FilesIcon(
            kind = kind.iconKind(),
            contentDescription = null,
            modifier = Modifier.size(size * 0.52f),
            tint = tone.foreground,
            strokeWidth = 1.9.dp,
        )
    }
}

@Composable
fun FilesLoading(modifier: Modifier = Modifier) {
    val palette = LocalFilesPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = palette.accent,
            strokeWidth = 3.dp,
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: FilesIconKind = FilesIconKind.Folder,
) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .background(palette.accentSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = palette.onAccentSoft,
                strokeWidth = 1.8.dp,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------- 文件行 ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    entry: FileEntry,
    modifier: Modifier = Modifier,
    selecting: Boolean = false,
    selected: Boolean = false,
    subtitleOverride: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val kind = entry.kind()
    val background = if (selected) palette.accentSoft else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(FilesShapes.Control)
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            SelectionMark(selected = selected)
            Spacer(Modifier.width(10.dp))
        }
        KindBadge(kind = kind)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                color = palette.text,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitleOverride ?: defaultSubtitle(entry),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!selecting && entry.isDirectory) {
            Spacer(Modifier.width(4.dp))
            FilesIcon(
                kind = FilesIconKind.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.muted.copy(alpha = 0.6f),
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun defaultSubtitle(entry: FileEntry): String {
    val now = remember { System.currentTimeMillis() }
    val time = FileTimeFormat.format(entry.lastModified, now)
    return if (entry.isDirectory) {
        "${stringResource(R.string.kind_folder)} · $time"
    } else {
        "${FileSizeFormat.format(entry.size)} · $time"
    }
}

@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalFilesPalette.current
    val description = stringResource(if (selected) R.string.cd_selected else R.string.cd_unselected)
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.background(palette.accent)
                } else {
                    Modifier.border(1.8.dp, palette.muted.copy(alpha = 0.7f), CircleShape)
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            FilesIcon(
                kind = FilesIconKind.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = palette.onAccent,
                strokeWidth = 2.4.dp,
            )
        }
    }
}

// ---------- 存储空间条 ----------

@Composable
fun StorageBar(
    stats: StorageStats,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
) {
    val palette = LocalFilesPalette.current
    val description = stringResource(R.string.cd_storage_usage)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(FilesShapes.Pill)
            .background(palette.hairline)
            .semantics { contentDescription = description },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(stats.usedRatio.coerceIn(0f, 1f))
                .height(height)
                .clip(FilesShapes.Pill)
                .background(if (stats.usedRatio > 0.9f) palette.danger else palette.accent),
        )
    }
}

// ---------- 对话框 ----------

@Composable
fun NameInputDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    issue: NameIssue?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    var text by remember(initialName) { mutableStateOf(initialName) }
    val errorText = nameIssueText(issue)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 300) text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dialog_name_hint), color = palette.muted) },
                    isError = errorText != null,
                    shape = FilesShapes.Control,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(text) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        cursorColor = palette.accent,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline,
                        errorBorderColor = palette.danger,
                        focusedContainerColor = palette.surfaceAlt,
                        unfocusedContainerColor = palette.surfaceAlt,
                        errorContainerColor = palette.surfaceAlt,
                    ),
                )
                if (errorText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorText,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
            ) {
                Text(text = confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.body),
            ) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = FilesShapes.Panel,
    )
}

@Composable
fun DeleteConfirmDialog(
    entries: List<FileEntry>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val hasFolder = entries.any { it.isDirectory }
    val message = if (entries.size == 1) {
        stringResource(R.string.dialog_delete_message_one, entries.first().name)
    } else {
        stringResource(R.string.dialog_delete_message_many, entries.size)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.dialog_delete_title), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                Text(text = message, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                if (hasFolder) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.dialog_delete_folder_note),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
            ) {
                Text(text = stringResource(R.string.dialog_delete_confirm), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.body),
            ) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = FilesShapes.Panel,
    )
}

@Composable
fun DetailsDialog(
    overlay: Overlay.Details,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val entry = overlay.entry
    val zone = remember { ZoneId.systemDefault() }
    val kind = entry.kind()
    val sizeText = when {
        overlay.loading -> stringResource(R.string.details_calculating)
        overlay.error != null -> stringResource(overlay.error.labelRes())
        overlay.size != null && entry.isDirectory -> stringResource(
            R.string.details_folder_summary,
            FileSizeFormat.format(overlay.size.totalBytes),
            overlay.size.fileCount,
            overlay.size.folderCount,
        )
        overlay.size != null -> FileSizeFormat.format(overlay.size.totalBytes)
        else -> stringResource(R.string.details_calculating)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KindBadge(kind = kind, size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.dialog_details_title),
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                DetailRow(label = stringResource(R.string.details_name), value = entry.name)
                DetailRow(label = stringResource(R.string.details_type), value = stringResource(kind.labelRes()))
                DetailRow(label = stringResource(R.string.details_size), value = sizeText)
                DetailRow(
                    label = stringResource(R.string.details_modified),
                    value = FileTimeFormat.formatFull(entry.lastModified, zone),
                )
                DetailRow(
                    label = stringResource(R.string.details_path),
                    value = entry.path,
                    monospace = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
            ) {
                Text(text = stringResource(R.string.details_close), fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = FilesShapes.Panel,
    )
}

@Composable
private fun DetailRow(label: String, value: String, monospace: Boolean = false) {
    val palette = LocalFilesPalette.current
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            color = palette.muted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = palette.text,
            fontFamily = if (monospace) FontFamily.Monospace else null,
            fontSize = if (monospace) 12.sp else 14.sp,
        )
    }
}

@Composable
fun OperationDialog(
    op: OperationUiState,
    onCancel: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val title = when (op.kind) {
        OpKind.DELETE -> stringResource(R.string.op_delete)
        OpKind.PASTE -> stringResource(
            if (op.pasteMode == ClipboardMode.CUT) R.string.op_paste_cut else R.string.op_paste_copy,
        )
    }
    AlertDialog(
        onDismissRequest = { },
        title = {
            Text(text = title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { op.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(FilesShapes.Pill),
                    color = palette.accent,
                    trackColor = palette.hairline,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.op_progress_items, op.itemIndex, op.itemCount),
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = op.itemName,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (op.kind == OpKind.PASTE && op.totalBytes > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.op_progress_detail,
                            FileSizeFormat.format(op.bytesCopied),
                            FileSizeFormat.format(op.totalBytes),
                        ),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        },
        confirmButton = {
            if (op.kind == OpKind.PASTE) {
                TextButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.body),
                ) {
                    Text(text = stringResource(R.string.op_cancel))
                }
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = FilesShapes.Panel,
    )
}

// ---------- 底部：剪贴板条与多选栏 ----------

@Composable
fun ClipboardBar(
    clipboard: ClipboardState,
    canPaste: Boolean,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Card,
        color = palette.surface,
        contentColor = palette.text,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilesIcon(
                kind = if (clipboard.mode == ClipboardMode.COPY) FilesIconKind.Copy else FilesIconKind.Cut,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.onAccentSoft,
                strokeWidth = 1.9.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (clipboard.mode == ClipboardMode.COPY) R.string.clipboard_copy_bar else R.string.clipboard_cut_bar,
                    clipboard.paths.size,
                ),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = palette.body,
                modifier = Modifier.weight(1f),
            )
            if (canPaste) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = FilesShapes.Pill,
                    color = palette.accent,
                    contentColor = palette.onAccent,
                    modifier = Modifier
                        .clip(FilesShapes.Pill)
                        .clickable(onClick = onPaste),
                ) {
                    Text(
                        text = stringResource(
                            if (clipboard.mode == ClipboardMode.COPY) R.string.clipboard_paste_here else R.string.clipboard_paste_here_cut,
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.clipboard_target_tip),
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
            Spacer(Modifier.width(4.dp))
            HeaderIconButton(
                icon = FilesIconKind.Close,
                contentDescription = stringResource(R.string.clipboard_clear),
                onClick = onClear,
                background = Color.Transparent,
                tint = palette.muted,
            )
        }
    }
}

@Composable
fun SelectionBar(
    count: Int,
    single: Boolean,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Card,
        color = palette.surface,
        contentColor = palette.text,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = stringResource(R.string.selection_count, count),
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                color = palette.muted,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectionAction(R.string.selection_copy, FilesIconKind.Copy, palette.text, onCopy)
                SelectionAction(R.string.selection_cut, FilesIconKind.Cut, palette.text, onCut)
                if (single) {
                    SelectionAction(R.string.selection_rename, FilesIconKind.Edit, palette.text, onRename)
                    SelectionAction(R.string.selection_details, FilesIconKind.Info, palette.text, onDetails)
                }
                SelectionAction(R.string.selection_delete, FilesIconKind.Trash, palette.danger, onDelete)
            }
        }
    }
}

@Composable
private fun SelectionAction(
    labelRes: Int,
    icon: FilesIconKind,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(FilesShapes.Control)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FilesIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = tint,
            strokeWidth = 1.9.dp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = stringResource(labelRes),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}

// ---------- 排序面板 ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortSheet(
    current: SortSpec,
    onSelect: (SortSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.text,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 26.dp),
        ) {
            Text(
                text = stringResource(R.string.sort_title),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortPill(
                    label = stringResource(R.string.sort_by_name),
                    selected = current.field == SortField.NAME,
                    onClick = { onSelect(current.copy(field = SortField.NAME)) },
                )
                SortPill(
                    label = stringResource(R.string.sort_by_size),
                    selected = current.field == SortField.SIZE,
                    onClick = { onSelect(current.copy(field = SortField.SIZE)) },
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortPill(
                    label = stringResource(R.string.sort_by_time),
                    selected = current.field == SortField.TIME,
                    onClick = { onSelect(current.copy(field = SortField.TIME)) },
                )
                SortPill(
                    label = stringResource(R.string.sort_by_type),
                    selected = current.field == SortField.TYPE,
                    onClick = { onSelect(current.copy(field = SortField.TYPE)) },
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortPill(
                    label = stringResource(R.string.sort_asc),
                    selected = current.order == SortOrder.ASC,
                    onClick = { onSelect(current.copy(order = SortOrder.ASC)) },
                )
                SortPill(
                    label = stringResource(R.string.sort_desc),
                    selected = current.order == SortOrder.DESC,
                    onClick = { onSelect(current.copy(order = SortOrder.DESC)) },
                )
            }
        }
    }
}

@Composable
private fun SortPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = Modifier
            .clip(FilesShapes.Pill)
            .clickable(onClick = onClick),
        shape = FilesShapes.Pill,
        color = if (selected) palette.accent else palette.surfaceAlt,
        contentColor = if (selected) palette.onAccent else palette.body,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .heightIn(min = 38.dp)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

// ---------- 排序文案 ----------

@Composable
fun sortChipText(spec: SortSpec): String {
    val res = when (spec.field) {
        SortField.NAME -> if (spec.order == SortOrder.ASC) R.string.sort_chip_name_asc else R.string.sort_chip_name_desc
        SortField.SIZE -> if (spec.order == SortOrder.ASC) R.string.sort_chip_size_asc else R.string.sort_chip_size_desc
        SortField.TIME -> if (spec.order == SortOrder.ASC) R.string.sort_chip_time_asc else R.string.sort_chip_time_desc
        SortField.TYPE -> if (spec.order == SortOrder.ASC) R.string.sort_chip_type_asc else R.string.sort_chip_type_desc
    }
    return stringResource(res)
}

@Composable
fun sortFieldLabel(field: SortField): String = when (field) {
    SortField.NAME -> stringResource(R.string.sort_by_name)
    SortField.SIZE -> stringResource(R.string.sort_by_size)
    SortField.TIME -> stringResource(R.string.sort_by_time)
    SortField.TYPE -> stringResource(R.string.sort_by_type)
}

@Composable
fun sortOrderLabel(order: SortOrder): String =
    stringResource(if (order == SortOrder.ASC) R.string.sort_asc else R.string.sort_desc)

// ---------- 通用按钮与搜索框 ----------

@Composable
fun AccentPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier
            .clip(FilesShapes.Pill)
            .clickable(enabled = enabled, onClick = onClick),
        shape = FilesShapes.Pill,
        color = if (enabled) palette.accent else palette.muted.copy(alpha = 0.4f),
        contentColor = palette.onAccent,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SortChip(
    spec: SortSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier
            .clip(FilesShapes.Pill)
            .clickable(onClick = onClick),
        shape = FilesShapes.Pill,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilesIcon(
                kind = FilesIconKind.Sort,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = palette.body,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = sortChipText(spec),
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = palette.body,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    clearDescription: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    requestFocus: Boolean = false,
) {
    val palette = LocalFilesPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Pill,
        color = palette.surfaceAlt,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilesIcon(
                kind = FilesIconKind.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.muted,
                strokeWidth = 1.9.dp,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = hint,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
            }
            if (value.isNotEmpty()) {
                HeaderIconButton(
                    icon = FilesIconKind.Close,
                    contentDescription = clearDescription,
                    onClick = onClear,
                    background = Color.Transparent,
                    tint = palette.muted,
                )
            } else {
                Spacer(Modifier.width(10.dp))
            }
        }
    }
}

/** 文件所在位置的简短说明，例如「内部存储/Download」。 */
@Composable
fun locationSubtitle(root: String, entry: FileEntry): String {
    val rootLabel = stringResource(R.string.browser_root_name)
    val parent = PathUtils.parent(entry.path) ?: root
    val rel = PathUtils.relativeTo(root, parent)
    return if (rel.isEmpty()) rootLabel else "$rootLabel/$rel"
}
