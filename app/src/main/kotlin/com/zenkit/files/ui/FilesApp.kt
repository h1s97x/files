package com.zenkit.files.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.files.R
import com.zenkit.files.data.StorageAccess
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.ui.components.DeleteConfirmDialog
import com.zenkit.files.ui.components.DetailsDialog
import com.zenkit.files.ui.components.NameInputDialog
import com.zenkit.files.ui.components.OperationDialog
import com.zenkit.files.ui.components.labelRes

@Composable
fun FilesApp(
    viewModel: FilesViewModel,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = event.message(context)
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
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

    when {
        !state.hasAccess -> PermissionScreen(
            usesLegacyPermission = StorageAccess.requiresRuntimePermission(),
            onRequestAccess = onRequestAccess,
            onOpenSettings = onOpenSettings,
            onRecheck = { viewModel.refreshAccess() },
        )

        else -> when (val route = state.route) {
            Route.Home -> HomeScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )

            is Route.Browser -> BrowserScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )

            is Route.Category -> CategoryScreen(
                category = route.category,
                state = state,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )

            Route.Search -> SearchScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )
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
        )

        is Overlay.Rename -> NameInputDialog(
            title = stringResource(R.string.dialog_rename_title),
            initialName = overlay.entry.name,
            confirmLabel = stringResource(R.string.dialog_confirm),
            issue = overlay.issue,
            onConfirm = viewModel::submitName,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.DeleteConfirm -> DeleteConfirmDialog(
            entries = overlay.entries,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissOverlay,
        )

        is Overlay.Details -> DetailsDialog(
            overlay = overlay,
            onDismiss = viewModel::dismissOverlay,
        )

        null -> Unit
    }

    state.operation?.let { op ->
        OperationDialog(op = op, onCancel = viewModel::cancelOperation)
    }
}

private fun UiEvent.message(context: Context): String = when (this) {
    is UiEvent.Created -> context.getString(R.string.event_created, name)
    is UiEvent.Renamed -> context.getString(R.string.event_renamed, name)
    is UiEvent.Deleted -> context.getString(R.string.event_deleted, count)
    is UiEvent.DeletePartial -> context.getString(
        R.string.event_delete_partial,
        succeeded,
        failed,
        context.getString(firstError.labelRes()),
    )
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
}
