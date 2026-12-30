package com.metronome.toolshell

import com.metronome.toolshell.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object ApiClient {
    private val baseUrl: String = BuildConfig.TOOL_SERVER_URL.trimEnd('/')

    private fun open(path: String): HttpURLConnection {
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 30_000
        conn.requestMethod = "GET"
        return conn
    }

    /** 读取后端统一响应 {code,msg,data} 中的 data 对象 */
    fun getJson(path: String): JSONObject {
        val conn = open(path)
        try {
            val code = conn.responseCode
            val body = (if (code >= 400) conn.errorStream else conn.inputStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code != 200) throw IOException("请求失败 HTTP $code")
            val root = JSONObject(body)
            val bizCode = root.optInt("code", 500)
            if (bizCode != 200) throw IOException(root.optString("msg", "请求失败"))
            return root.optJSONObject("data") ?: throw IOException("响应缺少 data")
        } finally {
            conn.disconnect()
        }
    }

    fun getArray(path: String): JSONArray {
        val conn = open(path)
        try {
            val code = conn.responseCode
            val body = (if (code >= 400) conn.errorStream else conn.inputStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code != 200) throw IOException("请求失败 HTTP $code")
            val root = JSONObject(body)
            val bizCode = root.optInt("code", 500)
            if (bizCode != 200) throw IOException(root.optString("msg", "请求失败"))
            return root.optJSONArray("data") ?: JSONArray()
        } finally {
            conn.disconnect()
        }
    }

    /** 下载 zip 并逐字节校验 SHA-256 与 hash 一致；不一致则删除文件并抛错 */
    fun download(path: String, dest: File, expectedHash: String): Long {
        val conn = open(path)
        try {
            if (conn.responseCode != 200) throw IOException("下载失败 HTTP ${conn.responseCode}")
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val buf = ByteArray(64 * 1024)
            dest.parentFile?.mkdirs()
            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(dest).use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        digest.update(buf, 0, n)
                        out.write(buf, 0, n)
                        total += n
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expectedHash, ignoreCase = true)) {
                dest.delete()
                throw IOException("工具包 hash 校验失败：期望 $expectedHash，实际 $actual")
            }
            return total
        } catch (e: IOException) {
            dest.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }
}
