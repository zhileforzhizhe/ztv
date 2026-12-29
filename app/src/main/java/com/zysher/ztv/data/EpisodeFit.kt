package com.zysher.ztv.data

/**
 * v5.4.24 线路拟合：切换线路时把「当前正在看的这一集」对到新线路的集数上，
 * 而不是跳回第 1 集。不同线路的集数列表长度/排序可能不同，匹配策略：
 * 1. 集名完全相同（trim 后）→ 直接取该位置
 * 2. 集名里的集号一致（「第12集」「12」「EP12」都解析出 12）→ 取该位置
 * 3. 以上都对不上 → 按原序号对齐（新线路集数不够时回退第 1 集）
 * 都无法识别（如无集名/特别篇）时回退到原序号对齐，保底不越界。
 */
object EpisodeFit {

    private val episodeRe = Regex("第\\s*(\\d+)\\s*[集期话回]")
    private val numberRe = Regex("\\d+")

    /**
     * @param current 当前线路正在播放的集（可为 null）
     * @param currentIndex 当前线路的集序号
     * @param target 新线路的集数列表
     * @return 新线路里应加载的集序号（一定在 target.indices 内；target 为空返回 0）
     */
    fun fit(current: Episode?, currentIndex: Int, target: List<Episode>): Int {
        if (target.isEmpty()) return 0
        val curName = current?.name?.trim().orEmpty()
        if (curName.isNotEmpty()) {
            val exact = target.indexOfFirst { it.name.trim() == curName }
            if (exact >= 0) return exact
        }
        val curNum = episodeNumber(curName)
        if (curNum != null) {
            val same = target.indexOfFirst { episodeNumber(it.name.trim()) == curNum }
            if (same >= 0) return same
        }
        return if (currentIndex in target.indices) currentIndex else 0
    }

    /** 从集名解析集号：优先「第N集/期/话/回」，否则取第一段数字（"01" / "EP12" / "12集"） */
    internal fun episodeNumber(name: String): Int? {
        if (name.isEmpty()) return null
        episodeRe.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return numberRe.find(name)?.value?.toIntOrNull()
    }
}