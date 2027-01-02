package com.zysher.ztv

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.EpisodeFit
import com.zysher.ztv.data.NavItem
import com.zysher.ztv.data.PlaySource
import com.zysher.ztv.data.Repository
import com.zysher.ztv.data.Section
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.download.DownloadStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("ztv", Context.MODE_PRIVATE)

    // ---------- 播放会话 ----------

    sealed interface PlayState {
        /** 下载管理入口：已加载详情但尚未点选剧集，不自动播放 */
        data object Idle : PlayState
        data object Resolving : PlayState
        data class Ready(val url: String, val headers: Map<String, String>) : PlayState
        data class Failed(val msg: String) : PlayState
    }

    data class Session(
        val vodId: Long = 0L,
        val vodName: String,
        val source: PlaySource,
        val sourceIndex: Int,
        val episodes: List<Episode>,
        val index: Int,
        val state: PlayState,
        /** v5.1.0: 用户手动选定线路——失败时先询问，不直接换线 */
        val userPicked: Boolean = false,
        /** v5.1.0: 自动换源已尝试次数（一轮全试完即收场，防死循环） */
        val autoTries: Int = 0,
        /** v5.4.25: 本次进入播放后是否已经成功起播过——起播后(正在看)任何失败都不自动换线，改问用户 */
        val everPlayed: Boolean = false,
        /** v5.4.30: 换源/重新加载时携带的待恢复播放进度（毫秒），新源就绪后 seek 到此位置 */
        val resumePosMs: Long = 0L,
        /** 下载管理入口：复用正常播放详情页，锁定下载源、默认不播放 */
        val downloadMode: Boolean = false,
        /** v5.4.42: 当前 Ready 为本地已下载文件（非网络直链） */
        val localSource: Boolean = false,
        /** v5.4.42: 本地文件播放失败后已退回网络解析，避免本地/网络循环重试 */
        val localFallbackTried: Boolean = false,
    )

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** v5.1.0: 换源询问（非 null = 弹「当前线路无法播放，是否切换」对话框；值为当前线路名） */
    private val _switchPrompt = MutableStateFlow<String?>(null)
    val switchPrompt: StateFlow<String?> = _switchPrompt.asStateFlow()

    /** v5.1.0: 自动换源提示（非 null = 浮层「已切换到 XX」；UI 展示后调 clearSwitchNotice） */
    private val _switchNotice = MutableStateFlow<String?>(null)
    val switchNotice: StateFlow<String?> = _switchNotice.asStateFlow()

    /** v5.4.25: 观看途中中断/加载超时询问——不自动换线，让用户选「重新加载」还是「切换线路」 */
    data class InterruptPrompt(val msg: String, val lineName: String, val canSwitch: Boolean)
    private val _interruptPrompt = MutableStateFlow<InterruptPrompt?>(null)
    val interruptPrompt: StateFlow<InterruptPrompt?> = _interruptPrompt.asStateFlow()

    /** v5.1.0: 本装载周期内播放器是否已进入 READY（区分「首装失败」与「中途断流」） */
    private var playbackReadySeen = false

    // ---------- 首页 ----------

    data class HomeUi(
        val loading: Boolean = true,
        val refreshing: Boolean = false,
        val error: String? = null,
        val sections: List<Section> = emptyList(),
    )

    private val _home = MutableStateFlow(HomeUi())
    val home: StateFlow<HomeUi> = _home.asStateFlow()

    fun refreshHome(pull: Boolean = false) {
        // 缓存先行: 二次启动先展示落盘首页(启动遮罩秒退), 网络刷新成功后覆盖写回
        if (!pull && _home.value.sections.isEmpty()) {
            com.zysher.ztv.data.HomeCache.read(getApplication())?.let { cached ->
                _home.update { it.copy(loading = false, error = null, sections = cached) }
            }
        }
        if (pull) _home.update { it.copy(refreshing = true) }
        else _home.update { it.copy(loading = it.sections.isEmpty()) }
        viewModelScope.launch {
            try {
                val sections = Repository.indexRecommend()
                com.zysher.ztv.data.HomeCache.write(getApplication(), sections)
                _home.update {
                    it.copy(
                        loading = false, refreshing = false, error = null,
                        sections = sections,
                    )
                }
            } catch (e: Exception) {
                _home.update { it.copy(loading = false, refreshing = false, error = e.message ?: "加载失败") }
            }
        }
    }

    // ---------- 分类 ----------

    data class CategoryUi(
        val nav: List<NavItem> = emptyList(),
        val selectedType: Int = -1,
        val fClass: String? = null,
        val fYear: String? = null,
        val fArea: String? = null,
        val fLang: String? = null,
        val items: List<VideoItem> = emptyList(),
        val page: Int = 0,
        val pageCount: Int = 1,
        val loading: Boolean = false,
        val error: String? = null,
    )

    private val _category = MutableStateFlow(CategoryUi())
    val category: StateFlow<CategoryUi> = _category.asStateFlow()

    fun selectType(typeId: Int) {
        if (_category.value.selectedType == typeId && _category.value.items.isNotEmpty()) return
        _category.update {
            it.copy(
                selectedType = typeId, fClass = null, fYear = null, fArea = null, fLang = null,
                items = emptyList(), page = 0, pageCount = 1, error = null,
            )
        }
        loadCategory(reset = true)
    }

    fun setClass(v: String?) = setFilter { it.copy(fClass = v) }
    fun setYear(v: String?) = setFilter { it.copy(fYear = v) }
    fun setArea(v: String?) = setFilter { it.copy(fArea = v) }
    fun setLang(v: String?) = setFilter { it.copy(fLang = v) }

    private fun setFilter(reduce: (CategoryUi) -> CategoryUi) {
        _category.update { reduce(it).copy(items = emptyList(), page = 0, pageCount = 1, error = null) }
        loadCategory(reset = true)
    }

    fun loadCategory(reset: Boolean) {
        val s = _category.value
        val tid = s.selectedType
        if (tid <= 0 || s.loading) return
        if (!reset && s.items.isNotEmpty() && s.page >= s.pageCount) return
        val pg = if (reset) 1 else s.page + 1
        _category.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val p = Repository.videoList(tid, pg, s.fClass, s.fYear, s.fArea, s.fLang)
                _category.update {
                    it.copy(
                        loading = false,
                        items = if (reset) p.items else it.items + p.items,
                        page = p.page, pageCount = p.pageCount,
                    )
                }
            } catch (e: Exception) {
                _category.update { it.copy(loading = false, error = if (reset) e.message ?: "加载失败" else it.error) }
            }
        }
    }

    private fun loadNav() {
        viewModelScope.launch {
            runCatching { Repository.nav() }.onSuccess { list ->
                _category.update { it.copy(nav = list) }
                if (list.isNotEmpty() && _category.value.selectedType <= 0) {
                    selectType(list.first().typeId)
                }
            }
        }
    }

    // ---------- 榜单 ----------

    data class RankUi(
        val ranks: List<com.zysher.ztv.data.RankItem> = emptyList(),
        val selectedRank: Int = -1,
        val items: List<VideoItem> = emptyList(),
        val page: Int = 0,
        val pageCount: Int = 1,
        val loading: Boolean = false,
        val error: String? = null,
    )

    private val _rank = MutableStateFlow(RankUi())
    val rank: StateFlow<RankUi> = _rank.asStateFlow()

    fun selectRank(id: Int) {
        if (_rank.value.selectedRank == id && _rank.value.items.isNotEmpty()) return
        _rank.update { it.copy(selectedRank = id, items = emptyList(), page = 0, pageCount = 1, error = null) }
        loadRank(reset = true)
    }

    fun loadRank(reset: Boolean) {
        val s = _rank.value
        val id = s.selectedRank
        if (id <= 0 || s.loading) return
        if (!reset && s.items.isNotEmpty() && s.page >= s.pageCount) return
        val pg = if (reset) 1 else s.page + 1
        _rank.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val p = Repository.rankVideoList(id, pg)
                _rank.update {
                    it.copy(
                        loading = false,
                        items = if (reset) p.items else it.items + p.items,
                        page = p.page, pageCount = p.pageCount,
                    )
                }
            } catch (e: Exception) {
                _rank.update { it.copy(loading = false, error = if (reset) e.message ?: "加载失败" else it.error) }
            }
        }
    }

    private fun loadRankList() {
        viewModelScope.launch {
            runCatching { Repository.rankList() }.onSuccess { list ->
                _rank.update { it.copy(ranks = list) }
                if (list.isNotEmpty() && _rank.value.selectedRank <= 0) selectRank(list.first().id)
            }
        }
    }

    // ---------- 搜索 ----------

    data class SearchUi(
        val submitted: String? = null,
        val items: List<VideoItem> = emptyList(),
        val page: Int = 0,
        val pageCount: Int = 1,
        val loading: Boolean = false,
        val error: String? = null,
        val history: List<String> = emptyList(),
    )

    private val _search = MutableStateFlow(SearchUi())
    val search: StateFlow<SearchUi> = _search.asStateFlow()

    fun search(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) { _search.update { it.copy(submitted = null, items = emptyList(), loading = false) }; return }
        saveHistory(q)
        _search.update { it.copy(submitted = q, items = emptyList(), page = 0, pageCount = 1, error = null, history = loadHistory()) }
        loadSearch(reset = true)
    }

    fun loadSearch(reset: Boolean) {
        val s = _search.value
        val q = s.submitted ?: return
        if (s.loading) return
        if (!reset && s.items.isNotEmpty() && s.page >= s.pageCount) return
        val pg = if (reset) 1 else s.page + 1
        _search.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val p = Repository.search(q, pg)
                _search.update {
                    it.copy(
                        loading = false,
                        items = if (reset) p.items else it.items + p.items,
                        page = p.page, pageCount = p.pageCount,
                    )
                }
            } catch (e: Exception) {
                _search.update { it.copy(loading = false, error = if (reset) e.message ?: "搜索失败" else it.error) }
            }
        }
    }

    fun clearHistory() {
        prefs.edit().remove("history").apply()
        _search.update { it.copy(history = emptyList()) }
    }

    /** 删除单条搜索历史（v5.0.3 搜索历史管理页） */
    fun removeSearchHistory(q: String) {
        val cur = loadHistory().toMutableList()
        if (!cur.remove(q)) return
        val arr = org.json.JSONArray()
        cur.forEach { arr.put(it) }
        prefs.edit().putString("history", arr.toString()).apply()
        _search.update { it.copy(history = cur) }
    }

    private fun loadHistory(): List<String> = runCatching {
        val arr = JSONArray(prefs.getString("history", "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    private fun saveHistory(q: String) {
        val cur = loadHistory().toMutableList()
        cur.remove(q)
        cur.add(0, q)
        val arr = JSONArray()
        cur.take(10).forEach { arr.put(it) }
        prefs.edit().putString("history", arr.toString()).apply()
    }

    // ---------- 详情 ----------

    data class DetailUi(
        val vodId: Long = -1,
        val loading: Boolean = false,
        val error: String? = null,
        val detail: com.zysher.ztv.data.VodDetail? = null,
        val selectedSource: Int = 0,
    )

    private val _detail = MutableStateFlow(DetailUi())
    val detail: StateFlow<DetailUi> = _detail.asStateFlow()

    fun loadDetail(id: Long) {
        if (_detail.value.vodId == id && _detail.value.detail != null) return
        _detail.value = DetailUi(vodId = id, loading = true)
        viewModelScope.launch {
            try {
                val d = Repository.videoDetail(id)
                _detail.update { it.copy(loading = false, detail = d, selectedSource = 0) }
            } catch (e: Exception) {
                _detail.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }

    fun selectSource(i: Int) {
        _detail.update { it.copy(selectedSource = i) }
    }

    /** 直接播放: 加载详情后自动播第一个源第一集 (点开视频即播) */
    fun playDirect(id: Long) {
        viewModelScope.launch {
            // 播放历史续播: 起播源/集直接取上次观看记录（常见播放器行为：任何入口都续播）
            val h = com.zysher.ztv.history.WatchHistory.get(id)
            val startSrc = h?.sourceIndex ?: 0
            val startEp = h?.epIndex ?: 0
            if (_detail.value.vodId == id && _detail.value.detail != null) {
                startSessionFromDetail(startSrc, startEp)
                return@launch
            }
            _detail.value = DetailUi(vodId = id, loading = true)
            try {
                val d = Repository.videoDetail(id)
                _detail.update { it.copy(loading = false, detail = d, selectedSource = startSrc) }
                startSessionFromDetail(startSrc, startEp)
            } catch (e: Exception) {
                _detail.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }

    private fun startSessionFromDetail(
        sourceIndex: Int,
        epIndex: Int,
        userPicked: Boolean = false,
        resumePosMs: Long = 0L,
    ) {
        _interruptPrompt.value = null
        val d = _detail.value.detail ?: return
        // 兜底: 历史记录的源/集可能越界（源站内容变化），越界时回退第 0 集
        val si = if (sourceIndex in d.sources.indices) sourceIndex else 0
        val src = d.sources.getOrNull(si) ?: return
        val ei = if (epIndex in src.episodes.indices) epIndex else 0
        _session.value = Session(
            vodId = d.id,
            vodName = d.name,
            source = src,
            sourceIndex = si,
            episodes = src.episodes,
            index = ei,
            state = PlayState.Resolving,
            userPicked = userPicked,
            resumePosMs = resumePosMs.coerceAtLeast(0L),
        )
        resolveCurrent()
    }

    /** 下载管理入口：复用正常播放页，加载详情/离线缓存，锁定下载源，并且不自动播放 */
    fun openDownloadSession(
        vodId: Long,
        lockedSourceIndex: Int,
        lockedSourceCode: String,
        lockedSourceName: String,
        title: String,
    ) {
        viewModelScope.launch {
            _interruptPrompt.value = null
            _switchPrompt.value = null
            _session.value = null
            _detail.value = DetailUi(vodId = vodId, loading = true)
            val app = getApplication<Application>()
            val online = isOnlineNow(app)

            if (online && vodId > 0) {
                try {
                    val d = Repository.videoDetail(vodId)
                    val si = findLockedSourceIndex(d, lockedSourceIndex, lockedSourceCode, lockedSourceName)
                    if (si >= 0) {
                        val src = d.sources[si]
                        _detail.value = DetailUi(vodId = vodId, loading = false, detail = d, selectedSource = si)
                        val old = DownloadStore.cachedVod(vodId)
                        val sameCache = old == null ||
                            (old.sourceCode == src.code && old.sourceCode.isNotBlank()) ||
                            (old.sourceCode.isBlank() && old.sourceIndex == si)
                        if (sameCache) {
                            DownloadStore.cacheVod(
                                DownloadStore.CachedVod(
                                    vodId = vodId,
                                    name = d.name,
                                    pic = d.pic,
                                    year = d.year,
                                    area = d.area,
                                    remarks = d.remarks,
                                    actor = d.actor,
                                    director = d.director,
                                    blurb = d.content.takeIf { it.isNotBlank() } ?: d.blurb,
                                    sourceIndex = si,
                                    sourceCode = src.code,
                                    sourceName = src.name,
                                    episodes = src.episodes.map { it.name },
                                ),
                            )
                        }
                        _session.value = Session(
                            vodId = vodId,
                            vodName = d.name,
                            source = src,
                            // v5.4.36: 用按 sourceCode 重新解析出的 si，不能沿用旧 index
                            sourceIndex = si,
                            episodes = src.episodes,
                            index = 0,
                            state = PlayState.Idle,
                            downloadMode = true,
                            userPicked = true,
                        )
                        return@launch
                    }
                } catch (_: Exception) {
                    // 网络失败时回退本地缓存/下载记录，仍可打开页面
                }
            }

            val all = DownloadStore.records.value.filter {
                matchesDownloadSource(it, vodId, title, lockedSourceIndex, lockedSourceCode)
            }.sortedBy { it.episodeIndex }
            val cached = if (vodId > 0) DownloadStore.cachedVod(vodId) else null
            val meta = all.firstOrNull()
            val code = lockedSourceCode.ifBlank { meta?.sourceCode.orEmpty() }
            val srcName = lockedSourceName.ifBlank { meta?.sourceName.orEmpty() }
            // v5.4.36: 优先按 sourceCode 匹配缓存（线路顺序变化后 index 可能已不同）
            val cacheMatches = cached != null && (
                (code.isNotBlank() && cached.sourceCode == code) ||
                    (cached.sourceCode.isBlank() && cached.sourceIndex ==
                        (if (lockedSourceIndex >= 0) lockedSourceIndex else meta?.sourceIndex ?: 0))
                )
            val si = when {
                cacheMatches && cached != null -> cached.sourceIndex
                lockedSourceIndex >= 0 -> lockedSourceIndex
                else -> meta?.sourceIndex ?: 0
            }
            val vodName = cached?.name?.takeIf { it.isNotBlank() }
                ?: meta?.title?.takeIf { it.isNotBlank() }
                ?: title.ifBlank { "未命名影片" }
            val episodes = if (cacheMatches && cached != null && cached.episodes.isNotEmpty()) {
                val fromCache = cached.episodes.mapIndexed { idx, epName ->
                    val rec = all.firstOrNull { it.episodeIndex == idx && (it.episodeName == epName || it.episodeName.isBlank()) }
                        ?: all.firstOrNull { it.episodeName == epName }
                    Episode(epName, rec?.url.orEmpty())
                }
                val extras = all.filter { rec ->
                    fromCache.none { it.name == rec.episodeName.ifBlank { rec.sub } }
                }.map { rec ->
                    Episode(rec.episodeName.ifBlank { rec.sub }, rec.url)
                }
                fromCache + extras
            } else {
                all.map { rec -> Episode(rec.episodeName.ifBlank { rec.sub }, rec.url) }
            }
            val source = PlaySource(
                name = srcName,
                code = code,
                parseApi = meta?.parseApi.orEmpty(),
                extraParseApis = meta?.extraParseApis ?: emptyList(),
                headers = meta?.headers ?: emptyMap(),
                coreParams = emptyList(),
                episodes = episodes,
            )
            val pic = cached?.pic.orEmpty().ifBlank { meta?.cover.orEmpty() }
            val year = cached?.year.orEmpty().ifBlank { meta?.year.orEmpty() }
            val area = cached?.area.orEmpty().ifBlank { meta?.area.orEmpty() }
            val remarks = cached?.remarks.orEmpty().ifBlank { meta?.remarks.orEmpty() }
            val actor = cached?.actor.orEmpty().ifBlank { meta?.actor.orEmpty() }
            val director = cached?.director.orEmpty().ifBlank { meta?.director.orEmpty() }
            val blurb = cached?.blurb.orEmpty().ifBlank { meta?.blurb.orEmpty() }
            val detail = com.zysher.ztv.data.VodDetail(
                id = vodId,
                name = vodName,
                pic = pic,
                remarks = remarks,
                year = year,
                area = area,
                lang = "",
                actor = actor,
                director = director,
                klass = "",
                blurb = blurb,
                content = blurb,
                sources = listOf(source),
            )
            _detail.value = DetailUi(vodId = vodId, loading = false, detail = detail, selectedSource = si)
            _session.value = Session(
                vodId = vodId,
                vodName = vodName,
                source = source,
                sourceIndex = si,
                episodes = episodes,
                index = 0,
                state = PlayState.Idle,
                downloadMode = true,
                userPicked = true,
            )
        }
    }

    private fun isOnlineNow(app: Application): Boolean {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun matchesDownloadSource(
        rec: DownloadStore.Record,
        vodId: Long,
        title: String,
        lockedSourceIndex: Int,
        lockedSourceCode: String,
    ): Boolean {
        if (vodId > 0) {
            if (rec.vodId != vodId) return false
        } else if (rec.vodId > 0 || rec.title != title) {
            return false
        }
        if (lockedSourceCode.isNotBlank()) {
            if (rec.sourceCode.isNotBlank()) return rec.sourceCode == lockedSourceCode
            // 旧记录没有 sourceCode：退回按 index 匹配
        }
        if (lockedSourceIndex >= 0 && rec.sourceIndex != lockedSourceIndex) return false
        return true
    }

    private fun findLockedSourceIndex(
        d: com.zysher.ztv.data.VodDetail,
        lockedIndex: Int,
        lockedCode: String,
        lockedName: String,
    ): Int {
        if (lockedCode.isNotBlank()) {
            val byCode = d.sources.indices.filter { d.sources[it].code == lockedCode }
            if (lockedIndex in byCode) return lockedIndex
            if (byCode.size == 1) return byCode[0]
            val byName = byCode.filter { d.sources[it].name == lockedName }
            if (lockedIndex in byName) return lockedIndex
            if (byName.isNotEmpty()) return byName[0]
            if (byCode.isNotEmpty()) return byCode[0]
            return -1
        }
        return if (lockedIndex in d.sources.indices) lockedIndex else -1
    }

    /** 下载管理入口：点击已下载的剧集，直接用本地文件在正常播放器里播放 */
    fun playLocalDownload(uri: String, epIndex: Int) {
        val s = _session.value ?: return
        if (epIndex !in s.episodes.indices || uri.isBlank()) return
        _interruptPrompt.value = null
        _switchPrompt.value = null
        playbackReadySeen = false
        _session.update {
            it?.copy(
                index = epIndex,
                state = PlayState.Ready(uri, emptyMap()),
                resumePosMs = 0L,
                everPlayed = false,
                localSource = true,
                localFallbackTried = false,
            )
        }
    }

    /** 播放器内切换线路:
     *  - v5.4.24 线路拟合开: 保持当前观看集数——按集名/集号对到新线路的同一集,
     *    对不上时按原序号对齐, 不再一律跳回第 1 集;
     *  - 线路拟合关: 保持旧行为, 从第 0 集开始;
     *  - v5.1.0: 标记用户手动选定，失败时先询问不直接干预 */
    fun switchSource(i: Int, resumePosMs: Long = 0L) {
        val cur = _session.value ?: return
        if (cur.downloadMode) return // 下载管理入口锁定下载源
        if (i == cur.sourceIndex) return
        val target = _detail.value.detail?.sources?.getOrNull(i) ?: return
        val fitOn = ZtvPrefs.lineAlignFlow.value
        val ep = if (fitOn) {
            EpisodeFit.fit(cur.episodes.getOrNull(cur.index), cur.index, target.episodes)
        } else 0
        // v5.4.30: 线路拟合同时拟合播放进度——换源后从当前看到的进度继续，而不是回到 0
        startSessionFromDetail(
            i, ep, userPicked = true,
            resumePosMs = if (fitOn) resumePosMs else 0L,
        )
    }

    // ---------- 播放 ----------

    fun playEpisode(sourceIndex: Int, epIndex: Int) {
        _interruptPrompt.value = null
        val d = _detail.value.detail ?: return
        val src = d.sources.getOrNull(sourceIndex) ?: return
        if (epIndex !in src.episodes.indices) return
        _session.value = Session(
            vodId = d.id,
            vodName = d.name, source = src, sourceIndex = sourceIndex,
            episodes = src.episodes, index = epIndex, state = PlayState.Resolving,
            resumePosMs = 0L,
        )
        resolveCurrent()
    }

    fun playAdjacent(delta: Int) {
        _interruptPrompt.value = null
        val s = _session.value ?: return
        val ni = s.index + delta
        if (ni !in s.episodes.indices) return
        _session.update { it?.copy(index = ni, state = PlayState.Resolving, resumePosMs = 0L) }
        resolveCurrent()
    }

    /** 播放器内跳选集；force=true 用于下载管理 Idle 状态点当前第 1 集也要起播 */
    fun playEpisodeAt(epIndex: Int, force: Boolean = false) {
        _interruptPrompt.value = null
        val s = _session.value ?: return
        if (epIndex !in s.episodes.indices || (epIndex == s.index && !force)) return
        _session.update {
            it?.copy(index = epIndex, state = PlayState.Resolving, resumePosMs = 0L, everPlayed = false)
        }
        resolveCurrent()
    }

    fun closeSession() {
        _session.value = null
        _switchPrompt.value = null
        _switchNotice.value = null
        _interruptPrompt.value = null
    }

    fun retryResolve() {
        if (_session.value?.state is PlayState.Failed) {
            _session.update { it?.copy(state = PlayState.Resolving) }
            resolveCurrent()
        }
    }

    /**
     * v5.4.42: 播放当前集——优先使用已下载到本地的文件；
     * 没下载/文件不可读/本地文件播放失败（onPlaybackError 分支）再退回网络解析。
     */
    private fun resolveCurrent() {
        val s = _session.value ?: return
        if (!s.localFallbackTried) {
            val localUri = findPlayableLocalDownload(s, s.index)
            if (localUri != null) {
                playbackReadySeen = false
                _session.update { cur ->
                    if (cur != null && cur.sourceIndex == s.sourceIndex && cur.index == s.index &&
                        !cur.localFallbackTried
                    ) {
                        cur.copy(
                            state = PlayState.Ready(localUri, emptyMap()),
                            localSource = true,
                        )
                    } else cur
                }
                return
            }
        }
        resolveCurrentNetwork()
    }

    /** 走网络解析当前集（本地优先失败后的回退也走这里） */
    private fun resolveCurrentNetwork() {
        val s = _session.value ?: return
        playbackReadySeen = false // 新装载周期开始（换集/换源/重试都会重置「已起播」标记）
        viewModelScope.launch {
            try {
                val link = Repository.resolvePlay(s.source, s.episodes[s.index])
                // 只在会话仍是发起解析的源+集时落地（自动换源在途的旧解析结果丢弃）
                _session.update {
                    when {
                        it == null -> it
                        it.sourceIndex == s.sourceIndex && it.index == s.index ->
                            it.copy(
                                state = PlayState.Ready(link.url, link.headers),
                                localSource = false,
                            )
                        else -> it
                    }
                }
            } catch (e: Exception) {
                handleSourceFailure(e.message ?: "解析失败")
            }
        }
    }

    /** 查找当前会话这一集对应的已下载本地记录（同名重复集必须按集序号精确匹配） */
    private fun findPlayableLocalDownload(s: Session, epIndex: Int): String? {
        val ep = s.episodes.getOrNull(epIndex) ?: return null
        val sameNameCount = s.episodes.count { it.name == ep.name }
        val rec = DownloadStore.records.value
            .filter { it.status == DownloadStore.Status.DONE && !it.localUri.isNullOrBlank() }
            .filter { rec ->
                if (s.vodId > 0) rec.vodId == s.vodId
                else rec.vodId <= 0 && rec.title == s.vodName
            }
            .filter { rec -> matchesDownloadSource(rec, s.sourceIndex, s.source.code) }
            .filter { rec ->
                (rec.episodeIndex == epIndex &&
                    (rec.episodeName.isBlank() || rec.episodeName == ep.name)) ||
                    (rec.episodeName == ep.name && sameNameCount == 1)
            }
            .maxByOrNull { it.ts }
            ?: return null
        val uri = rec.localUri ?: return null
        return uri.takeIf(::localUriReadable)
    }

    /** 与 DownloadUi.downloadRecordMatchesSource 相同规则：优先 sourceCode，旧记录缺 code 退回 index */
    private fun matchesDownloadSource(rec: DownloadStore.Record, sourceIndex: Int, sourceCode: String): Boolean {
        if (sourceCode.isNotBlank()) {
            if (rec.sourceCode.isNotBlank()) return rec.sourceCode == sourceCode
            return rec.sourceIndex == sourceIndex
        }
        return rec.sourceIndex == sourceIndex
    }

    /** 本地文件是否仍可读（被用户清理/MediaStore 记录失效时直接走网络，不白等播放器报错） */
    private fun localUriReadable(uri: String): Boolean = runCatching {
        when {
            uri.startsWith("content://") -> {
                val app = getApplication<Application>()
                app.contentResolver.openAssetFileDescriptor(android.net.Uri.parse(uri), "r")?.use { true } ?: false
            }
            uri.startsWith("file://") -> {
                android.net.Uri.parse(uri).path?.let { p ->
                    java.io.File(p).let { it.exists() && it.length() > 0L }
                } ?: false
            }
            else -> false
        }
    }.getOrDefault(false)

    // ---------- 播放失败自动换源（v5.1.0）----------

    /** 播放器已成功起播（STATE_READY）——标记本次播放已进入「正在看」，此后任何失败都不自动换线 */
    fun markPlaybackReady() {
        playbackReadySeen = true
        _session.update { it?.let { cur -> if (cur.everPlayed) cur else cur.copy(everPlayed = true) } }
    }

    /** ExoPlayer 出错回调：首装失败按线路失败处置；中途断流置失败态并询问用户 */
    fun onPlaybackError(msg: String) {
        val s = _session.value
        // v5.4.42: 本地下载文件播放失败（损坏/解码不支持等）——同源同集自动退回网络播放一次；
        // 正在看的已下载剧集也不会直接弹失败。离线时无法回退，保持失败态。
        if (s != null && s.localSource && !s.localFallbackTried) {
            val app = getApplication<Application>()
            if (isOnlineNow(app)) {
                playbackReadySeen = false
                _session.update { cur ->
                    if (cur != null && cur.sourceIndex == s.sourceIndex && cur.index == s.index) {
                        cur.copy(
                            state = PlayState.Resolving,
                            localSource = false,
                            localFallbackTried = true,
                            everPlayed = false,
                        )
                    } else cur
                }
                resolveCurrentNetwork()
            } else {
                _session.update {
                    it?.copy(
                        state = PlayState.Failed("本地文件无法播放，且当前没有网络"),
                        localSource = false,
                    )
                }
            }
            return
        }
        if (!playbackReadySeen) handleSourceFailure("播放失败：$msg")
        else handleSourceFailure("播放出错：$msg")
    }

    /** 线路失败统一处置（解析失败/首装播放失败/播放中断都走这）：
     *  v5.4.25 用户设计：只有「首次打开还没播起来」才允许自动跳源；
     *  已经成功起播过(everPlayed，正在看) → 绝不自动换线，弹窗让用户选重新加载或切换线路；
     *  开关关 → 只置失败态，不跳线也不询问；
     *  用户手动选的线路(首次未播起) → 弹询问对话框，不直接干预；
     *  首次进入（自动模式，尚未播起）→ 自动切下一条，直到能播放为止。 */
    private fun handleSourceFailure(msg: String) {
        val s = _session.value ?: return
        if (s.downloadMode) {
            _session.update { it?.copy(state = PlayState.Failed(msg)) }
            return
        }
        when {
            s.everPlayed -> {
                _session.update { it?.copy(state = PlayState.Failed(msg)) }
                promptInterrupt(msg)
            }
            !ZtvPrefs.autoSwitchSourceFlow.value ->
                _session.update { it?.copy(state = PlayState.Failed(msg)) }
            s.userPicked ->
                _switchPrompt.value = com.zysher.ztv.data.SourceNames.display(
                    s.source.name, s.source.code, s.sourceIndex,
                    false,
                )
            else -> autoAdvanceSource()
        }
    }

    private fun promptInterrupt(msg: String) {
        val s = _session.value ?: return
        _interruptPrompt.value = InterruptPrompt(
            msg = msg,
            lineName = com.zysher.ztv.data.SourceNames.display(
                s.source.name, s.source.code, s.sourceIndex,
                false,
            ),
            canSwitch = !s.downloadMode && (_detail.value.detail?.sources?.size ?: 0) > 1,
        )
    }

    /** v5.4.25: 正在观看时缓冲卡住(加载慢)超过阈值——不自动换源，询问用户 */
    fun onBufferingTimeout() {
        val s = _session.value ?: return
        if (s.state !is PlayState.Ready) return
        if (_interruptPrompt.value != null || _switchPrompt.value != null) return
        promptInterrupt("加载超时")
    }

    /** v5.4.25: 中断询问 → 重新加载当前线路当前集（不换源；v5.4.30 保持当前进度） */
    fun retryFromPrompt(resumePosMs: Long = 0L) {
        _interruptPrompt.value = null
        _session.value ?: return
        _session.update {
            it?.copy(state = PlayState.Resolving, resumePosMs = resumePosMs.coerceAtLeast(0L))
        }
        resolveCurrent()
    }

    /** v5.4.25: 中断询问 → 用户主动选择切换到下一条线路（保持当前集与进度，线路拟合生效） */
    fun switchFromPrompt(resumePosMs: Long = 0L) {
        _interruptPrompt.value = null
        if (_session.value?.downloadMode == true) return
        val d = _detail.value.detail ?: return
        if (d.sources.size <= 1) return
        _session.update { it?.copy(autoTries = 0, userPicked = true) }
        autoAdvanceSource(resumePosMs)
    }

    /** v5.4.25: 忽略中断询问（保持当前画面/失败态，可稍后再点重试） */
    fun dismissInterruptPrompt() {
        _interruptPrompt.value = null
    }

    /** 自动切下一条线路（保留当前集数/进度；一轮全试完 → 失败态收场） */
    private fun autoAdvanceSource(resumePosMs: Long = 0L) {
        val s = _session.value ?: return
        if (s.downloadMode) return // 下载管理入口不允许切源
        val d = _detail.value.detail ?: return
        if (s.autoTries + 1 >= d.sources.size) {
            _session.update {
                it?.copy(state = PlayState.Failed("已尝试全部 ${d.sources.size} 条线路，均无法播放"))
            }
            return
        }
        val next = (s.sourceIndex + 1) % d.sources.size
        val src = d.sources.getOrNull(next) ?: return
        // v5.4.24: 线路拟合开时按集名/集号对齐当前集(对不上再按原序号)，关时保持原行为
        val fitOn = ZtvPrefs.lineAlignFlow.value
        val ei = if (fitOn) {
            EpisodeFit.fit(s.episodes.getOrNull(s.index), s.index, src.episodes)
        } else if (s.index in src.episodes.indices) s.index else 0
        _switchNotice.value = com.zysher.ztv.data.SourceNames.display(
            src.name, src.code, next,
            false,
        )
        _session.value = s.copy(
            source = src, sourceIndex = next, episodes = src.episodes, index = ei,
            state = PlayState.Resolving, autoTries = s.autoTries + 1,
            resumePosMs = if (fitOn) resumePosMs.coerceAtLeast(0L) else 0L,
        )
        resolveCurrent()
    }

    /** 用户在「线路无法播放」对话框确认切换：转自动模式继续找活线（直到能播） */
    fun confirmSwitchSource(resumePosMs: Long = 0L) {
        _switchPrompt.value = null
        _session.update { it?.copy(userPicked = false) }
        autoAdvanceSource(resumePosMs)
    }

    /** 用户拒绝切换：保持当前线路，置失败态（重试/上下集按钮可用） */
    fun dismissSwitchPrompt() {
        _switchPrompt.value = null
        _session.update { it?.copy(state = PlayState.Failed("当前线路无法播放")) }
    }

    fun clearSwitchNotice() {
        _switchNotice.value = null
    }

    init {
        // 首页优先渲染; 分类/榜单错峰加载, 不与首帧争资源 (低配设备冷启动响应)
        refreshHome()
        viewModelScope.launch {
            delay(500)
            loadNav()
            loadRankList()
        }
        _search.update { it.copy(history = loadHistory()) }
    }
}
