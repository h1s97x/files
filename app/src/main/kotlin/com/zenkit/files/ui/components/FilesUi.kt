package com.zenkit.files.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zenkit.files.R
import com.zenkit.files.data.PreviewContent
import com.zenkit.files.domain.ArchiveFormat
import com.zenkit.files.domain.BatchRenameError
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ClipboardState
import com.zenkit.files.domain.CompressFormat
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileClassifier
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileKind
import com.zenkit.files.domain.FileSizeFormat
import com.zenkit.files.domain.FileTimeFormat
import com.zenkit.files.domain.FontScaleOption
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.PreviewError
import com.zenkit.files.domain.PreviewKind
import com.zenkit.files.domain.PreviewSupport
import com.zenkit.files.domain.SortField
import com.zenkit.files.domain.SortOrder
import com.zenkit.files.domain.SortSpec
import com.zenkit.files.domain.StorageStats
import com.zenkit.files.domain.ThemeMode
import com.zenkit.files.domain.ZipArchive
import com.zenkit.files.ui.NameIssue
import com.zenkit.files.ui.OpKind
import com.zenkit.files.ui.OperationUiState
import com.zenkit.files.ui.Overlay
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette
import com.zenkit.files.ui.theme.kindTone
import java.time.ZoneId
import kotlin.math.roundToInt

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
fun PreviewError.labelRes(): Int = when (this) {
    PreviewError.NOT_FOUND -> R.string.error_not_found
    PreviewError.PERMISSION_DENIED -> R.string.error_permission_denied
    PreviewError.TOO_LARGE -> R.string.preview_error_too_large
    PreviewError.UNSUPPORTED -> R.string.preview_error_unsupported
    PreviewError.BINARY -> R.string.preview_error_binary
    PreviewError.DECODE_FAILED -> R.string.preview_error_decode_failed
    PreviewError.IO_ERROR -> R.string.error_io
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
    background: Color = LocalFilesPalette.current.surfaceHigh,
) {
    val palette = LocalFilesPalette.current
    val bordered = background != Color.Transparent
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background)
            .then(if (bordered) Modifier.border(1.dp, palette.hairline, CircleShape) else Modifier)
            .pressClickable(role = Role.Button, pressedScale = 0.88f, onClick = onClick)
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
            .background(
                Brush.linearGradient(
                    listOf(tone.background, lerp(tone.background, tone.foreground, 0.14f)),
                ),
            )
            .border(1.dp, tone.foreground.copy(alpha = 0.10f), FilesShapes.Badge),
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
            modifier = Modifier.size(30.dp),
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
            .padding(horizontal = 32.dp, vertical = 44.dp)
            .staggeredEntrance(0),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .background(palette.accentSoft.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .background(
                        Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd)),
                        CircleShape,
                    )
                    .border(1.dp, palette.onAccentSoft.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = icon,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.8.dp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------- 文件行 ----------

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
    val isSelected = selected
    val container by animateColorAsState(
        targetValue = if (selected) palette.accentSoft else palette.surface,
        animationSpec = tween(durationMillis = 180),
        label = "rowContainer",
    )
    val outline by animateColorAsState(
        targetValue = if (selected) palette.accent.copy(alpha = 0.55f) else palette.hairline,
        animationSpec = tween(durationMillis = 180),
        label = "rowOutline",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FilesShapes.Row)
            .background(container)
            .border(1.dp, outline, FilesShapes.Row)
            .semantics { if (selecting) this.selected = isSelected }
            .pressCombinedClickable(tapHaptic = selecting, onClick = onClick, onLongClick = onLongClick)
            .padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = selecting,
            enter = fadeIn(tween(180)) + expandHorizontally(tween(220)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(200)),
        ) {
            Box(modifier = Modifier.padding(end = 10.dp), contentAlignment = Alignment.Center) {
                SelectionMark(selected = selected)
            }
        }
        KindBadge(kind = kind, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitleOverride ?: defaultSubtitle(entry),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedVisibility(
            visible = !selecting && entry.isDirectory,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceAlt),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = FilesIconKind.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = palette.muted,
                    strokeWidth = 2.2.dp,
                )
            }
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
    val fill by animateColorAsState(
        targetValue = if (selected) palette.accent else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "markFill",
    )
    val outline by animateColorAsState(
        targetValue = if (selected) Color.Transparent else palette.muted.copy(alpha = 0.75f),
        animationSpec = tween(durationMillis = 160),
        label = "markOutline",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.3f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "markCheck",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "markCheckAlpha",
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.8.dp, outline, CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        FilesIcon(
            kind = FilesIconKind.Check,
            contentDescription = null,
            modifier = Modifier
                .size(13.dp)
                .graphicsLayer {
                    alpha = checkAlpha
                    scaleX = checkScale
                    scaleY = checkScale
                },
            tint = palette.onAccent,
            strokeWidth = 2.4.dp,
        )
    }
}

// ---------- 存储空间条 ----------

@Composable
fun StorageBar(
    stats: StorageStats,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    trackColor: Color = LocalFilesPalette.current.track,
) {
    val palette = LocalFilesPalette.current
    val ratio = stats.usedRatio.coerceIn(0f, 1f)
    val description = stringResource(R.string.cd_storage_usage_percent, (stats.usedRatio * 100f).roundToInt())
    val animated by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 800),
        label = "storageRatio",
    )
    val hot = ratio > 0.9f
    val start = if (hot) palette.danger else palette.accent
    val end = if (hot) palette.danger.copy(alpha = 0.72f) else palette.accentDeep
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(FilesShapes.Pill)
            .background(trackColor)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(ratio, 0f..1f)
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(FilesShapes.Pill)
                .background(Brush.horizontalGradient(listOf(start, end))),
        )
    }
}

// ---------- 通用条：列表汇总 + 排序入口 ----------

@Composable
fun ListMetaBar(
    text: String,
    sort: SortSpec,
    onSortClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalFilesPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        if (trailing != null) {
            trailing()
        } else {
            SortChip(spec = sort, onClick = onSortClick)
        }
    }
}

// ---------- 对话框 ----------

private const val NAME_COUNTER_THRESHOLD = 200

@Composable
fun NameInputDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    issue: NameIssue?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onNameChanged: () -> Unit = {},
) {
    val palette = LocalFilesPalette.current
    var text by remember(initialName) { mutableStateOf(initialName) }
    val errorText = nameIssueText(issue)
    val focusRequester = remember { FocusRequester() }
    val showCounter = text.length >= NAME_COUNTER_THRESHOLD
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        if (it.length <= PathUtils.MAX_NAME_LENGTH) {
                            text = it
                            onNameChanged()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dialog_name_hint), color = palette.muted) },
                    isError = errorText != null,
                    shape = FilesShapes.Inner,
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
                if (errorText != null || showCounter) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (errorText != null) {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.danger,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (showCounter) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.dialog_name_counter,
                                    text.length,
                                    PathUtils.MAX_NAME_LENGTH,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (text.length >= PathUtils.MAX_NAME_LENGTH) palette.danger else palette.muted,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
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
private fun batchRenameErrorText(error: BatchRenameError): String = stringResource(
    when (error) {
        BatchRenameError.EMPTY_TEMPLATE -> R.string.batch_rename_error_empty
        BatchRenameError.NO_PLACEHOLDER -> R.string.batch_rename_error_no_placeholder
        BatchRenameError.INVALID_NAME -> R.string.batch_rename_error_invalid
        BatchRenameError.TOO_LONG -> R.string.batch_rename_error_too_long
        BatchRenameError.DUPLICATE -> R.string.batch_rename_error_duplicate
        BatchRenameError.CONFLICT -> R.string.batch_rename_error_conflict
    },
)

@Composable
fun BatchRenameDialog(
    count: Int,
    initialTemplate: String,
    error: BatchRenameError?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onTemplateChanged: () -> Unit = {},
) {
    val palette = LocalFilesPalette.current
    var text by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    val errorText = error?.let { batchRenameErrorText(it) }
    val focusRequester = remember { FocusRequester() }
    val showCounter = text.length >= NAME_COUNTER_THRESHOLD
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_batch_rename_title, count),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.dialog_batch_rename_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        if (it.length <= PathUtils.MAX_NAME_LENGTH) {
                            text = it
                            onTemplateChanged()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dialog_batch_rename_hint), color = palette.muted) },
                    isError = errorText != null,
                    shape = FilesShapes.Inner,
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
                if (errorText != null || showCounter) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (errorText != null) {
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.danger,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (showCounter) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.dialog_name_counter,
                                    text.length,
                                    PathUtils.MAX_NAME_LENGTH,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (text.length >= PathUtils.MAX_NAME_LENGTH) palette.danger else palette.muted,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
            ) {
                Text(text = stringResource(R.string.dialog_confirm), fontWeight = FontWeight.SemiBold)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.dangerSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Trash,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.danger,
                        strokeWidth = 2.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.dialog_delete_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column {
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
                if (hasFolder) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.dialog_delete_folder_note),
                        style = MaterialTheme.typography.bodySmall,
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
    onOpen: (() -> Unit)? = null,
    openLabel: String? = null,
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
                KindBadge(kind = kind, size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.dialog_details_title),
                    style = MaterialTheme.typography.titleMedium,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onOpen != null && openLabel != null) {
                    TextButton(
                        onClick = onOpen,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                    ) {
                        Text(text = openLabel, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                ) {
                    Text(text = stringResource(R.string.details_close), fontWeight = FontWeight.SemiBold)
                }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(FilesShapes.Inner)
            .background(palette.surfaceAlt)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            fontWeight = FontWeight.Medium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
            fontSize = if (monospace) 12.sp else 14.sp,
            lineHeight = if (monospace) 17.sp else 20.sp,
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
        OpKind.COMPRESS -> stringResource(R.string.op_compress)
        OpKind.EXTRACT -> stringResource(R.string.op_extract)
        OpKind.PASTE -> stringResource(
            if (op.pasteMode == ClipboardMode.CUT) R.string.op_paste_cut else R.string.op_paste_copy,
        )
    }
    val fraction = op.fraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 200),
        label = "opFraction",
    )
    AlertDialog(
        onDismissRequest = { },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(fraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.accentText,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(FilesShapes.Pill)
                        .background(palette.track)
                        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction)
                            .fillMaxHeight()
                            .clip(FilesShapes.Pill)
                            .background(Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep))),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.op_progress_items, op.itemIndex, op.itemCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = op.itemName,
                        style = MaterialTheme.typography.bodySmall,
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
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        },
        confirmButton = {
            if (op.kind != OpKind.DELETE) {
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
        color = palette.surfaceHigh,
        contentColor = palette.text,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                FilesIcon(
                    kind = if (clipboard.mode == ClipboardMode.COPY) FilesIconKind.Copy else FilesIconKind.Cut,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.9.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (clipboard.mode == ClipboardMode.COPY) R.string.clipboard_copy_bar else R.string.clipboard_cut_bar,
                    clipboard.paths.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.body,
                modifier = Modifier.weight(1f),
            )
            if (canPaste) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(FilesShapes.Pill)
                        .background(Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep)))
                        .pressClickable(role = Role.Button, pressedScale = 0.93f, onClick = onPaste)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (clipboard.mode == ClipboardMode.COPY) R.string.clipboard_paste_here else R.string.clipboard_paste_here_cut,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.clipboard_target_tip),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }
            Spacer(Modifier.width(2.dp))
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
    single: Boolean,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onCompress: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Card,
        color = palette.surfaceHigh,
        contentColor = palette.text,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionAction(R.string.selection_copy, FilesIconKind.Copy, palette.text, palette.surfaceAlt, onCopy)
            SelectionAction(R.string.selection_cut, FilesIconKind.Cut, palette.text, palette.surfaceAlt, onCut)
            SelectionAction(R.string.selection_compress, FilesIconKind.Archive, palette.text, palette.surfaceAlt, onCompress)
            SelectionAction(R.string.selection_rename, FilesIconKind.Edit, palette.text, palette.surfaceAlt, onRename)
            AnimatedVisibility(
                visible = single,
                enter = fadeIn(tween(durationMillis = 160)) +
                    expandHorizontally(tween(durationMillis = 220), expandFrom = Alignment.Start),
                exit = fadeOut(tween(durationMillis = 120)) +
                    shrinkHorizontally(tween(durationMillis = 180), shrinkTowards = Alignment.Start),
            ) {
                SelectionAction(R.string.selection_details, FilesIconKind.Info, palette.text, palette.surfaceAlt, onDetails)
            }
            SelectionAction(R.string.selection_delete, FilesIconKind.Trash, palette.danger, palette.dangerSoft, onDelete)
        }
    }
}

@Composable
private fun SelectionAction(
    labelRes: Int,
    icon: FilesIconKind,
    tint: Color,
    background: Color,
    onClick: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .clip(FilesShapes.Control)
            .pressClickable(role = Role.Button, pressedScale = 0.9f, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = tint,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = if (tint == palette.danger) palette.danger else palette.body,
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
        shape = FilesShapes.Sheet,
        containerColor = palette.surface,
        contentColor = palette.text,
        scrimColor = palette.scrim.copy(alpha = 0.55f),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 28.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(FilesShapes.Pill)
                    .background(palette.muted.copy(alpha = 0.35f)),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.sort_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.sort_field_label),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortPill(
                    label = stringResource(R.string.sort_by_name),
                    selected = current.field == SortField.NAME,
                    onClick = { onSelect(current.copy(field = SortField.NAME)) },
                    modifier = Modifier.weight(1f),
                )
                SortPill(
                    label = stringResource(R.string.sort_by_size),
                    selected = current.field == SortField.SIZE,
                    onClick = { onSelect(current.copy(field = SortField.SIZE)) },
                    modifier = Modifier.weight(1f),
                )
                SortPill(
                    label = stringResource(R.string.sort_by_time),
                    selected = current.field == SortField.TIME,
                    onClick = { onSelect(current.copy(field = SortField.TIME)) },
                    modifier = Modifier.weight(1f),
                )
                SortPill(
                    label = stringResource(R.string.sort_by_type),
                    selected = current.field == SortField.TYPE,
                    onClick = { onSelect(current.copy(field = SortField.TYPE)) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.sort_order_label),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortPill(
                    label = stringResource(R.string.sort_asc),
                    selected = current.order == SortOrder.ASC,
                    onClick = { onSelect(current.copy(order = SortOrder.ASC)) },
                    modifier = Modifier.weight(1f),
                )
                SortPill(
                    label = stringResource(R.string.sort_desc),
                    selected = current.order == SortOrder.DESC,
                    onClick = { onSelect(current.copy(order = SortOrder.DESC)) },
                    modifier = Modifier.weight(1f),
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
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val background by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.surfaceAlt,
        animationSpec = tween(durationMillis = 180),
        label = "sortPillBg",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.body,
        animationSpec = tween(durationMillis = 180),
        label = "sortPillFg",
    )
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(FilesShapes.Pill)
            .background(background)
            .semantics { this.selected = selected }
            .pressClickable(role = Role.RadioButton, pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@StringRes
fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.appearance_theme_system
    ThemeMode.LIGHT -> R.string.appearance_theme_light
    ThemeMode.DARK -> R.string.appearance_theme_dark
}

@StringRes
fun FontScaleOption.labelRes(): Int = when (this) {
    FontScaleOption.SMALL -> R.string.appearance_font_small
    FontScaleOption.STANDARD -> R.string.appearance_font_standard
    FontScaleOption.LARGE -> R.string.appearance_font_large
    FontScaleOption.EXTRA_LARGE -> R.string.appearance_font_xlarge
}

// ---------- 外观设置 ----------

@Composable
fun AppearanceDialog(
    themeMode: ThemeMode,
    fontScale: FontScaleOption,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectFontScale: (FontScaleOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.appearance_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.appearance_theme_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        AppearancePill(
                            label = stringResource(mode.labelRes()),
                            selected = mode == themeMode,
                            onClick = { onSelectTheme(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.appearance_font_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FontScaleOption.entries.forEach { option ->
                        AppearancePill(
                            label = stringResource(option.labelRes()),
                            selected = option == fontScale,
                            onClick = { onSelectFontScale(option) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
            ) {
                Text(text = stringResource(R.string.appearance_close), fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
    )
}

@Composable
private fun AppearancePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val background by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.surfaceAlt,
        animationSpec = tween(durationMillis = 180),
        label = "appearancePillBg",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.body,
        animationSpec = tween(durationMillis = 180),
        label = "appearancePillFg",
    )
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(FilesShapes.Pill)
            .background(background)
            .semantics { this.selected = selected }
            .pressClickable(role = Role.RadioButton, pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------- 回收站 ----------

@Composable
fun ClearTrashDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.dangerSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Trash,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.danger,
                        strokeWidth = 2.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.trash_clear_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Text(
                text = stringResource(R.string.trash_clear_message, count),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
            ) {
                Text(text = stringResource(R.string.trash_clear_confirm), fontWeight = FontWeight.SemiBold)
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

// ---------- 压缩包查看 ----------

@Composable
fun ArchiveDialog(
    overlay: Overlay.Archive,
    onExtract: () -> Unit,
    onExtractEntry: (String) -> Unit,
    onPickDir: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onUnlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val listing = overlay.listing
    val targetDir = overlay.destDir ?: PathUtils.parent(overlay.entry.path).orEmpty()
    val needsPassword = listing?.encrypted == true || overlay.passwordRequired || overlay.passwordWrong
    val locked = listing == null && (overlay.passwordRequired || overlay.passwordWrong)
    val formatLabel = when (listing?.format ?: ArchiveFormat.ZIP) {
        ArchiveFormat.ZIP -> stringResource(R.string.archive_format_zip)
        ArchiveFormat.SEVEN_Z -> stringResource(R.string.archive_format_7z)
        ArchiveFormat.TAR -> stringResource(R.string.archive_format_tar)
        ArchiveFormat.TAR_GZ -> stringResource(R.string.archive_format_tar_gz)
        ArchiveFormat.TAR_BZ2 -> stringResource(R.string.archive_format_tar_bz2)
        ArchiveFormat.TAR_XZ -> stringResource(R.string.archive_format_tar_xz)
        ArchiveFormat.GZIP -> stringResource(R.string.archive_format_gz)
        ArchiveFormat.BZIP2 -> stringResource(R.string.archive_format_bz2)
        ArchiveFormat.XZ -> stringResource(R.string.archive_format_xz)
    }
    AlertDialog(
        onDismissRequest = { if (!overlay.extracting) onDismiss() },
        title = {
            Text(
                text = overlay.entry.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    overlay.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = palette.accent,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.archive_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }

                    overlay.error != null -> Text(
                        text = stringResource(overlay.error.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.danger,
                    )

                    listing == null && overlay.passwordWrong -> Text(
                        text = stringResource(R.string.archive_password_wrong),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.danger,
                    )

                    listing == null && overlay.passwordRequired -> Text(
                        text = stringResource(R.string.archive_password_required),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )

                    listing == null -> Text(
                        text = stringResource(R.string.archive_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )

                    listing.entries.isEmpty() -> Text(
                        text = stringResource(R.string.archive_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        val meta = if (listing.encrypted) {
                            "$formatLabel · ${stringResource(R.string.archive_encrypted)}"
                        } else {
                            formatLabel
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        listing.entries.forEach { item ->
                            val label = item.name.trimEnd('/').substringAfterLast('/').ifEmpty { item.name }
                            val sub = when {
                                !item.isSafe -> stringResource(R.string.archive_unsafe)
                                item.isDirectory -> stringResource(R.string.kind_folder)
                                else -> FileSizeFormat.format(item.size)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(FilesShapes.Inner)
                                        .background(palette.surfaceAlt),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FilesIcon(
                                        kind = if (item.isDirectory) FilesIconKind.Folder else FilesIconKind.File,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = if (item.isSafe) palette.muted else palette.danger,
                                        strokeWidth = 1.8.dp,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (item.isSafe) palette.text else palette.danger,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isSafe) palette.muted else palette.danger,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.isSafe && !item.isDirectory && !overlay.extracting) {
                                    TextButton(
                                        onClick = { onExtractEntry(item.name) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.archive_extract_entry),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                        )
                                    }
                                }
                            }
                        }
                        if (listing.truncated) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.archive_truncated, ZipArchive.MAX_ENTRIES),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                            )
                        }
                    }
                }
                if (!overlay.loading && overlay.error == null && needsPassword) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = overlay.password.orEmpty(),
                        onValueChange = onPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(stringResource(R.string.archive_password_label), color = palette.muted)
                        },
                        isError = overlay.passwordWrong,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = FilesShapes.Inner,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (locked) onUnlock() else onExtract() },
                        ),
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
                    val passwordMessage = when {
                        overlay.passwordWrong -> stringResource(R.string.archive_password_wrong)
                        overlay.passwordRequired -> stringResource(R.string.archive_password_required)
                        listing?.encrypted == true -> stringResource(R.string.archive_password_hint)
                        else -> null
                    }
                    if (passwordMessage != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = passwordMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overlay.passwordWrong) palette.danger else palette.muted,
                        )
                    }
                }
                if (!overlay.loading && overlay.error == null && listing != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.archive_target_dir, targetDir),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onPickDir,
                            enabled = !overlay.extracting,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                        ) {
                            Text(text = stringResource(R.string.archive_pick_dir), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (overlay.extracting) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = palette.accent,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.archive_extracting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (locked && !overlay.loading && !overlay.extracting) {
                    TextButton(
                        onClick = onUnlock,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                    ) {
                        Text(text = stringResource(R.string.archive_unlock), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                if (!overlay.loading && overlay.error == null && listing != null && !overlay.extracting) {
                    TextButton(
                        onClick = onExtract,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                    ) {
                        Text(text = stringResource(R.string.archive_extract), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !overlay.extracting,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                ) {
                    Text(text = stringResource(R.string.details_close), fontWeight = FontWeight.SemiBold)
                }
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
    )
}

// ---------- 压缩包创建与目标目录选择 ----------

@Composable
fun CompressDialog(
    overlay: Overlay.Compress,
    onConfirm: (String) -> Unit,
    onPickDir: () -> Unit,
    onDismiss: () -> Unit,
    onNameChanged: (String) -> Unit,
    onFormatChanged: (CompressFormat) -> Unit,
    onPasswordChanged: (String) -> Unit,
) {
    val palette = LocalFilesPalette.current
    var text by remember(overlay.entries, overlay.format) { mutableStateOf(overlay.archiveName) }
    val errorText = nameIssueText(overlay.issue)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.archive_compress_title), style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        if (it.length <= PathUtils.MAX_NAME_LENGTH) {
                            text = it
                            onNameChanged(it)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.archive_compress_name_hint), color = palette.muted)
                    },
                    isError = errorText != null,
                    shape = FilesShapes.Inner,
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
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.archive_compress_format_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppearancePill(
                        label = stringResource(R.string.archive_compress_format_zip),
                        selected = overlay.format == CompressFormat.ZIP,
                        onClick = { onFormatChanged(CompressFormat.ZIP) },
                        modifier = Modifier.weight(1f),
                    )
                    AppearancePill(
                        label = stringResource(R.string.archive_compress_format_7z),
                        selected = overlay.format == CompressFormat.SEVEN_Z,
                        onClick = { onFormatChanged(CompressFormat.SEVEN_Z) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = overlay.password,
                    onValueChange = onPasswordChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.archive_compress_password_label), color = palette.muted)
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = FilesShapes.Inner,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(text) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        cursorColor = palette.accent,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline,
                        focusedContainerColor = palette.surfaceAlt,
                        unfocusedContainerColor = palette.surfaceAlt,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.archive_compress_password_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.archive_compress_summary, overlay.entries.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.archive_target_dir, overlay.targetDir),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.body,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onPickDir,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                    ) {
                        Text(text = stringResource(R.string.archive_pick_dir), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
            ) {
                Text(text = stringResource(R.string.archive_compress_confirm), fontWeight = FontWeight.SemiBold)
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
fun DirectoryPickerDialog(
    overlay: Overlay.DirectoryPicker,
    onUp: () -> Unit,
    onEnter: (String) -> Unit,
    onSelect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onUp,
                    enabled = overlay.canGoUp && !overlay.loading,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                ) {
                    Text(text = stringResource(R.string.picker_up), fontWeight = FontWeight.SemiBold)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = overlay.currentDir,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                when {
                    overlay.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = palette.accent,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.picker_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }

                    overlay.error != null -> Text(
                        text = stringResource(overlay.error.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.danger,
                    )

                    overlay.dirs.isEmpty() -> Text(
                        text = stringResource(R.string.picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        overlay.dirs.forEach { dir ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(FilesShapes.Inner)
                                    .pressClickable(role = Role.Button, pressedScale = 0.98f) {
                                        onEnter(dir.path)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilesIcon(
                                    kind = FilesIconKind.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.muted,
                                    strokeWidth = 1.8.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = dir.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSelect,
                enabled = !overlay.loading && overlay.error == null,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
            ) {
                Text(text = stringResource(R.string.picker_select), fontWeight = FontWeight.SemiBold)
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

// ---------- 内置预览 ----------

@Composable
fun PreviewDialog(
    overlay: Overlay.Preview,
    onOpenExternal: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    val entry = overlay.entry
    val content = overlay.content
    var rotation by remember(entry.path) { mutableIntStateOf(0) }
    val subtitle = when {
        overlay.loading -> stringResource(R.string.preview_loading_short)
        overlay.error != null -> stringResource(overlay.error.labelRes())
        content is PreviewContent.Text -> if (content.truncated) {
            stringResource(
                R.string.preview_text_meta_truncated,
                content.encoding,
                FileSizeFormat.format(PreviewSupport.MAX_TEXT_BYTES.toLong()),
            )
        } else {
            stringResource(R.string.preview_text_meta, content.encoding)
        }
        content is PreviewContent.Image -> stringResource(R.string.preview_image_meta, content.width, content.height)
        else -> ""
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.background,
            contentColor = palette.text,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderIconButton(
                        icon = FilesIconKind.Close,
                        contentDescription = stringResource(R.string.details_close),
                        onClick = onDismiss,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (content is PreviewContent.Image) {
                        TextButton(
                            onClick = { rotation = PreviewSupport.nextRotation(rotation) },
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                        ) {
                            Text(
                                text = stringResource(R.string.preview_rotate),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenExternal,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText),
                    ) {
                        Text(
                            text = stringResource(R.string.preview_open_external),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (overlay.kind == PreviewKind.IMAGE && overlay.siblings.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = onPrevious, enabled = !overlay.loading) {
                            Text(
                                text = stringResource(R.string.preview_previous),
                                color = if (overlay.loading) palette.muted else palette.accentText,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.preview_image_index,
                                overlay.index + 1,
                                overlay.siblings.size,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                        TextButton(onClick = onNext, enabled = !overlay.loading) {
                            Text(
                                text = stringResource(R.string.preview_next),
                                color = if (overlay.loading) palette.muted else palette.accentText,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    when {
                        overlay.loading -> Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = palette.accent,
                                strokeWidth = 3.dp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.preview_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }

                        overlay.error != null -> EmptyState(
                            title = stringResource(overlay.error.labelRes()),
                            description = stringResource(R.string.preview_error_desc),
                            icon = FilesIconKind.Warning,
                        )

                        content is PreviewContent.Text -> PreviewTextBody(content)

                        content is PreviewContent.Image -> PreviewImageBody(content, entry.name, rotation)

                        else -> EmptyState(
                            title = stringResource(R.string.preview_error_decode_failed),
                            description = stringResource(R.string.preview_error_desc),
                            icon = FilesIconKind.Warning,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewTextBody(content: PreviewContent.Text) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(FilesShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, FilesShapes.Panel),
    ) {
        if (content.truncated) {
            Text(
                text = stringResource(
                    R.string.preview_truncated,
                    FileSizeFormat.format(PreviewSupport.MAX_TEXT_BYTES.toLong()),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.onAccentSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.accentSoft)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        SelectionContainer(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = content.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                ),
                color = palette.text,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}

@Composable
private fun PreviewImageBody(content: PreviewContent.Image, name: String, rotation: Int) {
    val palette = LocalFilesPalette.current
    val bitmap = content.bitmap
    if (bitmap == null) {
        EmptyState(
            title = stringResource(R.string.preview_error_decode_failed),
            description = stringResource(R.string.preview_error_desc),
            icon = FilesIconKind.Warning,
        )
        return
    }
    val image = remember(bitmap, rotation) {
        val base = bitmap.asImageBitmap()
        if (rotation == 0) {
            base
        } else {
            val source = base.asAndroidBitmap()
            val matrix = Matrix().apply { postRotate(rotation * 90f) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).asImageBitmap()
        }
    }
    var scale by remember(bitmap, rotation) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap, rotation) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(candidate: Offset, currentScale: Float): Offset {
        if (currentScale <= 1f) return Offset.Zero
        val maxX = boxSize.width * (currentScale - 1f) / 2f
        val maxY = boxSize.height * (currentScale - 1f) / 2f
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(FilesShapes.Panel)
            .background(palette.surfaceAlt)
            .border(1.dp, palette.hairline, FilesShapes.Panel)
            .onSizeChanged { size ->
                boxSize = size
                offset = clampOffset(offset, scale)
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    val factor = newScale / scale
                    val next = Offset(offset.x * factor + pan.x, offset.y * factor + pan.y)
                    scale = newScale
                    offset = clampOffset(next, newScale)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = image,
            contentDescription = name,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentScale = ContentScale.Fit,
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
    val shape = FilesShapes.Pill
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep))
    } else {
        Brush.horizontalGradient(listOf(palette.muted.copy(alpha = 0.45f), palette.muted.copy(alpha = 0.45f)))
    }
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = palette.accent.copy(alpha = 0.35f),
                spotColor = palette.accent.copy(alpha = 0.45f),
            )
            .clip(shape)
            .background(brush)
            .pressClickable(enabled = enabled, role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) palette.onAccent else palette.muted,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(FilesShapes.Pill)
            .background(palette.surfaceHigh)
            .border(1.dp, palette.hairline, FilesShapes.Pill)
            .pressClickable(role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = palette.text,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SortChip(
    spec: SortSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    val description = stringResource(
        R.string.cd_sort_chip,
        sortFieldLabel(spec.field),
        sortOrderLabel(spec.order),
    )
    Row(
        modifier = modifier
            .clip(FilesShapes.Pill)
            .background(palette.surfaceHigh)
            .border(1.dp, palette.hairline, FilesShapes.Pill)
            .pressClickable(role = Role.Button, pressedScale = 0.92f, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilesIcon(
            kind = FilesIconKind.Sort,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = palette.onAccentSoft,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = sortChipText(spec),
            style = MaterialTheme.typography.labelMedium,
            color = palette.text,
            maxLines = 1,
        )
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
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val container by animateColorAsState(
        targetValue = if (focused) palette.surfaceHigh else palette.surfaceAlt,
        animationSpec = tween(durationMillis = 180),
        label = "searchContainer",
    )
    val outline by animateColorAsState(
        targetValue = if (focused) palette.accent.copy(alpha = 0.6f) else palette.hairline,
        animationSpec = tween(durationMillis = 180),
        label = "searchOutline",
    )
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(FilesShapes.Pill)
            .background(container)
            .border(1.5.dp, outline, FilesShapes.Pill)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilesIcon(
            kind = FilesIconKind.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (focused) palette.accent else palette.muted,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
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
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = hint },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                cursorBrush = SolidColor(palette.accent),
                interactionSource = interactionSource,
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

/** 底部轻提示：深色胶囊样式，配合抬升表面保持一致的圆角语言。 */
@Composable
fun FilesSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalFilesPalette.current
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(18.dp),
            containerColor = palette.snackbar,
            contentColor = palette.onSnackbar,
            actionColor = palette.snackbarAction,
        )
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
