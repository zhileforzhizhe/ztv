package com.zysher.ztv

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.NavItem
import com.zysher.ztv.data.PlaySource
import com.zysher.ztv.data.Repository
import com.zysher.ztv.data.Section
import com.zysher.ztv.data.VideoItem
import com.zysher.ztv.ui.theme.ColorStyle
import com.zysher.ztv.ui.theme.ThemePrefs
import com.zysher.ztv.ui.theme.ThemeMode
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
        data object Resolving : PlayState
        data class Ready(val url: String, val headers: Map<String, String>) : PlayState
        data class Failed(val msg: String) : PlayState
    }

    data class Session(
        val vodName: String,
        val source: PlaySource,
        val sourceIndex: Int,
        val episodes: List<Episode>,
        val index: Int,
        val state: PlayState,
    )

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    // ---------- 主题 (FlClash 同款外观设置) ----------

    private val _themePrefs = MutableStateFlow(loadThemePrefs())
    val themePrefs: StateFlow<ThemePrefs> = _themePrefs.asStateFlow()

    private fun loadThemePrefs(): ThemePrefs {
        val p = prefs
        // 未在「外观」里主动改过主题 → 默认浅色 (FlClash 白色调); 改过则尊重用户选择
        val touched = p.getBoolean("theme_touched", false)
        return ThemePrefs(
            mode = if (touched) {
                ThemeMode.entries.getOrNull(p.getInt("theme_mode", 0)) ?: ThemeMode.SYSTEM
            } else {
                ThemeMode.LIGHT
            },
            pureBlack = p.getBoolean("pure_black", false),
            primaryColor = when (p.contains("primary_color_set")) {
                true -> if (p.getBoolean("primary_color_is_null", false)) null
                else p.getLong("primary_color", ThemePrefs.DEFAULT_PRIMARY_COLOR)
                false -> ThemePrefs.DEFAULT_PRIMARY_COLOR
            },
            colorStyle = ColorStyle.entries.getOrNull(p.getInt("color_style", 0)) ?: ColorStyle.VIVID,
            fontScale = p.getFloat("font_scale", 1.0f),
            floatingDock = p.getBoolean("floating_dock", true),
        )
    }

    private fun saveThemePrefs(t: ThemePrefs) {
        prefs.edit()
            .putBoolean("theme_touched", true)
            .putInt("theme_mode", t.mode.ordinal)
            .putBoolean("pure_black", t.pureBlack)
            .putBoolean("primary_color_set", true)
            .putBoolean("primary_color_is_null", t.primaryColor == null)
            .apply {
                t.primaryColor?.let { putLong("primary_color", it) }
            }
            .putInt("color_style", t.colorStyle.ordinal)
            .putFloat("font_scale", t.fontScale)
            .putBoolean("floating_dock", t.floatingDock)
            .apply()
    }

    fun updateTheme(transform: (ThemePrefs) -> ThemePrefs) {
        _themePrefs.update(transform)
        saveThemePrefs(_themePrefs.value)
    }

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
        if (pull) _home.update { it.copy(refreshing = true) }
        else _home.update { it.copy(loading = it.sections.isEmpty()) }
        viewModelScope.launch {
            try {
                val sections = Repository.indexRecommend()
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
            if (_detail.value.vodId == id && _detail.value.detail != null) {
                startSessionFromDetail(0, 0)
                return@launch
            }
            _detail.value = DetailUi(vodId = id, loading = true)
            try {
                val d = Repository.videoDetail(id)
                _detail.update { it.copy(loading = false, detail = d, selectedSource = 0) }
                startSessionFromDetail(0, 0)
            } catch (e: Exception) {
                _detail.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }

    private fun startSessionFromDetail(sourceIndex: Int, epIndex: Int) {
        val d = _detail.value.detail ?: return
        val src = d.sources.getOrNull(sourceIndex) ?: return
        if (epIndex !in src.episodes.indices) return
        _session.value = Session(d.name, src, sourceIndex, src.episodes, epIndex, PlayState.Resolving)
        resolveCurrent()
    }

    /** 播放器内切换线路 (保持第 0 集) */
    fun switchSource(i: Int) {
        val cur = _session.value ?: return
        if (i == cur.sourceIndex) return
        startSessionFromDetail(i, 0)
    }

    // ---------- 播放 ----------

    fun playEpisode(sourceIndex: Int, epIndex: Int) {
        val d = _detail.value.detail ?: return
        val src = d.sources.getOrNull(sourceIndex) ?: return
        if (epIndex !in src.episodes.indices) return
        _session.value = Session(d.name, src, sourceIndex, src.episodes, epIndex, PlayState.Resolving)
        resolveCurrent()
    }

    fun playAdjacent(delta: Int) {
        val s = _session.value ?: return
        val ni = s.index + delta
        if (ni !in s.episodes.indices) return
        _session.update { it?.copy(index = ni, state = PlayState.Resolving) }
        resolveCurrent()
    }

    /** 播放器内跳选集 */
    fun playEpisodeAt(epIndex: Int) {
        val s = _session.value ?: return
        if (epIndex !in s.episodes.indices || epIndex == s.index) return
        _session.update { it?.copy(index = epIndex, state = PlayState.Resolving) }
        resolveCurrent()
    }

    fun closeSession() {
        _session.value = null
    }

    fun retryResolve() {
        if (_session.value?.state is PlayState.Failed) {
            _session.update { it?.copy(state = PlayState.Resolving) }
            resolveCurrent()
        }
    }

    private fun resolveCurrent() {
        val s = _session.value ?: return
        viewModelScope.launch {
            try {
                val link = Repository.resolvePlay(s.source, s.episodes[s.index])
                _session.update { if (it != null) it.copy(state = PlayState.Ready(link.url, link.headers)) else it }
            } catch (e: Exception) {
                _session.update { if (it != null) it.copy(state = PlayState.Failed(e.message ?: "解析失败")) else it }
            }
        }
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
