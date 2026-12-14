# Remote Timer Lock

Quy tắc làm việc: [AGENTS.md](AGENTS.md) · Kiểm thử mới nhất: [VERIFICATION.md](VERIFICATION.md) · Ký & phát hành: [docs/release.md](docs/release.md) · Mockup HTML: [Android](docs/android-mockup.html), [Web](docs/web-mockup.html), [Windows](docs/windows-mockup.html).

Web phụ huynh cấp thời gian cho máy tính bảng Android 9+ và PC Windows đã đăng ký. Khi nhận lượt, máy hiện **Bạn được dùng trong … phút** và chỉ đếm ngược sau khi bấm **Bắt đầu**. Khi hết giờ hoặc nhận **Khóa ngay**, máy hiện **Hết thời gian** và khóa.

## Tính năng nguồn 2.1.0 & Windows
- **Android:** Chu kỳ liên lạc mặc định 30s (chỉnh 10–120s trong **Thiết lập → Điều khiển từ xa**). **Khóa & Cập nhật** hỗ trợ chọn ứng dụng ngoại lệ, tạm dừng media (cần quyền truy cập thông báo) và OTA thủ công (`timer-lock-android-vX.Y.Z.apk` / `remote-timer-lock.apk`).
- **Server:** Worker systemd chỉ chạy khi bấm **Kiểm tra cập nhật**, xác minh `rtl-server.json`, chữ ký OpenSSL SHA-256 (`rtl-server.json.sig`) và gói `timer-lock-dashboard-vX.Y.Z.tar.gz`; tự khôi phục bản trước nếu health check lỗi.
- **Thống kê thời lượng ước tính:** Android ghi mốc khi ứng dụng đổi và dùng thời gian đã tiêu thụ của đồng hồ. Windows kiểm tra ứng dụng theo nhịp hiện bộ đếm. Hai client gửi mốc theo nhịp liên lạc sẵn có (hàng đợi tối đa 128 mốc, gửi tối đa 16 mốc/lần). Server cộng khoảng giữa 2 mốc liên tiếp hợp lệ; không thu thập URL/nội dung màn hình.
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

Sau khi xác thực, chọn **Cấp thời gian mở khóa** trong Cài đặt hoặc tích **Cấp thời gian mở khóa sau khi lưu** khi thiết lập lần đầu. Chọn 30, 60 hoặc nhập 1–1440 phút. Xác nhận thay thế lượt hiện tại. Đồng hồ chạy khi bấm **Bắt đầu**.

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

## Báo cáo lỗi qua Google Apps Script (tùy chọn)

Android và Windows gửi mã lỗi theo nhịp liên lạc hiện có. Server chuyển tiếp trong RAM, không ghi báo cáo vào tệp trạng thái. Google Sheets giữ tối đa **100 báo cáo nhận gần nhất của tất cả thiết bị** trong trang tính `Errors`. Giới hạn áp dụng cho các dòng dữ liệu đang hiển thị trong bảng, không kiểm soát lịch sử phiên bản của Google. Không cần mở dashboard.

1. Tạo Google Sheet riêng tư mới. Sao chép ID nằm giữa `/d/` và `/edit` trên thanh địa chỉ. Mở **Tiện ích mở rộng → Apps Script** và dán nội dung [Code.gs](google/Code.gs).
2. Tạo khóa ngẫu nhiên bằng `openssl rand -hex 32`. Mở **Project Settings → Script properties** và đặt `SHEET_ID` bằng ID vừa lấy, `ERROR_SECRET` bằng khóa. Không gửi khóa qua chat, không đưa vào mã nguồn.
3. Chọn **Deploy → New deployment → Web app**. Chạy với tư cách chủ sở hữu và cho phép **Anyone** truy cập URL để server gọi được. Cấp quyền Google Sheets khi được hỏi. Web App chỉ nhận POST có chữ ký HMAC hợp lệ trong 5 phút. Giữ bảng tính ở chế độ riêng tư. Nếu tổ chức chặn truy cập ẩn danh, không dùng cấu hình này.
4. Sao chép URL triển khai kết thúc bằng `/exec`. Thêm hai trường sau vào đối tượng JSON hiện có trong `/etc/remote-timer-lock/config.json`, giữ nguyên các trường khác và thay giá trị mẫu tại máy chủ.

   ```json
   {
     "error_webapp": "URL_WEB_APP_CUA_BAN",
     "error_secret": "KHOA_NGAU_NHIEN_CUA_BAN"
   }
   ```

5. Đồng bộ giờ hệ thống và chạy `sudo systemctl restart remote-timer-lock`. Sau khi cài client và server hỗ trợ tính năng này, thử ngắt mạng thiết bị qua một lần đồng bộ rồi nối lại. Kiểm tra dòng `network` trên trang `Errors` và đối chiếu **Mã thiết bị** trên dashboard. Để tắt chuyển tiếp, bỏ hai trường trên rồi khởi động lại dịch vụ.

Mỗi máy giữ tối đa 100 sự kiện chưa xác nhận, bỏ sự kiện cũ nhất khi đầy. Khi không có cấu hình Google hoặc Google không phản hồi, máy vẫn giữ hàng đợi. Khi đổi máy chủ hoặc token, hàng đợi cũ bị xóa. Các lỗi giống nhau liên tiếp được gộp trong 5 phút. Báo cáo gồm ID ngẫu nhiên, mã thiết bị, nền tảng, phiên bản client lúc gửi, thời điểm, loại sự kiện và mã số. Không gửi tên máy, URL, token, PIN hay nội dung ngoại lệ.

- `network`, `pairing` là lỗi đồng bộ và ghép nối. `ota_check`, `ota_download`, `ota_install` là lỗi kiểm tra, tải hoặc cài cập nhật.
- Trên Android, `accessibility_disconnect` ghi nhận lúc hệ thống gọi onUnbind, kể cả khi chủ động tắt dịch vụ. `overlay_attach` và `overlay_resize` là lỗi lớp phủ. `timer_restore` đánh dấu lượt được khôi phục.
- `process_exit` dùng mã ApplicationExitInfo trên Android 11 trở lên. Mã 3 là thiếu bộ nhớ, 4 và 5 là sự cố ứng dụng, 6 là không phản hồi. Nếu Android dừng tiến trình đột ngột, dữ liệu chỉ có thể gửi sau khi dịch vụ kết nối lại.

### Thời gian dùng ứng dụng trên Personal Hub

Cập nhật bộ nhận [Code.gs](google/Code.gs) trước, sau đó cập nhật server, client và Personal Hub. Khi đã cấu hình chuyển tiếp Google, cùng bảng tính có thêm trang `Usage` lưu các lượt lâu dài, không tự xóa lượt cũ. Chỉ trang `Errors` giới hạn 100 báo cáo lỗi. Dữ liệu gồm mã thiết bị, nền tảng, phiên bản, mốc đồng bộ, mã lượt, số phút cấp từ xa, tên ứng dụng và thời gian dùng ước tính. Không chia sẻ bảng tính công khai.

Server gửi tổng lũy kế theo mã lượt, thường mỗi hai phút nếu có dữ liệu mới và khi nhận mốc kết thúc. Gửi lại cùng lượt sẽ cập nhật dòng cũ. Không tạo tệp hàng đợi mới trên server. Nếu server khởi động lại trước khi chuyển tiếp thành công, lượt đã kết thúc có thể thiếu trên Google. Dashboard Timer Lock vẫn dùng lịch sử cục bộ sẵn có.

Với lệnh cấp từ xa còn trong lịch sử, tổng thời gian mới ghi nhận của các ứng dụng trong cùng lệnh không vượt số phút cấp. Lượt cấp tại máy dùng đồng hồ của client. Thời gian ở màn hình chính, ứng dụng bị loại trừ, mất mốc hoặc đổi app quá nhanh có thể làm tổng thấp hơn thời gian cấp. Báo cáo cũ vượt giới hạn được đánh dấu để kiểm tra, không sửa ngược dữ liệu.

Với server 2.2.0, cập nhật bản triển khai Apps Script của bộ nhận và các tệp `Config.gs`, `TimerLock.gs`, `Hub.html` trong Personal Hub. Giữ nguyên URL, khóa và bảng tính. Bộ nhận thêm cột K vào `Usage` để lưu phần tăng theo ngày (UTC+7). Lượt cũ còn trong bảng được tính theo ngày cập nhật cuối. Không khôi phục được lượt đã bị ghi đè. Giới hạn dung lượng Google Sheets vẫn áp dụng.

Các kỳ ngày, tháng, năm tính theo giờ Việt Nam tại mốc đồng bộ server. Khi mất mạng hoặc qua nửa đêm, phần phát sinh giữa hai mốc được tính vào ngày của mốc sau. Dữ liệu được tổng hợp riêng từng máy và ứng dụng.
