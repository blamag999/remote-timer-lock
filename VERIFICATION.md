# Android và Server RC4 · 2.3.94

Đã phát hành từ `8e512bb5aec747e6f45843850fbd79e7149d0c7f`, Android versionCode 18. Giữ nguyên Windows, quy trình OTA, API và cách tính thưởng. [Lịch sử RC3](docs/verification-archive.md).

## Kiểm thử local

- Server đạt 47/47. SpellingCheck, TimerStateCheck và PollPacingCheck đạt.
- `scripts/rc-version.sh`, `scripts/sync-core.py --check` và `git diff --check` đạt.
- APK thử nghiệm SDK 34, chữ ký v3 và metadata đạt. SHA-256 local `b873a75948f3a1586ef7990eea449cf7a89b61dc6c412e77ed84b95bc387302d`. Đây là APK ký thử, chỉ dùng khi phát triển.
- Người dùng bỏ yêu cầu chụp ảnh. Chưa xác minh giao diện, phát âm và cập nhật trực tiếp trên thiết bị.

## Phát hành OTA đã xác minh

[Workflow 50428100490](https://github.com/blamag999/remote-timer-lock/actions/runs/50428100490) trên `rc` đã hoàn thành cả hai job. Đã tải lại các gói, kiểm tra SHA-256 và `SOURCE-COMMIT` trùng commit bên trên.

- [Android RC4](https://github.com/blamag999/remote-timer-lock/releases/tag/android-v2.3.94) đạt kiểm tra chữ ký APK, dấu vân tay chứng thư phát hành, versionName 2.3.94 và versionCode 18.
- [Server RC4](https://github.com/blamag999/remote-timer-lock/releases/tag/server-v2.3.94) đạt kiểm tra gói cập nhật và bootstrap, khóa công khai, chữ ký manifest, tag và mã băm gói OTA.
- Cả hai release bất biến, công khai, không đánh dấu prerelease. Latest vẫn là `android-v2.3.0` tại thời điểm kiểm tra. Chưa xác nhận thiết bị đã cài đặt.

## Cập nhật thử nghiệm

Sao lưu trạng thái Server trước khi cập nhật. Cập nhật Server rồi Android để nhận bộ đáp án mới khi bắt đầu bài mới. Bài đang làm vẫn dùng đề cũ.
