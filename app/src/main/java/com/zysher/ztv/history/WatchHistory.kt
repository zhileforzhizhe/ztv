package com.zysher.ztv.history

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 播放历史：记录每部影片看到哪个源/哪一集/播到哪里（按 vodId 去重，最近优先）。
 * 供播放页断点续播与设置页「播放历史」展示。
 */
object WatchHistory {

    data class Entry(
        val vodId: Long,
        val title: String,
        val pic: String,
        val sourceIndex: Int,
        val epIndex: Int,
        val epName: String,
        val positionMs: Long,
        val durationMs: Long,
        val ts: Long,
    )

    private lateinit var sp: SharedPreferences
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries

    fun init(context: Context) {
        sp = context.getSharedPreferences("ztv_history", Context.MODE_PRIVATE)
        _entries.value = load()
    }

    // ---------- 持久化 ----------

    private fun load(): List<Entry> {
        val arr = runCatching { JSONArray(sp.getString("entries", "[]")) }.getOrNull() ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { arr.optJSONObject(i) }.getOrNull()?.let { o ->
                Entry(
                    vodId = o.optLong("vodId"),
                    title = o.optString("title"),
                    pic = o.optString("pic"),
                    sourceIndex = o.optInt("sourceIndex"),
                    epIndex = o.optInt("epIndex"),
                    epName = o.optString("epName"),
                    positionMs = o.optLong("positionMs"),
                    durationMs = o.optLong("durationMs"),
                    ts = o.optLong("ts"),
                )
            }
        }.sortedByDescending { it.ts }
    }

    private fun save(list: List<Entry>) {
        val arr = JSONArray()
        list.take(200).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("vodId", e.vodId); put("title", e.title); put("pic", e.pic)
                    put("sourceIndex", e.sourceIndex); put("epIndex", e.epIndex)
                    put("epName", e.epName); put("positionMs", e.positionMs)
                    put("durationMs", e.durationMs); put("ts", e.ts)
                },
            )
        }
        sp.edit().putString("entries", arr.toString()).apply()
    }

    // ---------- 操作 ----------

    fun get(vodId: Long): Entry? = _entries.value.find { it.vodId == vodId }

    /** 更新/插入（同 vodId 覆盖，置顶） */
    fun put(e: Entry) {
        _entries.value = (listOf(e) + _entries.value.filter { it.vodId != e.vodId })
            .sortedByDescending { it.ts }
        save(_entries.value)
    }

    fun remove(vodId: Long) {
        _entries.value = _entries.value.filter { it.vodId != vodId }
        save(_entries.value)
    }

    fun clear() {
        _entries.value = emptyList()
        save(_entries.value)
    }
}
