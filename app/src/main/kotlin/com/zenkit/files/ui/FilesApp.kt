package com.zenkit.files.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.files.R
import com.zenkit.files.data.StorageAccess
import com.zenkit.files.domain.AnalysisListTarget
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.PreviewSupport
import com.zenkit.files.ui.components.AppearanceDialog
import com.zenkit.files.ui.components.ArchiveDialog
import com.zenkit.files.ui.components.BatchRenameDialog
import com.zenkit.files.ui.components.ClearTrashDialog
import com.zenkit.files.ui.components.CompressDialog
import com.zenkit.files.ui.components.DeleteConfirmDialog
import com.zenkit.files.ui.components.DetailsDialog
import com.zenkit.files.ui.components.DirectoryPickerDialog
import com.zenkit.files.ui.components.NameInputDialog
import com.zenkit.files.ui.components.OperationDialog
import com.zenkit.files.ui.components.PreviewDialog
import com.zenkit.files.ui.components.kind
import com.zenkit.files.ui.components.labelRes

private enum class ScreenKind { Home, Browser, Category, Analysis, AnalysisList, Search, Trash }

private data class ScreenKey(
    val kind: ScreenKind,
    val category: com.zenkit.files.domain.HomeCategory?,
    val depth: Int,
    val target: AnalysisListTarget? = null,
)

private fun Route.screenKey(depth: Int): ScreenKey = when (this) {
    Route.Home -> ScreenKey(ScreenKind.Home, null, depth)
    is Route.Browser -> ScreenKey(ScreenKind.Browser, null, depth)
    is Route.Category -> ScreenKey(ScreenKind.Category, category, depth)
    Route.Analysis -> ScreenKey(ScreenKind.Analysis, null, depth)
    is Route.AnalysisList -> ScreenKey(ScreenKind.AnalysisList, null, depth, target)
    Route.Search -> ScreenKey(ScreenKind.Search, null, depth)
    Route.Trash -> ScreenKey(ScreenKind.Trash, null, depth)
}

@Composable
fun FilesApp(
    viewModel: FilesViewModel,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = event.message(context)
            snackbarHostState.currentSnackbarData?.dismiss()
            val undoAction = event.undoAction()
            if (undoAction != null) {
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = context.getString(R.string.event_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    when (undoAction) {
                        is UndoAction.Delete -> viewModel.undoDelete(undoAction.batchId)
                        is UndoAction.Rename -> viewModel.undoRename(undoAction.undo)
                    }
                }
            } else {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    BackHandler(
        enabled = state.hasAccess && (state.operation != null || state.overlay != null || state.selecting || state.canGoBack),
    ) {
        when {
            // 操作进行中不允许返回，避免中途离开页面
            state.operation != null -> Unit
            state.overlay != null -> viewModel.dismissOverlay()
            state.selecting -> viewModel.clearSelection()
            else -> viewModel.back()
        }
    }

    AnimatedContent(
        targetState = state.hasAccess,
        transitionSpec = {
            fadeIn(tween(durationMillis = 280)) togetherWith fadeOut(tween(durationMillis = 180))
        },
        label = "accessTransition",
    ) { hasAccess ->
        if (!hasAccess) {
            PermissionScreen(
                usesLegacyPermission = StorageAccess.requiresRuntimePermission(),
                onRequestAccess = onRequestAccess,
                onOpenSettings = onOpenSettings,
                onRecheck = { viewModel.refreshAccess() },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                val depth = state.backStack.size
                AnimatedContent(
                    targetState = state.route.screenKey(depth),
                    transitionSpec = {
                        val forward = targetState.depth >= initialState.depth
                        if (forward) {
                            (
                                slideInHorizontally(
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                ) { it / 5 } +
                                    fadeIn(tween(durationMillis = 240))
                                ) togetherWith (
                                fadeOut(tween(durationMillis = 140)) +
                                    slideOutHorizontally(tween(durationMillis = 240)) { -it / 10 }
                                )
                        } else {
                            (
                                slideInHorizontally(
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                ) { -it / 10 } +
                                    fadeIn(tween(durationMillis = 240))
                                ) togetherWith (
                                fadeOut(tween(durationMillis = 140)) +
                                    slideOutHorizontally(tween(durationMillis = 240)) { it / 5 }
                                )
                        }
                    },
                    contentKey = { Triple(it.kind, it.category, it.target) },
                    label = "routeTransition",
                ) { key ->
                    when (key.kind) {
                        ScreenKind.Home -> HomeScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.Browser -> BrowserScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.Category -> CategoryScreen(
                            category = key.category ?: com.zenkit.files.domain.HomeCategory.entries.first(),
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.Analysis -> StorageAnalysisScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.AnalysisList -> AnalysisListScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.Search -> SearchScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )

                        ScreenKind.Trash -> TrashScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }

    when (val overlay = state.overlay) {
        is Overlay.NewFolder -> NameInputDialog(
            title = stringResource(R.string.dialog_new_folder_title),
            initialName = "",
            confirmLabel = stringResource(R.string.dialog_confirm),
            issue = overlay.issue,
            onConfirm = viewModel::submitName,
            onDismiss = viewModel::dismissOverlay,
            onNameChanged = viewModel::clearNameIssue,
        )

        is Overlay.Rename -> NameInputDialog(
            title = stringResource(R.string.dialog_rename_title),
            initialName = overlay.entry.name,
            confirmLabel = stringResource(R.string.dialog_confirm),
            issue = overlay.issue,
            onConfirm = viewModel::submitName,
            onDismiss = viewModel::dismissOverlay,
            onNameChanged = viewModel::clearNameIssue,
        )

        is Overlay.BatchRename -> BatchRenameDialog(
            count = overlay.entries.size,
            initialTemplate = overlay.template,
            error = overlay.error,
            onConfirm = viewModel::submitName,
            onDismiss = viewModel::dismissOverlay,
            onTemplateChanged = viewModel::clearNameIssue,
        )

        is Overlay.TrashRename -> NameInputDialog(
            title = stringResource(R.string.dialog_rename_title),
            initialName = com.zenkit.files.domain.PathUtils.nameOf(overlay.item.originalPath),
            confirmLabel = stringResource(R.string.dialog_confirm),
            issue = overlay.issue,
            onConfirm = viewModel::submitName,
            onDismiss = viewModel::dismissOverlay,
            onNameChanged = viewModel::clearNameIssue,
        )

        is Overlay.DeleteConfirm -> DeleteConfirmDialog(
            entries = overlay.entries,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.Details -> DetailsDialog(
            overlay = overlay,
            onDismiss = viewModel::dismissOverlay,
            onOpen = if (overlay.entry.isDirectory) {
                null
            } else {
                {
                    viewModel.openEntryFromDetails(overlay.entry)
                }
            },
            openLabel = when {
                overlay.entry.isDirectory -> null
                overlay.entry.kind() == com.zenkit.files.domain.FileKind.APK -> stringResource(R.string.details_install)
                overlay.entry.kind() == com.zenkit.files.domain.FileKind.ARCHIVE -> stringResource(R.string.details_open_archive)
                PreviewSupport.isPreviewable(overlay.entry.name) -> stringResource(R.string.details_preview)
                else -> stringResource(R.string.details_open_with)
            },
        )

        Overlay.Appearance -> AppearanceDialog(
            themeMode = appearance.themeMode,
            fontScale = appearance.fontScale,
            onSelectTheme = viewModel::setThemeMode,
            onSelectFontScale = viewModel::setFontScale,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.Archive -> ArchiveDialog(
            overlay = overlay,
            onExtract = viewModel::extractArchive,
            onExtractEntry = viewModel::extractArchiveEntry,
            onPickDir = viewModel::openArchiveDestPicker,
            onPasswordChange = viewModel::updateArchivePassword,
            onUnlock = viewModel::unlockArchive,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.Compress -> CompressDialog(
            overlay = overlay,
            onConfirm = viewModel::submitName,
            onPickDir = viewModel::openCompressDestPicker,
            onDismiss = viewModel::dismissOverlay,
            onNameChanged = viewModel::updateCompressName,
            onFormatChanged = viewModel::updateCompressFormat,
            onPasswordChanged = viewModel::updateCompressPassword,
        )

        is Overlay.DirectoryPicker -> DirectoryPickerDialog(
            overlay = overlay,
            onUp = viewModel::pickerUp,
            onEnter = viewModel::pickerEnter,
            onSelect = viewModel::confirmPickerDir,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.ClearTrashConfirm -> ClearTrashDialog(
            count = overlay.count,
            onConfirm = viewModel::confirmClearTrash,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.Preview -> PreviewDialog(
            overlay = overlay,
            onOpenExternal = viewModel::openPreviewExternally,
            onPrevious = viewModel::previewPrevious,
            onNext = viewModel::previewNext,
            onDismiss = viewModel::dismissOverlay,
        )

        null -> Unit
    }

    state.operation?.let { op ->
        OperationDialog(op = op, onCancel = viewModel::cancelOperation)
    }
}

private sealed interface UndoAction {
    data class Delete(val batchId: String) : UndoAction
    data class Rename(val undo: RenameUndo) : UndoAction
}

private fun UiEvent.undoAction(): UndoAction? = when (this) {
    is UiEvent.Deleted -> batchId?.let { UndoAction.Delete(it) }
    is UiEvent.DeletePartial -> batchId?.let { UndoAction.Delete(it) }
    is UiEvent.Renamed -> undo?.let { UndoAction.Rename(it) }
    else -> null
}

private fun UiEvent.message(context: Context): String = when (this) {
    is UiEvent.Created -> context.getString(R.string.event_created, name)
    is UiEvent.Renamed -> context.getString(R.string.event_renamed, name)
    is UiEvent.BatchRenamed -> context.getString(R.string.event_batch_renamed, count)
    is UiEvent.BatchRenamePartial -> context.getString(
        R.string.event_batch_rename_partial,
        succeeded,
        context.getString(failed.labelRes()),
    )
    is UiEvent.BatchRenameFailed -> context.getString(
        R.string.event_batch_rename_failed,
        context.getString(kind.labelRes()),
    )
    is UiEvent.RenameUndone -> context.getString(R.string.event_rename_undone, name)
    is UiEvent.RenameUndoFailed -> context.getString(R.string.event_rename_undo_failed, context.getString(kind.labelRes()))
    is UiEvent.Deleted -> context.getString(R.string.event_deleted, count)
    is UiEvent.DeletePartial -> context.getString(
        R.string.event_delete_partial,
        succeeded,
        failed,
        context.getString(firstError.labelRes()),
    )
    is UiEvent.RestoreFinished -> {
        val errorText = context.getString((firstError ?: ErrorKind.IO_ERROR).labelRes())
        when {
            restored > 0 && failed == 0 -> context.getString(R.string.event_restored, restored)
            restored == 0 && failed > 0 -> context.getString(R.string.event_restore_failed, errorText)
            else -> context.getString(R.string.event_restored_partial, restored, failed, errorText)
        }
    }
    is UiEvent.PasteFinished -> {
        val errorText = context.getString((firstError ?: ErrorKind.IO_ERROR).labelRes())
        when {
            cancelled -> context.getString(R.string.event_paste_cancelled, succeeded)
            succeeded == 0 && failed == 0 && skipped == 0 -> context.getString(R.string.event_paste_nothing)
            failed > 0 && skipped > 0 -> context.getString(R.string.event_paste_partial_skipped, succeeded, skipped, failed, errorText)
            failed > 0 -> context.getString(R.string.event_paste_partial, succeeded, failed, errorText)
            mode == ClipboardMode.CUT && skipped > 0 -> context.getString(R.string.event_paste_moved_skipped, succeeded, skipped)
            mode == ClipboardMode.CUT -> context.getString(R.string.event_paste_moved, succeeded)
            skipped > 0 -> context.getString(R.string.event_paste_done_skipped, succeeded, skipped)
            else -> context.getString(R.string.event_paste_done, succeeded)
        }
    }
    is UiEvent.ClipboardSet -> if (mode == ClipboardMode.COPY) {
        context.getString(R.string.event_copied, count)
    } else {
        context.getString(R.string.event_cut, count)
    }
    UiEvent.ClipboardCleared -> context.getString(R.string.event_clipboard_cleared)
    is UiEvent.LoadFailed -> context.getString(R.string.event_load_failed, context.getString(kind.labelRes()))
    is UiEvent.OpenFailed -> context.getString(R.string.event_open_failed, context.getString(kind.labelRes()))
    UiEvent.NoHandler -> context.getString(R.string.event_no_handler)
    UiEvent.InstallPermissionRequired -> context.getString(R.string.event_install_permission)
    is UiEvent.Extracted -> {
        val target = folderPath.ifEmpty { folderName }
        if (summary.failed > 0 || summary.skippedUnsafe > 0) {
            context.getString(R.string.event_extracted_partial, summary.extractedFiles, target, summary.skippedUnsafe, summary.failed)
        } else {
            context.getString(R.string.event_extracted, summary.extractedFiles, target)
        }
    }
    is UiEvent.ExtractFailed -> context.getString(R.string.event_extract_failed, context.getString(kind.labelRes()))
    UiEvent.ExtractCancelled -> context.getString(R.string.event_extract_cancelled)
    is UiEvent.ExtractedEntry -> context.getString(R.string.event_extracted_entry, name, dir)
    is UiEvent.Compressed -> context.getString(
        R.string.event_compressed,
        summary.files,
        com.zenkit.files.domain.PathUtils.nameOf(archivePath).ifEmpty { archivePath },
    )
    is UiEvent.CompressFailed -> context.getString(R.string.event_compress_failed, context.getString(kind.labelRes()))
    UiEvent.CompressCancelled -> context.getString(R.string.event_compress_cancelled)
    is UiEvent.TrashCleared -> context.getString(R.string.event_trash_cleared, count)
}
