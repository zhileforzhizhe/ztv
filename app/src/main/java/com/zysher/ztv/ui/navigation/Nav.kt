package com.zysher.ztv.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

/**
 * KernelSU Routes.kt + Navigator.kt 同款：类型安全导航键。
 * 每个目的地是一个 NavKey，@Serializable 使返回栈可持久化。
 */
@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Main : Route

    /** 设置 → 主题设置（KernelSU ColorPaletteScreen 同款） */
    @Serializable
    data object ColorPalette : Route

    /** 播放器（点开视频进入，vodId 由首页/分类/搜索/榜单传入）
     *  downloadMode=true 时为下载管理入口：复用同一个播放详情页，锁定下载源且不自动播放 */
    @Serializable
    data class Player(
        val vodId: Long,
        val downloadMode: Boolean = false,
        val lockedSourceIndex: Int = -1,
        val lockedSourceCode: String = "",
        val lockedSourceName: String = "",
        val downloadTitle: String = "",
    ) : Route

    /** 下载管理（设置页入口，按影视作品分组） */
    @Serializable
    data object Downloads : Route

    /** 下载设置（下载管理二级页：单集/批量线程、并发任务、单次上限） */
    @Serializable
    data object DownloadSettings : Route

    /** 下载详情（某部剧的下载剧集页） */
    @Serializable
    data class DownloadDetail(val vodId: Long, val title: String = "") : Route

    /** 播放历史（设置页入口，断点续播入口） */
    @Serializable
    data object History : Route

    /** 声音设置（设置页入口，声道偏好/播放器音量/静音） */
    @Serializable
    data object Audio : Route

    /** 应用信息（设置页「当前版本/包名」点入，扭曲波过渡进/出，v5.0.3） */
    @Serializable
    data object About : Route

    /** 搜索历史管理（搜索页/设置页入口：单条删除 + 全部清空，v5.0.3） */
    @Serializable
    data object SearchHistory : Route

    /** 播放器设置（设置 → 播放 → 播放器设置：视频高度/长按快进/跳过片头片尾/粒子特效，v5.4.30） */
    @Serializable
    data object PlayerSettings : Route

    /** 跳过片头片尾（播放器设置二级页：开关/预设/自定义时长，v5.4.30） */
    @Serializable
    data object SkipIntroOutro : Route

    /** 关于线路（v5.4.35：线路选择/自动切换线路/线路拟合 统一收纳的二级页） */
    @Serializable
    data object LineSettings : Route
}

/**
 * KernelSU Navigator 同款：持有 miuix-nav 返回栈的简单导航器。
 * 支持 push / pop / current / backStackSize。
 */
class Navigator(
    val backStack: NavBackStack,
) {
    /**
     * 幂等入栈：重复 push 同一个键会被运行时拒绝（contentKey 重复），跳过已存在的键。
     */
    fun push(key: NavKey) {
        if (key !in backStack) {
            backStack.add(key)
        }
    }

    fun pop(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.size - 1)
        return true
    }

    fun current(): NavKey? = backStack.lastOrNull()

    fun backStackSize(): Int = backStack.size
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("LocalNavigator not provided") }

@Composable
fun rememberNavigator(initial: Route): Navigator {
    val backStack = rememberNavBackStack<Route>(initial)
    return remember { Navigator(backStack) }
}
