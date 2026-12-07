package io.github.blamag999.remotetimerlock

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val repository = "blamag999/remote-timer-lock"
private const val assetName = "remote-timer-lock.apk"
private const val apkMime = "application/vnd.android.package-archive"
private const val maxApkBytes = 50 * 1024 * 1024L

internal data class ApkRelease(val tag: String, val url: URL)

private fun <T> readRelease(initial: URL, limit: Long, read: (InputStream, () -> Unit) -> T): T {
    var url = initial
    val deadline = SystemClock.elapsedRealtime() + if (limit == maxApkBytes) 180_000L else 30_000L
    val checkTransfer = {
        check(!Thread.currentThread().isInterrupted && SystemClock.elapsedRealtime() < deadline)
    }
    repeat(5) {
        checkTransfer()
        require(url.protocol == "https" && url.userInfo == null && (url.port == -1 || url.port == 443))
        require(url.host in setOf("api.github.com", "github.com", "release-assets.githubusercontent.com",
            "objects.githubusercontent.com"))
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            val status = connection.responseCode
            if (status in listOf(301, 302, 303, 307, 308)) {
                url = URL(url, requireNotNull(connection.getHeaderField("Location")))
            } else {
                check(status == 200)
                require(connection.contentLengthLong <= limit)
                return connection.inputStream.use { read(it, checkTransfer) }
            }
        } finally {
            connection.disconnect()
        }
    }
    error("Too many redirects")
}

internal fun findApkRelease(installed: String): ApkRelease? {
    val latest = readRelease(URL("https://api.github.com/repos/$repository/releases/latest"), 262144) { input, checkTransfer ->
        val bytes = ByteArray(262145)
        var size = 0
        while (size < bytes.size) {
            checkTransfer()
            val count = input.read(bytes, size, bytes.size - size)
            if (count < 0) break
            check(count > 0)
            size += count
        }
        require(size < bytes.size)
        JSONObject(String(bytes, 0, size, Charsets.UTF_8))
    }
    val tag = latest.getString("tag_name")
    require(tag.matches(Regex("v?[0-9]+\\.[0-9]+\\.[0-9]+")))
    val target = tag.removePrefix("v").split('.').map(String::toInt)
    val current = installed.split('.').mapNotNull(String::toIntOrNull)
    if (current.size == 3 && compareValuesBy(target, current, { it[0] }, { it[1] }, { it[2] }) <= 0) return null
    val assets = latest.getJSONArray("assets")
    val names = (0 until assets.length()).map { assets.getJSONObject(it).getString("name") }
    val versionedAsset = "timer-lock-android-v${tag.removePrefix("v")}.apk"
    val asset = listOf(versionedAsset, assetName).firstOrNull { it in names } ?: return null
    return ApkRelease(tag, URL("https://github.com/$repository/releases/download/$tag/$asset"))
}

private fun Context.updateFile() = File(cacheDir, assetName)

internal fun Context.downloadApk(release: ApkRelease) {
    val target = updateFile()
    val temporary = File.createTempFile("rtl-update-", ".apk", cacheDir)
    try {
        readRelease(release.url, maxApkBytes) { input, checkTransfer ->
            temporary.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    checkTransfer()
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(count > 0)
                    total += count
                    require(total <= maxApkBytes)
                    output.write(buffer, 0, count)
                }
            }
        }
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = packageManager.getPackageInfo(packageName, flags)
        val candidate = requireNotNull(packageManager.getPackageArchiveInfo(temporary.path, flags))
        require(candidate.packageName == packageName && candidate.longVersionCode > installed.longVersionCode)
        val current = requireNotNull(installed.signingInfo).apkContentsSigners.toSet()
        val next = requireNotNull(candidate.signingInfo).apkContentsSigners.toSet()
        require(current.isNotEmpty() && current == next)
        check(temporary.renameTo(target))
    } finally {
        temporary.delete()
    }
}

internal fun Context.apkInstallIntent() = Intent(Intent.ACTION_VIEW).apply {
    setDataAndType(Uri.parse("content://$packageName.update/$assetName"), apkMime)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

class ApkUpdateProvider : ContentProvider() {
    override fun onCreate() = true
    private fun file(uri: Uri): File {
        require(uri.path == "/$assetName")
        return requireNotNull(context).updateFile()
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        require(mode == "r")
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val apk = file(uri)
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            addRow(columns.map {
                when (it) {
                    OpenableColumns.DISPLAY_NAME -> assetName
                    OpenableColumns.SIZE -> apk.length()
                    else -> null
                }
            })
        }
    }
    override fun getType(uri: Uri) = apkMime
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
}
