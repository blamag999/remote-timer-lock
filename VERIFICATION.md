# Android RC3 · 2.3.93 · Chưa nghiệm thu giao diện

Bản tích hợp `c627c93` trên `task/RTL-RC3-UI-FIDELITY` kết hợp `rc` tại `6e947ec` với phần kết quả từ `92d11e3`. So với rc, chỉ mã trong `ParentActivity.finishStudy()` thay đổi. Giữ bản sửa đồng bộ thưởng và poll `08420f5`.

## Phạm vi

- Điểm và thưởng cùng nhóm, số lượng tách khỏi nhãn thống kê. Từ và nghĩa trên hai dòng. Tablet đọc theo hàng 1–2, 3–4. Nút cuối xếp dọc nếu không đủ chiều rộng.
- Android và Server 2.3.93, Android versionCode 17. Không sửa HTML, API, workflow hay logic chấm điểm.
- [Hồ sơ QA cũ](docs/qa/rc3-android-ui/VISUAL-QA.md) thuộc bản trước tích hợp. Chưa kiểm tra trực quan APK tích hợp. Chưa xác minh toàn bộ hành trình TX3, trợ năng, media và OTA trên thiết bị.
- [Lịch sử RC2](docs/verification-archive.md)

## Kiểm tra local

- Build bằng `android/build-local-rc.sh` với SDK 34, xác minh chữ ký thử nghiệm v3 và metadata APK đạt. Còn cảnh báo SOFT_INPUT_ADJUST_RESIZE đã lỗi thời.
- SHA-256 APK thử nghiệm `021d093d5a12edac52bee65201fe56779629e1501a1425522f63c97050947f9d`.
- TimerStateCheck, PollPacingCheck, 45/45 kiểm thử Server, `scripts/sync-core.py --check`, `scripts/rc-version.sh` và `git diff --check` đạt.
