# Android sau RC4 · Một bản cài, hai bố cục

Nguồn thử nghiệm dựa trên RC4 (2.3.94, commit `8e512bb`).

- Gradle 8.9 chạy thành công `:app:compileDebugKotlin`. Đối chiếu với RC4 xác nhận cấu hình Gradle, manifest, mã tìm bản cập nhật và workflow đóng gói dùng lại kênh Android hiện tại.
- 43 bài kiểm thử Server ngoài nhóm OTA đạt với Python ở chế độ UTF-8. Trong lần kiểm thử trước, hai bài OTA gặp giới hạn quyền tạo liên kết trên Windows.
- Sau khi nhấn mạnh số phút trong khung Hôm nay viền mỏng trên màn hình khóa, `:app:compileDebugKotlin` chạy thành công lần nữa.
- `:app:compileDebugKotlin` chạy thành công sau khi thêm bốn vector vị trí và đổi nhịp cảnh báo đồng hồ. Đối chiếu hình học bốn vector với Preview V6. Kiểm tra logic 26 điều khiển trong mẫu HTML bằng Node.
- :app:compileDebugKotlin đạt sau khi bỏ chế độ Theo hệ thống trên Android. Kiểm tra logic 25 điều khiển trong bảng biểu tượng chuẩn bằng Node.
- BLOCKED_VISUAL_QA. Chưa kiểm tra thao tác đổi bố cục, lưu qua khởi động lại, bố cục, Enter, TTS, nhịp cảnh báo hoặc bố cục bốn nút vị trí trên thiết bị. Chưa đóng gói APK hoặc chạy OTA.
