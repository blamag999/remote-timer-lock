# Kiểm thử ngày 14/12/2026

- Thời lượng ứng dụng · 18/18 kiểm thử server đạt. Mô phỏng 30 phút mẫu cho lệnh 5 và 10 phút qua hai lượt, gửi trùng và khởi tạo lại server. Đổi ứng dụng, tạm dừng và kết nối lại cho kết quả 8,5 giây và 8 giây. Node kiểm tra giới hạn riêng 100 lượt và 100 lỗi, bản tin cũ và gửi trùng. Biên dịch Android SDK 34 và .NET 8 đạt, TimerStateCheck và PollPacingCheck đạt. Chưa đo sai số trên thiết bị thật hoặc Google Sheets thật.

- Báo cáo lỗi Google Web App · 16/16 kiểm thử server đạt, gồm chữ ký, phản hồi sai, timeout và không lưu ID báo cáo vào tệp trạng thái. Node mô phỏng 105 báo cáo của hai máy, giữ 100 dòng mới nhất, không nhân đôi khi gửi lại, từ chối chữ ký sai và yêu cầu quá hạn. Kiểm tra cú pháp dashboard đạt. Kotlin SDK 34, TimerStateCheck, PollPacingCheck và biên dịch Windows .NET 8 đạt. Chưa triển khai Apps Script hoặc chạy xuyên suốt trên Google và thiết bị thật.
- Sau khi tách trạng thái công tắc trợ năng và kết nối dịch vụ, chạy lại AAPT2, biên dịch Kotlin SDK 34, TimerStateCheck và PollPacingCheck đều đạt. Chưa kiểm tra trực tiếp trên MIUI. Khi tái hiện, đối chiếu giờ mất kết nối với mục Thiết lập → Xem lần dừng ứng dụng gần nhất (Android 11 trở lên). Android có thể ngắt dịch vụ mà tiến trình vẫn chạy.
- AAPT2 xử lý tài nguyên và manifest, Kotlin biên dịch với SDK 34. TimerStateCheck và PollPacingCheck đạt. Mô phỏng khôi phục lượt tạm dừng trước và sau khi bật màn hình, giữ chính xác 12.345 ms rồi hết giờ.
- ADB không thấy thiết bị. Chưa thử ROM thật, mất mạng, dịch vụ bị dừng khi ngủ, xác nhận OTA hoặc thao tác ba nút và cử chỉ. Chưa đóng gói APK hay phát hành.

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
