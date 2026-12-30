package com.zenkit.files.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FilesIconKind {
    Back,
    Search,
    Close,
    More,
    Plus,
    FolderPlus,
    Sort,
    Check,
    Copy,
    Cut,
    Paste,
    Trash,
    Edit,
    Info,
    Refresh,
    ChevronRight,
    ChevronDown,
    Storage,
    Download,
    Image,
    Video,
    Audio,
    Document,
    Archive,
    Apk,
    Folder,
    File,
    Warning,
    Shield,
    Settings,
    Chart,
}

@Composable
fun FilesIcon(
    kind: FilesIconKind,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color,
    strokeWidth: Dp = 2.dp,
) {
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(
        modifier = modifier
            .size(24.dp)
            .then(semanticsModifier),
    ) {
        val scale = size.minDimension / 24f
        val stroke = strokeWidth.toPx()
        fun pt(x: Float, y: Float) = Offset(x * scale, y * scale)
        fun path(block: Path.() -> Unit) = Path().apply {
            // 统一按 24x24 坐标系绘制
            block()
        }
        val lineStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, pt(x1, y1), pt(x2, y2), stroke, StrokeCap.Round)
        }

        fun folderPath(): Path = path {
            moveTo(3f * scale, 7f * scale)
            lineTo(3f * scale, 19f * scale)
            lineTo(21f * scale, 19f * scale)
            lineTo(21f * scale, 8f * scale)
            lineTo(12f * scale, 8f * scale)
            lineTo(10f * scale, 5f * scale)
            lineTo(3f * scale, 5f * scale)
            close()
        }

        when (kind) {
            FilesIconKind.Back -> {
                val p = path {
                    moveTo(14.5f * scale, 5f * scale)
                    lineTo(7.5f * scale, 12f * scale)
                    lineTo(14.5f * scale, 19f * scale)
                }
                drawPath(p, tint, style = lineStyle)
            }

            FilesIconKind.Search -> {
                drawCircle(tint, 6f * scale, pt(10.5f, 10.5f), style = lineStyle)
                line(15.1f, 15.1f, 19.3f, 19.3f)
            }

            FilesIconKind.Close -> {
                line(7f, 7f, 17f, 17f)
                line(17f, 7f, 7f, 17f)
            }

            FilesIconKind.More -> {
                drawCircle(tint, 1.5f * scale, pt(12f, 5.5f))
                drawCircle(tint, 1.5f * scale, pt(12f, 12f))
                drawCircle(tint, 1.5f * scale, pt(12f, 18.5f))
            }

            FilesIconKind.Plus -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }

            FilesIconKind.FolderPlus -> {
                drawPath(folderPath(), tint, style = lineStyle)
                line(12f, 10.5f, 12f, 16f)
                line(9.25f, 13.25f, 14.75f, 13.25f)
            }

            FilesIconKind.Sort -> {
                line(4f, 7f, 20f, 7f)
                line(4f, 12f, 15f, 12f)
                line(4f, 17f, 10f, 17f)
            }

            FilesIconKind.Check -> {
                val p = path {
                    moveTo(5f * scale, 12.5f * scale)
                    lineTo(10f * scale, 17.5f * scale)
                    lineTo(19f * scale, 7.5f * scale)
                }
                drawPath(p, tint, style = lineStyle)
            }

            FilesIconKind.Copy -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(8.5f, 8.5f),
                    size = Size(11.5f * scale, 11.5f * scale),
                    cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                    style = lineStyle,
                )
                val back = path {
                    moveTo(15.5f * scale, 5.5f * scale)
                    lineTo(6.5f * scale, 5.5f * scale)
                    cubicTo(5.4f * scale, 5.5f * scale, 4.5f * scale, 6.4f * scale, 4.5f * scale, 7.5f * scale)
                    lineTo(4.5f * scale, 16.5f * scale)
                }
                drawPath(back, tint, style = lineStyle)
            }

            FilesIconKind.Cut -> {
                drawCircle(tint, 2.6f * scale, pt(7f, 7.5f), style = lineStyle)
                drawCircle(tint, 2.6f * scale, pt(7f, 16.5f), style = lineStyle)
                line(9.2f, 9f, 20f, 16.5f)
                line(9.2f, 15f, 20f, 7.5f)
            }

            FilesIconKind.Paste -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(5f, 4.5f),
                    size = Size(14f * scale, 16.5f * scale),
                    cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                    style = lineStyle,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = pt(8.5f, 2.5f),
                    size = Size(7f * scale, 4f * scale),
                    cornerRadius = CornerRadius(1.4f * scale, 1.4f * scale),
                    style = lineStyle,
                )
                line(8.5f, 12f, 15.5f, 12f)
                line(8.5f, 16f, 13f, 16f)
            }

            FilesIconKind.Trash -> {
                line(5f, 7f, 19f, 7f)
                val handle = path {
                    moveTo(9f * scale, 7f * scale)
                    lineTo(9f * scale, 4.5f * scale)
                    lineTo(15f * scale, 4.5f * scale)
                    lineTo(15f * scale, 7f * scale)
                }
                drawPath(handle, tint, style = lineStyle)
                val body = path {
                    moveTo(7f * scale, 7f * scale)
                    lineTo(8.2f * scale, 19.2f * scale)
                    lineTo(15.8f * scale, 19.2f * scale)
                    lineTo(17f * scale, 7f * scale)
                }
                drawPath(body, tint, style = lineStyle)
                line(10.2f, 11f, 10.6f, 16f)
                line(13.8f, 11f, 13.4f, 16f)
            }

            FilesIconKind.Edit -> {
                val pencil = path {
                    moveTo(5f * scale, 19f * scale)
                    lineTo(5.6f * scale, 14.8f * scale)
                    lineTo(15f * scale, 5.4f * scale)
                    lineTo(18.6f * scale, 9f * scale)
                    lineTo(9.2f * scale, 18.4f * scale)
                    close()
                }
                drawPath(pencil, tint, style = lineStyle)
                line(12.8f, 7.6f, 16.4f, 11.2f)
            }

            FilesIconKind.Info -> {
                drawCircle(tint, 8.6f * scale, pt(12f, 12f), style = lineStyle)
                drawCircle(tint, 1.1f * scale, pt(12f, 8.3f))
                line(12f, 11.2f, 12f, 16.2f)
            }

            FilesIconKind.Refresh -> {
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = pt(5f, 5f),
                    size = Size(14f * scale, 14f * scale),
                    style = lineStyle,
                )
                line(16f, 4.6f, 16.6f, 8.3f)
                line(16.6f, 8.3f, 12.9f, 8.9f)
            }

            FilesIconKind.ChevronRight -> {
                val p = path {
                    moveTo(9.5f * scale, 6f * scale)
                    lineTo(15.5f * scale, 12f * scale)
                    lineTo(9.5f * scale, 18f * scale)
                }
                drawPath(p, tint, style = lineStyle)
            }

            FilesIconKind.ChevronDown -> {
                val p = path {
                    moveTo(6f * scale, 9.5f * scale)
                    lineTo(12f * scale, 15.5f * scale)
                    lineTo(18f * scale, 9.5f * scale)
                }
                drawPath(p, tint, style = lineStyle)
            }

            FilesIconKind.Storage -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3.5f, 6f),
                    size = Size(17f * scale, 12f * scale),
                    cornerRadius = CornerRadius(3f * scale, 3f * scale),
                    style = lineStyle,
                )
                line(3.5f, 13f, 20.5f, 13f)
                drawCircle(tint, 1.1f * scale, pt(16.8f, 15.5f))
                line(7f, 15.5f, 11.5f, 15.5f)
            }

            FilesIconKind.Download -> {
                line(12f, 4f, 12f, 15f)
                val arrow = path {
                    moveTo(7.5f * scale, 10.8f * scale)
                    lineTo(12f * scale, 15.2f * scale)
                    lineTo(16.5f * scale, 10.8f * scale)
                }
                drawPath(arrow, tint, style = lineStyle)
                val tray = path {
                    moveTo(4.5f * scale, 16f * scale)
                    lineTo(4.5f * scale, 19f * scale)
                    lineTo(19.5f * scale, 19f * scale)
                    lineTo(19.5f * scale, 16f * scale)
                }
                drawPath(tray, tint, style = lineStyle)
            }

            FilesIconKind.Image -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3f, 5f),
                    size = Size(18f * scale, 14f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                    style = lineStyle,
                )
                drawCircle(tint, 1.6f * scale, pt(8.5f, 10f))
                val hill = path {
                    moveTo(5f * scale, 17f * scale)
                    lineTo(10f * scale, 12.5f * scale)
                    lineTo(14f * scale, 16f * scale)
                    lineTo(17f * scale, 13.5f * scale)
                    lineTo(20f * scale, 16.5f * scale)
                }
                drawPath(hill, tint, style = lineStyle)
            }

            FilesIconKind.Video -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3f, 6f),
                    size = Size(12.5f * scale, 12f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                    style = lineStyle,
                )
                val lens = path {
                    moveTo(15.5f * scale, 10.3f * scale)
                    lineTo(21f * scale, 7f * scale)
                    lineTo(21f * scale, 17f * scale)
                    lineTo(15.5f * scale, 13.7f * scale)
                    close()
                }
                drawPath(lens, tint, style = lineStyle)
            }

            FilesIconKind.Audio -> {
                line(9.2f, 17f, 9.2f, 6.2f)
                line(9.2f, 6.2f, 18f, 4f)
                line(18f, 4f, 18f, 14.4f)
                drawCircle(tint, 2.6f * scale, pt(6.6f, 17.2f), style = lineStyle)
                drawCircle(tint, 2.6f * scale, pt(15.4f, 14.6f), style = lineStyle)
            }

            FilesIconKind.Document -> {
                val page = path {
                    moveTo(6f * scale, 3f * scale)
                    lineTo(14f * scale, 3f * scale)
                    lineTo(18.5f * scale, 7.5f * scale)
                    lineTo(18.5f * scale, 21f * scale)
                    lineTo(6f * scale, 21f * scale)
                    close()
                }
                drawPath(page, tint, style = lineStyle)
                line(14f, 3.2f, 14f, 7.5f)
                line(14f, 7.5f, 18.3f, 7.5f)
                line(9f, 12f, 15.5f, 12f)
                line(9f, 15.5f, 15.5f, 15.5f)
                line(9f, 18.5f, 12.5f, 18.5f)
            }

            FilesIconKind.Archive -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(4f, 4f),
                    size = Size(16f * scale, 16f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                    style = lineStyle,
                )
                line(4f, 9f, 20f, 9f)
                line(10f, 4f, 10f, 7f)
                line(14f, 4f, 14f, 7f)
                line(10f, 11f, 10f, 13f)
                line(14f, 11f, 14f, 13f)
                line(12f, 13f, 12f, 17f)
            }

            FilesIconKind.Apk -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(4f, 6.5f),
                    size = Size(16f * scale, 13.5f * scale),
                    cornerRadius = CornerRadius(2.6f * scale, 2.6f * scale),
                    style = lineStyle,
                )
                line(4f, 11f, 20f, 11f)
                line(12f, 12.8f, 12f, 17f)
                val arrow = path {
                    moveTo(9.8f * scale, 15f * scale)
                    lineTo(12f * scale, 17.2f * scale)
                    lineTo(14.2f * scale, 15f * scale)
                }
                drawPath(arrow, tint, style = lineStyle)
            }

            FilesIconKind.Folder -> {
                drawPath(folderPath(), tint, style = lineStyle)
            }

            FilesIconKind.File -> {
                val page = path {
                    moveTo(6f * scale, 3f * scale)
                    lineTo(14f * scale, 3f * scale)
                    lineTo(18.5f * scale, 7.5f * scale)
                    lineTo(18.5f * scale, 21f * scale)
                    lineTo(6f * scale, 21f * scale)
                    close()
                }
                drawPath(page, tint, style = lineStyle)
                line(14f, 3.2f, 14f, 7.5f)
                line(14f, 7.5f, 18.3f, 7.5f)
            }

            FilesIconKind.Warning -> {
                val tri = path {
                    moveTo(12f * scale, 4f * scale)
                    lineTo(21f * scale, 19.5f * scale)
                    lineTo(3f * scale, 19.5f * scale)
                    close()
                }
                drawPath(tri, tint, style = lineStyle)
                line(12f, 9.5f, 12f, 14.5f)
                drawCircle(tint, 1.1f * scale, pt(12f, 17f))
            }

            FilesIconKind.Shield -> {
                val shield = path {
                    moveTo(12f * scale, 3f * scale)
                    lineTo(19.5f * scale, 6f * scale)
                    lineTo(19.5f * scale, 11.5f * scale)
                    cubicTo(19.5f * scale, 16f * scale, 16.5f * scale, 19.2f * scale, 12f * scale, 21f * scale)
                    cubicTo(7.5f * scale, 19.2f * scale, 4.5f * scale, 16f * scale, 4.5f * scale, 11.5f * scale)
                    lineTo(4.5f * scale, 6f * scale)
                    close()
                }
                drawPath(shield, tint, style = lineStyle)
                val check = path {
                    moveTo(8.5f * scale, 12f * scale)
                    lineTo(11f * scale, 14.5f * scale)
                    lineTo(15.5f * scale, 9.8f * scale)
                }
                drawPath(check, tint, style = lineStyle)
            }

            FilesIconKind.Settings -> {
                // 两条滑块：表示外观 / 偏好设置
                line(4f, 8f, 20f, 8f)
                drawCircle(tint, 2.6f * scale, pt(9f, 8f))
                line(4f, 16f, 20f, 16f)
                drawCircle(tint, 2.6f * scale, pt(15f, 16f))
            }

            FilesIconKind.Chart -> {
                line(3.5f, 19.5f, 20.5f, 19.5f)
                line(6.5f, 19.5f, 6.5f, 12.5f)
                line(11.2f, 19.5f, 11.2f, 8f)
                line(16f, 19.5f, 16f, 4.5f)
            }
        }
    }
}
