package com.zysher.ztv.ui.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 莫奈取色（封面 → 两色）：整页染色背景的统一取色入口。
 *
 * 取色策略：主色走 vibrant 链（鲜明），次色走 muted 链（柔和）；
 * 次色缺失或与主色过近时，由主色亮度派生（暗压/亮提），保证两色
 * 始终有明显差异——两色渐变流动才看得出来。
 */
object Monet {

    /**
     * 染层可见性归一化 (v5.0)：取色器给的 vibrant/muted 色也常发灰发淡，
     * 直接叠浓度在白底/黑底上都看不出来（v4.1.1 两轮调淡的教训）。
     * HSV 域把颜色修「浓」：饱和度拉足(≥0.45)，深色底提亮 / 浅色底压暗。
     */
    fun boostForGradient(argb: Int, dark: Boolean): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        hsv[1] = (hsv[1] * 1.35f).coerceIn(0.45f, 1f)
        hsv[2] = if (dark) hsv[2].coerceIn(0.55f, 1f) else hsv[2].coerceIn(0.40f, 0.72f)
        return android.graphics.Color.HSVToColor(hsv)
    }

    /** 封面提取两色 (主色, 次色)，ARGB；失败返回 null */
    suspend fun twoColors(context: Context, pic: String): Pair<Int, Int>? =
        withContext(Dispatchers.IO) {
            val bmp = runCatching {
                val loader = coil.Coil.imageLoader(context)
                val req = coil.request.ImageRequest.Builder(context)
                    .data(pic)
                    .allowHardware(false)
                    .build()
                (loader.execute(req).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            }.getOrNull() ?: return@withContext null

            val palette = withContext(Dispatchers.Default) {
                androidx.palette.graphics.Palette.from(bmp)
                    .maximumColorCount(32)
                    .generate()
            }
            val primary = palette.vibrantSwatch ?: palette.lightVibrantSwatch
                ?: palette.darkVibrantSwatch ?: palette.dominantSwatch
                ?: return@withContext null
            val second = palette.mutedSwatch ?: palette.darkMutedSwatch
                ?: palette.lightMutedSwatch

            val p = primary.rgb
            val s = second?.rgb?.takeIf { farEnough(it, p) } ?: derive(p)
            p to s
        }

    /** 两色距离是否足够远（RGB 欧氏距离 > 48） */
    private fun farEnough(a: Int, b: Int): Boolean {
        val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
        val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db > 48 * 48
    }

    /** 主色亮度派生次色：偏暗提亮、偏亮压暗，保证与主色拉开差距 */
    private fun derive(rgb: Int): Int {
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        return if (lum < 128) {
            // 暗色 → 提亮 1.6x
            val f = { c: Int -> (c * 1.6f).toInt().coerceIn(0, 255) }
            (0xFF shl 24) or (f(r) shl 16) or (f(g) shl 8) or f(b)
        } else {
            // 亮色 → 压暗 0.55x
            val f = { c: Int -> (c * 0.55f).toInt().coerceIn(0, 255) }
            (0xFF shl 24) or (f(r) shl 16) or (f(g) shl 8) or f(b)
        }
    }
}
