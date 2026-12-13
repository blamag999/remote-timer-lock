# Remote Timer Lock

Quy tắc làm việc: [AGENTS.md](AGENTS.md) · Kiểm thử mới nhất: [VERIFICATION.md](VERIFICATION.md) · Ký & phát hành: [docs/release.md](docs/release.md) · Mockup HTML: [Android](docs/android-mockup.html), [Web](docs/web-mockup.html), [Windows](docs/windows-mockup.html).

Web phụ huynh cấp thời gian cho máy tính bảng Android 9+ và PC Windows đã đăng ký. Khi nhận lượt, máy hiện **Bạn được dùng trong … phút** và chỉ đếm ngược sau khi bấm **Bắt đầu**. Khi hết giờ hoặc nhận **Khóa ngay**, máy hiện **Hết thời gian** và khóa.

## Tính năng nguồn 2.1.0 & Windows
- **Android:** Chu kỳ liên lạc mặc định 30s (chỉnh 10–120s trong **Thiết lập → Điều khiển từ xa**). **Khóa & Cập nhật** hỗ trợ chọn ứng dụng ngoại lệ, tạm dừng media (cần quyền truy cập thông báo) và OTA thủ công (`timer-lock-android-vX.Y.Z.apk` / `remote-timer-lock.apk`).
- **Server:** Worker systemd chỉ chạy khi bấm **Kiểm tra cập nhật**, xác minh `rtl-server.json`, chữ ký OpenSSL SHA-256 (`rtl-server.json.sig`) và gói `timer-lock-dashboard-vX.Y.Z.tar.gz`; tự khôi phục bản trước nếu health check lỗi.
- **Thống kê thời lượng ước tính:** Client gửi tên ứng dụng đang hiển thị theo nhịp liên lạc sẵn có (hàng đợi tối đa 128 mốc, gửi tối đa 16 mốc/lần). Server cộng khoảng giữa 2 mốc liên tiếp hợp lệ; không thu thập URL/nội dung màn hình.
- **Windows:** Chi tiết ở [windows/README.md](windows/README.md). Dùng cùng URL API thiết bị, token riêng mỗi PC, cảnh báo trước 5 phút/1 phút và nút **Tắt máy** trên màn hình chặn.

## 1. Cài máy chủ trên Armbian TX3 Mini

Cần Python 3.8+, systemd 247+ và Tailscale. Giải nén gói, vào thư mục chứa `server` và chạy (thay chữ viết hoa bằng cấu hình thật):

```sh
sudo RTL_DEVICE_BIND=IP_LAN_CUA_BAN sh server/install.sh
systemctl status remote-timer-lock --no-pager
sudo ss -ltnp
sudo tailscale serve status
```

Web nghe tại `127.0.0.1:8765`, API thiết bị nghe tại `IP_LAN_CUA_BAN:8766`. Nếu chưa cấu hình Tailscale Serve:

```sh
sudo tailscale serve --bg --https=CONG_HTTPS_CUA_BAN http://127.0.0.1:8765
sudo tailscale serve status
```

- Giới hạn cổng HTTPS quản trị cho thiết bị phụ huynh qua Tailscale vì web không yêu cầu mật khẩu.
- Trong **Quản lý thiết bị**, đặt tên (≤32 ký tự) và token (chữ không dấu, số, `.`, `_`, `-`). Một token chỉ ghép với 1 thiết bị; khi cài lại, bấm **Gỡ kết nối** trên web trước khi nhập lại token.
- APK chỉ chấp nhận HTTP với IPv4 LAN riêng dạng số (hoặc dùng HTTPS).
- Cập nhật: chạy lại `sudo sh server/install.sh` (giữ cấu hình, token, lịch sử). Xem log: `sudo journalctl -u remote-timer-lock -n 50`. Gỡ: `sudo sh server/uninstall.sh`.

## 2. Cài APK trên Fire HD 10

1. Kết nối máy tính bảng vào cùng Wi-Fi LAN với TX3, cài APK (hoặc `adb install -r remote-timer-lock-debug.apk`).
2. Mở app → **Thiết lập nguyên tắc** → bật **Dịch vụ trợ năng**, nhập `http://IP_LAN_CUA_BAN:8766` và token thiết bị.
3. Đặt mã xác nhận (8–128 ký tự; bỏ trống ở lần đầu nếu không cần khóa thao tác **Mở khóa**/**Cài đặt**) → **Hoàn tất cài đặt**.
4. Tùy chọn bật **Bảo vệ chống gỡ trực tiếp** (dùng **Chuẩn bị gỡ** khi cần gỡ).

Bộ đếm Android chỉ trừ giờ khi màn hình bật, kể cả khi đang ở màn hình khóa. Tắt màn hình giữ nguyên thời gian còn lại. Khởi động lại quay về trạng thái khóa. Có thể cấp giờ tại chỗ qua **Mở khóa** khi mất mạng.

## 3. Thử nghiệm nhanh trên thiết bị

1. Trên web: chọn **Tùy chỉnh** → nhập **1** → **Bắt đầu**, kiểm tra máy nhận ở trạng thái **Chờ bắt đầu** (chưa đếm).
2. Bấm **Bắt đầu** trên máy, mở app khác để kiểm tra ô đếm góc trên cho phép chạm xuyên qua.
3. Tắt Wi-Fi và tắt màn hình lâu hơn thời lượng còn lại. Bật màn hình để kiểm tra bộ đếm tiếp tục với số giây còn lại lúc tắt, rồi để máy hết giờ khi màn hình đang bật. Bật mạng lại để kiểm tra báo cáo.
4. Cấp lượt khi ngoại tuyến: vào mạng trước 30 phút phải nhận được; quá 30 phút thành **Không gửi được · Đã hủy**.
5. Thử **Khóa ngay**, **Mở khóa** bằng mã, cấp giờ tại chỗ và khởi động lại khi còn giờ; kiểm tra từ chối token trùng khi ghép 2 thiết bị.

## Build & kiểm thử

Cần JDK 17, Gradle 8.9 và Android SDK Platform/Build-Tools 34.

```sh
gradle -p android :app:assembleDebug
python3 -m unittest discover -s server -v
```

Trên Windows có thể dùng `android/build-offline.ps1`. Chi tiết kết quả kiểm thử xem ở [VERIFICATION.md](VERIFICATION.md).
