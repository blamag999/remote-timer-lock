# Timer Lock cho Windows

Client WinForms .NET 8 dùng API thiết bị của server. Phiên bản nguồn là 1.0.0. Bản xem thử Windows x64 chạy từ ZIP, có runtime đi kèm, chưa ký Authenticode và chưa đưa lên GitHub Releases. [Mockup Windows](../docs/windows-mockup.html).

## Khi được phép triển khai

1. Giữ một tài khoản admin riêng có mật khẩu và dùng tài khoản thường cho người cần quản lý. Giải nén đầy đủ gói vào một thư mục dưới `Program Files` mà chỉ admin có quyền sửa.
2. Tạo thiết bị PC và token riêng trên dashboard. Sao chép `client.example.json` thành `client.json` cạnh chương trình, thay `URL_API_CUA_BAN` bằng URL API thiết bị, nhập token riêng và đặt chu kỳ 10–120 giây. Giới hạn quyền đọc tệp cấu hình cho tài khoản dùng app và admin. Dùng HTTPS hoặc địa chỉ IPv4 LAN riêng dạng số cho HTTP.
3. Dùng `register-logon-task.ps1` dưới quyền admin với `-User <tài-khoản-thường> -Executable <đường-dẫn-tới-timer-lock-windows.exe>`. Tác vụ đăng nhập và kiểm tra khởi chạy lại mỗi phút chạy trong phiên của tài khoản được chọn, ở mức quyền thường. Task Scheduler bỏ qua lượt mới nếu client đang chạy. Trên máy thật, kiểm tra tác vụ và thời điểm lớp chặn hiện sau khi đăng nhập trước khi dùng thường xuyên.

## Tên tệp khi cập nhật

- Bản tải về dùng tên `timer-lock-windows-vX.Y.Z.exe`. Tác vụ đăng nhập luôn trỏ tới đường dẫn cố định `timer-lock-windows.exe` trong thư mục cài đặt.
- Khi hết lượt, mở `autoupdate.bat` hoặc vào **Cài đặt → Kiểm tra cập nhật**. Tệp BAT gọi `update-client.ps1` và xin quyền quản trị. Script tìm tệp phiên bản mới trên GitHub Releases, xác minh bản đang chạy và bản tải về có chữ ký hợp lệ từ cùng chứng chỉ rồi mới thay tệp.
- Script tạm dừng tác vụ, thay `timer-lock-windows.exe` trong một thao tác và lưu `timer-lock-windows-backup.exe`. Sau đó script bật lại tác vụ, kiểm tra client mới khởi động và nhận phản hồi từ server, rồi thử khôi phục bản cũ nếu kiểm tra thất bại. `client.json` và dữ liệu người dùng được giữ qua cập nhật.
- Bản ZIP xem thử chưa ký nên chức năng thay tệp OTA sẽ từ chối. Kiểm thử OTA đầu cuối cần bản cài hiện tại và bản mới cùng được ký Authenticode bằng chứng chỉ Windows tin cậy. Script tuân theo chính sách PowerShell của máy.

## Đóng gói Windows đã ký qua GitHub Actions

- Tạo hoặc lấy chứng chỉ Authenticode có mục đích **Code Signing** và tệp PFX chứa khóa riêng. Với PC do bạn quản lý, có thể tạo chứng chỉ nội bộ bằng `New-SelfSignedCertificate -Type CodeSigningCert -Subject 'CN=Timer Lock' -CertStoreLocation Cert:\CurrentUser\My` trên Windows. Giữ PFX và mật khẩu ngoài repo. Đối chiếu thumbprint của chứng chỉ công khai trước khi cấu hình tin cậy nó trên từng PC. Chứng chỉ tự ký cần được PC tin cậy riêng.
- Trong **Settings → Secrets and variables → Actions**, thêm `WINDOWS_SIGNING_PFX` chứa Base64 của PFX và `WINDOWS_SIGNING_PASSWORD` chứa mật khẩu PFX. Giữ lại chứng chỉ gốc để ký các bản OTA tiếp theo vì client so sánh thumbprint của chứng chỉ với bản đang cài.
- Mở **Actions → Package signed Windows client → Run workflow**. Workflow chỉ chạy thủ công. Artifact chứa EXE có tên phiên bản và ZIP x64 gồm EXE tên cố định, script đã ký và chứng chỉ công khai. Chỉ đưa artifact lên GitHub Releases khi đã được cho phép phát hành.

## Hành vi

- Sau đăng nhập, client hiện lớp chặn trên các màn hình. Dashboard cấp lượt, người dùng bấm **Bắt đầu**, hết giờ thì lớp chặn trở lại. Client luôn khởi tạo ở trạng thái khóa sau khi mở lại.
- Cảnh báo 5 và 1 phút trên ô đếm. Nút **Tắt máy** có xác nhận, dùng lệnh tắt thông thường của Windows. Phiên và cửa sổ vẫn mở khi hết giờ.
- Lấy mẫu tên ứng dụng trước mặt theo nhịp liên lạc. Client giữ hàng đợi trên đĩa theo tài khoản và xóa các mốc đã được máy chủ xác nhận. Dashboard tổng hợp thời lượng ước tính.
- Lớp phủ hoạt động trong phiên tương tác. Chưa xác minh khả năng chặn phím hệ thống, giao diện bảo mật Windows, thời gian khởi động lại client sau khi bị kết thúc hoặc các tình huống nhiều màn hình trên Windows thật.
