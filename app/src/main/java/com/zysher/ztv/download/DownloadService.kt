package com.zysher.ztv.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import android.provider.MediaStore
import androidx.core.net.toUri
import com.zysher.ztv.MainActivity
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 下载前台服务：串行消费 [DownloadStore] 队列。
 * - m3u8: 主清单→选最高带宽变体→逐段下载（支持 AES-128 解密）→合并为单 .ts
 * - 直链文件（mp4 等）: 流式下载
 * - 输出到公共 Downloads/ZTV/（MediaStore，API 29+ 免权限）
 * - 前台通知实时进度 + PARTIAL_WAKE_LOCK 保证后台活跃
 */
class DownloadService : Service() {

    companion object {
        private const val CHANNEL_ID = "ztv_downloads"
        private const val NOTIF_ID = 1001
        private const val SEGMENT_RETRY = 2

        /** 字节数 → MB 计量（≥1GB 用 GB），通知栏不显示 B/KB 小单位 */
        fun fmtMb(b: Long): String = when {
            b >= 1L shl 30 -> String.format("%.2f GB", b / 1073741824.0)
            else -> String.format("%.1f MB", b / 1048576.0)
        }

        @Volatile
        private var running = false

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun fetchText(url: String, headers: Map<String, String>): String =
            String(fetch(url, headers), Charsets.UTF_8)

        /** 通用 GET（重定向跟随），返回全量字节 */
        fun fetch(url: String, headers: Map<String, String>): ByteArray {
            val conn = open(url, headers)
            try {
                return conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }

        private fun open(url: String, headers: Map<String, String>): HttpURLConnection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
    }

    private lateinit var nm: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID, "视频下载", NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "视频下载进度通知"
                    setShowBadge(false)
                }
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat(buildProgressNotification("准备下载…", null, 0, 0))
        synchronized(this) {
            if (!running) {
                running = true
                Thread { workerLoop() }.start()
            }
        }
        return START_NOT_STICKY
    }

    // ---------- 工作循环 ----------

    private fun workerLoop() {
        acquireWake()
        try {
            while (true) {
                val rec = DownloadStore.pollNext()
                if (rec == null) {
                    // 竞态缓冲：enqueue+start() 与本循环退出、stopSelf 撞车时，
                    // 新任务可能在 pollNext 空手后一瞬入队。等 300ms 再确认一次，
                    // 仍无任务才真正收工（漏网任务由用户下次下载操作重新拉起服务兜底）。
                    Thread.sleep(300)
                    if (DownloadStore.pollNext() == null) break
                    continue
                }
                // 标记 RUNNING（FAILED 的重试也归位 RUNNING）
                DownloadStore.update(rec.id) { it.copy(status = DownloadStore.Status.RUNNING, error = null) }
                notifyProgress(rec)
                try {
                    val uri = downloadRecord(rec)
                    DownloadStore.update(rec.id) {
                        it.copy(status = DownloadStore.Status.DONE, localUri = uri, done = it.total)
                    }
                    notifyDone(rec.title + rec.sub, uri)
                } catch (e: Exception) {
                    DownloadStore.update(rec.id) {
                        it.copy(status = DownloadStore.Status.FAILED, error = e.message ?: "下载失败")
                    }
                    notifyFailed(rec.title + rec.sub, e.message ?: "")
                }
            }
        } finally {
            releaseWake()
            running = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun acquireWake() {
        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ztv:download").apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
            }
        }
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    /** 记录是否仍处于 RUNNING（用户删除/取消时中止） */
    private fun isCancelled(id: String): Boolean {
        val cur = DownloadStore.records.value.find { it.id == id } ?: return true
        return cur.status != DownloadStore.Status.RUNNING
    }

    // ---------- 下载核心 ----------

    private fun downloadRecord(rec: DownloadStore.Record): String {
        // URL 判断不可靠（带 query）：显式 .m3u8 或 Content-Type 兜底嗅探
        if (rec.url.substringBefore('#').substringBefore('?')
                .contains(".m3u8", ignoreCase = true)
        ) {
            return downloadHls(rec)
        }
        // 直链：先开连接嗅探 Content-Type，实为 m3u8 则转 HLS（防伪装/无后缀）
        val conn = open(rec.url, rec.headers)
        val mime = conn.contentType ?: ""
        return if (mime.contains("mpegurl", ignoreCase = true)) {
            conn.disconnect()
            downloadHls(rec)
        } else {
            downloadDirect(rec, conn)
        }
    }

    /** HLS: 主清单 → 最高带宽变体 → 逐段下载（AES-128 解密）→ 合并 .ts */
    private fun downloadHls(rec: DownloadStore.Record): String {
        var playlistUrl = rec.url
        var text = fetchText(playlistUrl, rec.headers)

        // 主清单: 选最高带宽变体
        if (text.contains("#EXT-X-STREAM-INF")) {
            val variant = parseMasterPlaylist(text)
                ?: throw IOException("播放列表解析失败")
            playlistUrl = resolveUrl(playlistUrl, variant)
            text = fetchText(playlistUrl, rec.headers)
        }

        val segs = parseMediaPlaylist(text, playlistUrl)
        if (segs.segments.isEmpty()) throw IOException("无媒体分片")

        val ext = if (segs.fmp4) ".mp4" else ".ts"
        val (uri, out) = createOutput(sanitize(rec.title + "_" + rec.sub), ext, if (segs.fmp4) "video/mp4" else "video/mp2t")
        try {
            // 初始化段（fMP4）
            if (segs.initUrl != null) {
                val init = segs.initUrl!!
                val bytes = fetchWithRetry(init, rec.headers)
                out.write(segs.initKey?.let { decrypt(bytes, it, rec.headers) } ?: bytes)
                out.flush()
            }

            val list = segs.segments
            val threads = com.zysher.ztv.ZtvPrefs.downloadThreadsFlow.value.coerceIn(1, 64)
            if (threads <= 1) {
                // 单线程：串行逐段
                for ((i, seg) in list.withIndex()) {
                    if (isCancelled(rec.id)) throw IOException("已取消")
                    val bytes = fetchWithRetry(seg.url, rec.headers)
                    val plain = seg.key?.let { decrypt(bytes, it, rec.headers) } ?: bytes
                    out.write(plain)
                    out.flush()
                    DownloadStore.update(rec.id) { it.copy(total = list.size.toLong(), done = (i + 1).toLong()) }
                    DownloadStore.records.value.find { it.id == rec.id }?.let { notifyProgress(it) }
                }
            } else {
                // 多线程：按线程数分批并发抓取分片，按序解密落盘
                // （解密与写盘固定在服务线程上，keyCache 无并发问题；分片顺序由批次保证）
                val pool = java.util.concurrent.Executors.newFixedThreadPool(threads)
                try {
                    var i = 0
                    while (i < list.size) {
                        if (isCancelled(rec.id)) throw IOException("已取消")
                        val batch = list.subList(i, minOf(i + threads, list.size))
                        val futures = batch.map { seg ->
                            pool.submit<ByteArray> { fetchWithRetry(seg.url, rec.headers) }
                        }
                        for ((bi, f) in futures.withIndex()) {
                            val bytes = try {
                                f.get()
                            } catch (e: java.util.concurrent.ExecutionException) {
                                throw (e.cause as? Exception) ?: e
                            }
                            val seg = batch[bi]
                            val plain = seg.key?.let { decrypt(bytes, it, rec.headers) } ?: bytes
                            out.write(plain)
                            out.flush()
                            val doneN = i + bi + 1
                            DownloadStore.update(rec.id) { it.copy(total = list.size.toLong(), done = doneN.toLong()) }
                        }
                        DownloadStore.records.value.find { it.id == rec.id }?.let { notifyProgress(it) }
                        i += batch.size
                    }
                } finally {
                    pool.shutdown()
                }
            }
            finishPending(uri)
            return uri.toString()
        } catch (e: Exception) {
            runCatching { out.close() }
            runCatching { contentResolver.delete(uri, null, null) }
            throw e
        } finally {
            runCatching { out.close() }
        }
    }

    /** 直链文件流式下载（连接已在 downloadRecord 打开并嗅探过类型） */
    private fun downloadDirect(rec: DownloadStore.Record, conn: HttpURLConnection): String {
        val total = conn.contentLength.toLong().coerceAtLeast(0L)
        val mime = conn.contentType?.substringBefore(';')?.trim().takeIf { !it.isNullOrBlank() }
        val name = sanitize(rec.title + "_" + rec.sub)
        val ext = guessExt(rec.url, mime)
        val (uri, out) = createOutput(name, ext, mime ?: "video/mp4")
        try {
            conn.inputStream.use { input ->
                copyWithProgress(input, out, total, rec)
            }
            finishPending(uri)
            return uri.toString()
        } catch (e: Exception) {
            runCatching { out.close() }
            runCatching { contentResolver.delete(uri, null, null) }
            throw e
        } finally {
            conn.disconnect()
            runCatching { out.close() }
        }
    }

    private fun copyWithProgress(input: InputStream, out: OutputStream, total: Long, rec: DownloadStore.Record) {
        val buf = ByteArray(64 * 1024)
        var done = 0L
        var lastNotify = 0L
        while (true) {
            if (isCancelled(rec.id)) throw IOException("已取消")
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            done += n
            DownloadStore.update(rec.id) { it.copy(total = total, done = done) }
            if (System.currentTimeMillis() - lastNotify > 500) {
                lastNotify = System.currentTimeMillis()
                notifyProgress(DownloadStore.records.value.find { it.id == rec.id } ?: return)
            }
        }
        out.flush()
    }

    // ---------- m3u8 解析 ----------

    /** AES-128 密钥描述 */
    data class AesKey(val keyUrl: String, val ivHex: String?)

    data class Segment(val url: String, val key: AesKey?)

    data class Playlist(
        val segments: List<Segment>,
        val initUrl: String?,
        val initKey: AesKey?,
        val fmp4: Boolean,
    )

    /** 主清单 → 变体 URL 列表（带宽降序），返回最高带宽 */
    private fun parseMasterPlaylist(text: String): String? {
        var bestBw = -1L
        var bestUrl: String? = null
        val lines = text.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                var j = i + 1
                while (j < lines.size && (lines[j].isBlank() || lines[j].startsWith("#"))) j++
                if (j < lines.size) {
                    val u = lines[j].trim()
                    if (bw >= bestBw) {
                        bestBw = bw
                        bestUrl = u
                    }
                    i = j
                }
            }
            i++
        }
        return bestUrl
    }

    private fun parseMediaPlaylist(text: String, playlistUrl: String): Playlist {
        val lines = text.lines()
        val segments = mutableListOf<Segment>()
        var initUrl: String? = null
        var initKey: AesKey? = null
        var curKey: AesKey? = null
        var mediaSeq = 0L
        var fmp4 = false

        Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { mediaSeq = it }

        for (raw in lines) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-KEY") -> {
                    val method = Regex("METHOD=([A-Za-z0-9-]+)").find(line)?.groupValues?.get(1)
                    if (method == "AES-128") {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                        val iv = Regex("IV=0[xX]([0-9a-fA-F]+)").find(line)?.groupValues?.get(1)
                        if (uri != null) {
                            curKey = AesKey(resolveUrl(playlistUrl, uri), iv)
                        }
                    } else {
                        curKey = null // NONE / 其他
                    }
                }

                line.startsWith("#EXT-X-MAP") -> {
                    fmp4 = true
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    if (uri != null) {
                        initUrl = resolveUrl(playlistUrl, uri)
                        initKey = curKey
                    }
                }

                line.startsWith("#") || line.isEmpty() -> {}

                else -> {
                    var key = curKey
                    // 无显式 IV: 按媒体序号生成
                    if (key != null && key.ivHex == null) {
                        key = key.copy(ivHex = "%032x".format(mediaSeq + segments.size))
                    }
                    segments.add(Segment(resolveUrl(playlistUrl, line), key))
                }
            }
        }
        return Playlist(segments, initUrl, initKey, fmp4)
    }

    /** AES-128-CBC 解密（NoPadding，分片按 16 字节块）；key 请求带上源站 headers（防盗链） */
    private fun decrypt(data: ByteArray, key: AesKey, headers: Map<String, String>): ByteArray {
        val keyBytes = keyCache.getOrPut(key.keyUrl) {
            fetch(key.keyUrl, headers)
        }
        val ivBytes = ByteArray(16)
        val hex = (key.ivHex ?: "").padStart(32, '0').take(32)
        for (i in 0 until 16) {
            ivBytes[i] = ((Character.digit(hex[i * 2], 16) shl 4) or Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
        return cipher.doFinal(data)
    }

    private val keyCache = mutableMapOf<String, ByteArray>()

    private fun fetchWithRetry(url: String, headers: Map<String, String>): ByteArray {
        var last: Exception? = null
        repeat(SEGMENT_RETRY + 1) {
            try {
                return fetch(url, headers)
            } catch (e: Exception) {
                last = e
                Thread.sleep(800)
            }
        }
        throw last ?: IOException("下载失败: $url")
    }

    private fun resolveUrl(base: String, ref: String): String {
        if (ref.startsWith("http://") || ref.startsWith("https://")) return ref
        val b = base.toUri()
        return if (ref.startsWith("//")) {
            (b.scheme ?: "http") + ":" + ref
        } else if (ref.startsWith("/")) {
            b.scheme + "://" + b.host + (if (b.port > 0) ":" + b.port else "") + ref
        } else {
            val dir = base.substringBeforeLast('/')
            "$dir/$ref"
        }
    }

    // ---------- MediaStore 输出 ----------

    private fun createOutput(name: String, ext: String, mime: String): Pair<Uri, OutputStream> {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name$ext")
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ZTV")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("创建下载文件失败")
        val out = contentResolver.openOutputStream(uri, "w")
            ?: throw IOException("打开下载文件失败")
        return uri to out
    }

    private fun finishPending(uri: Uri) {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            contentResolver.update(uri, values, null, null)
        }
    }

    private fun guessExt(url: String, mime: String?): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase()
        if (ext.length in 2..4 && ext.all { it.isLetterOrDigit() }) return ".$ext"
        return when {
            mime?.contains("mp4") == true -> ".mp4"
            mime?.contains("mp2t") == true -> ".ts"
            mime?.contains("mpegurl") == true -> ".m3u8"
            else -> ".mp4"
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(80).ifBlank { "video" }

    // ---------- 通知 ----------

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java),
        if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0,
    )

    private fun baseBuilder(): Notification.Builder =
        if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
        else Notification.Builder(this)

    private fun buildProgressNotification(title: String, sub: String?, done: Long, total: Long): Notification {
        val b = baseBuilder()
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentIntent(contentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        sub?.let { b.setContentText(it) }
        if (total > 0) {
            b.setProgress(100, ((done * 100) / total).toInt().coerceIn(0, 100), false)
            b.setContentText("${fmtMb(done)} / ${fmtMb(total)} · ${done * 100 / total}%")
        } else {
            b.setProgress(0, 0, true)
        }
        return b.build()
    }

    private fun notifyProgress(rec: DownloadStore.Record) {
        nm.notify(
            NOTIF_ID,
            buildProgressNotification(
                "正在下载 · ${rec.title}${rec.sub}",
                null, rec.done, rec.total,
            ),
        )
    }

    private fun notifyDone(title: String, uriStr: String) {
        val uri = uriStr.toUri()
        val viewIntent = PendingIntent.getActivity(
            this, 1,
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0,
        )
        val n = baseBuilder()
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("下载完成 · $title")
            .setContentText("点击播放")
            .setContentIntent(viewIntent)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt() + 2000, n)
    }

    private fun notifyFailed(title: String, msg: String) {
        val n = baseBuilder()
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("下载失败 · $title")
            .setContentText(msg.take(60))
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt() + 3000, n)
    }
}
