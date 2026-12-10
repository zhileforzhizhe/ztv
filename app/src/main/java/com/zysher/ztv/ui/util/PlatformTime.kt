package com.zysher.ztv.ui.util

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 平台时间显示工具。
 *
 * 平台接口返回的时间字符串无时区后缀、实为 UTC（如 2026-11-25T04:52:30.179878），
 * 直接字符串截取显示会比北京时间早 8 小时（中午的调用显示成凌晨）。
 * 这里按 UTC 解析后转设备本地时区再格式化。
 */
object PlatformTime {
    private val outFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    /** "2026-11-25T04:52:30.179878" → "11-25 12:52"（设备本地时区）。解析失败回退原始截取。 */
    fun short(iso: String?): String {
        val raw = iso ?: return "-"
        return runCatching {
            LocalDateTime.parse(raw.take(26))
                .atZone(ZoneOffset.UTC)
                .withZoneSameInstant(ZoneId.systemDefault())
                .format(outFmt)
        }.getOrElse {
            raw.take(16).let { if (it.length >= 16) it.substring(5).replace("T", " ") else it }
        }
    }
}
