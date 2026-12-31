package com.zysher.ztv.download

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 下载记录 + 影视缓存：
 * - SharedPreferences 持久化 + StateFlow 供所有页面共享下载状态
 * - 记录按「剧集」分组，保留影片元信息/封面/线路信息，支持离线打开展示
 * - 临时分片保存在 filesDir/download_tmp，支持断点续传
 */
object DownloadStore {

    enum class Status { QUEUED, RUNNING, DONE, FAILED }

    /** 单条下载记录（一集） */
    data class Record(
        val id: String,
        val vodId: Long = 0L,
        val title: String,
        val sub: String,
        /** 原始播放地址（可能是需要解析的短链） */
        val url: String,
        val headers: Map<String, String>,
        val status: Status,
        /** 直链下载=总字节数；HLS=总片段数 */
        val total: Long,
        /** 直链下载=已完成字节数；HLS=已完成片段数 */
        val done: Long,
        val localUri: String?,
        val ts: Long,
        val error: String? = null,
        // 影片缓存信息（离线详情页展示用）
        val cover: String = "",
        val year: String = "",
        val area: String = "",
        val remarks: String = "",
        val actor: String = "",
        val director: String = "",
        val blurb: String = "",
        // 线路 / 集数定位
        val sourceIndex: Int = 0,
        val sourceCode: String = "",
        val sourceName: String = "",
        val parseApi: String = "",
        val extraParseApis: List<String> = emptyList(),
        val episodeIndex: Int = -1,
        val episodeName: String = "",
        val batch: Boolean = false,
        /** 最近一次解析出的直链 */
        val resolvedUrl: String? = null,
        /** 完成后文件大小（字节，用于完成态展示） */
        val fileBytes: Long = 0L,
        /** HLS 断点：done 个完整分片对应的临时文件字节偏移；用于进程被杀后截掉未记账的尾字节 */
        val doneBytes: Long = 0L,
    )

    /** 影片离线缓存：即使没网也展示完整剧集列表（未下载的灰掉） */
    data class CachedVod(
        val vodId: Long,
        val name: String,
        val pic: String = "",
        val year: String = "",
        val area: String = "",
        val remarks: String = "",
        val actor: String = "",
        val director: String = "",
        val blurb: String = "",
        val sourceIndex: Int = 0,
        val sourceCode: String = "",
        val sourceName: String = "",
        val episodes: List<String> = emptyList(),
        val updatedAt: Long = 0L,
    )

    private lateinit var sp: SharedPreferences
    private lateinit var appContext: Context
    private val lock = Any()

    private val _records = MutableStateFlow<List<Record>>(emptyList())
    val records: StateFlow<List<Record>> = _records

    private val _cachedVods = MutableStateFlow<Map<Long, CachedVod>>(emptyMap())
    val cachedVods: StateFlow<Map<Long, CachedVod>> = _cachedVods

    private val _catalogVersion = MutableStateFlow(0)
    val catalogVersion: StateFlow<Int> = _catalogVersion

    fun init(context: Context) {
        appContext = context.applicationContext
        sp = appContext.getSharedPreferences("ztv_downloads", Context.MODE_PRIVATE)
        // 进程重启恢复：上次被杀时 RUNNING 的任务归位 QUEUED，保留断点（临时文件仍在）
        val list = load().map {
            if (it.status == Status.RUNNING) it.copy(status = Status.QUEUED, error = null) else it
        }
        _records.value = list
        save(list)
        _cachedVods.value = loadCatalog()
    }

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
        put("id", r.id)
        put("vodId", r.vodId)
        put("title", r.title)
        put("sub", r.sub)
        put("url", r.url)
        put("headers", JSONObject(r.headers))
        put("status", r.status.name)
        put("total", r.total)
        put("done", r.done)
        r.localUri?.let { put("localUri", it) }
        put("ts", r.ts)
        r.error?.let { put("error", it) }
        put("cover", r.cover)
        put("year", r.year)
        put("area", r.area)
        put("remarks", r.remarks)
        put("actor", r.actor)
        put("director", r.director)
        put("blurb", r.blurb)
        put("sourceIndex", r.sourceIndex)
        put("sourceCode", r.sourceCode)
        put("sourceName", r.sourceName)
        put("parseApi", r.parseApi)
        put("extraParseApis", JSONArray(r.extraParseApis))
        put("episodeIndex", r.episodeIndex)
        put("episodeName", r.episodeName)
        put("batch", r.batch)
        r.resolvedUrl?.let { put("resolvedUrl", it) }
        put("fileBytes", r.fileBytes)
        put("doneBytes", r.doneBytes)
    }

    private fun fromJson(o: JSONObject): Record {
        val headers = mutableMapOf<String, String>()
        val h = o.optJSONObject("headers")
        h?.keys()?.forEach { k -> h.optString(k).takeIf { it.isNotEmpty() }?.let { headers[k] = it } }
        val extras = o.optJSONArray("extraParseApis")?.let { a ->
            (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
        } ?: emptyList()
        return Record(
            id = o.optString("id"),
            vodId = o.optLong("vodId", 0L),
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
            cover = o.optString("cover"),
            year = o.optString("year"),
            area = o.optString("area"),
            remarks = o.optString("remarks"),
            actor = o.optString("actor"),
            director = o.optString("director"),
            blurb = o.optString("blurb"),
            sourceIndex = o.optInt("sourceIndex", 0),
            sourceCode = o.optString("sourceCode"),
            sourceName = o.optString("sourceName"),
            parseApi = o.optString("parseApi"),
            extraParseApis = extras,
            episodeIndex = o.optInt("episodeIndex", -1),
            episodeName = o.optString("episodeName"),
            batch = o.optBoolean("batch", false),
            resolvedUrl = o.optString("resolvedUrl").takeIf { it.isNotEmpty() },
            fileBytes = o.optLong("fileBytes", 0L),
            doneBytes = o.optLong("doneBytes", 0L),
        )
    }

    private fun loadCatalog(): Map<Long, CachedVod> {
        val raw = runCatching { JSONArray(sp.getString("vod_catalog", "[]")) }.getOrNull() ?: JSONArray()
        val map = LinkedHashMap<Long, CachedVod>()
        for (i in 0 until raw.length()) {
            val o = raw.optJSONObject(i) ?: continue
            runCatching {
                val eps = o.optJSONArray("episodes")?.let { a ->
                    (0 until a.length()).map { a.optString(it) }
                } ?: emptyList()
                val v = CachedVod(
                    vodId = o.optLong("vodId"),
                    name = o.optString("name"),
                    pic = o.optString("pic"),
                    year = o.optString("year"),
                    area = o.optString("area"),
                    remarks = o.optString("remarks"),
                    actor = o.optString("actor"),
                    director = o.optString("director"),
                    blurb = o.optString("blurb"),
                    sourceIndex = o.optInt("sourceIndex", 0),
                    sourceCode = o.optString("sourceCode"),
                    sourceName = o.optString("sourceName"),
                    episodes = eps,
                    updatedAt = o.optLong("updatedAt"),
                )
                if (v.vodId > 0) map[v.vodId] = v
            }
        }
        return map
    }

    private fun saveCatalog(map: Map<Long, CachedVod>) {
        val arr = JSONArray()
        map.values.forEach { v ->
            arr.put(JSONObject().apply {
                put("vodId", v.vodId)
                put("name", v.name)
                put("pic", v.pic)
                put("year", v.year)
                put("area", v.area)
                put("remarks", v.remarks)
                put("actor", v.actor)
                put("director", v.director)
                put("blurb", v.blurb)
                put("sourceIndex", v.sourceIndex)
                put("sourceCode", v.sourceCode)
                put("sourceName", v.sourceName)
                put("episodes", JSONArray(v.episodes))
                put("updatedAt", v.updatedAt)
            })
        }
        sp.edit().putString("vod_catalog", arr.toString()).apply()
    }

    // ---------- 影视缓存 ----------

    fun cacheVod(v: CachedVod) {
        if (v.vodId <= 0) return
        synchronized(lock) {
            val next = _cachedVods.value.toMutableMap()
            next[v.vodId] = v.copy(updatedAt = System.currentTimeMillis())
            _cachedVods.value = next
            saveCatalog(next)
            _catalogVersion.value = _catalogVersion.value + 1
        }
    }

    fun cachedVod(vodId: Long): CachedVod? = _cachedVods.value[vodId]

    fun removeCachedVod(vodId: Long) {
        if (vodId <= 0) return
        synchronized(lock) {
            val next = _cachedVods.value.toMutableMap()
            next.remove(vodId)
            _cachedVods.value = next
            saveCatalog(next)
        }
    }

    // ---------- 临时文件 ----------

    private fun ensureTempDir(): File =
        File(appContext.filesDir, "download_tmp").apply { mkdirs() }

    private fun safeStem(id: String): String =
        id.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(120).ifBlank { "download" }

    /** 临时文件：kind=direct / hls */
    fun partFile(id: String, kind: String): File =
        File(ensureTempDir(), "${safeStem(id)}.$kind.part")

    fun cleanupTemp(id: String) {
        val prefix = safeStem(id) + "."
        runCatching {
            ensureTempDir().listFiles()?.forEach { f ->
                if (f.name.startsWith(prefix)) runCatching { f.delete() }
            }
        }
    }

    // ---------- 队列操作 ----------

    fun find(id: String): Record? = _records.value.find { it.id == id }

    /** 入队（幂等：同 id 已存在则忽略），返回是否成功入队 */
    fun enqueue(record: Record): Boolean = synchronized(lock) {
        if (_records.value.any { it.id == record.id }) return false
        val rec = record.copy(
            status = Status.QUEUED,
            total = 0,
            done = 0,
            doneBytes = 0,
            localUri = null,
            error = null,
            ts = System.currentTimeMillis(),
        )
        val list = listOf(rec) + _records.value
        _records.value = list
        save(list)
        true
    }

    /** 原子领取一个排队任务（按 batch 区分单集/批量），置为 RUNNING */
    fun claimNext(batch: Boolean): Record? = synchronized(lock) {
        val rec = _records.value.lastOrNull { it.status == Status.QUEUED && it.batch == batch } ?: return null
        val updated = rec.copy(status = Status.RUNNING, error = null)
        val list = _records.value.map { if (it.id == rec.id) updated else it }
        _records.value = list
        save(list)
        updated
    }

    /**
     * 更新内存状态并通知 UI；persist=false 用于高频直链进度（每 400ms 一次），
     * 避免几十个批量任务同时把整份记录 JSON 反复写 SharedPreferences。
     * 直链断点依赖临时文件长度，进程被杀也不会丢进度；状态切换/失败/完成仍会持久化。
     */
    fun update(id: String, persist: Boolean = true, transform: (Record) -> Record) = synchronized(lock) {
        var changed = false
        val list = _records.value.map {
            if (it.id == id) {
                changed = true
                transform(it)
            } else it
        }
        if (changed) {
            _records.value = list
            if (persist) save(list)
        }
    }

    fun retry(id: String) = synchronized(lock) {
        val list = _records.value.map {
            if (it.id == id && it.status == Status.FAILED) {
                it.copy(status = Status.QUEUED, error = null)
            } else it
        }
        _records.value = list
        save(list)
    }

    /** 删除记录 + 已落盘文件 + 临时文件（运行中任务会在下一次检查时自动中止） */
    fun removeAndCleanup(id: String) {
        val rec = synchronized(lock) {
            val target = _records.value.find { it.id == id } ?: return
            val list = _records.value.filter { it.id != id }
            _records.value = list
            save(list)
            target
        }
        runCatching {
            rec.localUri?.let { uri ->
                appContext.contentResolver.delete(Uri.parse(uri), null, null)
            }
        }
        cleanupTemp(id)
    }

    fun remove(id: String) = removeAndCleanup(id)

    fun activeCount(): Int =
        _records.value.count { it.status == Status.QUEUED || it.status == Status.RUNNING }

    fun doneCount(): Int = _records.value.count { it.status == Status.DONE }
}
