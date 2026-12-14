# Lưu trữ kiểm thử trước đây

## Mockup dashboard web

- Dựa trên dashboard hiện hành. Thêm phiên bản APK, chu kỳ và lần liên lạc cuối theo từng thiết bị, cùng luồng cập nhật máy chủ theo yêu cầu.
- Chromium đã qua 8 tổ hợp chiều rộng và giao diện sáng/tối. Đã thử tạo, đổi tên, xem token, gỡ kết nối, cấp giờ, khóa, lọc lịch sử, hủy cập nhật, cập nhật thành công và khôi phục bản trước. Các thao tác dùng dữ liệu trong bộ nhớ và không gọi API thật.
- Sau khi nhúng CSS và JavaScript, Chromium đã đối chiếu kích thước và kiểu hiển thị các khối cũ với `server/web` ở 390 px và 1280 px, chế độ sáng và tối. Đã thử cấp giờ và OTA từ thư mục chỉ có tệp HTML, không tải tài nguyên phụ.
- Sau khi rút gọn nhãn và dành chỗ cho phản hồi, Chromium đã so sánh vị trí và kích thước các khối ở 320, 390, 768 và 1280 px, cả sáng và tối. Đã thử đổi thiết bị, tên dài, hiện/ẩn token và lỗi, lọc lịch sử, hộp xác nhận, cập nhật thành công và khôi phục. Các khối được đo giữ nguyên vị trí.

## Mockup giao diện hiện hành của APK 2.0.1

- Xác nhận APK có sẵn là 2.0.1 (versionCode 4) và đối chiếu nhãn trong DEX với `TimerUi.kt`, `LockService.kt` và `ParentActivity.kt`. Mockup dùng màu, kích thước và thứ tự thành phần từ mã Android.
- Bản đề xuất sau đối chiếu giữ màu, nhãn và luồng thao tác. Nội dung có lề hai bên và giới hạn chiều rộng 380–560 dp tùy màn hình. Nút trong giao diện chính cao tối thiểu 48 dp. Đây là thay đổi trong mockup.
- Chromium đã qua 84 tổ hợp mô phỏng: 3 cấu hình, 7 trạng thái, 2 cỡ chữ và 2 chiều rộng trình duyệt. Đã kiểm tra chỉ một màn hình hiển thị, căn giữa, lề hai bên, không tràn ngang, bàn phím mẫu, luồng cấp giờ và bộ đếm.
- Sau khi đổi bố cục, Chromium đã qua 84 tổ hợp trên ba khung màn hình. Đã kiểm tra nút Cài đặt bằng kích thước nút chính, lỗi khi bỏ trống Tùy chỉnh, biên chu kỳ 10–120 giây, chuyển tab bằng bàn phím, thêm và xóa ngoại lệ, báo thức và OTA thủ công. Danh sách ứng dụng là dữ liệu mẫu. Chưa triển khai vào APK hoặc server.
- Chromium đã qua 12 tổ hợp cho màn hình mã xác nhận và ô Tùy chỉnh đặt cùng hàng với nút chọn giờ. Đã kiểm tra căn thẳng cột, nhập số không làm dịch nút xác nhận, phản hồi khi nhập sai và ba dòng hướng dẫn đã rút gọn.
- Chromium đã qua 6 tổ hợp kiểm tra vị trí nút khi hiện hoặc ẩn phản hồi. Đã thử đặt và đổi mã ở biên 8–32 ký tự, từ chối mã ngoài biên hoặc toàn khoảng trắng, và bỏ trống khi giữ mã hiện tại trong mockup.
- Khung mô phỏng: 720 × 1152 dp, 1152 × 720 dp và 360 × 780 dp. ADB không thấy thiết bị kết nối, nên vị trí thanh hệ thống, kiểu nút gốc và bàn phím Fire OS còn cần đối chiếu trên máy thật.

## APK và server 2.0.1 — 07/12/2026

- Build và xác minh chữ ký APK 2.0.1, versionCode 4, minSdk 28. SHA-256 là `095cbffb1be63d0aa48cc09696ec44d67609dec863f5663677bd727c90c3b86a`.
- Kiểm thử Kotlin đã qua cho bộ đếm và URL máy chủ, gồm chấp nhận HTTP chỉ với IPv4 LAN riêng dạng số và tiếp tục chấp nhận HTTPS.
- Bảy kiểm thử Python và kiểm tra cú pháp Bash đã đạt. Server kiểm tra địa chỉ thiết bị trước khi mở cổng, còn web luôn nghe loopback.
- Chưa cập nhật trên TX3 hoặc thử HTTP LAN trên Fire HD 10 thật.

## APK và server 2.0.0 — 07/12/2026

- Build APK ngoại tuyến bằng JDK 17, Kotlin 1.9.23 và Android SDK/Build-Tools 34. Android SDK xác nhận versionCode 3, minSdk 28 và chữ ký v3 hợp lệ.
- SHA-256 của APK là `8c72543e5d3e878f9a24282af33c63e0f6caf602000400089d8c327be9b28e58`.
- Kiểm thử Kotlin xác nhận lượt chờ không đếm trước khi bấm bắt đầu, lượt chỉ bắt đầu một lần, đồng hồ hết hạn và khóa hủy lượt chờ.
- Sáu kiểm thử Python đạt, gồm giữ lệnh qua restart, trễ tối đa 30 phút, xóa lịch sử sau 30 ngày, nhận lại xác nhận, tách lệnh theo thiết bị, kiểm tra trùng token, gỡ ghép và ghép lại.
- Chrome qua HTTPS nội bộ với trình giả lập API thiết bị: tạo máy, xem token, từ chối token trùng, cấp khi ngoại tuyến, bắt đầu đếm, khóa, xem cập nhật lịch sử và ghép lại. Kiểm tra chiều ngang ở kích thước 390 px. Đã kiểm tra cú pháp JavaScript và tập lệnh cài/gỡ.
- Chưa cài trên TX3 và chưa có Fire HD 10 kết nối để xác minh bàn phím, lớp nổi, firmware, Tailscale Serve hoặc service trên phần cứng. Gói cài được bàn giao để chủ thiết bị tự cài.

## APK 1.1.0

- Build ngoại tuyến thành công. Kiểm thử bộ đếm Kotlin tiếp tục đạt.
- Android SDK xác nhận versionCode 2, minSdk 28 và chữ ký hợp lệ. APK dùng cùng chứng chỉ với 1.0.0 để cập nhật tại chỗ.
- Đã kiểm tra manifest và XML biên dịch trong APK. Receiver yêu cầu `BIND_DEVICE_ADMIN` và không khai báo chính sách quản trị bổ sung.
- SHA-256 là `c5d2989c78288aacac05f05e8391e83bcfb0d0e800d8e2f061143eef65e65659`.
- Chưa xác minh thao tác bật quyền, gỡ và thu hồi trên Fire HD 10 thật. Server không thay đổi trong bản này.

## APK 1.0.0 và server

- APK 1.0.0 được biên dịch ngoại tuyến bằng JDK 17, Kotlin 1.9.23 và Android SDK/Build-Tools 34. Android SDK xác nhận minSdk 28, targetSdk 34 và chữ ký APK v3 hợp lệ. Đây là chữ ký kiểm thử.
- SHA-256 của APK bàn giao là `24c1afa424bf41b56aca9ebe3a1f023186840674bb9b1f94cb158735c74533fe`.
- Kiểm thử Kotlin với đồng hồ giả đã qua các trường hợp khóa mặc định, cấp giờ, giây cuối, hết hạn sau bước nhảy thời gian, cấp lại, phiên mới và khóa ngay.
- Bốn kiểm thử Python đã qua, gồm HTTP loopback thực, phân quyền token, kiểm tra đầu vào, trạng thái online/offline và xác nhận, lệnh hết hạn/đổi phiên, khôi phục máy chủ và không phát lại lệnh cấp giờ.
- Đã kiểm tra cú pháp JavaScript, script cài/cập nhật và script gỡ máy chủ.
- Gradle thông thường sử dụng plugin Kotlin khai báo trong mã nguồn. Bản bàn giao dùng quy trình build ngoại tuyến vì máy thiếu plugin này trong cache.
- ADB không phát hiện thiết bị Android kết nối. Chưa cài và kiểm thử tương tác trên Fire HD 10, chưa chạy systemd hoặc Tailscale Serve trên TX3 Mini. Chưa triển khai vào TX3.


# Kiểm thử ngày 13/12/2026

- Biên dịch toàn bộ mã Kotlin Android bằng SDK 34. Bộ kiểm tra độc lập đạt các tình huống giữ thời gian khi tắt màn hình, tiếp tục đếm, hết giờ đúng lúc tắt và khóa khi đang tạm dừng.
- Chạy bộ kiểm thử máy chủ trên Windows. 13/14 đạt, gồm kiểm tra dashboard giữ nguyên thời gian khi nhận báo cáo tạm dừng và tương thích client cũ. Kiểm thử khôi phục bản OTA dừng vì Windows thiếu quyền tạo symlink (WinError 1314). `node --check server/web/app.js` đạt.
- ADB chưa thấy thiết bị. Chưa kiểm thử lớp chặn, nút Home và Đa nhiệm ở chế độ ba nút hoặc cử chỉ trên Poco X3. Chưa đóng gói hoặc phát hành.

## Build và kiểm thử ngày 08/12/2026 (RTL-ANDROID-UI-02)

> Bản lưu cũ (1.0.0–2.0.1 và mockup): xem [docs/verification-archive.md](docs/verification-archive.md).

## Android UI, UX & App Branding (`task/RTL-ANDROID-UI-02`)

- **Build APK local**: `gradle -p android :app:assembleDebug` thành công (`BUILD SUCCESSFUL in 59s`, 35 tác vụ thực thi, 0 lỗi), tạo ra `android/app/build/outputs/apk/debug/app-debug.apk` dung lượng `2.5 MB`.
- **Server regression tests**: `python3 -m unittest discover -s server -v` đạt `13/13` (`OK`).
- **Tài nguyên logo & icon**: đã chuẩn hóa mẫu số 2 thành SVG (`docs/branding/logo-sample-2.svg`, `logo-sample-2-foreground.svg`), Android Vector Drawable (`ic_app_logo.xml`, `ic_launcher_background.xml`, `ic_launcher_foreground.xml`), Adaptive Icon (`mipmap-anydpi-v26/`) và legacy PNG (`mdpi` → `xxxhdpi`), gắn vào `AndroidManifest.xml`, `ParentActivity`, và `LockService`.
- **Giới hạn môi trường kiểm thử**: VM không có `/dev/kvm` và chưa cài Android emulator system image, nên chưa chạy live UI/IME/animation/RAM/CPU trên thiết bị hoặc emulator Android thật. Ảnh đối chiếu và GIF animation trong `docs/ui-preview/` là bản render minh họa theo thông số bố cục thực tế trong mã nguồn.

## Phát hành chung (06/12/2026)

- Đã kiểm tra cú pháp hai workflow và chạy thử script đóng gói với tệp giả. OpenSSL xác minh cả hai manifest, PowerShell kiểm tra chữ ký Windows và từ chối SHA-256 khác manifest. 12 kiểm thử Python đạt. Chưa tạo khóa phát hành thật, build APK mới, kích hoạt workflow hoặc phát hành ba thành phần.

## Windows x64 xem thử và OTA

- Kiểm tra mã WinForms và PowerShell cho OTA bất biến: nhận đúng một EXE hợp lệ, từ chối Release có thể sửa, nhiều EXE, thiếu SHA-256, sai repo và tệp bị sửa. Chưa chạy OTA đầu cuối trên Windows. API GitHub trả 403 khi bật cài đặt bất biến từ kết nối Codex.
- Đã kiểm tra mockup ở 390, 768 và 1280 px. Đã thử cảnh báo, xác nhận hoặc hủy cập nhật và hộp xác nhận tắt máy trên Chromium.
- Đã kiểm tra cú pháp PowerShell và 12 kiểm thử Python. Đã tạo client Windows x64 dạng một tệp thực thi kèm runtime, đóng ZIP cùng `autoupdate.bat`, script OTA, cấu hình mẫu và tài liệu.
- ZIP chưa ký Authenticode. Chưa chạy client, UAC, Task Scheduler hoặc OTA và khôi phục đầu cuối trên Windows thật. Chưa đăng GitHub Release.

## Windows 1.0.0 và thống kê ứng dụng

- Kiểm tra biên dịch mã WinForms với .NET 8 và mã Kotlin với SDK 34. Bộ kiểm tra Kotlin về đồng hồ, URL và nhịp thử lại đều đạt. Chưa tạo tệp cài hoặc phát hành.
- 12 kiểm thử Python đạt, gồm phép tính YouTube khoảng 10 phút, đổi ứng dụng, bỏ qua khoảng mất dữ liệu, xác nhận trùng và khôi phục trạng thái sau khi máy chủ khởi động lại.
- Đã dùng client giao thức C# báo cáo vào máy chủ loopback, mở lại hàng đợi từ đĩa, xác nhận xóa đúng mốc đã lưu và xem kết quả trên dashboard Chromium. Chưa chạy WinForms, tác vụ đăng nhập, nhiều màn hình và tắt máy trên Windows thật. Chưa đo RAM/CPU hoặc xác minh cảnh báo trên thiết bị Android thật.

## Mã nguồn 2.1.0

- Rà lại tài nguyên Android: chỉ cập nhật mỗi giây khi ô đếm đang hiện, dùng một lịch hết giờ khi ô đếm bị ẩn, gửi một yêu cầu tại một thời điểm và giãn thử lại tối đa 240 giây khi mạng lỗi. Luồng I/O cài đặt dừng theo vòng đời màn hình. Kiểm tra Kotlin, `PollPacingCheck`, bộ kiểm thử đồng hồ/URL và 11 kiểm thử Python đều đạt. `aapt` xác nhận APK có sẵn vẫn là 2.0.1 (versionCode 4), còn thay đổi này nằm trong nguồn 2.1.0 (versionCode 5). ADB không có thiết bị kết nối để đo RAM, CPU hoặc kiểm tra rò rỉ lúc chạy.
- Đã chạy 11 kiểm thử Python, gồm chu kỳ liên lạc tương thích APK cũ, hàng đợi OTA, từ chối đường dẫn lạ trong gói và khôi phục phiên bản khi kiểm tra sức khỏe thất bại.
- Đã chạy máy chủ loopback và Chromium với thiết bị mô phỏng ghép nối qua HTTP. Dashboard nhận bản APK và chu kỳ 30 giây, từ chối yêu cầu OTA sai origin và hiển thị trạng thái thiếu khóa cấu hình.
- Đã kiểm tra mã Kotlin bằng SDK 34 và chạy bộ kiểm thử độc lập cho đồng hồ và URL. Chưa tạo APK, gói phát hành hoặc GitHub Release. Chưa xác minh trình cài Android, cảnh báo Đồng hồ, lệnh tạm dừng media và hướng màn hình trên thiết bị thật. Chưa chạy cập nhật có chữ ký trên TX3.
