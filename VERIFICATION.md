# Android điện thoại và máy tính bảng · Sau RC4

Nguồn thử nghiệm dựa trên RC4 (2.3.94, commit `8e512bb`). Hai bản vẫn dùng phiên bản nguồn 2.3.94. Xem kết quả kiểm thử RC4 trong commit gốc.

- Gradle 8.9 chạy thành công `:app:compilePhoneDebugKotlin` và `:app:compileTabletDebugKotlin`. Manifest sau khi hợp nhất có mã ứng dụng riêng cho mỗi bản.
- AAPT2 liên kết tài nguyên cả hai bản. Ba bài kiểm thử Kotlin độc lập SpellingCheck, TimerStateCheck và PollPacingCheck đều đạt.
- 43 bài kiểm thử Server ngoài nhóm OTA đạt với Python chạy ở chế độ UTF-8. Hai bài OTA gặp giới hạn quyền tạo liên kết trên Windows trong lần chạy đầy đủ.
- Đối chiếu 2.891 mục phiên âm với hai danh mục đang dùng. `scripts/sync-core.py --check` và `git diff --check` đạt.
- BLOCKED_VISUAL_QA. Chưa cài và mở hai bản trên thiết bị để kiểm tra bố cục, thao tác Enter và âm thanh TTS. Chưa phát hành APK hoặc chạy OTA.
