package io.github.blamag999.remotetimerlock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.net.HttpURLConnection
import java.net.URL

internal object StudyIllustrations {
    private val pathPattern = Regex("art/[0-9]{3,5}\\.png")
    private val youngArtPattern = Regex("art/20[0-9]{3}\\.png")
    private val memory = LruCache<String, Bitmap>(32)

    fun supports(value: String) = pathPattern.matches(value)

    fun get(context: Context, path: String): Bitmap {
        require(supports(path))
        memory.get(path)?.let { return it }
        val file = context.cacheDir.resolve("study-" + path.substringAfter('/'))
        fun decode(data: ByteArray): Bitmap {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            require(bounds.outWidth in 1..640 && bounds.outHeight in 1..640)
            return requireNotNull(BitmapFactory.decodeByteArray(data, 0, data.size))
        }
        val youngArt = youngArtPattern.matches(path)
        val maxBytes = if (youngArt) 163840 else 65536
        if (file.length() in 1..maxBytes.toLong()) {
            runCatching { decode(file.readBytes()) }.getOrNull()?.let {
                memory.put(path, it)
                return it
            }
        }
        val data = run {
            val branch = if (youngArt) "rc" else "main"
            val url = URL("https://raw.githubusercontent.com/blamag999/remote-timer-lock/$branch/learning/$path")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 4000
                connection.readTimeout = 4000
                require(connection.responseCode == 200)
                connection.inputStream.use {
                    val bytes = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    while (true) {
                        val count = it.read(buffer)
                        if (count < 0) break
                        require(bytes.size() + count <= maxBytes)
                        bytes.write(buffer, 0, count)
                    }
                    bytes.toByteArray()
                }
            } finally { connection.disconnect() }
        }
        val bitmap = decode(data)
        runCatching {
            val temp = java.io.File.createTempFile("image-", ".tmp", context.cacheDir)
            try {
                temp.writeBytes(data)
                check(temp.renameTo(file))
            } finally { temp.delete() }
            val files = context.cacheDir.listFiles { f ->
                f.name.startsWith("study-") && f.name.endsWith(".png")
            }.orEmpty()
            if (files.size > 128) files.sortedByDescending { it.lastModified() }.drop(128).forEach { it.delete() }
        }
        memory.put(path, bitmap)
        return bitmap
    }
}
