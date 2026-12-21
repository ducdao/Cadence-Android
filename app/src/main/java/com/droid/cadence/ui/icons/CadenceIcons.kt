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

    val ArrowDropDown: ImageVector by lazy {
        icon("ArrowDropDown") {
            path(fill = fill) {
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(fill = fill) {
                moveTo(9f, 16.17f)
                lineTo(4.83f, 12f)
                lineTo(3.41f, 13.41f)
                lineTo(9f, 19f)
                lineTo(21f, 7f)
                lineTo(19.59f, 5.59f)
                close()
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(10f, 17f)
                lineTo(5f, 12f)
                lineTo(6.41f, 10.59f)
                lineTo(10f, 14.17f)
                lineTo(17.59f, 6.58f)
                lineTo(19f, 8f)
                close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            path(fill = fill) {
                moveTo(3f, 17f)
                verticalLineTo(19f)
                horizontalLineTo(9f)
                verticalLineTo(17f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 5f)
                verticalLineTo(7f)
                horizontalLineTo(13f)
                verticalLineTo(5f)
                horizontalLineTo(3f)
                close()
                moveTo(13f, 21f)
                verticalLineTo(19f)
                horizontalLineTo(21f)
                verticalLineTo(17f)
                horizontalLineTo(13f)
                verticalLineTo(15f)
                horizontalLineTo(11f)
                verticalLineTo(21f)
                horizontalLineTo(13f)
                close()
                moveTo(7f, 9f)
                verticalLineTo(11f)
                horizontalLineTo(3f)
                verticalLineTo(13f)
                horizontalLineTo(7f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                close()
                moveTo(21f, 13f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(21f)
                close()
                moveTo(15f, 9f)
                horizontalLineTo(17f)
                verticalLineTo(7f)
                horizontalLineTo(21f)
                verticalLineTo(5f)
                horizontalLineTo(17f)
                verticalLineTo(3f)
                horizontalLineTo(15f)
                verticalLineTo(9f)
                close()
            }
        }
    }

    val GraphicEq: ImageVector by lazy {
        icon("GraphicEq") {
            path(fill = fill) {
                moveTo(7f, 18f)
                horizontalLineTo(9f)
                verticalLineTo(6f)
                horizontalLineTo(7f)
                verticalLineTo(18f)
                close()
                moveTo(11f, 22f)
                horizontalLineTo(13f)
                verticalLineTo(2f)
                horizontalLineTo(11f)
                verticalLineTo(22f)
                close()
                moveTo(3f, 14f)
                horizontalLineTo(5f)
                verticalLineTo(10f)
                horizontalLineTo(3f)
                verticalLineTo(14f)
                close()
                moveTo(15f, 18f)
                horizontalLineTo(17f)
                verticalLineTo(6f)
                horizontalLineTo(15f)
                verticalLineTo(18f)
                close()
                moveTo(19f, 10f)
                verticalLineTo(14f)
                horizontalLineTo(21f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                close()
            }
        }
    }

    val Timer: ImageVector by lazy {
        icon("Timer") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(9f, 1f)
                horizontalLineTo(15f)
                verticalLineTo(3f)
                horizontalLineTo(9f)
                close()
                moveTo(11f, 8f)
                horizontalLineTo(13f)
                verticalLineTo(14f)
                horizontalLineTo(11f)
                close()
                moveTo(19.03f, 7.39f)
                lineTo(20.45f, 5.97f)
                curveTo(20.02f, 5.46f, 19.55f, 4.98f, 19.04f, 4.56f)
                lineTo(17.62f, 5.98f)
                curveTo(16.07f, 4.74f, 14.12f, 4f, 12f, 4f)
                curveTo(7.03f, 4f, 3f, 8.03f, 3f, 13f)
                curveTo(3f, 17.97f, 7.02f, 22f, 12f, 22f)
                curveTo(16.97f, 22f, 21f, 17.97f, 21f, 13f)
                curveTo(21f, 10.88f, 20.26f, 8.93f, 19.03f, 7.39f)
                close()
                moveTo(12f, 20f)
                curveTo(8.13f, 20f, 5f, 16.87f, 5f, 13f)
                curveTo(5f, 9.13f, 8.13f, 6f, 12f, 6f)
                curveTo(15.87f, 6f, 19f, 9.13f, 19f, 13f)
                curveTo(19f, 16.87f, 15.87f, 20f, 12f, 20f)
                close()
            }
        }
    }

    val BatterySaver: ImageVector by lazy {
        icon("BatterySaver") {
            path(fill = fill, pathFillType = PathFillType.EvenOdd) {
                moveTo(16f, 4f)
                horizontalLineTo(14f)
                verticalLineTo(2f)
                horizontalLineTo(10f)
                verticalLineTo(4f)
                horizontalLineTo(8f)
                curveTo(7.45f, 4f, 7f, 4.45f, 7f, 5f)
                verticalLineTo(21f)
                curveTo(7f, 21.55f, 7.45f, 22f, 8f, 22f)
                horizontalLineTo(16f)
                curveTo(16.55f, 22f, 17f, 21.55f, 17f, 21f)
                verticalLineTo(5f)
                curveTo(17f, 4.45f, 16.55f, 4f, 16f, 4f)
                close()
                moveTo(15f, 14f)
                horizontalLineTo(13f)
                verticalLineTo(16f)
                horizontalLineTo(11f)
                verticalLineTo(14f)
                horizontalLineTo(9f)
                verticalLineTo(12f)
                horizontalLineTo(11f)
                verticalLineTo(10f)
                horizontalLineTo(13f)
                verticalLineTo(12f)
                horizontalLineTo(15f)
                verticalLineTo(14f)
                close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        icon("Upload") {
            path(fill = fill) {
                moveTo(5f, 20f)
                horizontalLineTo(19f)
                verticalLineTo(18f)
                horizontalLineTo(5f)
                verticalLineTo(20f)
                close()
                moveTo(5f, 10f)
                horizontalLineTo(9f)
                verticalLineTo(16f)
                horizontalLineTo(15f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                lineTo(12f, 3f)
                lineTo(5f, 10f)
                close()
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            path(fill = fill) {
                moveTo(5f, 20f)
                horizontalLineTo(19f)
                verticalLineTo(18f)
                horizontalLineTo(5f)
                verticalLineTo(20f)
                close()
                moveTo(19f, 9f)
                horizontalLineTo(15f)
                verticalLineTo(3f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                horizontalLineTo(5f)
                lineTo(12f, 16f)
                lineTo(19f, 9f)
                close()
            }
        }
    }

    val FullscreenExit: ImageVector by lazy {
        icon("FullscreenExit") {
            path(fill = fill) {
                moveTo(5f, 16f)
                horizontalLineTo(8f)
                verticalLineTo(19f)
                horizontalLineTo(10f)
                verticalLineTo(14f)
                horizontalLineTo(5f)
                verticalLineTo(16f)
                close()
                moveTo(8f, 8f)
                horizontalLineTo(5f)
                verticalLineTo(10f)
                horizontalLineTo(10f)
                verticalLineTo(5f)
                horizontalLineTo(8f)
                verticalLineTo(8f)
                close()
                moveTo(14f, 19f)
                horizontalLineTo(16f)
                verticalLineTo(16f)
                horizontalLineTo(19f)
                verticalLineTo(14f)
                horizontalLineTo(14f)
                verticalLineTo(19f)
                close()
                moveTo(16f, 8f)
                verticalLineTo(5f)
                horizontalLineTo(14f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                verticalLineTo(8f)
                horizontalLineTo(16f)
                close()
            }
        }
    }

    val PlaylistPlay: ImageVector by lazy {
        icon("PlaylistPlay") {
            path(fill = fill) {
                moveTo(3f, 10f)
                horizontalLineTo(14f)
                verticalLineTo(12f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 6f)
                horizontalLineTo(14f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(16f)
                horizontalLineTo(3f)
                close()
                moveTo(16f, 13f)
                verticalLineTo(21f)
                lineTo(22f, 17f)
                close()
            }
        }
    }

    val DirectionsRun: ImageVector by lazy {
        icon("DirectionsRun") {
            path(fill = fill) {
                // Head
                moveTo(13.49f, 5.48f)
                curveTo(14.59f, 5.48f, 15.49f, 4.58f, 15.49f, 3.48f)
                curveTo(15.49f, 2.38f, 14.59f, 1.48f, 13.49f, 1.48f)
                curveTo(12.39f, 1.48f, 11.49f, 2.38f, 11.49f, 3.48f)
                curveTo(11.49f, 4.58f, 12.39f, 5.48f, 13.49f, 5.48f)
                close()
                // Striding runner silhouette
                moveTo(9.89f, 19.38f)
                lineTo(10.89f, 14.98f)
                lineTo(12.99f, 16.98f)
                verticalLineTo(22.98f)
                horizontalLineTo(14.99f)
                verticalLineTo(15.48f)
                lineTo(12.89f, 13.48f)
                lineTo(13.49f, 10.48f)
                curveTo(14.79f, 11.98f, 16.79f, 12.98f, 18.99f, 12.98f)
                verticalLineTo(10.98f)
                curveTo(17.09f, 10.98f, 15.49f, 9.98f, 14.69f, 8.58f)
                lineTo(13.69f, 6.98f)
                curveTo(13.29f, 6.38f, 12.69f, 5.98f, 11.99f, 5.98f)
                curveTo(11.69f, 5.98f, 11.49f, 6.08f, 11.19f, 6.08f)
                lineTo(5.99f, 8.28f)
                verticalLineTo(12.98f)
                horizontalLineTo(7.99f)
                verticalLineTo(9.58f)
                lineTo(9.79f, 8.88f)
                lineTo(8.19f, 16.98f)
                lineTo(3.29f, 15.98f)
                lineTo(2.89f, 17.98f)
                close()
            }
        }
    }

    val CloudOff: ImageVector by lazy {
        icon("CloudOff") {
            path(fill = fill) {
                moveTo(19.35f, 10.04f)
                curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
                curveTo(10.52f, 4f, 9.15f, 4.43f, 7.99f, 5.17f)
                lineTo(9.45f, 6.63f)
                curveTo(10.21f, 6.23f, 11.08f, 6f, 12f, 6f)
                curveTo(15.04f, 6f, 17.5f, 8.46f, 17.5f, 11.5f)
                verticalLineTo(12f)
                horizontalLineTo(19f)
                curveTo(20.66f, 12f, 22f, 13.34f, 22f, 15f)
                curveTo(22f, 16.13f, 21.36f, 17.11f, 20.44f, 17.62f)
                lineTo(21.89f, 19.07f)
                curveTo(23.16f, 18.16f, 24f, 16.68f, 24f, 15f)
                curveTo(24f, 12.36f, 21.95f, 10.22f, 19.35f, 10.04f)
                close()
                moveTo(3f, 5.27f)
                lineTo(5.75f, 8.02f)
                curveTo(2.56f, 8.15f, 0f, 10.77f, 0f, 14f)
                curveTo(0f, 17.31f, 2.69f, 20f, 6f, 20f)
                horizontalLineTo(17.73f)
                lineTo(19.73f, 22f)
                lineTo(21f, 20.73f)
                lineTo(4.27f, 4f)
                close()
                moveTo(7.73f, 10f)
                lineTo(15.73f, 18f)
                horizontalLineTo(6f)
                curveTo(3.79f, 18f, 2f, 16.21f, 2f, 14f)
                curveTo(2f, 11.79f, 3.79f, 10f, 6f, 10f)
                close()
            }
        }
    }

    val TouchApp: ImageVector by lazy {
        icon("TouchApp") {
            path(fill = fill) {
                moveTo(9f, 11.24f)
                verticalLineTo(7.5f)
                curveTo(9f, 6.12f, 10.12f, 5f, 11.5f, 5f)
                curveTo(12.88f, 5f, 14f, 6.12f, 14f, 7.5f)
                verticalLineTo(11.24f)
                curveTo(15.21f, 10.43f, 16f, 9.06f, 16f, 7.5f)
                curveTo(16f, 5.01f, 13.99f, 3f, 11.5f, 3f)
                curveTo(9.01f, 3f, 7f, 5.01f, 7f, 7.5f)
                curveTo(7f, 9.06f, 7.79f, 10.43f, 9f, 11.24f)
                close()
                moveTo(18.84f, 15.87f)
                lineTo(14.3f, 13.61f)
                curveTo(14.07f, 13.5f, 13.82f, 13.44f, 13.56f, 13.44f)
                horizontalLineTo(13f)
                verticalLineTo(7.5f)
                curveTo(13f, 6.67f, 12.33f, 6f, 11.5f, 6f)
                curveTo(10.67f, 6f, 10f, 6.67f, 10f, 7.5f)
                verticalLineTo(18.24f)
                lineTo(6.57f, 17.52f)
                curveTo(6.46f, 17.5f, 6.34f, 17.49f, 6.23f, 17.49f)
                curveTo(5.82f, 17.49f, 5.44f, 17.66f, 5.17f, 17.93f)
                lineTo(4.38f, 18.73f)
                lineTo(9.32f, 23.67f)
                curveTo(9.69f, 24.04f, 10.2f, 24.25f, 10.73f, 24.25f)
                horizontalLineTo(17.52f)
                curveTo(18.52f, 24.25f, 19.37f, 23.52f, 19.5f, 22.53f)
                lineTo(20.15f, 17.78f)
                curveTo(20.26f, 16.97f, 19.71f, 16.21f, 18.84f, 15.87f)
                close()
            }
        }
    }

    val Sensors: ImageVector by lazy {
        icon("Sensors") {
            path(fill = fill) {
                // Center dot
                moveTo(12f, 10f)
                curveTo(10.9f, 10f, 10f, 10.9f, 10f, 12f)
                curveTo(10f, 13.1f, 10.9f, 14f, 12f, 14f)
                curveTo(13.1f, 14f, 14f, 13.1f, 14f, 12f)
                curveTo(14f, 10.9f, 13.1f, 10f, 12f, 10f)
                close()
            }
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Inner waves
                moveTo(8.5f, 8.5f)
                curveTo(6.6f, 10.4f, 6.6f, 13.6f, 8.5f, 15.5f)
                moveTo(15.5f, 8.5f)
                curveTo(17.4f, 10.4f, 17.4f, 13.6f, 15.5f, 15.5f)
                // Outer waves
                moveTo(5.6f, 5.6f)
                curveTo(2.1f, 9.1f, 2.1f, 14.9f, 5.6f, 18.4f)
                moveTo(18.4f, 5.6f)
                curveTo(21.9f, 9.1f, 21.9f, 14.9f, 18.4f, 18.4f)
            }
        }
    }

    val Replay10: ImageVector by lazy {
        icon("Replay10") {
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Open circular arc (counter-clockwise arrow)
                moveTo(12f, 5f)
                curveTo(16.42f, 5f, 20f, 8.58f, 20f, 13f)
                curveTo(20f, 17.42f, 16.42f, 21f, 12f, 21f)
                curveTo(7.58f, 21f, 4f, 17.42f, 4f, 13f)
            }
            path(fill = fill) {
                // Counter-clockwise arrowhead at top
                moveTo(12f, 2f)
                lineTo(8f, 5.2f)
                lineTo(12f, 8.4f)
                close()
                // "1"
                moveTo(8.5f, 11.2f)
                horizontalLineTo(9.8f)
                verticalLineTo(16f)
                horizontalLineTo(8.6f)
                verticalLineTo(12.4f)
                lineTo(7.6f, 12.8f)
                verticalLineTo(11.7f)
                close()
            }
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 1.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // "0"
                moveTo(13.5f, 11.3f)
                curveTo(14.7f, 11.3f, 15.2f, 12.2f, 15.2f, 13.6f)
                curveTo(15.2f, 15.0f, 14.7f, 15.9f, 13.5f, 15.9f)
                curveTo(12.3f, 15.9f, 11.8f, 15.0f, 11.8f, 13.6f)
                curveTo(11.8f, 12.2f, 12.3f, 11.3f, 13.5f, 11.3f)
                close()
            }
        }
    }

    val Forward10: ImageVector by lazy {
        icon("Forward10") {
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Open circular arc (clockwise arrow)
                moveTo(12f, 5f)
                curveTo(7.58f, 5f, 4f, 8.58f, 4f, 13f)
                curveTo(4f, 17.42f, 7.58f, 21f, 12f, 21f)
                curveTo(16.42f, 21f, 20f, 17.42f, 20f, 13f)
            }
            path(fill = fill) {
                // Clockwise arrowhead at top
                moveTo(12f, 2f)
                lineTo(16f, 5.2f)
                lineTo(12f, 8.4f)
                close()
                // "1"
                moveTo(8.5f, 11.2f)
                horizontalLineTo(9.8f)
                verticalLineTo(16f)
                horizontalLineTo(8.6f)
                verticalLineTo(12.4f)
                lineTo(7.6f, 12.8f)
                verticalLineTo(11.7f)
                close()
            }
            path(
                fill = null,
                stroke = fill,
                strokeLineWidth = 1.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // "0"
                moveTo(13.5f, 11.3f)
                curveTo(14.7f, 11.3f, 15.2f, 12.2f, 15.2f, 13.6f)
                curveTo(15.2f, 15.0f, 14.7f, 15.9f, 13.5f, 15.9f)
                curveTo(12.3f, 15.9f, 11.8f, 15.0f, 11.8f, 13.6f)
                curveTo(11.8f, 12.2f, 12.3f, 11.3f, 13.5f, 11.3f)
                close()
            }
        }
    }
}
