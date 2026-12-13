package com.zysher.ztv.net

import android.util.Base64
import com.zysher.ztv.BuildConfig
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * ZTV 网络协议层（自研加密协议实现）。
 *
 * 请求: POST {API}  body = b64url无填充(IV16 || AES-128-CBC-PKCS7(json{method,data,csrf}, signkey))
 * 响应: '{' 开头明文 JSON; 否则 = concat(b64(随机字节切块) of nums诱饵||IV||CBC密文||hint诱饵),
 *       服务端随机切掉 JSON 头部再加密, 本地补头重建。
 * 解析接口: GET {parse_api}<token> → b64(若干 128B RSA-1024 PKCS#1 v1.5 块), 内置私钥逐块解。
 */
object Protocol {

    // ---- 协议常量（编译期由 protocol.properties/CI Secrets 注入 BuildConfig，
    // 仓库源码不携带真实值；缺失时网络功能不可用但构建通过）----
    private val BT = BuildConfig.PROTO_BT
    private val SALT = BuildConfig.PROTO_SALT
    private val PKG = BuildConfig.PROTO_PKG
    // ---- API 线路（v5.0.1 起容灾: 主线路被墙/故障自动轮转）----
    private val API_BASES: Array<String> =
        BuildConfig.API_BASES.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toTypedArray()

    // 会话内粘住可用线路; 持久化到偏好——冷启动直接从上次活线开始(免吃主线路超时),
    // 活线故障时 withFailover 自动轮转全部线路, 主线路恢复后也会被轮回来
    @Volatile
    private var activeBase: Int = com.zysher.ztv.ZtvPrefs.getActiveApiBase()
        set(v) {
            // 空配置防御: API_BASES 为空时 coerceIn(0,-1) 会抛异常
            field = if (API_BASES.isEmpty()) 0 else v.coerceIn(0, API_BASES.size - 1)
            com.zysher.ztv.ZtvPrefs.setActiveApiBase(field)
        }

    /** 多线路容灾: 从当前线路起依次尝试全部线路, 任一成功即粘住并返回 */
    private fun <T> withFailover(path: String, block: (url: String) -> T): T {
        var last: Exception? = null
        for (i in API_BASES.indices) {
            val idx = (activeBase + i) % API_BASES.size
            try {
                val r = block(API_BASES[idx] + path)
                activeBase = idx
                return r
            } catch (e: java.io.IOException) {
                last = e // 连接重置/超时 → 线路不通, 切下一条
            } catch (e: org.json.JSONException) {
                last = e // WAF 拦截页等非协议响应 → 也切
            }
        }
        throw last ?: java.io.IOException("全部 API 线路不可用")
    }

    // ---- 手动选线路（v5.0.2 设置页）----
    /** 当前实际使用的线路下标（可能已被容灾自动切换） */
    fun currentLine(): Int = activeBase

    fun lineCount(): Int = API_BASES.size

    fun lineLabel(idx: Int): String =
        API_BASES[idx.coerceIn(0, API_BASES.lastIndex)].removePrefix("http://")

    /** 手动切换线路: 立即生效并持久化; 该线故障时自动容灾仍会轮转 */
    fun selectLine(idx: Int) {
        activeBase = idx.coerceIn(0, API_BASES.lastIndex)
    }

    // RSA-1024 私钥（解解析接口响应; /Ao 引导同钥）——BuildConfig 注入
    private val RSA_N = java.math.BigInteger(BuildConfig.PROTO_RSA_N, 16)
    private val RSA_D = java.math.BigInteger(BuildConfig.PROTO_RSA_D, 16)

    val SIGNKEY: ByteArray = md5((BT + SALT + PKG).toByteArray(Charsets.UTF_8))
    private val SECRET = SecretKeySpec(SIGNKEY, "AES")
    private val RNG = SecureRandom()

    private val HEADERS = mapOf(
        "user-agent" to "Dart/3.14 (dart:io)",
        "version" to BuildConfig.PROTO_VERSION,
        "version-number" to BuildConfig.PROTO_VERSION_NUMBER,
        "pk-id" to PKG,
        "build-time" to BT,
        "platform" to "android",
        "platform-version" to "AP3A.240905.015.A2",
        "content-type" to "text/plain",
        "accept-encoding" to "gzip",
    )

    // 会话 cookie（可选回传）
    @Volatile
    private var cookie: String? = null

    // ---- 基础工具 ----

    fun md5(b: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(b)

    private fun pkcs7Pad(b: ByteArray): ByteArray {
        val p = 16 - b.size % 16
        return b + ByteArray(p) { p.toByte() }
    }

    private fun aesCbc(data: ByteArray, iv: ByteArray, encrypt: Boolean): ByteArray {
        val c = Cipher.getInstance("AES/CBC/NoPadding")
        c.init(if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE, SECRET, IvParameterSpec(iv))
        return c.doFinal(data)
    }

    private fun b64DecodeFix(seg: String): ByteArray {
        val s = seg.trim()
        val pad = (4 - s.length % 4) % 4
        return Base64.decode(s + "=".repeat(pad), Base64.DEFAULT)
    }

    private fun indexOfBytes(hay: ByteArray, needle: ByteArray, from: Int = 0): Int {
        if (needle.isEmpty() || hay.size - needle.size < from) return -1
        var i = maxOf(from, 0)
        val limit = hay.size - needle.size
        while (i <= limit) {
            var j = 0
            while (j < needle.size && hay[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return -1
    }

    private fun lastIndexOfBytes(hay: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        var i = hay.size - needle.size
        while (i >= 0) {
            var j = 0
            while (j < needle.size && hay[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i--
        }
        return -1
    }

    private fun startsWithBytes(hay: ByteArray, pre: ByteArray): Boolean {
        if (hay.size < pre.size) return false
        for (i in pre.indices) if (hay[i] != pre[i]) return false
        return true
    }

    // ---- HTTP ----

    private fun openConn(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 25000
            cookie?.let { setRequestProperty("cookie", it) }
        }

    private fun readBody(conn: HttpURLConnection): ByteArray {
        val raw = try {
            (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
                ?.use { it.readBytes() } ?: ByteArray(0)
        } finally {
        }
        conn.getHeaderField("Set-Cookie")?.let {
            it.split(";").firstOrNull()?.trim()?.takeIf { s -> s.isNotEmpty() }?.let { c -> cookie = c }
        }
        if (conn.contentEncoding?.equals("gzip", true) == true ||
            (raw.size > 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte())
        ) {
            return GZIPInputStream(ByteArrayInputStream(raw)).use { it.readBytes() }
        }
        return raw
    }

    // ---- 请求签名 ----

    /** 手工构建保证键序: method → data → csrf */
    fun buildBody(method: String, data: Map<String, Any?>): ByteArray {
        val d = if (data.isEmpty()) mapOf("token" to "") else data
        val sb = StringBuilder()
        sb.append("{\"method\":\"").append(method).append("\",\"data\":{")
        var first = true
        for ((k, v) in d) {
            if (!first) sb.append(',')
            first = false
            sb.append(JSONObject.quote(k) ?: "\"\"").append(':').append(jsonValue(v))
        }
        sb.append("},\"csrf\":").append(System.currentTimeMillis()).append('}')
        val pt = pkcs7Pad(sb.toString().toByteArray(Charsets.UTF_8))
        val iv = ByteArray(16).also { RNG.nextBytes(it) }
        val ct = aesCbc(pt, iv, true)
        return Base64.encodeToString(iv + ct, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            .toByteArray(Charsets.US_ASCII)
    }

    private fun jsonValue(v: Any?): String = when (v) {
        null -> "null"
        is String -> JSONObject.quote(v) ?: "\"\""
        is Int, is Long, is Boolean -> v.toString()
        else -> JSONObject.quote(v.toString()) ?: "\"\""
    }

    // ---- 响应解密 ----

    private val HINT = "xddappsecretkey".toByteArray(Charsets.US_ASCII)
    private val HEAD_STD = "{\"code\":1,\"msg\":\"\",\"data\":".toByteArray(Charsets.UTF_8)
    private val HEAD_MSG = "{\"code\":1,\"msg\":\"".toByteArray(Charsets.UTF_8)
    private val HEAD_DATA = "{\"code\":1,\"msg\":\"\",\"data\":{".toByteArray(Charsets.UTF_8)
    private val DATA_KEY = "\"data\":".toByteArray(Charsets.UTF_8)
    private val KEY_COMMA = ",\"".toByteArray(Charsets.UTF_8)

    fun decryptLogs(body: ByteArray): JSONObject {
        if (body.isNotEmpty() && body[0] == '{'.code.toByte()) {
            return JSONObject(String(body, Charsets.UTF_8))
        }
        // 1) 全部 b64 段解码拼接（'=' padding 即块边界; %3==0 块无 padding 无缝合并）
        val segs = ArrayList<String>()
        var pos = 0
        outer@ while (pos < body.size) {
            var j = pos
            while (j < body.size && isB64Char(body[j])) j++
            if (j == pos) break@outer
            var k = j
            var pads = 0
            while (k < body.size && pads < 2 && body[k] == '='.code.toByte()) { k++; pads++ }
            segs.add(String(body, pos, j - pos + pads, Charsets.US_ASCII))
            pos = j + pads
        }
        if (segs.isEmpty()) return fallbackRaw(body)
        var full = ByteArray(0)
        for (s in segs) full += b64DecodeFix(s)
        // 2) 去尾部诱饵 hint
        val hi = lastIndexOfBytes(full, HINT)
        if (hi >= 0 && full.size - hi <= 24) full = full.copyOf(hi)
        // 3) 十六进制诱饵文本边界 + %16 对齐（IV 前部可能撞上文本字节）
        val n = full.size
        var i = 0
        while (i < n && isHexChar(full[i])) i++
        val t = i - (((i - n) % 16 + 16) % 16)
        if (n - t < 32) return fallbackRaw(full)
        // 4) CBC 解密 + PKCS7
        val iv = full.copyOfRange(t, t + 16)
        val pt = aesCbc(full.copyOfRange(t + 16, n), iv, false)
        val pad = pt.last().toInt() and 0xff
        if (pad !in 1..16) return fallbackRaw(pt)
        for (b in pt.size - pad until pt.size) {
            if (pt[b].toInt() and 0xff != pad) return fallbackRaw(pt)
        }
        // 5) 补头重建 JSON（服务端随机切掉了头部）
        return extractJson(pt.copyOfRange(0, pt.size - pad))
    }

    private fun isB64Char(b: Byte): Boolean {
        val c = b.toInt() and 0xff
        return c == 43 /* + */ || c == 47 /* / */ ||
            (c in 48..57) /* 0-9 */ ||
            (c in 65..90) /* A-Z */ ||
            (c in 97..122) /* a-z */
    }

    private fun isHexChar(b: Byte): Boolean {
        val c = b.toInt() and 0xff
        // '0'-'9' 'a'-'f' 'x'
        return (c in 48..57) || (c in 97..102) || c == 120
    }

    private fun tryJson(cand: ByteArray): JSONObject? = try {
        val o = JSONObject(String(cand, Charsets.UTF_8))
        if (o.has("data")) o else null
    } catch (e: Exception) {
        null
    }

    private fun extractJson(pt: ByteArray): JSONObject {
        val maxJ = minOf(16, pt.size)
        // 切口在 msg 内
        if (indexOfBytes(pt, DATA_KEY) >= 0) {
            for (j in 0 until maxJ) {
                tryJson(HEAD_MSG + pt.copyOfRange(j, pt.size))?.let { return it }
            }
        }
        // 切口在 data 值内: 补头从键边界起
        for (j in 0 until maxJ) {
            val frag = pt.copyOfRange(j, pt.size)
            if (frag.isNotEmpty() && frag[0] == '"'.code.toByte()) {
                tryJson(HEAD_DATA + frag)?.let { return it }
            }
            var m = indexOfBytes(frag, KEY_COMMA)
            while (m >= 0) {
                tryJson(HEAD_DATA + frag.copyOfRange(m + 1, frag.size))?.let { return it }
                m = indexOfBytes(frag, KEY_COMMA, m + 1)
            }
        }
        // 切口在 '","data":' 固定区: 按标准头各切口位对齐重建
        for (j in 0 until maxJ) {
            val frag = pt.copyOfRange(j, pt.size)
            for (cut in 0..HEAD_STD.size) {
                if (startsWithBytes(frag, HEAD_STD.copyOfRange(cut, HEAD_STD.size))) {
                    tryJson(HEAD_STD.copyOfRange(0, cut) + frag)?.let { return it }
                }
            }
        }
        return fallbackRaw(pt)
    }

    private fun fallbackRaw(b: ByteArray): JSONObject =
        JSONObject().put("_raw", String(b, Charsets.UTF_8).take(300))

    // ---- 解析接口响应（RSA-1024 块）----

    fun decryptParse(body: ByteArray): String {
        if (body.isNotEmpty() && body[0] == '{'.code.toByte()) return String(body, Charsets.UTF_8)
        val s = String(body, Charsets.UTF_8).filterNot { it.isWhitespace() }
        if (s.isEmpty()) return String(body, Charsets.UTF_8)
        val raw = b64DecodeFix(s)
        val sb = StringBuilder()
        var i = 0
        while (i < raw.size) {
            val end = minOf(i + 128, raw.size)
            val blk = raw.copyOfRange(i, end)
            i = end
            if (blk.size < 128) {
                sb.append(String(blk, Charsets.UTF_8))
                continue
            }
            val m = java.math.BigInteger(1, blk).modPow(RSA_D, RSA_N)
            val mb = m.toByteArray()
            val full = ByteArray(128)
            val src = if (mb.size > 128) mb.copyOfRange(mb.size - 128, mb.size) else mb
            System.arraycopy(src, 0, full, 128 - src.size, src.size)
            if (full[0] == 0.toByte() && full[1] == 2.toByte()) {
                var z = 2
                while (z < 128 && full[z] != 0.toByte()) z++
                if (z < 128) sb.append(String(full, z + 1, 128 - z - 1, Charsets.UTF_8))
            } else {
                sb.append(String(full, Charsets.UTF_8))
            }
        }
        return sb.toString()
    }

    // ---- 对外 API ----

    /** 引导检查, 返回 "ok" 即通 */
    fun boot(): String = withFailover(BuildConfig.PROTO_PATH_BOOT) { url ->
        val conn = openConn(url, "GET")
        HEADERS.forEach { (k, v) -> if (k != "content-type") conn.setRequestProperty(k, v) }
        String(readBody(conn), Charsets.UTF_8)
    }

    /** POST logs 通道并解密响应 */
    fun postLogs(method: String, data: Map<String, Any?> = emptyMap()): JSONObject =
        withFailover(BuildConfig.PROTO_PATH_LOGS) { url ->
            val conn = openConn(url, "POST").apply {
                setDoOutput(true)
                HEADERS.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            conn.outputStream.use { it.write(buildBody(method, data)) }
            decryptLogs(readBody(conn))
        }

    /** GET 任意接口（解析接口等）, 返回原始 body */
    fun getRaw(url: String, extraHeaders: Map<String, String> = emptyMap()): ByteArray {
        val conn = openConn(url, "GET").apply {
            HEADERS.forEach { (k, v) ->
                if (k != "content-type") setRequestProperty(k, v)
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return readBody(conn)
    }
}
