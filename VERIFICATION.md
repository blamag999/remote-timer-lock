# Android và Server RC4 · 2.3.94

Nguồn từ `3026858`, Android versionCode 18. Giữ nguyên Windows, quy trình OTA, API và cách tính thưởng. [Lịch sử RC3](docs/verification-archive.md).

## Kiểm thử local

- Server đạt 47/47. SpellingCheck, TimerStateCheck và PollPacingCheck đạt.
- `scripts/rc-version.sh`, `scripts/sync-core.py --check` và `git diff --check` đạt.
- APK thử nghiệm SDK 34, chữ ký v3 và metadata đạt. SHA-256 local `b873a75948f3a1586ef7990eea449cf7a89b61dc6c412e77ed84b95bc387302d`. Bản OTA cần chữ ký phát hành riêng.
- Người dùng bỏ yêu cầu chụp ảnh. Chưa xác minh giao diện, phát âm và cập nhật trực tiếp trên thiết bị.

## Cập nhật thử nghiệm

Sao lưu trạng thái Server trước khi cập nhật. Cập nhật Server rồi Android để nhận bộ đáp án mới khi bắt đầu bài mới. Bài đang làm vẫn dùng đề cũ.
