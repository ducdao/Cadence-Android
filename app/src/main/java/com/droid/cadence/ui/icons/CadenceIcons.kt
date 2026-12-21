package com.droid.cadence.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CadenceIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private val fill = SolidColor(Color.Black)

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = fill) {
                moveTo(8f, 5.14f)
                verticalLineTo(18.86f)
                curveTo(8f, 19.65f, 8.87f, 20.12f, 9.54f, 19.7f)
                lineTo(19.6f, 12.84f)
                curveTo(20.22f, 12.44f, 20.22f, 11.56f, 19.6f, 11.16f)
                lineTo(9.54f, 4.3f)
                curveTo(8.87f, 3.88f, 8f, 4.35f, 8f, 5.14f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = fill) {
                moveTo(7f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(7f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(17f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("SkipNext") {
            path(fill = fill) {
                moveTo(6f, 18f)
                lineTo(14.5f, 12f)
                lineTo(6f, 6f)
                close()
                moveTo(16f, 6f)
                horizontalLineTo(18f)
                verticalLineTo(18f)
                horizontalLineTo(16f)
                close()
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        icon("SkipPrevious") {
            path(fill = fill) {
                moveTo(6f, 6f)
                horizontalLineTo(8f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(18f, 18f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    val QueueMusic: ImageVector by lazy {
        icon("QueueMusic") {
            path(fill = fill) {
                moveTo(3f, 6f)
                horizontalLineTo(15f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 10f)
                horizontalLineTo(15f)
                verticalLineTo(12f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 14f)
                horizontalLineTo(11f)
                verticalLineTo(16f)
                horizontalLineTo(3f)
                close()
                moveTo(17f, 10f)
                verticalLineTo(16.2f)
                curveTo(16.6f, 16.07f, 16.17f, 16f, 15.75f, 16f)
                curveTo(14.23f, 16f, 13f, 17.12f, 13f, 18.5f)
                curveTo(13f, 19.88f, 14.23f, 21f, 15.75f, 21f)
                curveTo(17.27f, 21f, 18.5f, 19.88f, 18.5f, 18.5f)
                verticalLineTo(12f)
                horizontalLineTo(21f)
                verticalLineTo(10f)
                close()
            }
        }
    }

    val LibraryMusic: ImageVector by lazy {
        icon("LibraryMusic") {
            path(fill = fill) {
                moveTo(4f, 6f)
                horizontalLineTo(2f)
                verticalLineTo(20f)
                curveTo(2f, 21.1f, 2.9f, 22f, 4f, 22f)
                horizontalLineTo(18f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(20f, 2f)
                horizontalLineTo(8f)
                curveTo(6.9f, 2f, 6f, 2.9f, 6f, 4f)
                verticalLineTo(16f)
                curveTo(6f, 17.1f, 6.9f, 18f, 8f, 18f)
                horizontalLineTo(20f)
                curveTo(21.1f, 18f, 22f, 17.1f, 22f, 16f)
                verticalLineTo(4f)
                curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f)
                close()
                moveTo(18f, 7f)
                horizontalLineTo(15f)
                verticalLineTo(12.5f)
                curveTo(15f, 13.88f, 13.88f, 15f, 12.5f, 15f)
                curveTo(11.12f, 15f, 10f, 13.88f, 10f, 12.5f)
                curveTo(10f, 11.12f, 11.12f, 10f, 12.5f, 10f)
                curveTo(13.07f, 10f, 13.58f, 10.19f, 14f, 10.51f)
                verticalLineTo(5f)
                horizontalLineTo(18f)
                close()
            }
        }
    }

    val Speed: ImageVector by lazy {
        icon("Speed") {
            path(fill = fill) {
                moveTo(12f, 4f)
                curveTo(6.48f, 4f, 2f, 8.48f, 2f, 14f)
                curveTo(2f, 16.5f, 2.92f, 18.78f, 4.44f, 20.53f)
                lineTo(6.05f, 19.12f)
                curveTo(4.82f, 17.75f, 4.06f, 15.96f, 4.06f, 14f)
                curveTo(4.06f, 9.61f, 7.61f, 6.06f, 12f, 6.06f)
                curveTo(16.39f, 6.06f, 19.94f, 9.61f, 19.94f, 14f)
                curveTo(19.94f, 15.96f, 19.18f, 17.75f, 17.95f, 19.12f)
                lineTo(19.56f, 20.53f)
                curveTo(21.08f, 18.78f, 22f, 16.5f, 22f, 14f)
                curveTo(22f, 8.48f, 17.52f, 4f, 12f, 4f)
                close()
                moveTo(12f, 12f)
                curveTo(10.9f, 12f, 10f, 12.9f, 10f, 14f)
                curveTo(10f, 15.1f, 10.9f, 16f, 12f, 16f)
                curveTo(13.1f, 16f, 14f, 15.1f, 14f, 14f)
                curveTo(14f, 13.72f, 13.94f, 13.45f, 13.84f, 13.21f)
                lineTo(17.5f, 9.55f)
                lineTo(16.08f, 8.13f)
                lineTo(12.42f, 11.79f)
                curveTo(12.28f, 11.73f, 12.14f, 12f, 12f, 12f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 8.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 8.5f)
                moveTo(12f, 2.5f)
                verticalLineTo(5f)
                moveTo(12f, 19f)
                verticalLineTo(21.5f)
                moveTo(4.93f, 4.93f)
                lineTo(6.7f, 6.7f)
                moveTo(17.3f, 17.3f)
                lineTo(19.07f, 19.07f)
                moveTo(2.5f, 12f)
                horizontalLineTo(5f)
                moveTo(19f, 12f)
                horizontalLineTo(21.5f)
                moveTo(4.93f, 19.07f)
                lineTo(6.7f, 17.3f)
                moveTo(17.3f, 6.7f)
                lineTo(19.07f, 4.93f)
            }
        }
    }

    val AddLink: ImageVector by lazy {
        icon("AddLink") {
            path(fill = fill) {
                moveTo(11f, 17f)
                horizontalLineTo(7f)
                curveTo(4.24f, 17f, 2f, 14.76f, 2f, 12f)
                curveTo(2f, 9.24f, 4.24f, 7f, 7f, 7f)
                horizontalLineTo(11f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                curveTo(5.34f, 9f, 4f, 10.34f, 4f, 12f)
                curveTo(4f, 13.66f, 5.34f, 15f, 7f, 15f)
                horizontalLineTo(11f)
                close()
                moveTo(8f, 11f)
                horizontalLineTo(16f)
                verticalLineTo(13f)
                horizontalLineTo(8f)
                close()
                moveTo(17f, 7f)
                horizontalLineTo(13f)
                verticalLineTo(9f)
                horizontalLineTo(17f)
                curveTo(18.66f, 9f, 20f, 10.34f, 20f, 12f)
                curveTo(20f, 13.66f, 18.66f, 15f, 17f, 15f)
                horizontalLineTo(13f)
                verticalLineTo(17f)
                horizontalLineTo(17f)
                curveTo(19.76f, 17f, 22f, 14.76f, 22f, 12f)
                curveTo(22f, 9.24f, 19.76f, 7f, 17f, 7f)
                close()
            }
        }
    }

    val AudioFile: ImageVector by lazy {
        icon("AudioFile") {
            path(fill = fill) {
                moveTo(14f, 2f)
                horizontalLineTo(6f)
                curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
                verticalLineTo(20f)
                curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
                horizontalLineTo(18f)
                curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
                verticalLineTo(8f)
                close()
                moveTo(13f, 9f)
                verticalLineTo(3.5f)
                lineTo(18.5f, 9f)
                close()
                moveTo(12f, 11f)
                verticalLineTo(16.18f)
                curveTo(11.69f, 16.06f, 11.35f, 16f, 11f, 16f)
                curveTo(9.62f, 16f, 8.5f, 17.12f, 8.5f, 18.5f)
                curveTo(8.5f, 19.88f, 9.62f, 21f, 11f, 21f)
                curveTo(12.38f, 21f, 13.5f, 19.88f, 13.5f, 18.5f)
                verticalLineTo(13f)
                horizontalLineTo(16f)
                verticalLineTo(11f)
                close()
            }
        }
    }

    val Add: ImageVector by lazy {
        icon("Add") {
            path(fill = fill) {
                moveTo(11f, 5f)
                horizontalLineTo(13f)
                verticalLineTo(11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                verticalLineTo(19f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                close()
            }
        }
    }

    val Remove: ImageVector by lazy {
        icon("Remove") {
            path(fill = fill) {
                moveTo(5f, 11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                close()
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            path(fill = fill) {
                moveTo(3f, 17.25f)
                verticalLineTo(21f)
                horizontalLineTo(6.75f)
                lineTo(17.81f, 9.94f)
                lineTo(14.06f, 6.19f)
                close()
                moveTo(20.71f, 7.04f)
                curveTo(21.1f, 6.65f, 21.1f, 6.02f, 20.71f, 5.63f)
                lineTo(18.37f, 3.29f)
                curveTo(17.98f, 2.9f, 17.35f, 2.9f, 16.96f, 3.29f)
                lineTo(15.13f, 5.12f)
                lineTo(18.88f, 8.87f)
                close()
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("Delete") {
            path(fill = fill) {
                moveTo(6f, 19f)
                curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f)
                horizontalLineTo(16f)
                curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f)
                verticalLineTo(7f)
                horizontalLineTo(6f)
                close()
                moveTo(19f, 4f)
                horizontalLineTo(15.5f)
                lineTo(14.5f, 3f)
                horizontalLineTo(9.5f)
                lineTo(8.5f, 4f)
                horizontalLineTo(5f)
                verticalLineTo(6f)
                horizontalLineTo(19f)
                close()
            }
        }
    }

    val DragHandle: ImageVector by lazy {
        icon("DragHandle") {
            path(fill = fill) {
                moveTo(5f, 9f)
                horizontalLineTo(19f)
                verticalLineTo(11f)
                horizontalLineTo(5f)
                close()
                moveTo(5f, 13f)
                horizontalLineTo(19f)
                verticalLineTo(15f)
                horizontalLineTo(5f)
                close()
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("MoreVert") {
            path(fill = fill) {
                moveTo(12f, 6f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 6f)
                moveTo(12f, 12f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 12f)
                moveTo(12f, 18f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 18f)
            }
        }
    }

    val Metronome: ImageVector by lazy {
        icon("Metronome") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f)
                lineTo(5f, 21f)
                horizontalLineTo(19f)
                close()
                moveTo(12f, 6.2f)
                lineTo(16.1f, 18f)
                horizontalLineTo(7.9f)
                close()
            }
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 17f)
                lineTo(17.5f, 8.5f)
            }
        }
    }

    val Print: ImageVector by lazy {
        icon("Print") {
            path(fill = fill) {
                moveTo(19f, 8f)
                horizontalLineTo(5f)
                curveTo(3.34f, 8f, 2f, 9.34f, 2f, 11f)
                verticalLineTo(17f)
                horizontalLineTo(6f)
                verticalLineTo(21f)
                horizontalLineTo(18f)
                verticalLineTo(17f)
                horizontalLineTo(22f)
                verticalLineTo(11f)
                curveTo(22f, 9.34f, 20.66f, 8f, 19f, 8f)
                close()
                moveTo(16f, 19f)
                horizontalLineTo(8f)
                verticalLineTo(14f)
                horizontalLineTo(16f)
                close()
                moveTo(18f, 3f)
                horizontalLineTo(6f)
                verticalLineTo(7f)
                horizontalLineTo(18f)
                close()
            }
        }
    }

    val Speaker: ImageVector by lazy {
        icon("Speaker") {
            path(fill = fill) {
                moveTo(3f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(4f)
                lineTo(7f, 9f)
                close()
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(16.02f)
                curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f)
                close()
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            path(fill = fill) {
                moveTo(5f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(7f)
                horizontalLineTo(7f)
                verticalLineTo(10f)
                horizontalLineTo(5f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(19f)
                verticalLineTo(10f)
                horizontalLineTo(17f)
                verticalLineTo(7f)
                horizontalLineTo(14f)
                close()
                moveTo(5f, 14f)
                horizontalLineTo(7f)
                verticalLineTo(17f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(5f)
                close()
                moveTo(17f, 14f)
                horizontalLineTo(19f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                verticalLineTo(17f)
                horizontalLineTo(17f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path(fill = fill) {
                moveTo(17.65f, 6.35f)
                curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
                curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
                curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
                horizontalLineTo(17.65f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
                lineTo(13f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(4f)
                close()
            }
        }
    }

    val OpenInNew: ImageVector by lazy {
        icon("OpenInNew") {
            path(fill = fill) {
                moveTo(19f, 19f)
                horizontalLineTo(5f)
                verticalLineTo(5f)
                horizontalLineTo(12f)
                verticalLineTo(3f)
                horizontalLineTo(5f)
                curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f)
                verticalLineTo(19f)
                curveTo(3f, 20.1f, 3.89f, 21f, 5f, 21f)
                horizontalLineTo(19f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
                verticalLineTo(12f)
                horizontalLineTo(19f)
                close()
                moveTo(14f, 3f)
                verticalLineTo(5f)
                horizontalLineTo(17.59f)
                lineTo(7.76f, 14.83f)
                lineTo(9.17f, 16.24f)
                lineTo(19f, 6.41f)
                verticalLineTo(10f)
                horizontalLineTo(21f)
                verticalLineTo(3f)
                close()
            }
        }
    }

    val Keyboard: ImageVector by lazy {
        icon("Keyboard") {
            path(fill = fill) {
                moveTo(20f, 5f)
                horizontalLineTo(4f)
                curveTo(2.9f, 5f, 2.01f, 5.9f, 2.01f, 7f)
                lineTo(2f, 17f)
                curveTo(2f, 18.1f, 2.9f, 19f, 4f, 19f)
                horizontalLineTo(20f)
                curveTo(21.1f, 19f, 22f, 18.1f, 22f, 17f)
                verticalLineTo(7f)
                curveTo(22f, 5.9f, 21.1f, 5f, 20f, 5f)
                close()
                moveTo(11f, 8f)
                horizontalLineTo(13f)
                verticalLineTo(10f)
                horizontalLineTo(11f)
                close()
                moveTo(11f, 11f)
                horizontalLineTo(13f)
                verticalLineTo(13f)
                horizontalLineTo(11f)
                close()
                moveTo(8f, 8f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(8f)
                close()
                moveTo(8f, 11f)
                horizontalLineTo(10f)
                verticalLineTo(13f)
                horizontalLineTo(8f)
                close()
                moveTo(5f, 8f)
                horizontalLineTo(7f)
                verticalLineTo(10f)
                horizontalLineTo(5f)
                close()
                moveTo(5f, 11f)
                horizontalLineTo(7f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                close()
                moveTo(16f, 17f)
                horizontalLineTo(8f)
                verticalLineTo(15f)
                horizontalLineTo(16f)
                close()
                moveTo(14f, 11f)
                horizontalLineTo(16f)
                verticalLineTo(13f)
                horizontalLineTo(14f)
                close()
                moveTo(14f, 8f)
                horizontalLineTo(16f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(17f, 11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                close()
                moveTo(17f, 8f)
                horizontalLineTo(19f)
                verticalLineTo(10f)
                horizontalLineTo(17f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(fill = fill) {
                moveTo(19f, 6.41f)
                lineTo(17.59f, 5f)
                lineTo(12f, 10.59f)
                lineTo(6.41f, 5f)
                lineTo(5f, 6.41f)
                lineTo(10.59f, 12f)
                lineTo(5f, 17.59f)
                lineTo(6.41f, 19f)
                lineTo(12f, 13.41f)
                lineTo(17.59f, 19f)
                lineTo(19f, 17.59f)
                lineTo(13.41f, 12f)
                close()
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            path(fill = fill) {
                moveTo(7.41f, 15.41f)
                lineTo(12f, 10.83f)
                lineTo(16.59f, 15.41f)
                lineTo(18f, 14f)
                lineTo(12f, 8f)
                lineTo(6f, 14f)
                close()
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            path(fill = fill) {
                moveTo(7.41f, 8.59f)
                lineTo(12f, 13.17f)
                lineTo(16.59f, 8.59f)
                lineTo(18f, 10f)
                lineTo(12f, 16f)
                lineTo(6f, 10f)
                close()
            }
        }
    }

    val PulseWave: ImageVector by lazy {
        icon("PulseWave") {
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 12f)
                horizontalLineTo(5.5f)
                lineTo(8f, 5.5f)
                lineTo(11.5f, 18.5f)
                lineTo(15f, 8.5f)
                lineTo(17.5f, 12f)
                horizontalLineTo(22f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") {
            path(fill = fill) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                lineTo(21f, 6f)
                lineTo(17f, 2f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(7f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineTo(14f)
                lineTo(3f, 18f)
                lineTo(7f, 22f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                close()
            }
        }
    }

    val RepeatOne: ImageVector by lazy {
        icon("RepeatOne") {
            path(fill = fill) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                lineTo(21f, 6f)
                lineTo(17f, 2f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(7f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineTo(14f)
                lineTo(3f, 18f)
                lineTo(7f, 22f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                close()
                moveTo(13f, 15f)
                verticalLineTo(9f)
                horizontalLineTo(12f)
                lineTo(10f, 10f)
                verticalLineTo(11.5f)
                horizontalLineTo(11.5f)
                verticalLineTo(15f)
                close()
            }
        }
    }
}
