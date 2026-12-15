# Giao diện client Android và Windows · Chưa phát hành

- Android SDK 34, JDK 17, aapt2 và Kotlin biên dịch tài nguyên và mã nguồn thành công. TimerStateCheck và PollPacingCheck đạt. Có cảnh báo API SOFT_INPUT_ADJUST_RESIZE cũ.
- Windows WinForms .NET 8 Debug biên dịch trên Linux, không lỗi hoặc cảnh báo. Kiểm tra đồng bộ mã sinh và chạy bộ test lõi C# đạt. Hai nền tảng kiểm tra mốc trùng, giảm, cắt qua nửa đêm và chu kỳ khi ngủ.
- Kiểm thử .NET tạm với lớp DailyUsage và thư mục dữ liệu trống qua hai lượt, khoảng không có ứng dụng và mốc trùng. Sau khi đọc lại, hai ứng dụng đạt lần lượt 50 và 10 giây như dự kiến.
- Chưa chạy giao diện native, đo pin, kiểm tra tắt mở màn hình, VPN, trợ năng hoặc OTA trên thiết bị thật. Chưa đóng gói, ký hay phát hành.

## Windows Lite chính dùng Desktop Runtime 8 x64 cài riêng

- Biên dịch Debug .NET 8 và kiểm thử lõi C# đạt. Đọc YAML và phân tích cú pháp PowerShell thành công.
- PowerShell với thư mục runtime giả lập từ chối bốn trường hợp thiếu runtime, chỉ có Core, Desktop 9 và Desktop 8 preview. Chấp nhận Core và Desktop 8.0.5.
- Chưa kiểm tra registry, Task Scheduler và chuyển bản OTA trên Windows thật. Chưa đóng gói hoặc đo kích thước EXE.
