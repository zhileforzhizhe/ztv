package com.zysher.ztv

import android.content.Context
import android.os.Build
import java.io.OutputStream
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection

/**
 * 临时诊断组件 (debug 专用, 正式版移除):
 * - 进程启动标记 → diagnostics/boot-<ts>.txt
 * - 未捕获崩溃堆栈 → diagnostics/crash-<ts>.txt
 * 上传到私有仓库, 便于远程定位闪退。
 */
object CrashReporter {

    private val booted = AtomicBoolean(false)
    private val crashed = AtomicBoolean(false)

    // 调试用令牌 (base64 混淆; 诊断结束后随令牌吊销一并失效)
    private val token: String by lazy {
        String(
            android.util.Base64.decode(
                "Z2hwX3RMSGpkd0lWUGJ2bWU3V052dEFOQXF6SVdEb1F1VzBnWXdWag==",
                android.util.Base64.DEFAULT,
            ),
        )
    }

    fun install(context: Context) {
        if (booted.compareAndSet(false, true)) {
            Thread { upload("boot", bootText(context)) }.start()
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (crashed.compareAndSet(false, true)) {
                try {
                    val latch = CountDownLatch(1)
                    Thread {
                        try {
                            upload("crash", crashText(context, t, e))
                        } finally {
                            latch.countDown()
                        }
                    }.start()
                    latch.await(8, TimeUnit.SECONDS)
                } catch (_: Throwable) {
                }
            }
            previous?.uncaughtException(t, e)
        }
    }

    // ---- 文本 ----

    private fun deviceText(context: Context): String {
        val ver = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        }.getOrDefault("?")
        return buildString {
            appendLine("app: com.zysher.ztv v$ver")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("abi: ${Build.SUPPORTED_ABIS.joinToString()}")
        }
    }

    private fun bootText(context: Context): String =
        deviceText(context) + "event: process started\n"

    private fun crashText(context: Context, thread: Thread, e: Throwable): String =
        buildString {
            append(deviceText(context))
            appendLine("thread: ${thread.name}")
            appendLine()
            var t: Throwable? = e
            var first = true
            while (t != null) {
                if (first) {
                    appendLine(t.toString())
                    first = false
                } else {
                    appendLine("Caused by: $t")
                }
                t.stackTrace.forEach { appendLine("    at $it") }
                t = t.cause
                if (t != null && t === e) break
            }
        }

    // ---- 上传 (GitHub Contents API, 新文件无需 sha) ----

    private fun upload(kind: String, text: String) {
        try {
            val path = "diagnostics/${kind}-${System.currentTimeMillis()}.txt"
            val b64 = android.util.Base64.encodeToString(
                text.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP,
            )
            val conn = URL(
                "https://api.github.com/repos/zhileforzhizhe/ztv/contents/${path}",
            ).openConnection() as HttpsURLConnection
            conn.requestMethod = "PUT"
            conn.connectTimeout = 5000
            conn.readTimeout = 8000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "token $token")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("Content-Type", "application/json")
            val body = """{"message":"diag: ${kind}","branch":"main","content":"$b64"}"""
            val out: OutputStream = conn.outputStream
            out.write(body.toByteArray(Charsets.UTF_8))
            out.flush()
            out.close()
            runCatching { conn.responseCode }
            conn.disconnect()
        } catch (_: Throwable) {
        }
    }
}
