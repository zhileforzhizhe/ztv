package com.zysher.ztv

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.OutputStream
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.HttpsURLConnection

/**
 * 临时诊断组件 (debug 专用, 正式版移除):
 * - 进程启动标记 → diagnostics/boot-<ts>.txt
 * - 首帧渲染就绪 → diagnostics/ui-ready-<ts>.txt
 * - 未捕获崩溃堆栈 → diagnostics/crash-<ts>.txt
 * - 主线程卡死看门狗 (>5s, ANR/渲染卡死) → diagnostics/anr-<ts>.txt
 * 上传到私有仓库, 便于远程定位闪退。
 */
object CrashReporter {

    private val booted = AtomicBoolean(false)
    private val uiReady = AtomicBoolean(false)
    private val crashed = AtomicBoolean(false)
    private val anrReported = AtomicBoolean(false)
    private val lastBeat = AtomicLong(0)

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
        appContext = context.applicationContext
        if (booted.compareAndSet(false, true)) {
            Thread { upload("boot", bootText()) }.start()
        }
        startWatchdog()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (crashed.compareAndSet(false, true)) {
                try {
                    val latch = CountDownLatch(1)
                    Thread {
                        try {
                            upload("crash", crashText(t, e))
                        } finally {
                            latch.countDown()
                        }
                    }.start()
                    latch.await(12, TimeUnit.SECONDS)
                } catch (_: Throwable) {
                }
            }
            previous?.uncaughtException(t, e)
        }
    }

    /** 首帧渲染完成后调用: 区分「组合阶段卡死」与「渲染后卡死/原生崩溃」 */
    fun markUiReady() {
        if (uiReady.compareAndSet(false, true)) {
            Thread { upload("ui-ready", deviceText() + "event: first frame drawn\n") }.start()
        }
    }

    // ---- ANR 看门狗 ----

    private fun startWatchdog() {
        lastBeat.set(System.currentTimeMillis())
        val main = Handler(Looper.getMainLooper())
        val heartbeat = object : Runnable {
            override fun run() {
                lastBeat.set(System.currentTimeMillis())
                main.postDelayed(this, 500)
            }
        }
        main.post(heartbeat)
        Thread {
            while (true) {
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                val stall = System.currentTimeMillis() - lastBeat.get()
                if (stall > 5000 && anrReported.compareAndSet(false, true)) {
                    val stack = Looper.getMainLooper().thread.stackTrace
                    upload("anr", anrText(stall, stack))
                }
            }
        }.start()
    }

    private fun anrText(stallMs: Long, stack: Array<StackTraceElement>): String =
        deviceText() + "event: UI thread blocked ${stallMs}ms (possible ANR / renderer stall)\n\n" +
            stack.joinToString("\n") { "    at $it" } + "\n"

    // ---- 文本 ----

    @Volatile
    private var appContext: Context? = null

    private fun deviceText(): String {
        val ver = runCatching {
            appContext?.let {
                it.packageManager.getPackageInfo(it.packageName, 0).versionName ?: "?"
            } ?: "?"
        }.getOrDefault("?")
        return buildString {
            appendLine("app: com.zysher.ztv v$ver")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("abi: ${Build.SUPPORTED_ABIS.joinToString()}")
        }
    }

    private fun bootText(): String =
        deviceText() + "event: process started\n"

    private fun crashText(thread: Thread, e: Throwable): String =
        buildString {
            append(deviceText())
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

    // ---- 上传 (GitHub Contents API, 新文件无需 sha; 带 2 次重试) ----

    private fun upload(kind: String, text: String) {
        val path = "diagnostics/${kind}-${System.currentTimeMillis()}.txt"
        val b64 = android.util.Base64.encodeToString(
            text.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP,
        )
        val body = """{"message":"diag: ${kind}","branch":"main","content":"$b64"}"""
        repeat(3) { attempt ->
            try {
                val conn = URL(
                    "https://api.github.com/repos/zhileforzhizhe/ztv/contents/${path}",
                ).openConnection() as HttpsURLConnection
                conn.requestMethod = "PUT"
                conn.connectTimeout = 4000
                conn.readTimeout = 6000
                conn.doOutput = true
                conn.setRequestProperty("Authorization", "token $token")
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("Content-Type", "application/json")
                val out: OutputStream = conn.outputStream
                out.write(body.toByteArray(Charsets.UTF_8))
                out.flush()
                out.close()
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) return
            } catch (_: Throwable) {
            }
            if (attempt < 2) runCatching { Thread.sleep(400) }
        }
    }
}
