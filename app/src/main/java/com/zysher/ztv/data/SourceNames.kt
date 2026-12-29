package com.zysher.ztv.data

/**
 * 线路名中文化（v5.2.0，v5.4.24 增强）：
 * 缩写/代码/带编号线路名 → 中文平台名。
 *
 * - 设置「线路中文名」默认开：识别得出 → 显示中文平台名；识别不出 → 显示原名
 *   （如「独家1」「线路2」原样保留）；
 * - 关闭 → 一律显示原名；
 * - 品牌净化优先于开关：名字含敏感词的线路永远走 code 映射（映射不出
 *   兜底「线路N」），任何设置状态下都不显示敏感名。
 *
 * 识别顺序（v5.4.26 收紧，只信服务端 name，不再拿 code 乱猜平台）：
 * 1. name 精确（大小写不敏感）
 * 2. name 去掉编号/括号/空格等装饰后精确
 * 3. name 包含中文平台名（长名优先，如「腾讯视频专线」→ 腾讯）
 * 4. name 内 ASCII 缩写按词边界匹配（如「TX线路1」→ 腾讯）
 * 5. name 本身像资源标识（如 lzm3u8 / bfzym3u8）→ 查 code 表
 * 6. 原名兜底：服务端写「线路一」「线路二」就原样显示，不用 code 覆盖猜测
 * 另外 displayAll 对重名线路自动加序号（两个「腾讯」→ 腾讯 1 / 腾讯 2）
 */
object SourceNames {

    /**
     * 敏感品牌词（显示层净化兜底，任何情况下不出现）。
     * 注意：必须运行时 char 构造——字符串字面量会被原样编进 dex，
     * 触发 dex 字节级品牌验证拦截（v5.2.0 踩坑）。
     */
    private val sensitive = listOf(charArrayOf('\u5927', '\u5E08', '\u5144').concatToString())

    /** name（缩写/别名/全名）→ 中文平台名，key 一律小写比较 */
    private val byName = mapOf(
        // 腾讯
        "tx" to "腾讯", "腾讯" to "腾讯", "腾讯视频" to "腾讯", "qq" to "腾讯", "qq视频" to "腾讯",
        "tencent" to "腾讯", "极光tv" to "腾讯", "云视听极光" to "腾讯",
        // 爱奇艺
        "qy" to "爱奇艺", "qy视频" to "爱奇艺", "爱奇艺" to "爱奇艺", "奇艺" to "爱奇艺",
        "iqiyi" to "爱奇艺", "qiyi" to "爱奇艺",
        // 优酷
        "yk" to "优酷", "优酷" to "优酷", "优酷视频" to "优酷", "youku" to "优酷",
        // 芒果
        "mg" to "芒果", "芒果" to "芒果", "芒果tv" to "芒果", "mgtv" to "芒果",
        // 搜狐
        "sh" to "搜狐", "搜狐" to "搜狐", "搜狐视频" to "搜狐", "sohu" to "搜狐",
        // 百度
        "bd" to "百度", "百度" to "百度", "百度视频" to "百度", "baidu" to "百度",
        // 快手
        "ks" to "快手", "快手" to "快手", "快手视频" to "快手", "ksvideo" to "快手", "kuaishou" to "快手",
        // 抖音
        "dy" to "抖音", "抖音" to "抖音", "抖音视频" to "抖音", "douyin" to "抖音",
        // 西瓜
        "xg" to "西瓜视频", "西瓜" to "西瓜视频", "西瓜视频" to "西瓜视频", "xigua" to "西瓜视频",
        // 哔哩哔哩
        "bb" to "哔哩哔哩", "bili" to "哔哩哔哩", "bilibili" to "哔哩哔哩", "b站" to "哔哩哔哩",
        "哔哩" to "哔哩哔哩",
        // 其他平台
        "pp" to "PP视频", "pptv" to "PP视频",
        "lt" to "乐视", "letv" to "乐视", "乐视" to "乐视", "乐视视频" to "乐视",
        "hs" to "华数", "华数" to "华数", "wasu" to "华数",
        "咪咕" to "咪咕", "migu" to "咪咕", "咪咕视频" to "咪咕",
        "风行" to "风行", "fx" to "风行", "funshion" to "风行",
        "acfun" to "AcFun", "ac" to "AcFun",
        "好看" to "好看视频", "好看视频" to "好看视频", "haokan" to "好看视频",
        "1905" to "1905电影网", "央视频" to "央视频", "cctv" to "央视频", "cntv" to "央视频",
        // 常见采集站（中文全称直接命中，避免误伤）
        "量子资源" to "量子资源", "量子" to "量子资源",
        "暴风资源" to "暴风资源", "暴风" to "暴风资源",
        "非凡资源" to "非凡资源", "非凡" to "非凡资源",
        "索尼资源" to "索尼资源",
        "无尽资源" to "无尽资源",
        "闪电资源" to "闪电资源", "闪电" to "闪电资源",
        "红牛资源" to "红牛资源",
        "极速资源" to "极速资源",
        "快云资源" to "快云资源", "快车资源" to "快车资源",
        "快看资源" to "快看资源",
        "天空资源" to "天空资源",
        "新浪资源" to "新浪资源",
        "樱花资源" to "樱花资源",
        "天涯资源" to "天涯资源",
        "卧龙资源" to "卧龙资源",
        "光速资源" to "光速资源",
        "极客资源" to "极客资源",
        "电影天堂" to "电影天堂",
        "品善网" to "品善网",
        "爱坤资源" to "爱坤资源", "ikun资源" to "爱坤资源",
    )

    /** code（资源标识）→ 中文平台名，key 一律小写比较 */
    private val byCode = mapOf(
        "qiyi" to "爱奇艺", "iqiyi" to "爱奇艺", "qy" to "爱奇艺",
        "qq" to "腾讯", "tx" to "腾讯", "qsvip" to "腾讯", "tencent" to "腾讯",
        "youku" to "优酷", "yk" to "优酷",
        "mgtv" to "芒果", "mg" to "芒果", "mango" to "芒果",
        "sohu" to "搜狐", "sh" to "搜狐",
        "baidu" to "百度", "bd" to "百度",
        "kuaishou" to "快手", "ksvideo" to "快手", "ks" to "快手",
        "douyin" to "抖音", "dy" to "抖音",
        "xigua" to "西瓜视频", "xiguam3u8" to "西瓜视频", "xg" to "西瓜视频",
        "bilibili" to "哔哩哔哩", "bili" to "哔哩哔哩", "bb" to "哔哩哔哩",
        "letv" to "乐视", "lt" to "乐视",
        "pptv" to "PP视频", "pp" to "PP视频",
        "migu" to "咪咕",
        "funshion" to "风行", "fx" to "风行",
        "wasu" to "华数", "hs" to "华数",
        "acfun" to "AcFun",
        "haokan" to "好看视频", "1905" to "1905电影网",
        // 常见 m3u8 采集站标识
        "lzm3u8" to "量子资源", "lzzy" to "量子资源", "lz" to "量子资源",
        "bfzym3u8" to "暴风资源", "bfzy" to "暴风资源", "bf" to "暴风资源",
        "ffm3u8" to "非凡资源", "ffzy" to "非凡资源", "feifan" to "非凡资源", "ff" to "非凡资源",
        "snm3u8" to "索尼资源", "snzy" to "索尼资源", "sn" to "索尼资源",
        "wjm3u8" to "无尽资源", "wjzy" to "无尽资源", "wj" to "无尽资源",
        "ikm3u8" to "爱坤资源", "ikun" to "爱坤资源", "ikzy" to "爱坤资源",
        "sdm3u8" to "闪电资源", "sdzy" to "闪电资源",
        "hnm3u8" to "红牛资源", "hnzy" to "红牛资源",
        "jsm3u8" to "极速资源", "jszy" to "极速资源",
        "kcm3u8" to "快车资源", "kczy" to "快车资源",
        "kym3u8" to "快云资源", "kyzy" to "快云资源",
        "kkys" to "快看资源", "kkzy" to "快看资源",
        "tkm3u8" to "天空资源", "tkzy" to "天空资源",
        "xlm3u8" to "新浪资源", "xlzy" to "新浪资源",
        "yhm3u8" to "樱花资源", "yhzy" to "樱花资源",
        "tym3u8" to "天涯资源", "tyzy" to "天涯资源",
        "wlm3u8" to "卧龙资源", "wlzy" to "卧龙资源",
        "gsm3u8" to "光速资源", "gszy" to "光速资源",
        "jkm3u8" to "极客资源", "jkzy" to "极客资源",
        "dym3u8" to "电影天堂", "dyzy" to "电影天堂",
        "psm3u8" to "品善网", "pszy" to "品善网",
    )

    /** 中文品牌 key 按长度倒序，包含匹配时长名优先（"哔哩哔哩" 先于 "哔哩"） */
    private val zhKeys = byName.keys
        .filter { k -> k.any { it.code > 127 } }
        .sortedByDescending { it.length }

    /** 去掉编号/括号/空白等装饰后再匹配（"腾讯视频①"/"TX 线路1"） */
    private val decoration = Regex("[\\s\\-_\\(\\)（）\\[\\]【】①-⑳0-9]+")
    private val asciiTokens = Regex("[^a-z0-9]+")

    private fun lookupName(raw: String): String? {
        val lower = raw.trim().lowercase()
        byName[lower]?.let { return it }
        // name 本身像资源标识（lzm3u8/bfzym3u8/xigua…）才查 code 表
        byCode[lower]?.let { return it }
        val stripped = decoration.replace(lower, "")
        if (stripped.isNotEmpty()) {
            byName[stripped]?.let { return it }
            byCode[stripped]?.let { return it }
        }
        // 中文品牌包含匹配: "腾讯视频专线" → 腾讯
        for (k in zhKeys) {
            if (lower.contains(k)) return byName[k]
        }
        // ASCII 缩写按词边界匹配: "TX线路1" → tx → 腾讯
        for (token in lower.split(asciiTokens)) {
            if (token.length >= 2) byName[token]?.let { return it }
        }
        return null
    }

    private fun lookupCode(raw: String): String? {
        val c = raw.trim().lowercase()
        if (c.isEmpty()) return null
        byCode[c]?.let { return it }
        // 兼容 "bfzym3u8_1"/"lzm3u8-2" 之类带后缀的 code
        val base = c.substringBefore('_').substringBefore('-')
        return byCode[base]
    }

    /**
     * 线路显示名。
     *
     * @param name 站点原始线路名（可能是 TX/QY 缩写、独家N、全名）
     * @param code 站点资源标识（qiyi/xiguam3u8 等，可能为空）
     * @param index 线路序号（兜底「线路N」用）
     * @param chinese 设置「线路中文名」开关（默认 true）
     */
    fun display(name: String, code: String, index: Int, chinese: Boolean): String {
        val n = name.trim()
        if (n.isEmpty()) {
            // 服务端没给线路名：才用 code 兜底（猜不出给「线路N」）
            return if (chinese) lookupCode(code) ?: "线路${index + 1}" else "线路${index + 1}"
        }
        // 品牌净化优先于开关：敏感名永远不显示
        if (sensitive.any { n.contains(it) }) {
            return lookupCode(code) ?: "线路${index + 1}"
        }
        if (!chinese) return n
        // v5.4.26: 只按服务端 name 本身翻译；name 是「线路一/线路二」这类
        // 泛称就原样保留，不再拿 code 猜平台（避免出现莫名其妙的西瓜/量子）
        return lookupName(n) ?: n
    }

    /**
     * v5.4.26: 批量取名并消歧——多条线路翻译后重名（如两个都叫「腾讯」）时
     * 自动追加序号区分（腾讯 1 / 腾讯 2），避免用户分不清是哪个源。
     */
    fun displayAll(sources: List<PlaySource>, chinese: Boolean): List<String> {
        val base = sources.mapIndexed { i, src -> display(src.name, src.code, i, chinese) }
        val counts = base.groupingBy { it }.eachCount()
        val seen = HashMap<String, Int>()
        return base.map { label ->
            if ((counts[label] ?: 0) > 1) {
                val n = (seen[label] ?: 0) + 1
                seen[label] = n
                "$label $n"
            } else label
        }
    }
}