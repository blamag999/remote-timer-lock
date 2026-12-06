package io.github.blamag999.remotetimerlock

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.util.Base64
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal fun Context.preferences() = getSharedPreferences("timer", Context.MODE_PRIVATE)

internal fun Context.isConfigured(): Boolean = preferences().let {
    it.getBoolean("configured", it.contains("pin") && it.contains("url"))
}

class ParentActivity : Activity() {
    private lateinit var layout: LinearLayout
    private var authorized = false
    private var leavingForSettings = false
    private var destination = SETTINGS
    private val prefs get() = preferences()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.statusBarColor = accent
        window.navigationBarColor = ink
        destination = intent.getStringExtra(DESTINATION).takeIf { it == GRANT } ?: SETTINGS
        authenticate()
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < 29) LockService.setParentInForeground(true)
        if (leavingForSettings) {
            leavingForSettings = false
            authenticate()
        }
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        LockService.setParentInForeground(isTopResumedActivity)
    }

    override fun onPause() {
        LockService.setParentInForeground(false)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (authorized && !isFinishing) {
            authorized = false
            authenticate(promptOnly = true)
        }
    }

    private fun render(title: String) {
        layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(26), dp(20), dp(26))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(surface)
            isFillViewport = true
            addView(layout)
        })
        label(title, 30f, true)
    }

    private fun label(value: String, size: Float = 16f, bold: Boolean = false): TextView =
        textLabel(value, size, bold).also {
            it.setPadding(0, dp(7), 0, dp(7))
            layout.addView(it)
        }

    private fun button(value: String, primary: Boolean = false, action: () -> Unit) {
        layout.addView(actionButton(value, primary, action))
    }

    private fun field(title: String, type: Int, value: String = "") = EditText(this).also {
        label(title).apply {
            val id = android.view.View.generateViewId()
            it.id = id
            labelFor = id
        }
        it.inputType = type
        it.isSingleLine = true
        it.setText(value)
        it.setTextColor(ink)
        it.setHintTextColor(muted)
        it.setPadding(dp(12), dp(10), dp(12), dp(10))
        it.background = rounded(tint, 8)
        it.minHeight = dp(46)
        layout.addView(it)
    }

    private fun authenticate(promptOnly: Boolean = false) {
        val saved = prefs.getString("pin", null)
        if (saved == null && !promptOnly) {
            enter()
            return
        }
        if (saved == null) {
            render("Remote Timer Lock")
            button("Tiếp tục", true) { enter() }
            return
        }
        render("Mã xác nhận")
        val credential = field("Mật khẩu hoặc PIN", PASSWORD)
        val status = label("")
        button("Xác nhận", true) {
            if (SystemClock.elapsedRealtime() < retryAt) {
                status.text = "Chờ 30 giây sau lần nhập sai."
                return@button
            }
            val candidate = credential.text.toString()
            credential.text.clear()
            val bytes = Base64.decode(saved, Base64.NO_WRAP)
            if (candidate.length in 1..128 && MessageDigest.isEqual(
                    bytes.copyOfRange(16, bytes.size), derive(candidate, bytes.copyOf(16)))) {
                retryAt = 0L
                enter()
            } else {
                retryAt = SystemClock.elapsedRealtime() + 30_000L
                status.text = "Mã xác nhận sai. Chờ 30 giây để thử lại."
            }
        }
        button("Quay lại") { finish() }
    }

    private fun enter() {
        authorized = true
        if (destination == GRANT) showGrant() else showSettings()
    }

    private fun derive(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, 150_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun showGrant() {
        render("Chọn thời gian sử dụng")
        var selected = 30
        val duration = label("Đã chọn 30 phút")
        val number = field("Số phút tùy chỉnh", InputType.TYPE_CLASS_NUMBER)
        val status = label("")
        for (minutes in listOf(15, 30, 60, 120)) {
            button("$minutes phút") {
                selected = minutes
                number.text.clear()
                duration.text = "Đã chọn $minutes phút"
            }
        }
        button("Xác nhận", true) {
            if (!authorized) return@button
            val input = number.text.toString()
            val minutes = if (input.isEmpty()) selected else input.toIntOrNull()
            val service = LockService.active
            if (minutes == null || minutes !in 1..1440) {
                status.text = "Nhập từ 1 đến 1440 phút."
            } else if (service == null) {
                status.text = "Hãy bật dịch vụ trợ năng trong Cài đặt."
            } else {
                service.prepareLocal(minutes)
                finish()
            }
        }
        button("Quay lại") { finish() }
    }

    private fun showSettings() {
        render("Thiết lập nguyên tắc")
        val serviceStatus = if (LockService.active != null) "Đang bật" else "Đang tắt"
        label("Dịch vụ trợ năng · $serviceStatus", bold = true)
        button("Mở cài đặt trợ năng") {
            openSystem(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        showDeviceAdmin()

        label("Điều khiển từ xa", 20f, true)
        val previousUrl = prefs.getString("url", "").orEmpty()
        val previousToken = prefs.getString("token", "").orEmpty()
        val url = field("URL máy chủ (HTTP LAN hoặc HTTPS)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            previousUrl)
        val token = field("Token thiết bị", PASSWORD)
        if (previousToken.isNotEmpty()) label("Bỏ trống token nếu giữ kết nối hiện tại.", 14f)

        val hasCredential = prefs.contains("pin")
        val code = field(if (hasCredential) "Đổi mã xác nhận" else "Tạo mã xác nhận (tùy chọn)", PASSWORD)
        label(if (hasCredential) "Tối thiểu 8 ký tự. Bỏ trống để giữ mã hiện tại."
            else "Tối thiểu 8 ký tự. Nếu bỏ trống, ai dùng máy cũng có thể mở khóa hoặc vào cài đặt.", 14f)
        val status = label("")
        status.text = LockService.active?.pairingError.orEmpty()
        var saving = false
        button("Hoàn tất cài đặt", true) {
            if (!authorized || saving) return@button
            val service = LockService.active
            if (service == null) {
                status.text = "Bật dịch vụ trợ năng trước khi hoàn tất."
                return@button
            }
            val enteredUrl = url.text.toString().trim()
            val enteredToken = token.text.toString().trim()
            val endpoint = try {
                if (enteredUrl.isEmpty() && enteredToken.isEmpty()) null else Endpoint.parse(
                    enteredUrl, enteredToken.ifEmpty { previousToken })
            } catch (_: Exception) {
                status.text = "Dùng URL HTTP với IP LAN riêng hoặc URL HTTPS, cùng token thiết bị."
                return@button
            }
            val value = code.text.toString()
            if (value.isNotEmpty() && (value.length !in 8..128 || value.isBlank())) {
                status.text = "Nhập mã từ 8 đến 128 ký tự."
                return@button
            }
            val changed = endpoint?.url.orEmpty() != previousUrl || endpoint?.token.orEmpty() != previousToken
            val edit = prefs.edit().putBoolean("configured", true)
            if (endpoint == null) edit.remove("url").remove("token")
            else edit.putString("url", endpoint.url).putString("token", endpoint.token)
            if (endpoint?.token.orEmpty() != previousToken) edit.remove("applied").remove("source")
            if (value.isNotEmpty()) {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                edit.putString("pin", Base64.encodeToString(salt + derive(value, salt), Base64.NO_WRAP))
            }
            fun finishSettings() {
                if (!edit.commit()) {
                    status.text = "Không lưu được cài đặt."
                    return
                }
                service.configurationFinished(changed)
                finish()
            }
            if (endpoint == null) {
                finishSettings()
                return@button
            }
            val client = runCatching { clientId() }.getOrNull()
            if (client == null) {
                status.text = "Không lưu được mã nhận diện máy."
                return@button
            }
            saving = true
            status.text = "Đang kiểm tra token…"
            Thread {
                val result = runCatching { register(endpoint, client) }
                runOnUiThread {
                    saving = false
                    if (isFinishing || !authorized || !status.isAttachedToWindow) return@runOnUiThread
                    val issue = result.exceptionOrNull()
                    if (issue == null) finishSettings()
                    else status.text = (issue as? PairingError)?.message
                        ?: "Không kết nối được máy chủ. Kiểm tra URL và mạng."
                }
            }.start()
        }
        button("Quay lại") { finish() }
    }

    private fun openSystem(intent: Intent) {
        leavingForSettings = true
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            leavingForSettings = false
            label("Hệ thống không có màn hình cấp quyền này.")
        } catch (_: SecurityException) {
            leavingForSettings = false
            label("Hệ thống không cho mở màn hình cấp quyền này.")
        }
    }

    private fun showDeviceAdmin() {
        val manager = getSystemService(DevicePolicyManager::class.java)
        if (manager == null || !packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)) {
            label("Bảo vệ · Thiết bị không hỗ trợ Device Admin")
            return
        }
        if (manager.isDeviceOwnerApp(packageName) || manager.isProfileOwnerApp(packageName)) {
            label("Bảo vệ · Do chế độ thiết bị được quản lý kiểm soát")
            return
        }
        val receiver = ComponentName(this, TimerAdminReceiver::class.java)
        if (manager.isAdminActive(receiver)) {
            label("Bảo vệ chống gỡ trực tiếp · Đang bật", bold = true)
            button("Chuẩn bị gỡ") {
                AlertDialog.Builder(this).setTitle("Tắt bảo vệ chống gỡ?")
                    .setMessage("Sau đó bạn có thể gỡ ứng dụng trong Cài đặt hệ thống.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Tắt bảo vệ") { _, _ ->
                        if (authorized) {
                            manager.removeActiveAdmin(receiver)
                            authorized = false
                            authenticate()
                        }
                    }.show()
            }
        } else {
            label("Bảo vệ chống gỡ trực tiếp · Đang tắt", bold = true)
            button("Bật bảo vệ") {
                openSystem(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, receiver)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_description)))
            }
        }
    }

    companion object {
        internal const val DESTINATION = "destination"
        internal const val SETTINGS = "settings"
        internal const val GRANT = "grant"
        private const val PASSWORD = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        private var retryAt = 0L
    }
}
