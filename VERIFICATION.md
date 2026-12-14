# Android sau 2.2.4 · 14/12/2026

- Kotlin và tài nguyên Android biên dịch với SDK 34. TimerStateCheck và PollPacingCheck đạt. Mô phỏng mạng con IPv4 /24 và /30, địa chỉ khác mạng, IPv6, HTTPS, đổi mạng sau lỗi liên tiếp và lỗi của yêu cầu đang chạy khi đổi mạng. Có kiểm tra tạm dừng đồng hồ khi tắt màn hình.
- Chưa thử đường truyền thực tế qua VPN, Wi-Fi, chế độ chặn kết nối ngoài VPN hoặc nhận lệnh khóa trên thiết bị. Chưa đóng gói APK hay phát hành thay đổi này.

# Server 2.2.1 · 14/12/2026

- 19/19 kiểm thử server đạt, gồm chuyển tiếp không khóa, chữ ký HMAC khi đã cấu hình, gửi lại sau timeout và xác nhận phản hồi. Kiểm tra cú pháp dashboard đạt.
- Mô phỏng Node của Google Apps Script và Personal Hub đạt, gồm giới hạn 100 lỗi, lưu hơn 100 lượt, kiểm tra 522 lượt trên hai máy và thống kê qua giao thừa theo giờ Việt Nam.
- Chưa kiểm tra thực tế trên TX3 và tài khoản Google. Android và Windows không thay đổi.
