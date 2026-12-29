package com.zenkit.files

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.files.data.StorageAccess
import com.zenkit.files.ui.FilesApp
import com.zenkit.files.ui.FilesViewModel
import com.zenkit.files.ui.theme.FilesTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FilesViewModel by viewModels {
        FilesViewModel.factory((application as FilesApplication).container)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        viewModel.refreshAccess()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            FilesTheme(
                darkTheme = appearance.isDark(isSystemInDarkTheme()),
                fontScale = appearance.fontScale.scale,
            ) {
                FilesApp(
                    viewModel = viewModel,
                    onRequestAccess = {
                        if (StorageAccess.requiresRuntimePermission()) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_EXTERNAL_STORAGE,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                                ),
                            )
                        } else {
                            StorageAccess.openAllFilesAccessSettings(this)
                        }
                    },
                    onOpenSettings = { StorageAccess.openAppDetailsSettings(this) },
                )
            }
        }
        viewModel.refreshAccess()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }
}
