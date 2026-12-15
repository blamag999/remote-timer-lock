# Timer Lock cho Windows

Bản chính Windows Lite dùng WinForms .NET 8 x64. EXE chỉ chứa ứng dụng và dùng runtime cài chung trên máy. Bản này giữ giao diện Windows mới và lõi đồng hồ dùng chung với Android.

### Chuẩn bị một lần cho mỗi PC

Chạy `powershell -NoProfile -File .\check-runtime.ps1` trong thư mục đã giải nén. Nếu thiếu, cài [**.NET Desktop Runtime 8 x64**](https://dotnet.microsoft.com/download/dotnet/8.0) cho toàn máy hoặc chạy lệnh sau rồi kiểm tra lại.

```powershell
winget install --id Microsoft.DotNet.DesktopRuntime.8 -e --architecture x64
```

.NET Framework 4.8 hoặc .NET Runtime 8 cơ bản chưa đủ để chạy WinForms .NET 8. Khi chuyển từ bản kèm runtime, chuẩn bị runtime trước lần OTA đầu tiên và cập nhật bộ script từ ZIP gồm cả `check-runtime.ps1`. Trình cập nhật cũ chỉ thay EXE nên chưa kiểm tra điều kiện này. Giữ nguyên `client.json` của máy.

Trong lượt đang chạy, bấm biểu tượng Timer Lock ở khay hệ thống để xem **Đang dùng** và **Hôm nay**. Đồng hồ nổi cho phép bấm xuyên. Khi máy bị khóa, vào **Cài đặt → Đồng hồ nổi** để chỉnh vị trí, cỡ và độ hiển thị. Tùy chọn và thống kê ngày gần nhất nằm ở `%LOCALAPPDATA%\TimerLock` của người dùng. Cấp giờ trên dashboard như trước.

## Khi được phép triển khai

1. Giữ một tài khoản admin riêng có mật khẩu và dùng tài khoản thường cho người cần quản lý. Giải nén đầy đủ gói vào một thư mục dưới `Program Files` mà chỉ admin có quyền sửa.
2. Tạo thiết bị PC và token riêng trên dashboard. Sao chép `client.example.json` thành `client.json` cạnh chương trình, thay `URL_API_CUA_BAN` bằng URL API thiết bị, nhập token riêng và đặt chu kỳ 10–120 giây. Giới hạn quyền đọc tệp cấu hình cho tài khoản dùng app và admin. Dùng HTTPS hoặc địa chỉ IPv4 LAN riêng dạng số cho HTTP.
3. Dùng `register-logon-task.ps1` dưới quyền admin với `-User <tài-khoản-thường> -Executable <đường-dẫn-tới-timer-lock-windows.exe>`. Tác vụ đăng nhập và kiểm tra khởi chạy lại mỗi phút chạy trong phiên của tài khoản được chọn, ở mức quyền thường. Task Scheduler bỏ qua lượt mới nếu client đang chạy. Trên máy thật, kiểm tra tác vụ và thời điểm lớp chặn hiện sau khi đăng nhập trước khi dùng thường xuyên.

## Tên tệp khi cập nhật

- Bản tải về dùng tên `timer-lock-windows-vX.Y.Z.exe`. Tác vụ đăng nhập luôn trỏ tới đường dẫn cố định `timer-lock-windows.exe` trong thư mục cài đặt.
- Khi hết lượt, mở `autoupdate.bat` hoặc vào **Cài đặt → Kiểm tra cập nhật**. Chỉ chấp nhận GitHub Release ổn định, bất biến, của repo này và có đúng một EXE Windows mang tên `timer-lock-windows-vX.Y.Z.exe`. Cả giao diện và script xác minh SHA-256 theo metadata của GitHub. Script kiểm tra lại Release theo ID, phiên bản EXE và chữ ký manifest bằng khóa trong `release-public.cer` trước khi thay tệp.
- Script tạm dừng tác vụ, thay `timer-lock-windows.exe` và lưu `timer-lock-windows-backup.exe`. Sau đó bật lại tác vụ, kiểm tra client khởi động và nhận phản hồi từ server, rồi thử khôi phục bản cũ nếu kiểm tra thất bại. Giữ `client.json` và dữ liệu người dùng.
- Bản đang dùng updater Authenticode cần thay thủ công **cả EXE và `update-client.ps1`** một lần bằng gói có cơ chế mới. Windows vẫn có thể cảnh báo SmartScreen hoặc áp dụng chính sách chạy PowerShell của máy.

## Đóng gói và phát hành Windows

1. Workflow **Package or publish all components** tạo gói Windows có manifest đã ký và khóa công khai để cài lần đầu. Workflow Windows riêng chỉ tạo tệp dùng thử. Xem [thiết lập ký chung](../README.md#thiết-lập-ký-và-phát-hành-chung).
2. Trước khi phát hành, bật **Settings → General → Releases → Enable release immutability**. Tạo Release ở trạng thái Draft, thêm đúng một EXE có tên phiên bản rồi Publish khi được phép. Có thể thêm ZIP cài thử cùng Release.
3. Release đã xuất bản trước khi bật bất biến không đáp ứng điều kiện OTA. Dùng tag phiên bản mới khi cần sửa tệp. Trình cập nhật cần đọc được metadata GitHub, gồm `immutable: true` và `digest` SHA-256 của asset.

Trong mã nguồn hiện tại, tắt màn hình hoặc khóa phiên Windows tạm dừng lượt. Khi quay lại, đồng hồ tiếp tục với thời lượng còn lại. Phần này dùng TimerState.g.cs sinh từ lõi Kotlin.

## Bản thử nghiệm cũ

Thư mục `windows-lite/` lưu thử nghiệm .NET Framework 4.8 trước đây. Chỉ dự án `windows/` được dùng để phát hành.
