package com.zysher.ztv.ui.util

import android.content.pm.ApplicationInfo
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * KernelSU KernelSUApplication.setEnableOnBackInvokedCallback 同款：
 * 运行时切换预测性返回手势（Android 13+ 隐藏 API，需豁免）。
 */
fun setEnableOnBackInvokedCallback(appInfo: ApplicationInfo, enable: Boolean) {
    runCatching {
        HiddenApiBypass.addHiddenApiExemptions("Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback")
        val applicationInfoClass = ApplicationInfo::class.java
        val method = applicationInfoClass.getDeclaredMethod("setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType)
        method.isAccessible = true
        method.invoke(appInfo, enable)
    }
}
