# 2.3.0 · Kiểm thử mã nguồn, chưa phát hành

- 25 kiểm thử Python đạt, gồm mô phỏng đổi IP, mất giao diện LAN, tên máy sau đổi, mã xác thực hết hạn và chống phát lại.
- Thử lớp Discovery C# với server Python qua loopback 3 lần. Mỗi lần ghép và đồng bộ 4 lượt, nhận tên mới và ghi nhận 2 yêu cầu identify. Sau khi tái hiện lỗi dùng lại kết nối đã đóng, server gửi Connection close rõ ràng.
- Kotlin, tài nguyên Android SDK 34, TimerStateCheck và PollPacingCheck đạt. Cảnh báo SOFT_INPUT_ADJUST_RESIZE cũ. Lõi chung đã thử mất tiến trình, hết hạn, tạm dừng và khác lần khởi động.
- Windows .NET 8 Debug biên dịch không lỗi hoặc cảnh báo. Kiểm tra mã sinh, kiểm thử lõi C# và kiểm tra tên 5 tài nguyên nhúng đạt.
- PowerShell phân tích cú pháp và mô phỏng 5 trường hợp runtime, lưu và hoàn tác cấu hình, tác vụ thiếu, có sẵn và sai đường dẫn.
- Chưa chạy trên TX3, MIUI, Lenovo hay Windows thật. Chưa đo pin hoặc kiểm tra multicast, WARP, DPI, DPAPI, UAC, WinGet, Task Scheduler, nâng cấp và rollback thật. Chưa đóng gói hoặc ký.

- Dashboard trên Chromium 375 và 1280 px với API giả lập đạt kiểm tra mở và thu gọn Nâng cao, giữ URL, hủy hộp thoại cập nhật và khôi phục phiên bản sau lỗi HTTP 503.
