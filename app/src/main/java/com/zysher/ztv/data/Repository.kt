package com.zysher.ztv.data

import com.zysher.ztv.net.Protocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 数据仓库：全部 API 的挂起封装（IO 线程） */
object Repository {

    private suspend fun call(method: String, data: Map<String, Any?> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) { Protocol.postLogs(method, data) }

    private fun check(resp: JSONObject): JSONObject {
        if (resp.has("_raw")) throw ProtocolException("响应解密失败: ${resp.optString("_raw").take(60)}")
        val code = resp.optInt("code", -1)
        if (code != 1) throw ProtocolException(resp.optString("msg").ifBlank { "code=$code" })
        return resp
    }

    class ProtocolException(msg: String) : Exception(msg)

    // ---- 基础 ----

    suspend fun boot(): Boolean = withContext(Dispatchers.IO) {
        runCatching { Protocol.boot().trim() == "ok" }.getOrDefault(false)
    }

    suspend fun nav(): List<NavItem> {
        val resp = check(call("nav"))
        val arr = resp.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).map { parseNavItem(arr.getJSONObject(it)) }
    }

    // ---- 首页 ----

    suspend fun indexRecommend(): List<Section> {
        val resp = check(call("index_recommend"))
        val d = resp.optJSONObject("data") ?: return emptyList()
        return d.optJSONArray("videos")?.let { a ->
            (0 until a.length()).map { parseSection(a.getJSONObject(it)) }.filter { it.vlist.isNotEmpty() }
        } ?: emptyList()
    }

    // ---- 分类 ----

    suspend fun videoList(
        tid: Int, pg: Int,
        klass: String? = null, year: String? = null, area: String? = null, lang: String? = null,
    ): Page<VideoItem> {
        val data = LinkedHashMap<String, Any?>()
        data["tid"] = tid
        data["pg"] = pg
        data["token"] = ""
        klass?.takeIf { it.isNotEmpty() }?.let { data["class"] = it }
        year?.takeIf { it.isNotEmpty() }?.let { data["year"] = it }
        area?.takeIf { it.isNotEmpty() }?.let { data["area"] = it }
        lang?.takeIf { it.isNotEmpty() }?.let { data["lang"] = it }
        return parseList(check(call("video_list", data))) { parseVideoItem(it) }
    }

    // ---- 搜索 ----

    suspend fun search(text: String, pg: Int): Page<VideoItem> =
        parseList(check(call("search", mapOf("text" to text, "pg" to pg, "token" to "")))) { parseVideoItem(it) }

    // ---- 榜单 ----

    suspend fun rankList(): List<RankItem> {
        val resp = check(call("rank_list"))
        val arr = resp.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).map { parseRankItem(arr.getJSONObject(it)) }
    }

    suspend fun rankVideoList(id: Int, pg: Int): Page<VideoItem> =
        parseList(check(call("rank_video_list", mapOf("id" to id, "pg" to pg, "token" to "")))) { parseVideoItem(it) }

    // ---- 详情 ----

    suspend fun videoDetail(id: Long): VodDetail {
        val resp = check(
            call(
                "video_detail",
                mapOf(
                    "id" to id,
                    "sign_md5" to com.zysher.ztv.BuildConfig.PROTO_DETAIL_SIGN_MD5,
                    "apk_path" to com.zysher.ztv.BuildConfig.PROTO_DETAIL_APK_PATH,
                    "apk_length" to com.zysher.ztv.BuildConfig.PROTO_DETAIL_APK_LENGTH,
                ),
            )
        )
        return parseVodDetail(resp)
    }

    // ---- 播放解析 ----

    data class ResolvedLink(val url: String, val headers: Map<String, String>)

    /** 解析直链: http(s) 开头直连, 否则走解析接口 */
    suspend fun resolvePlay(source: PlaySource, episode: Episode): ResolvedLink =
        withContext(Dispatchers.IO) {
            if (episode.url.startsWith("http")) {
                return@withContext ResolvedLink(episode.url, source.headers)
            }
            val apis = buildList {
                if (source.parseApi.isNotEmpty()) add(source.parseApi)
                addAll(source.extraParseApis)
            }
            var lastErr: Exception? = null
            for (api in apis) {
                try {
                    val raw = Protocol.getRaw(api + episode.url)
                    val text = Protocol.decryptParse(raw)
                    val url = JSONObject(text).optString("url")
                    if (url.startsWith("http")) {
                        return@withContext ResolvedLink(url, source.headers)
                    }
                    lastErr = ProtocolException("解析返回无 url: ${text.take(60)}")
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            throw lastErr ?: ProtocolException("无可用解析接口")
        }
}
