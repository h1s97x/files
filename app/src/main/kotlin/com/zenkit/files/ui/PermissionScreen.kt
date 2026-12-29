package com.zenkit.files.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.files.R
import com.zenkit.files.ui.components.AccentPillButton
import com.zenkit.files.ui.components.FilesBackdrop
import com.zenkit.files.ui.components.FilesIcon
import com.zenkit.files.ui.components.FilesIconKind
import com.zenkit.files.ui.components.SecondaryPillButton
import com.zenkit.files.ui.components.pressClickable
import com.zenkit.files.ui.components.staggeredEntrance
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
    FilesBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            HeroBadge(modifier = Modifier.staggeredEntrance(0, stepMillis = 0))
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.staggeredEntrance(1),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.staggeredEntrance(2),
            )
            Spacer(Modifier.height(24.dp))

            InfoCard(
                title = stringResource(R.string.permission_usage_title),
                icon = FilesIconKind.Info,
                modifier = Modifier.staggeredEntrance(3),
            ) {
                Text(
                    text = stringResource(
                        if (usesLegacyPermission) R.string.permission_usage_storage else R.string.permission_usage_all_files,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.body,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(FilesShapes.Inner)
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilesIcon(
                        kind = FilesIconKind.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = palette.onAccentSoft,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = stringResource(R.string.permission_not_network),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.body,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            InfoCard(
                title = stringResource(R.string.permission_steps_title),
                icon = FilesIconKind.Check,
                modifier = Modifier.staggeredEntrance(4),
            ) {
                val steps = stringResource(
                    if (usesLegacyPermission) R.string.permission_steps_body_10 else R.string.permission_steps_body_11,
                ).split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    steps.forEachIndexed { index, raw ->
                        StepRow(number = index + 1, text = raw.replace(Regex("^\\d+\\.\\s*"), ""))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.permission_steps_fallback),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            Spacer(Modifier.height(26.dp))

            AccentPillButton(
                text = stringResource(R.string.permission_grant),
                onClick = onRequestAccess,
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(5),
            )
            Spacer(Modifier.height(10.dp))
            SecondaryPillButton(
                text = stringResource(R.string.permission_grant_settings),
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(6),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.permission_recheck),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accentText,
                modifier = Modifier
                    .staggeredEntrance(7)
                    .clip(FilesShapes.Pill)
                    .pressClickable(role = Role.Button, pressedScale = 0.94f, onClick = onRecheck)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeroBadge(modifier: Modifier = Modifier) {
    val palette = LocalFilesPalette.current
    Box(
        modifier = modifier.size(152.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .clip(CircleShape)
                .background(palette.accentSoft.copy(alpha = 0.32f)),
        )
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd))),
        )
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep))),
            contentAlignment = Alignment.Center,
        ) {
            FilesIcon(
                kind = FilesIconKind.Shield,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = palette.onAccent,
                strokeWidth = 1.8.dp,
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    icon: FilesIconKind,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalFilesPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FilesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    FilesIcon(
                        kind = icon,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = palette.onAccentSoft,
                        strokeWidth = 2.dp,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    val palette = LocalFilesPalette.current
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onAccentSoft,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.body,
            modifier = Modifier
                .weight(1f)
                .padding(top = 1.dp),
        )
    }
}
