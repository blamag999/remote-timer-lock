# Android RC5 · 2.3.95

Bản thử giao diện lấy từ `0fe2af5`, trước luồng PIN và Remote Server. Android giữ mã ứng dụng và kênh OTA của RC4. Version code tăng từ 18 lên 19. Server RC4 vẫn là phiên bản đang dùng cho đợt thử này.

- `scripts/rc-version.sh` trả RC5/2.3.95. Gradle 8.9 chạy thành công `:app:assembleDebug`. AAPT xác nhận mã ứng dụng, version code 19 và version name 2.3.95.
- Máy ảo Android 14 cài và mở được APK debug. Kiểm tra bố cục Điện thoại ở 320×640 dp và Máy tính bảng ở 800×1280 dp. Kiểm tra chế độ Sáng/Tối, lưu lựa chọn qua lần mở lại và chọn được cả bốn vị trí đồng hồ.
- Đã xem ảnh màn Cài đặt thực tế và đối chiếu nhóm điều khiển và lưới vị trí với Preview V6. Các nút kính trong ngoài cụm vị trí vẫn ở mẫu thiết kế. Chưa nghiệm thu phản hồi từ vựng, TTS hoặc nháy dưới một phút trên thiết bị thật.
