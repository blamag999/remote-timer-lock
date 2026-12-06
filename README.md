# Remote Timer Lock

Remote Timer Lock quản lý thời gian sử dụng một máy tính bảng Android 9 trở lên. Phụ huynh dùng web tiếng Việt để cấp 15, 30, 60, 120 phút hoặc nhập từ 1 đến 1440 phút, gửi lệnh khóa và xem xác nhận của thiết bị.

Mỗi lượt cấp mới đặt lại thời hạn tính từ lúc máy tính bảng nhận lệnh. Đồng hồ `SystemClock.elapsedRealtime()` tính cả thời gian ngủ và chạy độc lập với Wi-Fi, máy chủ và giờ hệ thống. Sau khi Android khởi động lại hoặc tạo lại dịch vụ khóa, bộ đếm bắt đầu ở 0. Khi màn hình ngủ qua thời hạn, lớp chặn được áp dụng khi dịch vụ có thể xử lý sự kiện trở lại.

## Cài máy chủ trên Armbian TX3 Mini

Cần Python 3.8 trở lên, systemd 247 trở lên và TX3, điện thoại phụ huynh, máy tính bảng có thể truy cập cùng tailnet. Chạy từ thư mục gốc của mã nguồn đã giải nén hoặc clone.

```sh
sudo sh server/install.sh
sudo tailscale serve --bg http://127.0.0.1:8765
sudo tailscale serve status
sudo cat /etc/remote-timer-lock/config.json
```

Dùng URL HTTPS do Tailscale in ra. Bật HTTPS cho tailnet nếu được yêu cầu. Python chỉ lắng nghe loopback. Nếu cổng 8765 đang được dùng, chọn cổng khác trong lần cài đầu bằng `sudo RTL_PORT=8766 sh server/install.sh` và thay cổng trong lệnh Serve. Trên điện thoại phụ huynh, mở URL HTTPS và nhập `admin_token`. Chỉ nhập `device_token` trên máy tính bảng. Giữ riêng hai mã và PIN. [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve)

Chạy lại `sudo sh server/install.sh` từ mã nguồn mới để cập nhật và giữ cấu hình cùng số thứ tự lệnh. Xem trạng thái bằng `systemctl status remote-timer-lock` và nhật ký bằng `sudo journalctl -u remote-timer-lock -n 50`.

Gỡ máy chủ bằng `sudo sh server/uninstall.sh`. Script giữ cấu hình, dữ liệu số thứ tự lệnh và cấu hình Tailscale. Có thể tắt riêng đích Serve nếu nó chỉ phục vụ ứng dụng này bằng `sudo tailscale serve --bg http://127.0.0.1:8765 off` với đúng cổng đã cấu hình. Giữ file trạng thái khi khôi phục cùng một thiết bị. Nếu mất file hoặc khôi phục từ bản cũ, đổi token thiết bị trên server, khởi động lại dịch vụ và lưu token mới trong APK để ghép lại.

## Cài APK trên Fire HD 10

1. Kết nối máy tính bảng với tailnet và mở URL HTTPS trong trình duyệt để kiểm tra DNS và chứng chỉ. Nếu không có GMS, dùng APK Android chính thức từ trang gói Tailscale. [Gói Tailscale chính thức](https://dl.tailscale.com/stable/)
2. Cài APK Remote Timer Lock từ ứng dụng quản lý tệp hoặc dùng `adb install remote-timer-lock-debug.apk` khi USB debugging đã được phụ huynh bật.
3. Mở Remote Timer Lock, tạo PIN phụ huynh 6–12 chữ số, nhập URL HTTPS và `device_token`, rồi chọn **Lưu kết nối**.
4. Chọn **Mở cài đặt trợ năng**, bật dịch vụ **Remote Timer Lock**, rồi về màn hình chính. Trong web, chờ **Trực tuyến**. Thử cấp 1 phút qua mục tùy chỉnh, rồi mở một ứng dụng giải trí. Khi hết giờ, bấm **Phụ huynh** trên lớp chặn hoặc mở biểu tượng Remote Timer Lock để dùng PIN và mở khẩn cấp 15 phút.

Fire HD 10 đời 2021 thuộc Fire OS 7, tương ứng Android 9/API 28. Tên mục cài đặt và khả năng hệ thống khởi chạy lại dịch vụ trợ năng tùy firmware. Trên Android mới hơn, cài APK ngoài cửa hàng có thể yêu cầu chủ thiết bị cho phép cài đặt bị hạn chế qua giao diện Android. [Thông số Fire HD 10](https://www.developer.amazon.com/docs/device-specs/ft-identify-tablet-devices)

### Bật bảo vệ chống gỡ trực tiếp

1. Trong Remote Timer Lock, nhập PIN phụ huynh và chọn **Bật bảo vệ chống gỡ trực tiếp**.
2. Đọc màn hình cấp quyền **Device Admin** của hệ thống và chọn bật. Quay về ứng dụng, nhập PIN để kiểm tra trạng thái.
3. Khi cần gỡ, nhập PIN và chọn **Chuẩn bị gỡ**, xác nhận **Tắt bảo vệ**, rồi gỡ ứng dụng trong Cài đặt hệ thống.

Android yêu cầu ngừng quyền Device Admin trước khi gỡ trực tiếp. Nếu tắt quyền từ Cài đặt hệ thống, ứng dụng chỉ có thể cung cấp lời cảnh báo. Fire OS vẫn quản lý xác nhận thu hồi Device Admin và Trợ năng. Tính năng này không yêu cầu quyền xóa thiết bị, đặt mật khẩu hệ thống hay khóa màn hình. [Android Device Admin](https://developer.android.com/work/device-admin)

## Hành vi và giới hạn

- Khi trực tuyến và hệ điều hành cho chạy dịch vụ, thiết bị hỏi lệnh mỗi 5 giây. Web đánh dấu ngoại tuyến sau 18 giây không có báo cáo. Lệnh mở hết hiệu lực sau 15 giây hoặc khi thiết bị sang phiên khác. Lệnh khóa được giữ để áp dụng khi kết nối lại, trừ khi có lệnh mới hơn thay thế. Web chỉ xác nhận sau khi thiết bị báo đã áp dụng lệnh.
- PIN bảo vệ phần cấu hình, mở khẩn cấp và nút chuẩn bị gỡ trong ứng dụng. Cài đặt Android, giao diện gọi khẩn cấp, thông báo hệ thống và cơ chế thu hồi quyền vẫn do Android quản lý.
- Lớp chặn dựa trên sự kiện chuyển cửa sổ. Launcher, Cài đặt và các thành phần hệ thống thiết yếu được phép hoạt động. Hãy kiểm tra hệ thống điều hướng, cửa sổ khẩn cấp, đa cửa sổ và các giao diện riêng của Amazon trên firmware cụ thể. Nếu Accessibility bị tắt, ứng dụng bị buộc dừng hay Fire OS không chạy dịch vụ, lớp chặn không hoạt động.
- Ứng dụng không đọc nội dung cửa sổ. Báo cáo máy chủ gồm phiên kết nối, số lệnh đã áp dụng và số giây còn lại. Mỗi bộ cài máy chủ ghép với một máy tính bảng.

## Build và kiểm thử

Bản build Gradle cần JDK 17, Gradle 8.9 và Android SDK Platform/Build-Tools 34. Cấu hình `ANDROID_HOME` đến SDK.

```sh
gradle -p android :app:assembleDebug
python3 -m unittest discover -s server -v
```

APK Gradle ở `android/app/build/outputs/apk/debug/app-debug.apk`. Trên Windows, nếu thiếu plugin Kotlin trong cache, `android/build-offline.ps1` có thể dùng trình biên dịch Kotlin 1.9.23 đi kèm bản phân phối Gradle 8.9. Script nhận các tham số `-Sdk`, `-GradleHome`, `-Output` và `-DebugKeystore`. Bản APK bàn giao dùng chữ ký kiểm thử. Các bản nâng cấp tại chỗ cần cùng khóa ký. Hãy dùng khóa riêng ổn định nếu vận hành lâu dài.

Trên Fire HD 10, kiểm tra lần lượt mở ứng dụng khi khóa, cấp 1 phút, cắt Wi-Fi, ngủ quá thời hạn rồi đánh thức, khởi động lại khi còn thời gian, khóa từ xa, mở khẩn cấp offline, và vào Cài đặt hoặc thu hồi Accessibility. Trên TX3, khởi động lại dịch vụ trong lúc có lệnh, kiểm tra URL HTTPS từ Fire HD và điện thoại và đối chiếu xác nhận lệnh.

Để kiểm thử Device Admin trên Fire HD 10, cập nhật APK bằng `adb install -r remote-timer-lock-debug.apk`, bật bảo vệ và thử gỡ qua Cài đặt. Kiểm tra Fire OS yêu cầu tắt Device Admin trước khi gỡ. Sau đó kiểm tra cả đường **Chuẩn bị gỡ** có PIN trong app và đường thu hồi hợp lệ trong Cài đặt hệ thống.

## Nguồn tham khảo

- [Android AccessibilityService](https://developer.android.com/guide/topics/ui/accessibility/views/service)
- [Android DevicePolicyManager](https://developer.android.com/reference/android/app/admin/DevicePolicyManager)
- [Tailscale trên Android](https://tailscale.com/docs/install/android)
