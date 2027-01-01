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
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.net.toUri
import com.zysher.ztv.MainActivity
import com.zysher.ztv.ZtvPrefs
import com.zysher.ztv.data.Episode
import com.zysher.ztv.data.PlaySource
import com.zysher.ztv.data.Repository
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.ArrayDeque
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 下载前台服务（v5.4.32 大改版）：
 * - 调度器：单集下载同时 1 个任务；批量下载最多 N 个任务并发，线程预算按活跃任务数动态平分
 * - 断点续传：
 *   · 直链 mp4：临时文件 + HTTP Range 从断点续下
 *   · HLS：临时 .part 文件 + 已完成分片数持久化，重启/失败重试跳过已落盘分片
 * - 解析：需要 parseApi 的短链在服务内用 Repository.resolvePlay 解析
 * - 输出：完成后复制到公共 Downloads/ZTV（MediaStore，API 29+ 免权限）并清理临时文件
 */
class DownloadService : Service() {

    companion object {
        private const val CHANNEL_ID = "ztv_downloads"
        private const val NOTIF_ID = 1001
        private const val SEGMENT_RETRY = 2
        private const val DIRECT_RETRY = 2
        private const val MIN_FREE_BYTES = 64L * 1024 * 1024
        /** 同时进行的单集下载任务上限（线程仍由单集线程总预算动态平分） */
        private const val SINGLE_TASK_LIMIT = 6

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
            val conn = open(url, headers, null)
            try {
                val code = conn.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                return conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }

        private fun open(
            url: String,
            headers: Map<String, String>,
            rangeStart: Long?,
            rangeLength: Long? = null,
        ): HttpURLConnection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 25000
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (rangeStart != null && rangeStart > 0) {
                    val range = if (rangeLength != null && rangeLength > 0) {
                        "bytes=$rangeStart-${rangeStart + rangeLength - 1}"
                    } else {
                        "bytes=$rangeStart-"
                    }
                    setRequestProperty("Range", range)
                    setRequestProperty("Accept-Encoding", "identity")
                } else if (rangeStart != null && rangeLength != null && rangeLength > 0) {
                    // 0 起点 + 有限长度（EXT-X-BYTERANGE 常见从 0 开始的单一资源分片）
                    setRequestProperty("Range", "bytes=0-${rangeLength - 1}")
                    setRequestProperty("Accept-Encoding", "identity")
                }
            }
    }

    @Volatile
    private var latestStartId = 0

    private lateinit var nm: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private val fetchPool = Executors.newCachedThreadPool()
    private val schedulerLock = Any()
    private val permitLock = Object()
    private var batchInFlight = 0
    private var singleInFlight = 0

    /** 分片线程配额：单集任务共享「单集下载线程数」，批量任务共享「批量下载总线程数」。
     *  在途分片总数永不超过当前设置预算，任务多时自动少分、任务少时自动多分。 */
    private fun acquirePermit(id: String, batch: Boolean) {
        while (true) {
            if (isCancelled(id)) throw IOException("已取消")
            val ok: Boolean = synchronized(permitLock) {
                val budget = (if (batch) {
                    ZtvPrefs.batchDownloadThreadsFlow
                } else {
                    ZtvPrefs.singleDownloadThreadsFlow
                }).value.coerceIn(1, 64)
                if (batch) {
                    if (batchInFlight < budget) {
                        batchInFlight++
                        true
                    } else false
                } else {
                    if (singleInFlight < budget) {
                        singleInFlight++
                        true
                    } else false
                }
            }
            if (ok) return
            Thread.sleep(32)
        }
    }

    private fun releasePermit(batch: Boolean) {
        synchronized(permitLock) {
            if (batch) {
                if (batchInFlight > 0) batchInFlight--
            } else {
                if (singleInFlight > 0) singleInFlight--
            }
            permitLock.notifyAll()
        }
    }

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
        latestStartId = startId
        startForegroundCompat(buildProgressNotification("准备下载…", 0, 0))
        synchronized(schedulerLock) {
            if (!running) {
                running = true
                Thread { schedulerLoop() }.start()
            }
        }
        return START_NOT_STICKY
    }

    // ---------- 调度器 ----------

    private fun schedulerLoop() {
        acquireWake()
        try {
            while (true) {
                val snapshot = DownloadStore.records.value
                val toStart = ArrayList<DownloadStore.Record>()
                // 单集下载：允许多个单集任务同时进行（最多 SINGLE_TASK_LIMIT 个），
                // 它们共享「单集下载线程数」预算并按活跃任务数动态平分；
                // 旧版同时只跑 1 个单集任务，导致第二个单集任务永远排队的假死感。
                val singleBudget = ZtvPrefs.singleDownloadThreadsFlow.value.coerceIn(1, 64)
                val singleLimit = minOf(SINGLE_TASK_LIMIT, singleBudget)
                val runningSingle = snapshot.count {
                    it.status == DownloadStore.Status.RUNNING && !it.batch
                }
                var singleSlots = singleLimit - runningSingle
                while (singleSlots > 0) {
                    val next = DownloadStore.claimNext(batch = false) ?: break
                    toStart += next
                    singleSlots--
                }
                // 批量下载：活跃任务数不超过 min(批量任务数上限, 批量总线程数)
                val budget = ZtvPrefs.batchDownloadThreadsFlow.value.coerceIn(1, 64)
                val taskLimit = minOf(
                    ZtvPrefs.batchDownloadTasksFlow.value.coerceIn(1, 6),
                    budget,
                )
                val runningBatch = snapshot.count {
                    it.status == DownloadStore.Status.RUNNING && it.batch
                }
                var slots = taskLimit - runningBatch
                while (slots > 0) {
                    val next = DownloadStore.claimNext(batch = true) ?: break
                    toStart += next
                    slots--
                }
                // 先把本轮要启动的任务全部标记 RUNNING，再发线程：
                // 这样每个任务计算活跃数时已包含彼此，动态平分线程不会超总预算
                toStart.forEach { launchTask(it) }

                val now = DownloadStore.records.value
                if (now.none {
                        it.status == DownloadStore.Status.QUEUED ||
                            it.status == DownloadStore.Status.RUNNING
                    }
                ) {
                    // 竞态缓冲：enqueue+start 与退出撞车。
                    // v5.4.36: 「确认无任务 → running=false → stopSelf」必须在同一把
                    // schedulerLock 内完成，否则新任务在检查与置 false 之间入队时，
                    // onStartCommand 看到 running=true 不启动而旧调度器已退出 → 任务卡排队。
                    Thread.sleep(300)
                    var exitStartId = -1
                    synchronized(schedulerLock) {
                        val stillIdle = DownloadStore.records.value.none {
                            it.status == DownloadStore.Status.QUEUED ||
                                it.status == DownloadStore.Status.RUNNING
                        }
                        if (stillIdle) {
                            exitStartId = latestStartId
                            running = false
                        }
                    }
                    if (exitStartId >= 0) {
                        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                        // 若退出瞬间又有新 start 命令到达，stopSelfResult 返回 false 不停止服务
                        stopSelfResult(exitStartId)
                        break
                    }
                    continue
                }
                Thread.sleep(200)
            }
        } finally {
            // 注意：资源释放放到 onDestroy；调度器退出瞬间可能已有新 start 命令复用本 Service
        }
    }

    override fun onDestroy() {
        runCatching { fetchPool.shutdownNow() }
        runCatching { releaseWake() }
        synchronized(schedulerLock) { running = false }
        super.onDestroy()
    }

    /** 当前任务可用分片窗口：单集/批量各自按「线程总预算 / 同类型活跃任务数」动态平分 */
    private fun segmentThreads(rec: DownloadStore.Record): Int {
        val budget = (if (rec.batch) {
            ZtvPrefs.batchDownloadThreadsFlow
        } else {
            ZtvPrefs.singleDownloadThreadsFlow
        }).value.coerceIn(1, 64)
        val active = DownloadStore.records.value.count {
            it.status == DownloadStore.Status.RUNNING && it.batch == rec.batch
        }.coerceAtLeast(1)
        return (budget / active).coerceAtLeast(1)
    }

    private fun launchTask(rec: DownloadStore.Record) {
        Thread {
            DownloadStore.find(rec.id)?.let { notifyProgress(it) }
            try {
                // v5.4.39: 首次瞬时失败（解析接口抖动/网络瞬断）自动等 700ms 用最新断点续传重试一次，
                // 避免用户刚点下载就误冒红点；仍失败才进入 FAILED 等用户手动重试。
                val uri = try {
                    downloadRecord(rec)
                } catch (e: Exception) {
                    val fresh = DownloadStore.find(rec.id)
                    if (fresh == null || fresh.status != DownloadStore.Status.RUNNING) throw e
                    Thread.sleep(700)
                    val again = DownloadStore.find(rec.id)
                    if (again == null || again.status != DownloadStore.Status.RUNNING) throw e
                    downloadRecord(again)
                }
                var doneNow = false
                DownloadStore.update(rec.id) {
                    if (it.status == DownloadStore.Status.RUNNING) {
                        doneNow = true
                        val total = if (it.total > 0) it.total else it.done
                        it.copy(
                            status = DownloadStore.Status.DONE,
                            localUri = uri,
                            total = total,
                            done = total,
                            error = null,
                        )
                    } else it
                }
                if (doneNow) notifyDone(rec.title + " " + rec.sub, uri)
            } catch (e: Exception) {
                val still = DownloadStore.find(rec.id)
                if (still == null) {
                    // 用户删除/取消：清理临时文件
                    DownloadStore.cleanupTemp(rec.id)
                } else {
                    DownloadStore.update(rec.id) {
                        if (it.status == DownloadStore.Status.RUNNING) {
                            it.copy(
                                status = DownloadStore.Status.FAILED,
                                error = e.message ?: "下载失败",
                            )
                        } else it
                    }
                    if (DownloadStore.find(rec.id)?.status == DownloadStore.Status.FAILED) {
                        notifyFailed(rec.title + " " + rec.sub, e.message ?: "")
                    }
                }
            }
        }.start()
    }

    private fun acquireWake() {
        if (wakeLock == null) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ztv:download").apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    /** 记录是否已被删除/取消（只有仍处于 RUNNING 才继续） */
    private fun isCancelled(id: String): Boolean {
        val cur = DownloadStore.find(id) ?: return true
        return cur.status != DownloadStore.Status.RUNNING
    }

    // ---------- 下载核心 ----------

    private fun downloadRecord(rec: DownloadStore.Record): String {
        val free = runCatching { StatFs(filesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free in 0 until MIN_FREE_BYTES) throw IOException("存储空间不足")
        // v5.4.36: 解析型短链每次都重新解析，避免重试/续传时使用已过期的 resolvedUrl
        var target: String? = if (rec.url.startsWith("http://") || rec.url.startsWith("https://")) {
            rec.url
        } else {
            null
        }
        if (target == null) {
            // 解析接口短链：服务内现场解析，不要求播放器先解析过
            val src = PlaySource(
                name = rec.sourceName,
                code = rec.sourceCode,
                parseApi = rec.parseApi,
                extraParseApis = rec.extraParseApis,
                headers = rec.headers,
                coreParams = emptyList(),
                episodes = listOf(Episode(rec.episodeName, rec.url)),
            )
            val link = runBlocking { Repository.resolvePlay(src, Episode(rec.episodeName, rec.url)) }
            target = link.url
            DownloadStore.update(rec.id) {
                if (it.status == DownloadStore.Status.RUNNING) it.copy(resolvedUrl = target) else it
            }
        }
        val url = target ?: throw IOException("播放地址为空")
        if (isHlsUrl(url)) return downloadHls(rec, url, rec.headers)
        return downloadDirect(rec, url, rec.headers)
    }

    private fun isHlsUrl(url: String): Boolean =
        url.substringBefore('#').substringBefore('?').contains(".m3u8", ignoreCase = true)

    // ---------- 直链（mp4 等）断点续传 ----------

    private fun downloadDirect(
        rec: DownloadStore.Record,
        url: String,
        headers: Map<String, String>,
    ): String {
        val tmp = DownloadStore.partFile(rec.id, "direct")
        if (!tmp.exists() && rec.done > 0) {
            DownloadStore.update(rec.id) {
                if (it.status == DownloadStore.Status.RUNNING) it.copy(done = 0, doneBytes = 0) else it
            }
        }
        var attempts = 0
        while (true) {
            if (isCancelled(rec.id)) throw IOException("已取消")
            var existing = if (tmp.exists()) tmp.length() else 0L
            var conn: HttpURLConnection? = null
            try {
                val c = open(url, headers, if (existing > 0) existing else null)
                conn = c
                val code = c.responseCode
                if (code == 416) {
                    val total = parseContentRangeTotal(c.getHeaderField("Content-Range"))
                    if (existing > 0 && total != null && total > 0 && existing >= total) {
                        c.disconnect()
                        return finalizeDirect(tmp, rec, url, null)
                    }
                    c.disconnect()
                    runCatching { tmp.delete() }
                    DownloadStore.update(rec.id) {
                        if (it.status == DownloadStore.Status.RUNNING) it.copy(done = 0, total = 0, doneBytes = 0) else it
                    }
                    continue
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                val mime = c.contentType?.substringBefore(';')?.trim()
                if (mime?.contains("mpegurl", ignoreCase = true) == true) {
                    c.disconnect()
                    return downloadHls(rec, url, headers)
                }
                val isPartial = code == 206 && existing > 0
                var start = existing
                val total: Long
                if (isPartial) {
                    val rangeStart = parseContentRangeStart(c.getHeaderField("Content-Range"))
                    val rangeTotal = parseContentRangeTotal(c.getHeaderField("Content-Range"))
                    if (rangeStart != null && rangeStart != existing) {
                        // 服务端返回的续传起点不对：清掉重下
                        c.disconnect()
                        runCatching { tmp.delete() }
                        DownloadStore.update(rec.id) {
                            if (it.status == DownloadStore.Status.RUNNING) it.copy(done = 0, total = 0, doneBytes = 0) else it
                        }
                        continue
                    }
                    total = when {
                        rangeTotal != null && rangeTotal > 0 -> rangeTotal
                        c.contentLengthLong > 0 -> existing + c.contentLengthLong
                        else -> 0L
                    }
                } else {
                    // 服务端不支持 Range 或首次下载：从 0 开始（截断临时文件）
                    if (existing > 0) {
                        runCatching { tmp.delete() }
                        existing = 0
                        start = 0
                    }
                    total = c.contentLengthLong.coerceAtLeast(0L)
                }
                DownloadStore.update(rec.id) {
                    if (it.status == DownloadStore.Status.RUNNING) {
                        it.copy(total = total, done = start, doneBytes = 0)
                    } else it
                }
                val out = FileOutputStream(tmp, isPartial && existing > 0)
                try {
                    c.inputStream.use { input -> copyWithProgress(input, out, start, total, rec) }
                    out.flush()
                } finally {
                    runCatching { out.close() }
                    runCatching { c.disconnect() }
                }
                val finalLen = tmp.length()
                if (total > 0 && finalLen < total) {
                    throw IOException("连接中断（$finalLen/$total）")
                }
                return finalizeDirect(tmp, rec, url, mime)
            } catch (e: Exception) {
                runCatching { conn?.disconnect() }
                if (isCancelled(rec.id)) throw IOException("已取消")
                attempts++
                val curLen = if (tmp.exists()) tmp.length() else 0L
                DownloadStore.update(rec.id) {
                    if (it.status == DownloadStore.Status.RUNNING) it.copy(done = curLen) else it
                }
                if (attempts <= DIRECT_RETRY) {
                    Thread.sleep(700L * attempts)
                    continue
                }
                throw e
            }
        }
    }

    private fun copyWithProgress(
        input: InputStream,
        out: OutputStream,
        startDone: Long,
        total: Long,
        rec: DownloadStore.Record,
    ) {
        val buf = ByteArray(64 * 1024)
        var done = startDone
        var lastUpdate = 0L
        var lastNotify = 0L
        var lastPersist = SystemClock.elapsedRealtime()
        while (true) {
            if (isCancelled(rec.id)) throw IOException("已取消")
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            done += n
            val now = SystemClock.elapsedRealtime()
            if (now - lastUpdate > 400 || (total > 0 && done >= total)) {
                lastUpdate = now
                val persist = now - lastPersist > 2000 || (total > 0 && done >= total)
                if (persist) lastPersist = now
                DownloadStore.update(rec.id, persist = persist) {
                    if (it.status == DownloadStore.Status.RUNNING) {
                        it.copy(total = total, done = done, doneBytes = 0)
                    } else it
                }
                if (now - lastNotify > 500) {
                    lastNotify = now
                    DownloadStore.find(rec.id)?.let { notifyProgress(it) }
                }
            }
        }
        out.flush()
        DownloadStore.update(rec.id) {
            if (it.status == DownloadStore.Status.RUNNING) {
                it.copy(total = if (total > 0) total else done, done = done, doneBytes = 0)
            } else it
        }
    }

    private fun finalizeDirect(
        tmp: File,
        rec: DownloadStore.Record,
        url: String,
        mime: String?,
    ): String {
        val size = tmp.length()
        DownloadStore.update(rec.id) {
            if (it.status == DownloadStore.Status.RUNNING) {
                it.copy(total = size, done = size, fileBytes = size, doneBytes = 0)
            } else it
        }
        val ext = guessExt(url, mime)
        val name = sanitize(rec.title + "_" + rec.sub)
        val uri = copyTempToMediaStore(tmp, rec, name, ext, mime ?: "video/mp4")
        runCatching { tmp.delete() }
        return uri
    }

    // ---------- HLS 断点续传 ----------

    private fun downloadHls(
        rec: DownloadStore.Record,
        initialUrl: String,
        headers: Map<String, String>,
    ): String {
        var playlistUrl = initialUrl
        var text = fetchTextWithRetry(playlistUrl, headers)
        if (text.contains("#EXT-X-STREAM-INF")) {
            val variant = parseMasterPlaylist(text) ?: throw IOException("播放列表解析失败")
            playlistUrl = resolveUrl(playlistUrl, variant)
            text = fetchTextWithRetry(playlistUrl, headers)
        }
        val segs = parseMediaPlaylist(text, playlistUrl)
        val list = segs.segments
        if (list.isEmpty()) throw IOException("无媒体分片")

        val ext = if (segs.fmp4) ".mp4" else ".ts"
        val mime = if (segs.fmp4) "video/mp4" else "video/mp2t"
        val name = sanitize(rec.title + "_" + rec.sub)
        val tmp = DownloadStore.partFile(rec.id, "hls")

        var done = rec.done.coerceAtLeast(0L).toInt()
        // 临时文件丢失或播放列表长度变了：断点作废，从头下
        if (done > 0 && (!tmp.exists() || tmp.length() == 0L || (rec.total > 0 && rec.total != list.size.toLong()))) {
            runCatching { tmp.delete() }
            done = 0
        }
        if (done > list.size) {
            runCatching { tmp.delete() }
            done = 0
        }
        if (done > 0 && tmp.exists()) {
            val savedBytes = rec.doneBytes
            if (savedBytes <= 0) {
                // v5.4.36: 旧记录或异常持久化缺少分片边界，无法保证对齐 → 安全起见重下
                runCatching { tmp.delete() }
                done = 0
            } else if (tmp.length() < savedBytes) {
                // 已记账的分片数据不完整：不能假装完成，作废重下
                runCatching { tmp.delete() }
                done = 0
            } else if (tmp.length() > savedBytes) {
                // 进程在写分片中途或写完后、记录完成前被杀：截回最后一个完整分片的边界
                runCatching {
                    RandomAccessFile(tmp, "rw").use { raf -> raf.setLength(savedBytes) }
                }
            }
        }
        if (done == 0) {
            DownloadStore.update(rec.id) {
                if (it.status == DownloadStore.Status.RUNNING) {
                    it.copy(total = list.size.toLong(), done = 0, doneBytes = 0)
                } else it
            }
        }
        // 全部片段已在临时文件中（上次完成前被杀）：直接封装输出
        if (done == list.size && tmp.exists()) {
            val fileSize = tmp.length()
            val uri = copyTempToMediaStore(tmp, rec, name, ext, mime)
            DownloadStore.update(rec.id) {
                if (it.status == DownloadStore.Status.RUNNING) it.copy(fileBytes = fileSize) else it
            }
            runCatching { tmp.delete() }
            return uri
        }

        val out = FileOutputStream(tmp, done > 0)
        var committedBytes = if (done > 0) tmp.length() else 0L
        var idx = done
        try {
            if (done == 0 && segs.initUrl != null) {
                if (isCancelled(rec.id)) throw IOException("已取消")
                val bytes = fetchWithRetry(segs.initUrl!!, headers)
                out.write(segs.initKey?.let { decrypt(bytes, it, headers) } ?: bytes)
                out.flush()
                committedBytes = tmp.length()
            }
            var lastNotify = 0L
            // v5.4.37: 滑动窗口分片调度——不再等一整批 16 个分片全部返回才提交下一批。
            // 窗口大小每次按当前活跃任务数重新计算；新任务加入时旧任务自然缩小窗口，
            // 线程配额由 acquirePermit 全局约束，真正实现"任务少多分、任务多少分"。
            val pending = ArrayDeque<Pair<Int, Future<File>>>()
            var nextSubmit = idx
            try {
                while (idx < list.size) {
                    if (isCancelled(rec.id)) throw IOException("已取消")
                    val target = segmentThreads(rec)
                    while (pending.size < target && nextSubmit < list.size) {
                        val segNo = nextSubmit
                        val seg = list[segNo]
                        val future = fetchPool.submit<File> {
                            val sf = DownloadStore.partFile(rec.id, "seg_$segNo")
                            var acquired = false
                            try {
                                // 许可在 worker 内获取：排队前被取消不会泄漏配额
                                acquirePermit(rec.id, rec.batch)
                                acquired = true
                                fetchToFileWithRetry(
                                    seg.url, headers, sf, rec.id,
                                    seg.rangeStart, seg.rangeLength,
                                )
                            } catch (e: Exception) {
                                runCatching { sf.delete() }
                                throw e
                            } finally {
                                if (acquired) releasePermit(rec.batch)
                            }
                        }
                        pending.addLast(segNo to future)
                        nextSubmit++
                    }
                    if (pending.isEmpty()) throw IOException("分片调度异常")
                    val (segNo, future) = pending.first()
                    if (isCancelled(rec.id)) throw IOException("已取消")
                    val segFile = try {
                        future.get()
                    } catch (e: ExecutionException) {
                        throw (e.cause as? Exception) ?: e
                    }
                    val raw = try {
                        segFile.readBytes()
                    } finally {
                        runCatching { segFile.delete() }
                    }
                    pending.removeFirst()
                    val seg = list[segNo]
                    val plain = seg.key?.let { decrypt(raw, it, headers) } ?: raw
                    out.write(plain)
                    out.flush()
                    idx++
                    committedBytes = tmp.length()
                    DownloadStore.update(rec.id) {
                        if (it.status == DownloadStore.Status.RUNNING) {
                            it.copy(
                                total = list.size.toLong(),
                                done = idx.toLong(),
                                doneBytes = committedBytes,
                            )
                        } else it
                    }
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastNotify > 500) {
                        lastNotify = now
                        DownloadStore.find(rec.id)?.let { notifyProgress(it) }
                    }
                }
            } catch (e: Exception) {
                pending.forEach { (_, f) -> f.cancel(true) }
                for (k in idx until nextSubmit) {
                    runCatching { DownloadStore.partFile(rec.id, "seg_$k").delete() }
                }
                throw e
            }
            out.flush()
            runCatching { out.close() }
        } catch (e: Exception) {
            runCatching { out.close() }
            // 丢弃半截分片，保证断点落在完整分片边界
            runCatching {
                RandomAccessFile(tmp, "rw").use { raf -> raf.setLength(committedBytes) }
            }
            DownloadStore.update(rec.id) {
                if (it.status == DownloadStore.Status.RUNNING) {
                    it.copy(done = idx.toLong(), doneBytes = committedBytes)
                } else it
            }
            throw e
        } finally {
            runCatching { out.close() }
        }

        val fileSize = tmp.length()
        val uri = copyTempToMediaStore(tmp, rec, name, ext, mime)
        DownloadStore.update(rec.id) {
            if (it.status == DownloadStore.Status.RUNNING) it.copy(fileBytes = fileSize) else it
        }
        runCatching { tmp.delete() }
        return uri
    }

    /** 临时文件 → MediaStore。中途取消会删除半成品（临时文件保留供下次续传） */
    private fun copyTempToMediaStore(
        tmp: File,
        rec: DownloadStore.Record,
        name: String,
        ext: String,
        mime: String,
    ): String {
        val (uri, out) = createOutput(name, ext, mime)
        try {
            FileInputStream(tmp).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled(rec.id)) throw IOException("已取消")
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            }
            out.flush()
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

    // ---------- m3u8 解析 ----------

    data class AesKey(val keyUrl: String, val ivHex: String?)

    data class Segment(
        val url: String,
        val key: AesKey?,
        val rangeStart: Long? = null,
        val rangeLength: Long? = null,
    )

    data class Playlist(
        val segments: List<Segment>,
        val initUrl: String?,
        val initKey: AesKey?,
        val fmp4: Boolean,
    )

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
        var pendingRangeStart: Long? = null
        var pendingRangeLen: Long? = null
        var lastRangeEnd = 0L

        Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(text)?.groupValues?.get(1)?.toLongOrNull()
            ?.let { mediaSeq = it }

        for (raw in lines) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-KEY") -> {
                    val method = Regex("METHOD=([A-Za-z0-9-]+)").find(line)?.groupValues?.get(1)
                    if (method == "AES-128") {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                        val iv = Regex("IV=0[xX]([0-9a-fA-F]+)").find(line)?.groupValues?.get(1)
                        if (uri != null) curKey = AesKey(resolveUrl(playlistUrl, uri), iv)
                    } else {
                        curKey = null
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

                // v5.4.36: 支持 EXT-X-BYTERANGE 字节区间分片（单文件多分片 HLS）
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val spec = line.substringAfter("#EXT-X-BYTERANGE:").trim()
                    val len = spec.substringBefore('@').toLongOrNull()
                    val off = spec.substringAfter('@', "").toLongOrNull()
                    if (len != null && len > 0) {
                        val st = if (off != null) off else lastRangeEnd
                        pendingRangeStart = st
                        pendingRangeLen = len
                    }
                }

                line.startsWith("#") || line.isEmpty() -> {}

                else -> {
                    var key = curKey
                    if (key != null && key.ivHex == null) {
                        key = key.copy(ivHex = "%032x".format(mediaSeq + segments.size))
                    }
                    val rs = pendingRangeStart
                    val rl = pendingRangeLen
                    if (rs != null && rl != null) lastRangeEnd = rs + rl
                    pendingRangeStart = null
                    pendingRangeLen = null
                    segments.add(
                        Segment(
                            url = resolveUrl(playlistUrl, line),
                            key = key,
                            rangeStart = rs,
                            rangeLength = rl,
                        ),
                    )
                }
            }
        }
        return Playlist(segments, initUrl, initKey, fmp4)
    }

    private fun decrypt(data: ByteArray, key: AesKey, headers: Map<String, String>): ByteArray {
        val keyBytes = keyCache.getOrPut(key.keyUrl) { fetch(key.keyUrl, headers) }
        val ivBytes = ByteArray(16)
        val hex = (key.ivHex ?: "").padStart(32, '0').take(32)
        for (i in 0 until 16) {
            ivBytes[i] = ((Character.digit(hex[i * 2], 16) shl 4) or
                Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
        // RFC 8216: AES-128 HLS 使用 PKCS7 填充（JCE 对 AES 即 PKCS5Padding）；
        // 少数非标服务端给的是整块无填充密文，填充校验失败时退回 NoPadding。
        val spec = SecretKeySpec(keyBytes, "AES")
        val iv = IvParameterSpec(ivBytes)
        return runCatching {
            val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
            c.init(Cipher.DECRYPT_MODE, spec, iv)
            c.doFinal(data)
        }.getOrElse {
            val c = Cipher.getInstance("AES/CBC/NoPadding")
            c.init(Cipher.DECRYPT_MODE, spec, iv)
            c.doFinal(data)
        }
    }

    private val keyCache = ConcurrentHashMap<String, ByteArray>()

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

    /** 流式下载到临时文件（分片用）：支持字节区间、重试、取消检查，不占用整块堆内存 */
    private fun fetchToFile(url: String, headers: Map<String, String>, outFile: File, id: String): File {
        val conn = open(url, headers, null)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled(id)) throw IOException("已取消")
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                    out.flush()
                }
            }
            return outFile
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun fetchToFile(
        url: String,
        headers: Map<String, String>,
        outFile: File,
        id: String,
        rangeStart: Long?,
        rangeLength: Long?,
    ): File {
        if (rangeStart == null && rangeLength == null) return fetchToFile(url, headers, outFile, id)
        val conn = open(url, headers, rangeStart, rangeLength)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            if (code != 206) throw IOException("服务端不支持字节区间分片(HTTP $code)")
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled(id)) throw IOException("已取消")
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                    out.flush()
                }
            }
            if (rangeLength != null && rangeLength > 0 && outFile.length() != rangeLength) {
                throw IOException("分片区间长度不符（${outFile.length()}/$rangeLength）")
            }
            return outFile
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun fetchToFileWithRetry(
        url: String,
        headers: Map<String, String>,
        outFile: File,
        id: String,
        rangeStart: Long?,
        rangeLength: Long?,
    ): File {
        var last: Exception? = null
        repeat(SEGMENT_RETRY + 1) {
            try {
                return fetchToFile(url, headers, outFile, id, rangeStart, rangeLength)
            } catch (e: Exception) {
                last = e
                if (isCancelled(id)) throw IOException("已取消")
                Thread.sleep(800)
            }
        }
        throw last ?: IOException("下载失败: $url")
    }

    private fun fetchTextWithRetry(url: String, headers: Map<String, String>): String {
        var last: Exception? = null
        repeat(SEGMENT_RETRY + 1) {
            try {
                return fetchText(url, headers)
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

    // ---------- HTTP Range 解析 ----------

    private fun parseContentRangeStart(header: String?): Long? =
        header?.let { Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)").find(it) }
            ?.groupValues?.getOrNull(1)?.toLongOrNull()

    private fun parseContentRangeTotal(header: String?): Long? =
        header?.let { Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)").find(it) }
            ?.groupValues?.getOrNull(3)?.toLongOrNull()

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
        // v5.4.36: 只接受真正的视频后缀，.php/.jsp/.html 等动态地址回退按 MIME 推断
        val okExt = setOf("mp4", "mkv", "webm", "mov", "avi", "ts", "flv", "m4v", "3gp")
        if (ext in okExt) return ".$ext"
        return when {
            mime?.contains("mp4") == true -> ".mp4"
            mime?.contains("mp2t") == true -> ".ts"
            mime?.contains("mpegurl") == true -> ".m3u8"
            mime?.contains("webm") == true -> ".webm"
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

    private fun buildProgressNotification(title: String, done: Long, total: Long): Notification {
        val b = baseBuilder()
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentIntent(contentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (total > 0) {
            b.setProgress(100, ((done * 100) / total).toInt().coerceIn(0, 100), false)
            b.setContentText("${done * 100 / total}%")
        } else {
            b.setProgress(0, 0, true)
        }
        return b.build()
    }

    private fun notifyProgress(rec: DownloadStore.Record) {
        val active = DownloadStore.activeCount().coerceAtLeast(1)
        nm.notify(
            NOTIF_ID,
            buildProgressNotification(
                "正在下载 · ${rec.title} ${rec.sub}（共 $active 项）",
                rec.done, rec.total,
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
