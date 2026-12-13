package com.zysher.ztv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 首页推荐磁盘缓存: 二次启动先展示落盘数据(启动遮罩秒退, 不再干等网络全量加载),
 * 网络刷新成功后覆盖写回。7 天过期自动作废。
 */
object HomeCache {
    private const val FILE = "home_cache.json"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    fun read(context: Context): List<Section>? {
        val f = file(context)
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > MAX_AGE_MS) return null
        return runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { parseSection(arr.getJSONObject(it)) }
                .filter { it.vlist.isNotEmpty() }
        }.getOrNull()
    }

    fun write(context: Context, sections: List<Section>) {
        runCatching {
            val arr = JSONArray()
            sections.forEach { s ->
                arr.put(
                    JSONObject()
                        .put("id", s.id)
                        .put("name", s.name)
                        .put(
                            "vlist",
                            JSONArray().apply {
                                s.vlist.forEach { v ->
                                    put(
                                        JSONObject()
                                            .put("vod_id", v.id)
                                            .put("vod_name", v.name)
                                            .put("vod_pic", v.pic)
                                            .put("vod_remarks", v.remarks)
                                            .put("vod_year", v.year)
                                            .put("vod_area", v.area)
                                            .put("vod_blurb", v.blurb),
                                    )
                                }
                            },
                        ),
                )
            }
            file(context).writeText(arr.toString())
        }
    }

    private fun file(context: Context): File = File(context.filesDir, FILE)
}
