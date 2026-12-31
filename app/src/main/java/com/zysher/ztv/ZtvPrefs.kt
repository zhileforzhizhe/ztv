package com.zysher.ztv

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * UI 偏好存储（prelook api.prefs 的 SharedPreferences+Flow 等价物）。
 * KernelSU SettingsUiState 同款字段集。
 * init() 在 MainActivity.onCreate 同步调用，loadAll() 后各 Flow 即为持久值。
 */
object ZtvPrefs {

    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("ztv_ui", Context.MODE_PRIVATE)
    }

    private fun SharedPreferences.getInt(key: String, default: Int) =
        if (contains(key)) all[key] as? Int ?: default else default

    private class IntPref(private val key: String, private val default: Int) {
        val flow = MutableStateFlow(default)
        fun load() {
            flow.value = sp.getInt(key, default)
        }

        fun set(v: Int) {
            flow.value = v
            sp.edit().putInt(key, v).apply()
        }
    }

    private class BoolPref(private val key: String, private val default: Boolean) {
        val flow = MutableStateFlow(default)
        fun load() {
            flow.value = sp.getBoolean(key, default)
        }

        fun set(v: Boolean) {
            flow.value = v
            sp.edit().putBoolean(key, v).apply()
        }
    }

    private class FloatPref(private val key: String, private val default: Float) {
        val flow = MutableStateFlow(default)
        fun load() {
            flow.value = sp.getFloat(key, default)
        }

        fun set(v: Float) {
            flow.value = v
            sp.edit().putFloat(key, v).apply()
        }
    }

    private class StringPref(private val key: String, private val default: String) {
        val flow = MutableStateFlow(default)
        fun load() {
            flow.value = sp.getString(key, default) ?: default
        }

        fun set(v: String) {
            flow.value = v
            sp.edit().putString(key, v).apply()
        }
    }

    // ---- 主题（KernelSU ColorMode 0-6 / keyColor / paletteStyle / colorSpec）----
    private val themeMode = IntPref("themeMode", 2) // v5.4.31: 首次进入默认深色模式 (ColorMode.DARK)
    private val themeKeyColor = IntPref("themeKeyColor", 0)
    private val themePaletteStyle = StringPref("themePaletteStyle", "TonalSpot")
    private val themeColorSpec = StringPref("themeColorSpec", "SPEC_2025")

    // ---- 效果开关 ----
    // 液态玻璃默认开启（用户明确要求）；模糊采样在高负载页面的代价由
    // 硬件加速纹理缓存兜底，如个别设备卡顿可手动关闭
    private val enableBlur = BoolPref("enableBlur", true)
    private val enableFloatingBottomBar = BoolPref("enableFloatingBottomBar", true)
    private val enableFloatingBottomBarBlur = BoolPref("enableFloatingBottomBarBlur", true)
    private val enableNavigationBadge = BoolPref("enableNavigationBadge", true)
    private val enablePredictiveBack = BoolPref("enablePredictiveBack", true)
    private val enableSwipeDismiss = BoolPref("enableSwipeDismiss", true)
    private val pagerInterceptionMode = IntPref("pagerInterceptionMode", 0) // 0=Native 原生嵌套滚动(子列表横滑优先, 修分类按钮被抢), 1=CrossAxisInterceptor 全屏拦截

    /** v5.1.0: 莫奈背景渐变总开关（各页渐变/顶栏着色/波过场取色；播放页独立渐变不受影响） */
    private val monetBg = BoolPref("monetBg", true)
    /** v5.1.0: 播放失败自动换源（默认开：首次进入自动跳活线直到能播；手动选的线路失败先询问；关=不干预） */
    private val autoSwitchSource = BoolPref("autoSwitchSource", true)
    /** v5.2.0: 线路名中文化（TX→腾讯/QY→爱奇艺，识别不出保留原名；默认开，设置可关） */
    private val sourceNames = BoolPref("sourceNames", true)
    /** v5.4.24: 线路拟合（切换线路时对齐当前观看集数，不跳回第 1 集；默认开） */
    private val lineAlign = BoolPref("lineAlign", true)
    /** v5.4.26: 竖屏播放画面距状态栏的额外下沉高度(dp)；默认 28 同旧版，0=贴状态栏，越大越靠屏幕中间 */
    private val videoTopOffset = IntPref("videoTopOffset", 28)
    /** v5.4.27: 跳过开头/结尾（默认关；开启后片头/片尾出现跳过按钮） */
    private val skipIntroOutro = BoolPref("skipIntroOutro", false)
    private val skipIntroSec = IntPref("skipIntroSec", 90)
    private val skipOutroSec = IntPref("skipOutroSec", 150)
    /** v5.4.29: 长按屏幕快进的倍速（默认 2x，可在设置 1.5x-4x 调节） */
    // v5.4.30: 默认 3x；换新 key 覆盖旧版默认 2x 的已存值
    private val longPressBoostSpeed = FloatPref("longPressBoostSpeedV2", 3.0f)
    /** v5.4.2: 全局震动反馈主开关（默认开；关 = 所有震感静音） */
    private val hapticsEnabled = BoolPref("hapticsEnabled", true)
    /** v5.4.9: 粒子特效总开关（播放条拖动粒子 + 进播放页过渡粒子，默认开） */
    private val particleFx = BoolPref("particleFx", true)

    /** v5.4.32: 单集下载线程上限（1-64） */
    private val singleDownloadThreads = IntPref("downloadSingleThreads", 16)
    /** v5.4.32: 批量下载所有任务共享的总线程上限（1-64，按并发任务数动态平分） */
    private val batchDownloadThreads = IntPref("downloadBatchThreads", 24)
    /** v5.4.32: 批量下载同时进行的任务数上限（1-6，且不超过总线程数） */
    private val batchDownloadTasks = IntPref("downloadBatchTasks", 2)
    /** v5.4.32: 单次批量下载最多勾选集数（1-100） */
    private val batchDownloadMax = IntPref("downloadBatchMax", 30)
    // API 线路(0主/1备1/2备2): 被墙自动轮转后记住活线, 冷启动直接用(v5.0.1)
    private val activeApiBase = IntPref("activeApiBase", 0)

    /** 选集布局：false=方格（默认） true=列表（一行一集） */
    private val epListLayout = BoolPref("epListLayout", false)
    private val monetFlowSpeed = IntPref("monetFlowSpeed", 1) // 详情莫奈背景飘动速度: 0低/1中/2高(默认中, 飘动常开)
    // ---- 声音 ----
    private val audioChannelMode = IntPref("audioChannelMode", 0) // 声道偏好: 0自动/1立体声/2单声道
    private val playerVolume = FloatPref("playerVolume", 1f) // 播放器音量 0.0-1.0
    private val audioMuted = BoolPref("audioMuted", false) // 静音
    // ---- 音效增强（v5.1.0, android.media.audiofx 挂音频会话；v5.3.0 参数化）----
    private val fxSurround = BoolPref("fxSurround", false) // 环绕声 Virtualizer
    private val fxBass = BoolPref("fxBass", false) // 低音增强 BassBoost
    private val fxLoudness = BoolPref("fxLoudness", false) // 响度增强 LoudnessEnhancer
    /** v5.3.0: 音效强度参数（0-1000 设备标度）与 EQ 段电平（dB×100，逗号分隔） */
    private val fxSurroundStrength = IntPref("fxSurroundStrength", 500)
    private val fxBassStrength = IntPref("fxBassStrength", 500)
    private val fxLoudnessGain = IntPref("fxLoudnessGain", 600) // 响度增益 mB(0.1dB)
    private val fxEqualizer = BoolPref("fxEqualizer", false) // 均衡器(默认关: 染色明显)
    private val eqBandLevels = StringPref("eqBandLevels", "") // 如 "-200,0,300,0,-100"
    /** v5.4.0: 当前 EQ 预设名（设备系统预设或「自定义」） */
    private val eqPreset = StringPref("eqPreset", "自定义")
    // v5.4.7: 键名 pageScale→uiScale + 默认 1.0→1.1（界面缩放默认调大一档）;
    // 换键保证老安装(可能存过旧默认 1.0)也吃到新默认
    private val pageScale = FloatPref("uiScale", 1.1f)
    private val selectedMainPage = IntPref("selectedMainPage", 0)

    // ---- Flow 暴露（ColorPaletteScreen / MainActivity collect）----
    val themeModeFlow: StateFlow<Int> get() = themeMode.flow
    val themeKeyColorFlow: StateFlow<Int> get() = themeKeyColor.flow
    val themePaletteStyleFlow: StateFlow<String> get() = themePaletteStyle.flow
    val themeColorSpecFlow: StateFlow<String> get() = themeColorSpec.flow
    val enableBlurFlow: StateFlow<Boolean> get() = enableBlur.flow
    val enableFloatingBottomBarFlow: StateFlow<Boolean> get() = enableFloatingBottomBar.flow
    val enableFloatingBottomBarBlurFlow: StateFlow<Boolean> get() = enableFloatingBottomBarBlur.flow
    val enableNavigationBadgeFlow: StateFlow<Boolean> get() = enableNavigationBadge.flow
    val enablePredictiveBackFlow: StateFlow<Boolean> get() = enablePredictiveBack.flow
    val enableSwipeDismissFlow: StateFlow<Boolean> get() = enableSwipeDismiss.flow
    val pagerInterceptionModeFlow: StateFlow<Int> get() = pagerInterceptionMode.flow
    val monetBgFlow: StateFlow<Boolean> get() = monetBg.flow
    val autoSwitchSourceFlow: StateFlow<Boolean> get() = autoSwitchSource.flow
    val sourceNamesFlow: StateFlow<Boolean> get() = sourceNames.flow
    val lineAlignFlow: StateFlow<Boolean> get() = lineAlign.flow
    val videoTopOffsetFlow: StateFlow<Int> get() = videoTopOffset.flow
    val skipIntroOutroFlow: StateFlow<Boolean> get() = skipIntroOutro.flow
    val skipIntroSecFlow: StateFlow<Int> get() = skipIntroSec.flow
    val skipOutroSecFlow: StateFlow<Int> get() = skipOutroSec.flow
    val longPressBoostSpeedFlow: StateFlow<Float> get() = longPressBoostSpeed.flow
    val hapticsEnabledFlow: StateFlow<Boolean> get() = hapticsEnabled.flow
    val particleFxFlow: StateFlow<Boolean> get() = particleFx.flow
    val downloadThreadsFlow: StateFlow<Int> get() = singleDownloadThreads.flow
    val singleDownloadThreadsFlow: StateFlow<Int> get() = singleDownloadThreads.flow
    val batchDownloadThreadsFlow: StateFlow<Int> get() = batchDownloadThreads.flow
    val batchDownloadTasksFlow: StateFlow<Int> get() = batchDownloadTasks.flow
    val batchDownloadMaxFlow: StateFlow<Int> get() = batchDownloadMax.flow
    val epListLayoutFlow: StateFlow<Boolean> get() = epListLayout.flow
    val monetFlowSpeedFlow: StateFlow<Int> get() = monetFlowSpeed.flow
    val audioChannelModeFlow: StateFlow<Int> get() = audioChannelMode.flow
    val playerVolumeFlow: StateFlow<Float> get() = playerVolume.flow
    val audioMutedFlow: StateFlow<Boolean> get() = audioMuted.flow
    val fxSurroundFlow: StateFlow<Boolean> get() = fxSurround.flow
    val fxBassFlow: StateFlow<Boolean> get() = fxBass.flow
    val fxLoudnessFlow: StateFlow<Boolean> get() = fxLoudness.flow
    val fxSurroundStrengthFlow: StateFlow<Int> get() = fxSurroundStrength.flow
    val fxBassStrengthFlow: StateFlow<Int> get() = fxBassStrength.flow
    val fxLoudnessGainFlow: StateFlow<Int> get() = fxLoudnessGain.flow
    val fxEqualizerFlow: StateFlow<Boolean> get() = fxEqualizer.flow
    val eqBandLevelsFlow: StateFlow<String> get() = eqBandLevels.flow
    val eqPresetFlow: StateFlow<String> get() = eqPreset.flow
    val pageScaleFlow: StateFlow<Float> get() = pageScale.flow
    val selectedMainPageFlow: StateFlow<Int> get() = selectedMainPage.flow

    // ---- 快照（冷启动同步读，首帧主题正确）----
    data class Snapshot(
        val themeMode: Int,
        val themeKeyColor: Int,
        val themePaletteStyle: String,
        val themeColorSpec: String,
        val enableBlur: Boolean,
        val enableFloatingBottomBar: Boolean,
        val enableFloatingBottomBarBlur: Boolean,
        val enableNavigationBadge: Boolean,
        val enablePredictiveBack: Boolean,
        val enableSwipeDismiss: Boolean,
        val pagerInterceptionMode: Int,
        val pageScale: Float,
        val selectedMainPage: Int,
    )

    fun loadAll() {
        themeMode.load()
        themeKeyColor.load()
        themePaletteStyle.load()
        themeColorSpec.load()
        enableBlur.load()
        enableFloatingBottomBar.load()
        enableFloatingBottomBarBlur.load()
        enableNavigationBadge.load()
        enablePredictiveBack.load()
        enableSwipeDismiss.load()
        pagerInterceptionMode.load()
        monetBg.load()
        autoSwitchSource.load()
        // v5.4.17 修复: 这批之前漏 load——冷启动永远读默认值, 开关关了重启
        // 也失效(用户实测"震动开关关了遮罩还震"的根因); 音效参数同理丢配置
        sourceNames.load()
        lineAlign.load()
        videoTopOffset.load()
        skipIntroOutro.load()
        skipIntroSec.load()
        skipOutroSec.load()
        longPressBoostSpeed.load()
        hapticsEnabled.load()
        particleFx.load()
        fxSurroundStrength.load()
        fxBassStrength.load()
        fxLoudnessGain.load()
        fxEqualizer.load()
        eqBandLevels.load()
        eqPreset.load()
        singleDownloadThreads.load()
        batchDownloadThreads.load()
        batchDownloadTasks.load()
        batchDownloadMax.load()
        activeApiBase.load()
        epListLayout.load()
        monetFlowSpeed.load()
        audioChannelMode.load()
        playerVolume.load()
        audioMuted.load()
        fxSurround.load()
        fxBass.load()
        fxLoudness.load()
        pageScale.load()
        selectedMainPage.load()
    }

    fun snapshot(): Snapshot = Snapshot(
        themeMode = themeMode.flow.value,
        themeKeyColor = themeKeyColor.flow.value,
        themePaletteStyle = themePaletteStyle.flow.value,
        themeColorSpec = themeColorSpec.flow.value,
        enableBlur = enableBlur.flow.value,
        enableFloatingBottomBar = enableFloatingBottomBar.flow.value,
        enableFloatingBottomBarBlur = enableFloatingBottomBarBlur.flow.value,
        enableNavigationBadge = enableNavigationBadge.flow.value,
        enablePredictiveBack = enablePredictiveBack.flow.value,
        enableSwipeDismiss = enableSwipeDismiss.flow.value,
        pagerInterceptionMode = pagerInterceptionMode.flow.value,
        pageScale = pageScale.flow.value,
        selectedMainPage = selectedMainPage.flow.value,
    )

    // ---- 写方法（ColorPaletteScreen scope.launch 内调用）----
    fun setThemeMode(v: Int) = themeMode.set(v)
    fun setThemeKeyColor(v: Int) = themeKeyColor.set(v)
    fun setThemePaletteStyle(v: String) = themePaletteStyle.set(v)
    fun setThemeColorSpec(v: String) = themeColorSpec.set(v)
    fun setEnableBlur(v: Boolean) = enableBlur.set(v)
    fun setEnableFloatingBottomBar(v: Boolean) = enableFloatingBottomBar.set(v)
    fun setEnableFloatingBottomBarBlur(v: Boolean) = enableFloatingBottomBarBlur.set(v)
    fun setEnablePredictiveBack(v: Boolean) = enablePredictiveBack.set(v)
    fun setEnableSwipeDismiss(v: Boolean) = enableSwipeDismiss.set(v)
    fun setPagerInterceptionMode(v: Int) = pagerInterceptionMode.set(v)
    fun setMonetBg(v: Boolean) = monetBg.set(v)
    fun setAutoSwitchSource(v: Boolean) = autoSwitchSource.set(v)
    fun setSourceNames(v: Boolean) = sourceNames.set(v)
    fun setLineAlign(v: Boolean) = lineAlign.set(v)
    fun setVideoTopOffset(v: Int) = videoTopOffset.set(v.coerceIn(0, 220))
    fun setSkipIntroOutro(v: Boolean) = skipIntroOutro.set(v)
    fun setSkipIntroSec(v: Int) = skipIntroSec.set(v.coerceIn(1, 300))
    fun setSkipOutroSec(v: Int) = skipOutroSec.set(v.coerceIn(1, 300))
    fun setLongPressBoostSpeed(v: Float) = longPressBoostSpeed.set(v.coerceIn(1.5f, 4f))
    fun setHapticsEnabled(v: Boolean) = hapticsEnabled.set(v)
    fun setParticleFx(v: Boolean) = particleFx.set(v)
    fun setDownloadThreads(v: Int) = singleDownloadThreads.set(v.coerceIn(1, 64))
    fun setSingleDownloadThreads(v: Int) = singleDownloadThreads.set(v.coerceIn(1, 64))
    fun setBatchDownloadThreads(v: Int) = batchDownloadThreads.set(v.coerceIn(1, 64))
    fun setBatchDownloadTasks(v: Int) = batchDownloadTasks.set(v.coerceIn(1, 6))
    fun setBatchDownloadMax(v: Int) = batchDownloadMax.set(v.coerceIn(1, 100))
    fun getActiveApiBase(): Int = activeApiBase.flow.value
    fun setActiveApiBase(v: Int) = activeApiBase.set(v)
    fun setMonetFlowSpeed(v: Int) = monetFlowSpeed.set(v.coerceIn(0, 2))
    fun setAudioChannelMode(v: Int) = audioChannelMode.set(v.coerceIn(0, 2))
    fun setPlayerVolume(v: Float) = playerVolume.set(v.coerceIn(0f, 1f))
    fun setAudioMuted(v: Boolean) = audioMuted.set(v)
    fun setFxSurround(v: Boolean) = fxSurround.set(v)
    fun setFxBass(v: Boolean) = fxBass.set(v)
    fun setFxLoudness(v: Boolean) = fxLoudness.set(v)
    fun setFxSurroundStrength(v: Int) = fxSurroundStrength.set(v.coerceIn(0, 1000))
    fun setFxBassStrength(v: Int) = fxBassStrength.set(v.coerceIn(0, 1000))
    fun setFxLoudnessGain(v: Int) = fxLoudnessGain.set(v.coerceIn(0, 3000))
    fun setFxEqualizer(v: Boolean) = fxEqualizer.set(v)
    fun setEqBandLevels(levels: List<Int>) =
        eqBandLevels.set(levels.joinToString(",") { it.coerceIn(-1500, 1500).toString() })
    fun setEqPreset(v: String) = eqPreset.set(v)
    fun setEpListLayout(v: Boolean) = epListLayout.set(v)
    fun setPageScale(v: Float) = pageScale.set(v)
    fun setSelectedMainPage(v: Int) = selectedMainPage.set(v)

    // ---- 搜索历史（v1 沿用，SharedPreferences "ztv"）----
    private fun historySp(context: Context) =
        context.getSharedPreferences("ztv", Context.MODE_PRIVATE)

    fun loadHistory(context: Context): List<String> {
        val raw = historySp(context).getString("search_history", "") ?: ""
        return raw.split('\n').filter { it.isNotBlank() }
    }

    fun saveHistory(context: Context, history: List<String>) {
        historySp(context).edit().putString("search_history", history.joinToString("\n")).apply()
    }
}
