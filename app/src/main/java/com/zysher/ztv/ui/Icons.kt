package com.zysher.ztv.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 极简自绘 Material 图标 (24dp viewport)。
 * 只做播放器需要的那几个, 避免引入 ~30MB 的 material-icons-extended。
 */
private fun icon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(pathData),
        fill = SolidColor(Color.Black),
    ).build()

val IconPause: ImageVector by lazy { icon("Pause", "M6,19h4V5H6V19zM14,5v14h4V5h-4z") }

val IconSkipNext: ImageVector by lazy { icon("SkipNext", "M6,18l8.5,-6L6,6v12zM16,6h2v12h-2V6z") }

val IconSkipPrevious: ImageVector by lazy { icon("SkipPrevious", "M6,6h2v12H6V6zM9.5,12l8.5,6V6L9.5,12z") }

val IconFullscreen: ImageVector by lazy {
    icon(
        "Fullscreen",
        "M7,14H5v5h5v-2H7V14zM5,10h2V7h3V5H5V10zM17,5v2h3v3h2V5H17zM19,19h-3v2h5v-5h-2V19z",
    )
}

val IconFullscreenExit: ImageVector by lazy {
    icon(
        "FullscreenExit",
        "M5,16h3v3h2v-5H5V16zM8,8H5v2h5V5H8V8zM16,16h-3v5h2v-3h3V16H16zM14,5v3h3v2h2V5H14z",
    )
}

val IconVolumeUp: ImageVector by lazy {
    icon(
        "VolumeUp",
        "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05C15.48,15.29 16.5,13.77 16.5,12zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77S18.01,4.14 14,3.23z",
    )
}

val IconBrightness: ImageVector by lazy {
    icon(
        "Brightness",
        "M6.76,4.84l-1.8,-1.79 -1.41,1.41 1.79,1.79 1.42,-1.41zM4,10.5H1v2h3v-2zM13,1.55h-2v2.95h2V1.55zM20.45,5.46l-1.41,-1.41 -1.79,1.79 1.41,1.41 1.79,-1.79zM20,10.5v2h3v-2h-3zM12,5.5c-3.31,0 -6,2.69 -6,6s2.69,6 6,6 6,-2.69 6,-6 -2.69,-6 -6,-6zM11,22.45h2v-2.95h-2v2.95zM3.55,18.54l1.41,1.41 1.79,-1.8 -1.41,-1.41 -1.79,1.8z",
    )
}
