package io.github.blamag999.remotetimerlock

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.util.Base64
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal fun Context.preferences() = getSharedPreferences("timer", Context.MODE_PRIVATE)

class ParentActivity : Activity() {
    private lateinit var layout: LinearLayout
    private var authorized = false
    private val prefs get() = preferences()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        show()
    }

    override fun onStop() {
        super.onStop()
        if (authorized) {
            authorized = false
            show()
        }
    }

    private fun render() {
        layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        setContentView(ScrollView(this).apply { addView(layout) })
    }

    private fun label(value: String) = TextView(this).also {
        it.text = value
        it.textSize = 18f
        layout.addView(it)
    }

    private fun button(value: String, action: () -> Unit) {
        layout.addView(Button(this).apply {
            text = value
            setOnClickListener { action() }
        })
    }

    private fun field(hintText: String, type: Int, value: String = "") = EditText(this).also {
        it.hint = hintText
        it.inputType = type
        it.isSingleLine = true
        it.setText(value)
        layout.addView(it)
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 150_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun show() {
        render()
        label("Remote Timer Lock")
        val saved = prefs.getString("pin", null)
        if (saved == null) {
            label("Thiết lập PIN phụ huynh từ 6 đến 12 chữ số.")
            val pin = field("PIN mới", PIN_TYPE)
            val confirm = field("Nhập lại PIN", PIN_TYPE)
            val status = label("")
            button("Tạo PIN") {
                val value = pin.text.toString()
                if (!value.matches(Regex("[0-9]{6,12}")) || value != confirm.text.toString()) {
                    status.text = "Kiểm tra độ dài và nhập lại PIN."
                    return@button
                }
                val salt = SecureRandom().generateSeed(16)
                val verifier = Base64.encodeToString(salt + derive(value, salt), Base64.NO_WRAP)
                if (!prefs.edit().putString("pin", verifier).commit()) {
                    status.text = "Không lưu được PIN."
                    return@button
                }
                settings()
            }
            return
        }

        val pin = field("PIN phụ huynh", PIN_TYPE)
        val status = label("")
        button("Xác thực") {
            if (SystemClock.elapsedRealtime() < retryAt) {
                status.text = "Chờ 30 giây sau lần nhập sai."
                return@button
            }
            val candidate = pin.text.toString()
            pin.text.clear()
            val bytes = Base64.decode(saved, Base64.NO_WRAP)
            if (candidate.matches(Regex("[0-9]{6,12}")) &&
                MessageDigest.isEqual(bytes.copyOfRange(16, bytes.size), derive(candidate, bytes.copyOf(16)))) {
                retryAt = 0
                settings()
            } else {
                retryAt = SystemClock.elapsedRealtime() + 30_000L
                status.text = "PIN sai. Chờ 30 giây để thử lại."
            }
        }
    }

    private fun settings() {
        authorized = true
        render()
        label("Dịch vụ khóa " + if (LockService.active != null) "đang hoạt động" else "đang tắt")
        val status = label("")
        button("Mở khẩn cấp 15 phút") {
            val service = LockService.active
            if (service == null) {
                status.text = "Hãy bật dịch vụ trợ năng trước."
            } else {
                service.emergencyUnlock()
                finish()
            }
        }
        val url = field("Địa chỉ HTTPS của máy chủ", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            prefs.getString("url", "").orEmpty())
        val token = field("Token thiết bị", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        button("Lưu kết nối") {
            val endpoint = try {
                Endpoint.parse(url.text.toString(), token.text.toString().trim().ifEmpty {
                    prefs.getString("token", "").orEmpty()
                })
            } catch (_: Exception) {
                status.text = "Kiểm tra địa chỉ HTTPS và token thiết bị."
                return@button
            }
            val changed = endpoint.url != prefs.getString("url", null) || endpoint.token != prefs.getString("token", null)
            if (changed && !prefs.edit().putString("url", endpoint.url).putString("token", endpoint.token)
                    .remove("applied").commit()) {
                status.text = "Không lưu được kết nối."
                return@button
            }
            if (changed) LockService.active?.reloadConnection()
            token.text.clear()
            status.text = "Đã lưu kết nối."
        }
        button("Mở cài đặt trợ năng") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        showDeviceAdmin()
    }

    private fun showDeviceAdmin() {
        val manager = getSystemService(DevicePolicyManager::class.java)
        if (manager == null || !packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)) {
            label("Thiết bị không hỗ trợ quyền quản trị ứng dụng.")
            return
        }
        val receiver = ComponentName(this, TimerAdminReceiver::class.java)
        if (manager.isDeviceOwnerApp(packageName) || manager.isProfileOwnerApp(packageName)) {
            label("Quyền quản trị do chế độ thiết bị được quản lý kiểm soát.")
            return
        }
        if (manager.isAdminActive(receiver)) {
            label("Bảo vệ chống gỡ trực tiếp đang bật.")
            button("Chuẩn bị gỡ") {
                AlertDialog.Builder(this)
                    .setTitle("Tắt bảo vệ chống gỡ?")
                    .setMessage("Sau đó bạn có thể gỡ Remote Timer Lock trong Cài đặt hệ thống.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Tắt bảo vệ") { _, _ ->
                        if (authorized) {
                            manager.removeActiveAdmin(receiver)
                            authorized = false
                            show()
                        }
                    }.show()
            }
            return
        }
        label("Bảo vệ chống gỡ trực tiếp đang tắt.")
        val status = label("")
        button("Bật bảo vệ chống gỡ trực tiếp") {
            val request = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, receiver)
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_description))
            try {
                startActivity(request)
            } catch (_: ActivityNotFoundException) {
                status.text = "Fire OS hoặc Android không mở được màn hình cấp quyền quản trị."
            } catch (_: SecurityException) {
                status.text = "Hệ thống không cho cấp quyền quản trị cho ứng dụng này."
            }
        }
    }

    companion object {
        private const val PIN_TYPE = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        private var retryAt = 0L
    }
}
