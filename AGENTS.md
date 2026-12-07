# Quy tắc làm việc

## Kiểm thử và phát hành

- Chạy mọi bài kiểm thử trực tiếp trên máy làm việc, kể cả máy Codex Cloud. Cấm chạy test bằng GitHub Actions.
- GitHub Actions chỉ dùng để build APK và phát hành lên GitHub Releases. Chỉ kích hoạt workflow khi người dùng cho phép rõ ràng. Workflow phải chạy thủ công (`workflow_dispatch`), không tự chạy khi push, tạo tag, mở PR hoặc đến lịch.
- Trong quá trình phát triển, chỉnh sửa mã nguồn, test và tài liệu trong phạm vi công việc. Chỉ build, đóng gói hoặc phát hành khi người dùng cho phép rõ ràng từng thao tác. Quyền chạy test không bao gồm quyền tạo APK hoặc gói bàn giao.

## Tài liệu và bàn giao

- Viết ngắn gọn, dẫn tới tệp hoặc mục liên quan và tránh lặp lại nội dung. Khi hoàn thành, ghi vào repo các thay đổi, quyết định cần biết, kết quả kiểm thử và việc còn lại để phiên sau tiếp nối. Commit và đẩy các thay đổi cùng ghi chú bàn giao lên GitHub. Không để thông tin cần cho bàn giao chỉ trong máy local hoặc chat.
- Đặt tài liệu đúng chỗ: `README.md` cho cài đặt và sử dụng, `VERIFICATION.md` cho kết quả kiểm thử và giới hạn đã biết. Chỉ ghi những gì thực sự đã chạy và kết quả quan sát được.

## Cấu trúc repo

- `android/` chứa ứng dụng Android, cấu hình build và kiểm thử Kotlin.
- `server/` chứa máy chủ Python, tập lệnh triển khai và kiểm thử Python. Giao diện web nằm trong `server/web/`.
- Đặt tệp mới cạnh thành phần liên quan và dùng tên dễ tìm. Khi di chuyển tệp, cập nhật các đường dẫn trong tài liệu, tập lệnh và cấu hình liên quan.
