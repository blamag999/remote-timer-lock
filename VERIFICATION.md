# Android RC3 · 2.3.93 · Chưa nghiệm thu giao diện

Bản tích hợp `c627c93` trên `task/RTL-RC3-UI-FIDELITY` kết hợp `rc` tại `6e947ec` với phần kết quả từ `92d11e3`. So với rc, chỉ mã trong `ParentActivity.finishStudy()` thay đổi. Giữ bản sửa đồng bộ thưởng và poll `08420f5`.

## Điều chỉnh tiếp theo trên `task/RTL-RC3-ANDROID-UI-CORRECTION-02`

Từ `8e79dcf`, Android và phần tạo đề tương tác Server chuyển ghép cặp sang Chọn nghĩa. Kiểm tra đề 10 từ, ba lựa chọn không trùng, kho nhỏ, tiếp tục bài, trả lời sai, gửi lại và số dư thưởng. Không chụp ảnh theo yêu cầu mới.

Sau `9013dae`, chỉ thay Android và tài liệu. Nút nổi, bảng liền mạch, Chọn nghĩa A/B/C, Điền chữ nhập đủ từ và thông báo phản hồi mới. Chưa kiểm chứng hiển thị và thời lượng thực tế trên thiết bị.

## Phạm vi

- Điểm và thưởng cùng nhóm, số lượng tách khỏi nhãn thống kê. Từ và nghĩa trên hai dòng. Tablet đọc theo hàng 1–2, 3–4. Nút cuối xếp dọc nếu không đủ chiều rộng.
- Android và Server 2.3.93, Android versionCode 17. Không sửa HTML, API, workflow hay logic chấm điểm.
- [Hồ sơ QA cũ](docs/qa/rc3-android-ui/VISUAL-QA.md) thuộc bản trước tích hợp. Chưa kiểm tra trực quan APK tích hợp. Chưa xác minh toàn bộ hành trình TX3, trợ năng, media và OTA trên thiết bị.
- [Lịch sử RC2](docs/verification-archive.md)

## Kiểm tra local

Sau `92c2c5e`, cập nhật nút phát âm. Đã build lại APK, chạy lại kiểm thử Kotlin và kiểm tra tài nguyên loa trong APK. Chưa kiểm tra phát âm trên thiết bị. Kết quả Server bên dưới từ lần trước.

- Build bằng `android/build-local-rc.sh` với SDK 34, xác minh chữ ký thử nghiệm v3 và metadata APK đạt. Còn cảnh báo SOFT_INPUT_ADJUST_RESIZE đã lỗi thời.
- SHA-256 APK thử nghiệm `208821c52cee8053a0dcff15d30ed3090ad4eae6c0a157c9a1ca0378098b0bd7`.
- 200 đề ngẫu nhiên trên young và b1, gồm cả hồ sơ có từ đến hạn ôn, đều đủ 10 câu và không lặp lựa chọn giữa các câu Chọn nghĩa.
- SpellingCheck đạt với từ ngắn, dài, sai từng vị trí, 100 giá trị khởi tạo gợi ý và các mốc 500/1500/2000 ms.
- TimerStateCheck, PollPacingCheck, 47/47 kiểm thử Server, `scripts/sync-core.py --check`, `scripts/rc-version.sh` và `git diff --check` đạt.
