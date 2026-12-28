package com.zenkit.files.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.ui.components.AccentPillButton
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.theme.FilesShapes
import com.zenkit.files.ui.theme.LocalFilesPalette

@Composable
fun PermissionScreen(
    usesLegacyPermission: Boolean,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit,
) {
    val palette = LocalFilesPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.Shield,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = palette.onAccentSoft,
                strokeWidth = 1.8.dp,
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.permission_title),
            style = MaterialTheme.typography.headlineSmall,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = FilesShapes.Panel,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.permission_usage_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (usesLegacyPermission) R.string.permission_usage_storage else R.string.permission_usage_all_files,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.body,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    FilesIcon(
                        kind = FilesIconKind.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.onAccentSoft,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.permission_not_network),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = FilesShapes.Panel,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.permission_steps_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        if (usesLegacyPermission) R.string.permission_steps_body_10 else R.string.permission_steps_body_11,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.body,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.permission_steps_fallback),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        }
        Spacer(Modifier.height(26.dp))

        AccentPillButton(
            text = stringResource(R.string.permission_grant),
            onClick = onRequestAccess,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onOpenSettings,
            colors = ButtonDefaults.textButtonColors(contentColor = palette.body),
        ) {
            Text(stringResource(R.string.permission_grant_settings))
        }
        TextButton(
            onClick = onRecheck,
            colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
        ) {
            Text(stringResource(R.string.permission_recheck))
        }
        Spacer(Modifier.height(12.dp))
    }
}
