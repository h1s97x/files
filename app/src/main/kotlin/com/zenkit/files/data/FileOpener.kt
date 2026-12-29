package com.zenkit.files.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.MimeTypes
import java.io.File

/** 打开文件 / 安装 APK 的结果，便于 ViewModel 给出提示。 */
sealed interface OpenResult {
    data object Opened : OpenResult
    data object NoHandler : OpenResult

    /** 已跳转到「安装未知应用」授权页，用户授权后需再次点击安装。 */
    data object InstallPermissionRequired : OpenResult
    data class Failed(val kind: ErrorKind) : OpenResult
}

interface FileOpener {
    fun open(entry: FileEntry): OpenResult
    fun installApk(entry: FileEntry): OpenResult
}

/**
 * 通过 [FileProvider] 把共享存储中的文件以 content:// URI 交给第三方应用，
 * 只授予只读权限，不暴露文件路径。
 */
class AndroidFileOpener(private val context: Context) : FileOpener {

    override fun open(entry: FileEntry): OpenResult {
        if (!File(entry.path).exists()) return OpenResult.Failed(ErrorKind.NOT_FOUND)
        val uri = uriFor(entry) ?: return OpenResult.Failed(ErrorKind.ILLEGAL_TARGET)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, MimeTypes.of(entry.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return launch(intent)
    }

    override fun installApk(entry: FileEntry): OpenResult {
        if (!File(entry.path).exists()) return OpenResult.Failed(ErrorKind.NOT_FOUND)
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(settings)
                OpenResult.InstallPermissionRequired
            } catch (_: ActivityNotFoundException) {
                OpenResult.NoHandler
            } catch (_: Exception) {
                OpenResult.Failed(ErrorKind.IO_ERROR)
            }
        }
        val uri = uriFor(entry) ?: return OpenResult.Failed(ErrorKind.ILLEGAL_TARGET)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, MimeTypes.APK)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        return launch(intent)
    }

    private fun uriFor(entry: FileEntry): Uri? = try {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(entry.path),
        )
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: Exception) {
        null
    }

    private fun launch(intent: Intent): OpenResult = try {
        context.startActivity(intent)
        OpenResult.Opened
    } catch (_: ActivityNotFoundException) {
        OpenResult.NoHandler
    } catch (_: SecurityException) {
        OpenResult.Failed(ErrorKind.PERMISSION_DENIED)
    } catch (_: Exception) {
        OpenResult.Failed(ErrorKind.IO_ERROR)
    }
}
