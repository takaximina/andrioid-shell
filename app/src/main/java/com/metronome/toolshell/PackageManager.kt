package com.metronome.toolshell

import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * 按 code/hash 管理本地工具包目录。
 * 命中 files/tools/<code>/<hash>/index.html 时直接复用，不请求下载。
 */
object PackageManager {
    private val codeRegex = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")
    private val hashRegex = Regex("^[0-9a-f]{64}$")

    fun localDir(filesDir: File, code: String, hash: String): File {
        if (!codeRegex.matches(code)) throw IOException("非法工具编码：$code")
        if (!hashRegex.matches(hash)) throw IOException("非法工具包 hash：$hash")
        return File(File(File(filesDir, "tools"), code), hash)
    }

    fun ensurePackage(filesDir: File, code: String, hash: String): File {
        val dir = localDir(filesDir, code, hash)
        if (File(dir, "index.html").isFile) return dir

        val tempZip = File(dir.parentFile, ".download-$hash.zip")
        val staging = File(dir.parentFile, ".staging-$hash")
        var success = false
        try {
            ApiClient.download("/client/tools/$code/packages/$hash", tempZip, hash)
            staging.deleteRecursively()
            unzipSafely(tempZip, staging)
            dir.deleteRecursively()
            if (!staging.renameTo(dir)) throw IOException("工具包目录切换失败：$dir")
            success = true
            return dir
        } finally {
            tempZip.delete()
            if (!success) staging.deleteRecursively()
        }
    }

    /** 解压并阻止 zip slip 路径穿越 */
    private fun unzipSafely(zip: File, target: File) {
        target.mkdirs()
        val root = target.canonicalPath
        ZipInputStream(zip.inputStream().buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val out = File(target, entry.name)
                val outPath = out.canonicalPath
                if (!outPath.startsWith(root + File.separator) && outPath != root) {
                    throw IOException("工具包包含非法路径：${entry.name}")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    val buf = ByteArray(64 * 1024)
                    out.outputStream().buffered().use { fos ->
                        while (true) {
                            val n = zis.read(buf)
                            if (n < 0) break
                            fos.write(buf, 0, n)
                        }
                    }
                }
                zis.closeEntry()
            }
        }
    }
}
