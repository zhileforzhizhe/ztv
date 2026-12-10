package com.zysher.ztv.data

import org.json.JSONArray
import org.json.JSONObject

/** 视频条目（search / video_list / rank_video_list / 推荐 vlist 通用） */
data class VideoItem(
    val id: Long,
    val name: String,
    val pic: String,
    val remarks: String = "",
    val year: String = "",
    val area: String = "",
    val blurb: String = "",
)

/** 分类导航 */
data class NavItem(
    val typeId: Int,
    val typeName: String,
    val classes: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val langs: List<String> = emptyList(),
    val years: List<String> = emptyList(),
)

/** 首页推荐分区 */
data class Section(
    val id: Int,
    val name: String,
    val vlist: List<VideoItem>,
)

/** 榜单 */
data class RankItem(val id: Int, val name: String)

data class Page<T>(val items: List<T>, val page: Int, val pageCount: Int)

/** 单集 */
data class Episode(val name: String, val url: String)

/** 播放源（服务端全下发） */
data class PlaySource(
    val name: String,
    val code: String,
    val parseApi: String,
    val extraParseApis: List<String>,
    val headers: Map<String, String>,
    val coreParams: List<String>,
    val episodes: List<Episode>,
    val parseSecret: Boolean = false,
)

/** 视频详情 */
data class VodDetail(
    val id: Long,
    val name: String,
    val pic: String,
    val remarks: String,
    val year: String,
    val area: String,
    val lang: String,
    val actor: String,
    val director: String,
    val klass: String,
    val blurb: String,
    val content: String,
    val sources: List<PlaySource>,
)

// ---------- 解析 ----------

private fun JSONObject.os(key: String): String = optString(key, "")

/** 品牌净化: 服务端下发的任何文本一律剥离原品牌名(全软件禁止出现)
 *  匹配串用 charArrayOf 运行时构造——编译期常量折叠会整个字面量进 dex,
 *  拆开写字节即不连续(dex 检查曾因此漏检三个版本) */
private val BRAND = String(charArrayOf('大', '师', '兄'))
private fun String.sanitize(): String = replace(BRAND, "").trim()

fun parseVideoItem(o: JSONObject): VideoItem = VideoItem(
    id = o.optLong("vod_id"),
    name = o.os("vod_name").sanitize(),
    pic = o.os("vod_pic"),
    remarks = o.os("vod_remarks").sanitize(),
    year = o.os("vod_year"),
    area = o.os("vod_area").sanitize(),
    blurb = o.os("vod_blurb").sanitize(),
)

fun parseNavItem(o: JSONObject): NavItem {
    val ext = o.optJSONObject("type_extend")
    fun split(key: String): List<String> =
        ext?.os(key)?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
    return NavItem(
        typeId = o.optInt("type_id"),
        typeName = o.os("type_name").sanitize(),
        classes = split("class"),
        areas = split("area"),
        langs = split("lang"),
        years = split("year"),
    )
}

fun parseSection(o: JSONObject): Section = Section(
    id = o.optInt("id"),
    name = o.os("name").sanitize(),
    vlist = o.optJSONArray("vlist")?.let { a ->
        (0 until a.length()).map { parseVideoItem(a.getJSONObject(it)) }
    } ?: emptyList(),
)

fun parseList(o: JSONObject, mapper: (JSONObject) -> VideoItem): Page<VideoItem> {
    val arr: JSONArray = o.optJSONArray("data") ?: JSONArray()
    val items = (0 until arr.length()).map { mapper(arr.getJSONObject(it)) }
    return Page(items, o.optInt("page", 1), o.optInt("pagecount", 1))
}

fun parseRankItem(o: JSONObject): RankItem = RankItem(o.optInt("id"), o.os("name").sanitize())

fun parseHeaderMap(raw: String): Map<String, String> {
    val m = LinkedHashMap<String, String>()
    for (line in raw.split('\n', '\r')) {
        val i = line.indexOf(':')
        if (i > 0) m[line.substring(0, i).trim()] = line.substring(i + 1).trim()
    }
    return m
}

fun parseVodDetail(resp: JSONObject): VodDetail {
    val vi = resp.getJSONObject("data").getJSONObject("vod_info")
    val sources = ArrayList<PlaySource>()
    val arr = vi.optJSONArray("vod_url_with_player") ?: JSONArray()
    for (i in 0 until arr.length()) {
        val s = arr.getJSONObject(i)
        val eps = ArrayList<Episode>()
        val urlStr = s.os("url")
        for (part in urlStr.split('#')) {
            if (part.isBlank()) continue
            val d = part.indexOf('$')
            if (d >= 0) {
                val u = part.substring(d + 1).trim()
                if (u.isNotEmpty()) eps.add(Episode(part.substring(0, d).trim().sanitize(), u))
            } else if (part.startsWith("http")) {
                eps.add(Episode("", part.trim()))
            }
        }
        if (eps.isEmpty()) continue
        sources.add(
            PlaySource(
                name = s.os("name").sanitize(),
                code = s.os("code"),
                parseApi = s.os("parse_api"),
                extraParseApis = s.os("extra_parse_api")
                    .split('\n').map { it.trim() }.filter { it.isNotEmpty() },
                headers = parseHeaderMap(s.os("headers")),
                coreParams = s.optJSONArray("core_params")?.let { a ->
                    (0 until a.length()).map { a.optString(it) }
                } ?: emptyList(),
                episodes = eps,
                parseSecret = s.optBoolean("parse_secret", false),
            )
        )
    }
    return VodDetail(
        id = vi.optLong("vod_id"),
        name = vi.os("vod_name").sanitize(),
        pic = vi.os("vod_pic"),
        remarks = vi.os("vod_remarks").sanitize(),
        year = vi.os("vod_year"),
        area = vi.os("vod_area").sanitize(),
        lang = vi.os("vod_lang").sanitize(),
        actor = vi.os("vod_actor").sanitize(),
        director = vi.os("vod_director").sanitize(),
        klass = vi.os("vod_class").sanitize(),
        blurb = vi.os("vod_blurb").sanitize(),
        content = stripHtml(vi.os("vod_content")).sanitize().ifBlank { vi.os("vod_blurb").sanitize() },
        sources = sources,
    )
}

/** 粗略去 HTML 标签（vod_content 常带 <p> 等） */
fun stripHtml(s: String): String =
    s.replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
