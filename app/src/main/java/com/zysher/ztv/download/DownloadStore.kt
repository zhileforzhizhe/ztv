package com.zysher.ztv.download

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 下载历史存储：SharedPreferences 持久化 + StateFlow 供 UI 观察。
 * 下载队列由 [DownloadService] 串行消费，这里只管记录与状态。
 */
object DownloadStore {

    /** 下载状态 */
    enum class Status { QUEUED, RUNNING, DONE, FAILED }

    /** 单条下载记录 */
    data class Record(
        val id: String,            // 唯一 id: url 的稳定 hash
        val title: String,         // 影片名
        val sub: String,           // 集数/线路说明
        val url: String,           // 已解析的直链 (m3u8 / mp4)
        val headers: Map<String, String>,
        val status: Status,
        val total: Long,           // 总片段数（未知资源型下载为字节总数）
        val done: Long,            // 已完成片段数（或字节数）
        val localUri: String?,     // 完成后的 MediaStore uri
        val ts: Long,              // 创建时间
        val error: String? = null,
    )

    private lateinit var sp: SharedPreferences
    private val _records = MutableStateFlow<List<Record>>(emptyList())
    val records: StateFlow<List<Record>> = _records

    fun init(context: Context) {
        sp = context.getSharedPreferences("ztv_downloads", Context.MODE_PRIVATE)
        // 进程重启恢复：上次被杀时标记 RUNNING 的任务不可能还在跑，归位 QUEUED，
        // 由应用启动时的 hasQueued() 检查自动拉起服务续传
        val list = load().map {
            if (it.status == Status.RUNNING) it.copy(status = Status.QUEUED) else it
        }
        _records.value = list
        save(list)
    }

    /** 是否有未开始的排队任务（应用启动时据此恢复下载服务） */
    fun hasQueued(): Boolean = _records.value.any { it.status == Status.QUEUED }

    // ---------- 持久化 ----------

    private fun load(): List<Record> {
        val arr = runCatching { JSONArray(sp.getString("records", "[]")) }.getOrNull() ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { arr.optJSONObject(i) }.getOrNull()?.let(::fromJson)
        }
    }

    private fun save(list: List<Record>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        sp.edit().putString("records", arr.toString()).apply()
    }

    private fun toJson(r: Record) = JSONObject().apply {
        put("id", r.id); put("title", r.title); put("sub", r.sub); put("url", r.url)
        put("headers", JSONObject(r.headers))
        put("status", r.status.name); put("total", r.total); put("done", r.done)
        r.localUri?.let { put("localUri", it) }
        put("ts", r.ts); r.error?.let { put("error", it) }
    }

    private fun fromJson(o: JSONObject): Record {
        val headers = mutableMapOf<String, String>()
        val h = o.optJSONObject("headers")
        h?.keys()?.forEach { k -> h.optString(k).takeIf { it.isNotEmpty() }?.let { headers[k] = it } }
        return Record(
            id = o.optString("id"),
            title = o.optString("title"),
            sub = o.optString("sub"),
            url = o.optString("url"),
            headers = headers,
            status = runCatching { Status.valueOf(o.optString("status")) }.getOrDefault(Status.QUEUED),
            total = o.optLong("total"),
            done = o.optLong("done"),
            localUri = o.optString("localUri").takeIf { it.isNotEmpty() },
            ts = o.optLong("ts"),
            error = o.optString("error").takeIf { it.isNotEmpty() },
        )
    }

    // ---------- 队列操作 ----------

    /** 入队（幂等：同 id 已存在则忽略），返回是否成功入队 */
    fun enqueue(title: String, sub: String, url: String, headers: Map<String, String>): Boolean {
        val id = url.hashCode().toLong().toString()
        if (_records.value.any { it.id == id }) return false
        val rec = Record(
            id = id, title = title, sub = sub, url = url, headers = headers,
            status = Status.QUEUED, total = 0, done = 0, localUri = null,
            ts = System.currentTimeMillis(),
        )
        update { listOf(rec) + it }
        return true
    }

    /** 取队首的待处理记录（QUEUED / FAILED 重试），无则 null */
    fun pollNext(): Record? {
        val list = _records.value
        val next = list.lastOrNull { it.status == Status.QUEUED }
            ?: list.lastOrNull { it.status == Status.FAILED }
            ?: return null
        return next
    }

    fun update(id: String, transform: (Record) -> Record) {
        update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    fun remove(id: String) {
        update { list -> list.filter { it.id != id } }
    }

    fun activeCount(): Int = _records.value.count { it.status == Status.QUEUED || it.status == Status.RUNNING }

    fun doneCount(): Int = _records.value.count { it.status == Status.DONE }

    private inline fun update(crossinline mutate: (List<Record>) -> List<Record>) {
        val list = mutate(_records.value)
        _records.value = list
        save(list)
    }
}
