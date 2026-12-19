package io.github.blamag999.remotetimerlock

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.OpenableColumns
import org.json.JSONArray
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private const val repository = "blamag999/remote-timer-lock"
private const val assetName = "remote-timer-lock.apk"
private const val apkMime = "application/vnd.android.package-archive"
private const val maxApkBytes = 50 * 1024 * 1024L

internal class ApkUpdateException(message: String) : Exception(message)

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
            connection.readTimeout = if (limit == maxApkBytes) 30000 else 10000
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

internal fun findApkRelease(installed: String, channel: String): ApkRelease? {
    val catalogLimit = 4 * 1024 * 1024
    val catalog = readRelease(URL("https://api.github.com/repos/$repository/releases?per_page=50"),
        catalogLimit.toLong()) { input, checkTransfer ->
        val bytes = ByteArray(catalogLimit + 1)
        var size = 0
        while (size < bytes.size) {
            checkTransfer()
            val count = input.read(bytes, size, bytes.size - size)
            if (count < 0) break
            check(count > 0)
            size += count
        }
        require(size < bytes.size)
        JSONArray(String(bytes, 0, size, Charsets.UTF_8))
    }
    val pattern = Regex("${Regex.escape(channel)}-v(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})")
    val current = installed.split('.').map(String::toInt)
    require(current.size == 3)
    var bestVersion = current
    var best: ApkRelease? = null
    for (index in 0 until catalog.length()) {
        val release = catalog.getJSONObject(index)
        val tag = release.optString("tag_name")
        val match = pattern.matchEntire(tag) ?: continue
        if (!release.optBoolean("immutable") || release.optBoolean("draft", true) ||
            release.optBoolean("prerelease", true)) continue
        val version = match.groupValues.drop(1).map(String::toInt)
        if (compareValuesBy(version, bestVersion, { it[0] }, { it[1] }, { it[2] }) <= 0) continue
        val name = "timer-lock-$channel-v${tag.removePrefix("$channel-v")}.apk"
        val url = "https://github.com/$repository/releases/download/$tag/$name"
        val assets = release.optJSONArray("assets") ?: continue
        if ((0 until assets.length()).any {
            val asset = assets.getJSONObject(it)
            asset.optString("name") == name && asset.optString("state") == "uploaded" &&
                asset.optString("browser_download_url") == url
        }) {
            bestVersion = version
            best = ApkRelease(tag, URL(url))
        }
    }
    return best
}

private fun Context.updateFile() = File(cacheDir, assetName)

internal fun Context.downloadApk(release: ApkRelease) {
    val target = updateFile()
    val temporary = File.createTempFile("rtl-update-", ".apk", cacheDir)
    try {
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
        } catch (_: Exception) {
            throw ApkUpdateException("Lỗi kết nối khi tải APK. Kiểm tra mạng và thử lại.")
        }
        @Suppress("DEPRECATION")
        val installedFlags = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        val installed = packageManager.getPackageInfo(packageName, installedFlags)
        val candidate = packageManager.getPackageArchiveInfo(temporary.path, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: throw ApkUpdateException("Tệp APK tải về không hợp lệ.")
        if (candidate.packageName != packageName || candidate.longVersionCode <= installed.longVersionCode) {
            throw ApkUpdateException("Phiên bản APK không hợp lệ hoặc không mới hơn.")
        }
        val current = installed.signerDigests()
        @Suppress("DEPRECATION")
        val next = candidate.signerDigests().ifEmpty {
            packageManager.getPackageArchiveInfo(temporary.path, PackageManager.GET_SIGNATURES)?.signerDigests().orEmpty()
        }
        if (next.isEmpty()) {
            throw ApkUpdateException("Không đọc được chữ ký từ tệp APK tải về.")
        }
        if (current.isEmpty() || current != next) {
            throw ApkUpdateException("Chữ ký APK không khớp với bản đang cài.")
        }
        if (!temporary.renameTo(target)) {
            throw ApkUpdateException("Không lưu được tệp APK tạm.")
        }
    } finally {
        temporary.delete()
    }
}

private fun PackageInfo.signerDigests(): Set<String> {
    @Suppress("DEPRECATION")
    val signers = signingInfo?.apkContentsSigners?.takeIf { it.isNotEmpty() }
        ?: signatures?.takeIf { it.isNotEmpty() }
        ?: return emptySet()
    val sha = MessageDigest.getInstance("SHA-256")
    return signers.map { sig ->
        sha.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
    }.toSet()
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

// Stage the verified APK while still on the download worker. The system owns
// the bytes during confirmation, even if the provider process is reclaimed.
internal fun Context.stageUpdate(): PackageInstaller.Session {
    val installer = packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
    params.setAppPackageName(packageName)
    if (Build.VERSION.SDK_INT >= 31) {
        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
    }
    val id = installer.createSession(params)
    try {
        installer.openSession(id).use { session ->
            updateFile().inputStream().use { input ->
                session.openWrite("base.apk", 0, input.channel.size()).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }
        }
        return installer.openSession(id)
    } catch (error: Exception) {
        runCatching { installer.abandonSession(id) }
        throw error
    }
}

internal fun Context.confirmUpdate(session: PackageInstaller.Session) {
    val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
    val callback = PendingIntent.getBroadcast(this, 0, Intent(this, InstallResult::class.java), flags)
    session.commit(callback.intentSender)
}

class InstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_SUCCESS || status == PackageInstaller.STATUS_FAILURE_ABORTED) return
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val prompt = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (prompt != null && runCatching {
                context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess) return
        }
        context.recordError("ota_install", status)
        Toast.makeText(context, "Không cài được bản cập nhật (mã Android $status).", Toast.LENGTH_LONG).show()
    }
}
