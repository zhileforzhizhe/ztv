package com.zysher.ztv.dlna

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.URL

/**
 * DLNA 投屏（零依赖实现：SSDP 发现 + AVTransport SOAP 控制）。
 *
 * 适配绝大多数智能电视/电视盒子的内置 DLNA 渲染器：
 * - 发现：SSDP M-SEARCH（组播 239.255.255.250:1900）→ 抓设备描述 XML → 解析 AVTransport 控制地址
 * - 控制：AVTransport SOAP 动作（SetAVTransportURI/Play/Pause/Stop/Seek/GetPositionInfo/GetTransportInfo）
 * - 投屏开始时同步一次手机断点（Seek 到手机当前进度），此后电视/手机双端进度独立可控
 */

data class DlnaDevice(val name: String, val controlUrl: URL)

/** SSDP 搜索 + 设备描述解析 */
object Ssdp {

    /** 搜索局域网内 DLNA 渲染设备（智能电视/电视盒子），默认 4s 超时 */
    suspend fun discover(
        context: android.content.Context,
        timeoutMs: Int = 4000,
    ): List<DlnaDevice> = withContext(Dispatchers.IO) {
        // 组播锁: 部分机型 Wi-Fi 驱动默认丢弃组播包, 搜索期间必须持有
        val wifi = context.applicationContext
            .getSystemService(android.content.Context.WIFI_SERVICE)
            as? android.net.wifi.WifiManager
        val mlock = wifi?.createMulticastLock("ztv-ssdp")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        val locations = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        try {
        runCatching {
            val socket = MulticastSocket()
            socket.soTimeout = timeoutMs
            val group = InetAddress.getByName("239.255.255.250")
            runCatching { socket.joinGroup(group) }
            val queries = listOf(
                "urn:schemas-upnp-org:service:AVTransport:1",
                "urn:schemas-upnp-org:device:MediaRenderer:1",
                "ssdp:all",
            )
            queries.forEach { st ->
                val msg = "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: $st\r\n\r\n"
                socket.send(DatagramPacket(msg.toByteArray(), msg.length, group, 1900))
                Thread.sleep(120)
            }
            while (true) {
                val buf = ByteArray(4096)
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(pkt)
                } catch (_: java.net.SocketTimeoutException) {
                    break
                }
                val resp = String(pkt.data, 0, pkt.length, Charsets.ISO_8859_1)
                if (!resp.startsWith("HTTP/1.1 200") && !resp.startsWith("HTTP/1.0 200")) continue
                Regex("LOCATION\\s*:\\s*(\\S+)", RegexOption.IGNORE_CASE)
                    .find(resp)?.groupValues?.get(1)?.trim()?.let { locations.add(it) }
            }
            socket.close()
        }
        locations.mapNotNull { loc -> runCatching { parseDevice(loc) }.getOrNull() }
            .distinctBy { it.name to it.controlUrl.toString() }
            .sortedBy { it.name }
        } finally {
            runCatching { mlock?.release() }
        }
    }

    /** 抓设备描述 XML，解析 friendlyName + AVTransport controlURL */
    private fun parseDevice(location: String): DlnaDevice? {
        val xml = httpGet(location, 3000) ?: return null
        val name = Regex("<friendlyName>([^<]+)</friendlyName>").find(xml)
            ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val urlBase = Regex("<URLBase>([^<]+)</URLBase>").find(xml)?.groupValues?.get(1)?.trim()
        val svcBlock = Regex("<service>(.*?)</service>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
            .firstOrNull { it.groupValues[1].contains("AVTransport") }
            ?: return null
        val controlPath = Regex("<controlURL>([^<]+)</controlURL>").find(svcBlock.groupValues[1])
            ?.groupValues?.get(1)?.trim() ?: return null
        val control = resolveUrl(urlBase ?: location, controlPath) ?: return null
        return DlnaDevice(name ?: "未知设备", control)
    }

    private fun resolveUrl(base: String, path: String): URL? = runCatching {
        if (path.startsWith("http")) URL(path) else URL(URL(base), path)
    }.getOrNull()

    private fun httpGet(url: String, timeoutMs: Int): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        val code = conn.responseCode
        val body = conn.inputStream?.bufferedReader()?.use { it.readText() }
        conn.disconnect()
        if (code in 200..299) body else null
    }.getOrNull()
}

/** 单台设备的 AVTransport SOAP 会话 */
class DlnaSession(val device: DlnaDevice) {

    private val urn = "urn:schemas-upnp-org:service:AVTransport:1"

    private fun soap(action: String, args: String, timeoutMs: Int = 5000): String? =
        runCatching {
            val body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
                "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
                "<s:Body><u:$action xmlns:u=\"$urn\">$args</u:$action></s:Body></s:Envelope>"
            val conn = device.controlUrl.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            conn.setRequestProperty("SOAPACTION", "\"$urn#$action\"")
            val out = conn.outputStream
            out.write(body.toByteArray(Charsets.UTF_8))
            out.flush()
            out.close()
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }
            conn.disconnect()
            if (code in 200..299) text else null
        }.getOrNull()

    fun setUri(uri: String, title: String) = soap(
        "SetAVTransportURI",
        "<InstanceID>0</InstanceID><CurrentURI>${xmlEscape(uri)}</CurrentURI>" +
            "<CurrentURIMetaData></CurrentURIMetaData>",
    )

    fun play() = soap("Play", "<InstanceID>0</InstanceID><Speed>1</Speed>")
    fun pause() = soap("Pause", "<InstanceID>0</InstanceID>")
    fun stop() = soap("Stop", "<InstanceID>0</InstanceID>")

    /** REL_TIME 秒值跳转（部分电视要求 H:MM:SS 格式） */
    fun seek(sec: Long) = soap(
        "Seek",
        "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>${fmtHms(sec)}</Target>",
    )

    /** (当前秒, 总秒)；电视未实现位置查询时返回 null */
    fun positionSec(): Pair<Long, Long>? {
        val r = soap("GetPositionInfo", "<InstanceID>0</InstanceID>") ?: return null
        val rel = Regex("<RelTime>([^<]+)</RelTime>").find(r)?.groupValues?.get(1) ?: return null
        val dur = Regex("<TrackDuration>([^<]+)</TrackDuration>").find(r)?.groupValues?.get(1)
        val relS = parseHms(rel) ?: return null
        val durS = dur?.let { parseHms(it) } ?: 0L
        return relS to durS
    }

    /** PLAYING / PAUSED_PLAYBACK / STOPPED / TRANSITIONING / NO_MEDIA_PRESENT */
    fun transportState(): String? = soap("GetTransportInfo", "<InstanceID>0</InstanceID>")
        ?.let { Regex("<CurrentTransportState>([^<]+)</CurrentTransportState>").find(it)?.groupValues?.get(1) }

    private fun xmlEscape(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun fmtHms(sec: Long): String {
        val s = sec.coerceAtLeast(0)
        return "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    }

    private fun parseHms(t: String): Long? = runCatching {
        val m = Regex("(\\d+):(\\d{1,2}):(\\d{1,2})").find(t) ?: return null
        (m.groupValues[1].toLong() * 3600) + (m.groupValues[2].toLong() * 60) + m.groupValues[3].toLong()
    }.getOrNull()
}

/**
 * 全局投屏会话（存活于页面之外——退出播放页投屏继续，重进播放页自动接回控制）。
 * 轮询电视进度（1.5s），电视被遥控器停止/播完时保留连接、可手动续播。
 */
object DlnaCast {

    data class CastState(
        val active: Boolean = false,
        val deviceName: String = "",
        /** 正在连接电视（SetURI+Play+Seek 序列进行中） */
        val starting: Boolean = false,
        val playing: Boolean = false,
        val posSec: Long = 0,
        val durSec: Long = 0,
    )

    private val _state = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = _state

    var session: DlnaSession? = null
        private set

    val isActive: Boolean get() = _state.value.active

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var lastCastUrl: String? = null

    /** 开始投屏：同步一次手机断点（seek 到 startSec），此后双端独立 */
    fun start(device: DlnaDevice, url: String, title: String, startSec: Long) {
        lastCastUrl = url
        scope.launch {
            _state.value = CastState(active = true, deviceName = device.name, starting = true)
            val s = DlnaSession(device)
            session = s
            if (s.setUri(url, title) == null) {
                // 连接失败：清状态（UI 弹"投屏失败"提示）
                _state.value = CastState()
                session = null
                return@launch
            }
            s.play()
            // 投屏断点：同步一次手机进度（部分电视需 PLAYING 后才接受 Seek，失败重试一次）
            if (startSec > 3) {
                delay(500)
                if (s.seek(startSec) == null) {
                    delay(800)
                    s.seek(startSec)
                }
            }
            _state.value = _state.value.copy(starting = false, playing = true, posSec = startSec)
            startPolling()
        }
    }

    /** 换集跟随：投屏中换集自动切到电视上（从头播） */
    fun playUrl(url: String, title: String, startSec: Long = 0) {
        val s = session ?: return
        if (url == lastCastUrl) return
        lastCastUrl = url
        scope.launch {
            _state.update { it.copy(starting = true) }
            s.setUri(url, title)
            s.play()
            if (startSec > 3) {
                delay(400)
                s.seek(startSec)
            }
            _state.update { it.copy(starting = false, playing = true, posSec = startSec, durSec = 0) }
        }
    }

    fun resume() { scope.launch { runCatching { session?.play() } } }
    fun pause() { scope.launch { runCatching { session?.pause() } } }

    fun seek(sec: Long) {
        _state.update { it.copy(posSec = sec) }
        scope.launch { runCatching { session?.seek(sec) } }
    }

    /** 停止投屏（alsoStopTv=true 同时停掉电视画面；拉回手机本机续播时用 false 不需要——手机接管） */
    fun stopCast(alsoStopTv: Boolean = true) {
        pollJob?.cancel()
        val s = session
        session = null
        _state.value = CastState()
        lastCastUrl = null
        if (alsoStopTv && s != null) scope.launch { runCatching { s.stop() } }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (_state.value.active) {
                delay(1500)
                val s = session ?: break
                val st = runCatching { s.transportState() }.getOrNull()
                val pos = runCatching { s.positionSec() }.getOrNull()
                _state.update { cur ->
                    cur.copy(
                        // 电视被遥控器停止/播完 → playing=false 但保留连接（可续播）
                        playing = st == "PLAYING" || st == "TRANSITIONING",
                        posSec = pos?.first ?: cur.posSec,
                        durSec = pos?.second ?: cur.durSec,
                    )
                }
            }
        }
    }
}
