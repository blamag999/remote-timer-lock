# Timer Lock cho Windows

Client WinForms .NET 8 dùng API thiết bị của server. Phiên bản nguồn là 1.0.0. Tên tệp phát hành đã chốt là `timer-lock-windows-v1.0.0.exe`. Chưa tạo hoặc phát hành tệp cài.

## Khi được phép triển khai

1. Giữ một tài khoản admin riêng có mật khẩu và dùng tài khoản thường cho người cần quản lý. Đặt client trong thư mục chỉ admin có quyền sửa.
2. Tạo thiết bị PC và token riêng trên dashboard. Sao chép `client.example.json` thành `client.json` cạnh chương trình, thay URL API thiết bị, token và chu kỳ 10–120 giây. Giới hạn quyền đọc tệp cấu hình cho tài khoản dùng app và admin. Dùng HTTPS hoặc địa chỉ IPv4 LAN riêng dạng số cho HTTP.
3. Dùng `register-logon-task.ps1` dưới quyền admin với `-User <tài-khoản-thường> -Executable <đường-dẫn-exe>`. Tác vụ đăng nhập và kiểm tra khởi chạy lại mỗi phút chạy trong phiên của tài khoản được chọn, ở mức quyền thường. Task Scheduler bỏ qua lượt mới nếu client đang chạy. Trên máy thật, kiểm tra tác vụ và thời điểm lớp chặn hiện sau khi đăng nhập trước khi dùng thường xuyên.

## Hành vi

- Sau đăng nhập, client hiện lớp chặn trên các màn hình. Dashboard cấp lượt, người dùng bấm **Bắt đầu**, hết giờ thì lớp chặn trở lại. Client luôn khởi tạo ở trạng thái khóa sau khi mở lại.
- Cảnh báo 5 và 1 phút trên ô đếm. Nút **Tắt máy** có xác nhận, dùng lệnh tắt thông thường của Windows. Phiên và cửa sổ vẫn mở khi hết giờ.
- Lấy mẫu tên ứng dụng trước mặt theo nhịp liên lạc. Client giữ hàng đợi trên đĩa theo tài khoản và xóa các mốc đã được máy chủ xác nhận. Dashboard tổng hợp thời lượng ước tính.
- Lớp phủ hoạt động trong phiên tương tác. Chưa xác minh khả năng chặn phím hệ thống, giao diện bảo mật Windows, thời gian khởi động lại client sau khi bị kết thúc hoặc các tình huống nhiều màn hình trên Windows thật.
