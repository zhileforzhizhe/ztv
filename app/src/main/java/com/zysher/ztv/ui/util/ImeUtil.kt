package com.zysher.ztv.ui.util

import android.app.Activity
import android.content.Context
import android.view.inputmethod.InputMethodManager

/**
 * 输入法工具（v5.0.3）。
 *
 * 修「后台切回播放页/主页偶发弹输入法」：搜索框在 HorizontalPager 里
 * 常驻组合（预组合 5 页），焦点不会被释放；Activity 退后台再回前台时
 * 窗口复焦，系统会为「仍聚焦的输入框」自动恢复软键盘——即使当前页面
 * 根本没有输入框。修法：ON_STOP（退后台）时收起输入法 + 主 pager 离开
 * 搜索页时收起，播放页进入时再兜底收一次。
 */
object ImeUtil {
    fun hide(context: Context) {
        runCatching {
            val activity = context as? Activity ?: return
            val imm = activity
                .getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                ?: return
            imm.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
            // v5.1.0: 关键——顺手清掉焦点。只收键盘不清焦点的话，窗口复焦时
            // 系统会为「仍聚焦的输入框」自动恢复软键盘（后台切回播放页弹输入
            // 法的根因）。清焦点后恢复前台不再弹。
            activity.window.currentFocus?.clearFocus()
        }
    }
}
