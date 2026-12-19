# Android Learning · Bàn giao RC4

Mốc phát hành và QA ở [VERIFICATION.md](../VERIFICATION.md). Xem [hướng dẫn học](../learning/README.md) và [quy tắc ví, ôn tập, nhập xuất](learning-control-decisions.md).

## Luồng đã triển khai

- `server/devices.py` tạo 10 câu, giữ đáp án và bản nháp, xử lý điểm và ví. `9013dae` thay ghép cặp ở bài tương tác mới bằng Chọn nghĩa. Đề cũ giữ nguyên để không làm mất lượt.
- `ParentActivity.kt` hiển thị câu hỏi, gửi câu trả lời, nhận phản hồi và kết quả. `TimerUi.kt` quản lý nút nổi, lưới, cột và màu. `92c2c5e` bổ sung `StudyRules.kt` cho Điền chữ và thời gian phản hồi. `3026858` dùng nút loa chung với `ic_pronounce.xml`.
- Đề Điền chữ từ Server RC4 vẫn khuyết một ký tự. Android ẩn thêm chữ theo ID lượt và chỉ số câu, yêu cầu nhập cả từ. Android kiểm tra các chữ đã biết trước khi gửi đáp án tương thích. Xem [quy tắc chi tiết](learning-control-decisions.md).
- Đúng 500 ms, sai 1.500 ms, chưa biết 2.000 ms sau khi nhận kết quả. Chọn nghĩa chạm để gửi ngay. Xếp chữ và Điền chữ cần xác nhận. Trang kết quả có 10 từ, phát âm, Thử thách tiếp và Đóng. Dùng phút tại màn hình khóa.

## Kiểm tra trên thiết bị còn chờ

1. Sao lưu TX3, cập nhật Server rồi Android từ bản ký phát hành. Kiểm tra hồ sơ, số dư, lệnh đang chờ và mở lại bài dở trước khi thử đề mới.
2. Kiểm tra ba nghĩa khác nhau mỗi câu, từ dài, ẩn chữ ở nhiều vị trí, sai chữ hiện hoặc ẩn, bàn phím, loa tiếng Anh, chữ lớn và chế độ tối. Thử các chiều rộng 320, 360, 393, 412, 600 và 800 dp.
3. Thử mất kết nối khi trả lời, gửi lại, dùng một phần ví trên máy khác, hạn mức ngày, đồng hồ khi ngoại tuyến và ưu tiên lệnh phụ huynh. Ghi lại bản cài và kết quả thực tế.

## Kiểm thử local

Từ gốc repo chạy `python3 -m unittest discover -s server -v`, `python3 scripts/sync-core.py --check` và `bash scripts/rc-version.sh`. Build debug bằng Gradle hoặc dùng [script build RC local](../android/build-local-rc.sh) với JDK 17, SDK 34, Gradle 8.9, ECJ và khóa thử riêng. Không dùng APK ký thử thay cho bản OTA.

Với Kotlin CLI trên PATH, chạy các bài kiểm tra độc lập như sau.

```bash
set -e
src=android/app/src
pkg=io.github.blamag999.remotetimerlock
out=$(mktemp -d)
kotlinc "$src/main/java/io/github/blamag999/remotetimerlock/"{StudyRules,TimerState,Endpoint,PollPacing,WakeRecovery}.kt "$src"/testStandalone/*.kt -d "$out"
for check in SpellingCheck TimerStateCheck PollPacingCheck; do
  kotlin -classpath "$out" "$pkg.${check}Kt"
done
```
