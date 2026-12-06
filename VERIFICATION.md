# Build và kiểm thử ngày 06/12/2026

- APK 1.0.0 được biên dịch ngoại tuyến bằng JDK 17, Kotlin 1.9.23 và Android SDK/Build-Tools 34. Android SDK xác nhận minSdk 28, targetSdk 34 và chữ ký APK v3 hợp lệ. Đây là chữ ký kiểm thử.
- SHA-256 của APK bàn giao là `24c1afa424bf41b56aca9ebe3a1f023186840674bb9b1f94cb158735c74533fe`.
- Kiểm thử Kotlin với đồng hồ giả đã qua các trường hợp khóa mặc định, cấp giờ, giây cuối, hết hạn sau bước nhảy thời gian, cấp lại, phiên mới và khóa ngay.
- Bốn kiểm thử Python đã qua, gồm HTTP loopback thực, phân quyền token, kiểm tra đầu vào, trạng thái online/offline và xác nhận, lệnh hết hạn/đổi phiên, khôi phục máy chủ và không phát lại lệnh cấp giờ.
- Đã kiểm tra cú pháp JavaScript, script cài/cập nhật và script gỡ máy chủ.
- Gradle thông thường sử dụng plugin Kotlin khai báo trong mã nguồn. Bản bàn giao dùng quy trình build ngoại tuyến vì máy thiếu plugin này trong cache.
- ADB không phát hiện thiết bị Android kết nối. Chưa cài và kiểm thử tương tác trên Fire HD 10, chưa chạy systemd hoặc Tailscale Serve trên TX3 Mini. Chưa triển khai vào TX3.
