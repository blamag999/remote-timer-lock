package io.github.blamag999.remotetimerlock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.net.HttpURLConnection
import java.net.URL

internal object StudyIllustrations {
    private val pathPattern = Regex("art/[0-9]{3,5}\\.png")
    private val memory = LruCache<String, Bitmap>(32)

    fun supports(value: String) = pathPattern.matches(value)

    fun get(context: Context, path: String): Bitmap {
        require(supports(path))
        memory.get(path)?.let { return it }
        val file = context.cacheDir.resolve("study-" + path.substringAfter('/'))
        val data = if (file.exists() && file.length() in 1..65536) file.readBytes() else {
            val url = URL("https://raw.githubusercontent.com/blamag999/remote-timer-lock/main/learning/$path")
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
                        require(bytes.size() + count <= 65536)
                        bytes.write(buffer, 0, count)
                    }
                    bytes.toByteArray()
                }
            } finally { connection.disconnect() }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        require(bounds.outWidth in 1..640 && bounds.outHeight in 1..640)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(data, 0, data.size))
        runCatching { if (!file.exists()) file.writeBytes(data) }
        memory.put(path, bitmap)
        return bitmap
    }
}
