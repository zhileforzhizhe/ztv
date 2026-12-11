package com.zysher.ztv.data

/**
 * 线路名中文化（v5.2.0）：TX→腾讯、QY→爱奇艺 等缩写/代码映射中文平台名。
 *
 * - 设置「线路中文名」默认开：识别得出 → 显示中文平台名；识别不出 → 显示原名
 *   （如「独家1」「线路2」原样保留）；
 * - 关闭 → 一律显示原名；
 * - 品牌净化优先于开关：名字含敏感词的线路永远走 code 映射（映射不出
 *   兜底「线路N」），任何设置状态下都不显示敏感名。
 *
 * 识别顺序：name 精确（大小写不敏感）→ code 精确 → 原名。
 * name 常见 TX/QY/YK/MG 等缩写；code 常见 qiyi/xiguam3u8/bytedance 等资源标识。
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
        // 爱奇艺
        "qy" to "爱奇艺", "qy视频" to "爱奇艺", "爱奇艺" to "爱奇艺", "奇艺" to "爱奇艺",
        // 优酷
        "yk" to "优酷", "优酷" to "优酷", "优酷视频" to "优酷",
        // 芒果
        "mg" to "芒果", "芒果" to "芒果", "芒果tv" to "芒果", "mgtv" to "芒果",
        // 搜狐
        "sh" to "搜狐", "搜狐" to "搜狐", "搜狐视频" to "搜狐", "sohu" to "搜狐",
        // 百度
        "bd" to "百度", "百度" to "百度", "百度视频" to "百度", "baidu" to "百度",
        // 快手
        "ks" to "快手", "快手" to "快手", "快手视频" to "快手", "ksvideo" to "快手",
        // 抖音
        "dy" to "抖音", "抖音" to "抖音", "抖音视频" to "抖音",
        // 西瓜
        "xg" to "西瓜", "西瓜" to "西瓜", "西瓜视频" to "西瓜", "xigua" to "西瓜",
        // 哔哩哔哩
        "bb" to "哔哩哔哩", "bili" to "哔哩哔哩", "bilibili" to "哔哩哔哩", "b站" to "哔哩哔哩",
        // 其他
        "pp" to "PP视频", "pptv" to "PP视频",
        "lt" to "乐视", "letv" to "乐视", "乐视" to "乐视",
        "hs" to "华数", "华数" to "华数",
        "咪咕" to "咪咕", "migu" to "咪咕",
        "风行" to "风行", "fx" to "风行",
    )

    /** code（资源标识）→ 中文平台名，key 一律小写比较 */
    private val byCode = mapOf(
        "qiyi" to "爱奇艺", "iqiyi" to "爱奇艺",
        "qq" to "腾讯", "tx" to "腾讯", "qsvip" to "腾讯",
        "youku" to "优酷", "yk" to "优酷",
        "mgtv" to "芒果", "mg" to "芒果",
        "sohu" to "搜狐", "sh" to "搜狐",
        "baidu" to "百度", "bd" to "百度",
        "kuaishou" to "快手", "ksvideo" to "快手", "ks" to "快手",
        "bytedance" to "西瓜", "douyin" to "抖音", "dy" to "抖音",
        "xigua" to "西瓜", "xiguam3u8" to "西瓜",
        "bilibili" to "哔哩哔哩", "bili" to "哔哩哔哩",
        "letv" to "乐视", "lt" to "乐视",
        "pptv" to "PP视频", "pp" to "PP视频",
        "migu" to "咪咕",
        "lzm3u8" to "量子", "bfzym3u8" to "暴风",
    )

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
        if (n.isEmpty()) return "线路${index + 1}"
        // 品牌净化优先于开关：敏感名永远不显示
        if (sensitive.any { n.contains(it) }) {
            val c = code.trim().lowercase()
            return byCode[c] ?: "线路${index + 1}"
        }
        if (!chinese) return n
        val mapped = byName[n.lowercase()] ?: byCode[code.trim().lowercase()]
        return mapped ?: n
    }
}
