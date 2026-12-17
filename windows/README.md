# Timer Lock · Windows Lite

Thiết kế đích đã duyệt: [Unified Design System](../docs/unified-ui.md) và [phạm vi cải tiến](../docs/improvement-plan.md). Hướng dẫn bên dưới mô tả bản hiện hành, không xác nhận UI mới đã triển khai.

Client WinForms x64 dùng .NET Desktop Runtime 8 cài riêng và lõi đồng hồ chung với Android. Tắt màn hình hoặc khóa phiên Windows sẽ tạm dừng lượt. Khi quay lại, đồng hồ tiếp tục với thời lượng còn lại.

### Chuẩn bị một lần cho mỗi PC

Sau khi giải nén gói Windows Lite, chạy **Start-Timer-Lock.cmd**. Nếu thiếu .NET Desktop Runtime 8 x64, chọn Y để cài qua WinGet. Nếu WinGet không khả dụng, trình khởi động mở [trang tải Microsoft](https://dotnet.microsoft.com/download/dotnet/8.0). Cài Desktop Runtime x64 rồi chạy lại. Máy đã có runtime có thể mở EXE trực tiếp.

Khi chuyển từ bản kèm runtime, chuẩn bị runtime trước lần OTA đầu tiên vì EXE mới cần nó để chạy. Từ 2.3.0, EXE chứa bộ script hỗ trợ. Khi mở thiết lập hoặc Cài đặt, ứng dụng yêu cầu UAC nếu cần khôi phục các tệp này trong Program Files. Không thay chứng chỉ tin cậy hoặc cấu hình.

Trong lượt đang chạy, bấm biểu tượng Timer Lock ở khay hệ thống để xem **Đang dùng** và **Hôm nay**. Đồng hồ nổi cho phép bấm xuyên. Khi máy bị khóa, vào **Cài đặt → Đồng hồ nổi** để chỉnh vị trí, cỡ và độ hiển thị. Tùy chọn và thống kê ngày gần nhất nằm ở `%LOCALAPPDATA%\TimerLock` của người dùng. Cấp giờ trên dashboard như trước.

## Cài đặt

1. Giữ một tài khoản admin riêng có mật khẩu và dùng tài khoản thường cho người cần quản lý. Giải nén đầy đủ gói vào một thư mục dưới `Program Files` mà chỉ admin có quyền sửa.
2. Tạo thiết bị và token trên TX3. Chạy `timer-lock-windows.exe` bằng tài khoản sẽ dùng máy. Nhập token, để trống URL để tự tìm TX3 trong LAN. Có thể kiểm tra kết nối trước khi ghép.
3. Chọn chu kỳ 10–120 giây, tự chạy khi đăng nhập, đồng hồ nổi và mã quản lý tùy chọn. Nếu đặt mã, cần nhập trước khi mở toàn bộ Cài đặt. Bấm **Lưu và hoàn tất** và chấp thuận UAC khi được hỏi. Nếu hủy sau khi server đã ghép, thử lưu lại trên cùng máy.
4. Khi máy khóa, vào **Cài đặt → Sửa kết nối** để thay đổi. Dùng URL thủ công nếu mạng chặn mDNS. Xem [hướng dẫn LAN](../README.md#ghép-máy-tự-động-trong-lan).

App tự ghi `client.json` cạnh EXE. DPAPI bảo vệ cấu hình theo tài khoản Windows đang chạy app. Không sao chép cấu hình sang tài khoản khác. Cấu hình JSON cũ vẫn đọc được, được mã hóa khi lưu lại. Nếu cấu hình hỏng hoặc không giải mã được, kiểm tra tài khoản Windows trước khi đồng ý thiết lập lại. Hủy thao tác sẽ giữ tệp cũ.

## Cập nhật OTA

- Bản tải về dùng tên `timer-lock-windows-vX.Y.Z.exe`. Tác vụ đăng nhập luôn trỏ tới đường dẫn cố định `timer-lock-windows.exe` trong thư mục cài đặt.
- Khi hết lượt, mở `autoupdate.bat` hoặc vào **Cài đặt → Kiểm tra cập nhật**. Chỉ chấp nhận GitHub Release ổn định, bất biến, của repo này và có đúng một EXE Windows mang tên `timer-lock-windows-vX.Y.Z.exe`. Cả giao diện và script xác minh SHA-256 theo metadata của GitHub. Script kiểm tra lại Release theo ID, phiên bản EXE và chữ ký manifest bằng khóa trong `release-public.cer` trước khi thay tệp.
- Nếu tắt tự khởi động, OTA tạo tác vụ theo yêu cầu cho đúng tài khoản, không thêm lịch đăng nhập. Cần Task Scheduler hoạt động.
- Script tạm dừng tác vụ, thay `timer-lock-windows.exe` và lưu `timer-lock-windows-backup.exe`. Sau đó bật lại tác vụ, kiểm tra client khởi động và nhận phản hồi từ server, rồi thử khôi phục bản cũ nếu kiểm tra thất bại. Giữ `client.json` và dữ liệu người dùng.
- Bản đang dùng updater Authenticode cần thay thủ công **EXE và `release-public.cer`** một lần bằng gói có cơ chế mới. Windows vẫn có thể cảnh báo SmartScreen hoặc áp dụng chính sách chạy PowerShell của máy.

Xem [hướng dẫn ký và phát hành](../docs/release.md).
