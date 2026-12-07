# Quy tắc làm việc

## Kiểm thử và phát hành

- Chạy mọi bài kiểm thử trực tiếp trên máy làm việc, kể cả máy Codex Cloud. Cấm chạy test bằng GitHub Actions.
- GitHub Actions dùng để build APK, đóng gói Windows có chữ ký hoặc phát hành lên GitHub Releases. Chỉ kích hoạt workflow khi người dùng cho phép rõ ràng. Workflow phải chạy thủ công (`workflow_dispatch`), không tự chạy khi push, tạo tag, mở PR hoặc đến lịch.
- Trong quá trình phát triển, chỉnh sửa mã nguồn, test và tài liệu trong phạm vi công việc. Chỉ build, đóng gói hoặc phát hành khi người dùng cho phép rõ ràng từng thao tác. Quyền chạy test không bao gồm quyền tạo APK hoặc gói bàn giao.
- Tên tệp phát hành gồm thành phần và phiên bản: `timer-lock-android-vX.Y.Z.apk`, `timer-lock-dashboard-vX.Y.Z.tar.gz`, `timer-lock-windows-vX.Y.Z.exe`.

## Hiệu năng và tài nguyên

- Giữ ứng dụng Android và Windows nhẹ khi chạy nền. Ưu tiên sự kiện có sẵn và hẹn đúng thời điểm cần xử lý. Chỉ cập nhật đồng hồ mỗi giây khi cần hiển thị. Gửi dữ liệu cùng chu kỳ liên lạc hiện có nếu phù hợp.
- Giới hạn số tác vụ mạng đồng thời, đặt thời gian chờ và giãn khoảng thử lại khi lỗi liên tiếp. Dừng lịch chờ, hủy đăng ký callback và giải phóng luồng, kết nối, lớp phủ khi vòng đời tương ứng kết thúc.
- Kiểm tra lúc máy chờ, màn hình tắt, mất mạng và qua nhiều lượt sử dụng. Khi có thiết bị thật, đo RAM và CPU trước/sau trong cùng điều kiện. Ghi rõ phần đã đo và phần mới kiểm tra bằng mã nguồn hoặc mô phỏng.

## Tài liệu và bàn giao

- Không đưa cấu hình triển khai thật vào repo, mockup hoặc gói bàn giao. IP LAN, URL nội bộ, tên máy riêng, token, mật khẩu và khóa do người dùng khai báo tại nơi triển khai. Tài liệu và cấu hình mẫu dùng placeholder, chẳng hạn `IP_LAN_CUA_BAN` hoặc `URL_API_CUA_BAN`. Kiểm thử chỉ dùng dữ liệu giả.
- Viết ngắn gọn, dẫn tới tệp hoặc mục liên quan và tránh lặp lại nội dung. Khi hoàn thành, ghi vào repo các thay đổi, quyết định cần biết, kết quả kiểm thử và việc còn lại để phiên sau tiếp nối. Commit và đẩy các thay đổi cùng ghi chú bàn giao lên GitHub. Không để thông tin cần cho bàn giao chỉ trong máy local hoặc chat.
- Đặt tài liệu đúng chỗ: `README.md` cho cài đặt và sử dụng, `VERIFICATION.md` cho kết quả kiểm thử và giới hạn đã biết. Chỉ ghi những gì thực sự đã chạy và kết quả quan sát được.

## Cấu trúc repo

- `android/` chứa ứng dụng Android, cấu hình build và kiểm thử Kotlin.
- `server/` chứa máy chủ Python, tập lệnh triển khai và kiểm thử Python. Giao diện web nằm trong `server/web/`.
- `windows/` chứa client Windows, cấu hình mẫu và tập lệnh đăng ký tự chạy sau đăng nhập.
- Đặt tệp mới cạnh thành phần liên quan và dùng tên dễ tìm. Khi di chuyển tệp, cập nhật các đường dẫn trong tài liệu, tập lệnh và cấu hình liên quan.
