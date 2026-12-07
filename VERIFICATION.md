# Build và kiểm thử ngày 06/12/2026

> Bản lưu cũ (1.0.0–2.0.1 và mockup): xem [docs/verification-archive.md](docs/verification-archive.md).

## Phát hành chung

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
