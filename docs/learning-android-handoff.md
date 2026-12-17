# Bàn giao triển khai Android Learning (tiếp nối `2b8d9bb`)

> **Chuẩn nghiệp vụ đích:** [learning-control-decisions.md](learning-control-decisions.md). Các mô tả cũ về tiến độ riêng theo máy/bộ, cấp thưởng trực tiếp, tiêu toàn bộ ví, timeout lượt học hoặc giới hạn cấp phép khác 60 phút chỉ là hiện trạng/lịch sử, không dùng làm yêu cầu triển khai. EDU-06 và quy tắc UI đã duyệt áp dụng theo hồ sơ quyết định.

Tài liệu lưu hiện trạng và kế hoạch để tiếp tục hoàn thiện giao diện Learning trên Android ở phiên sau. Giữ nguyên cơ chế thưởng, ôn tập, khóa máy, xác thực, theme chung và giao thức hiện có; không chạy GitHub Actions, không phát hành OTA/APK. Tham chiếu chuẩn: [android-ui.md](android-ui.md), [improvement-plan.md](improvement-plan.md), [learning/README.md](../learning/README.md).

## 1. Hiện trạng đã hoàn thành & push (HEAD `2b8d9bb`)

- **Kho ảnh minh họa Cambridge thiếu nhi**: `686/1.190` từ có ảnh PNG nguồn mở (`art/001–030` đã nâng cấp, `art/101–135` Fluent, `art/201–824` bổ sung; `689` tệp PNG, `12,45 MB`, `<= 64 KB`, `<= 640×640`, `art_tool.py audit` 0 lỗi); `504` từ trừu tượng/ngữ pháp giữ dạng chữ.
- **Từ loại & nghĩa tiếng Việt**:
  - [young-pos.json](../learning/young-pos.json): `1.190/1.190` từ, 12 mã từ loại Cambridge, `154` từ nhiều từ loại.
  - [young-sense.json](../learning/young-sense.json): `130` từ tách nghĩa theo từ loại (ví dụ `watch`: `n.` đồng hồ đeo tay; `v.` xem, theo dõi).
  - [young-vi.json](../learning/young-vi.json): đã rà `229` mục + nghĩa phẳng có nhãn tương thích app cũ.
  - [cambridge.json](../learning/cambridge.json): `239.841 B / 524.288 B`, đủ `pos`, `senses`, `meaning`, `image`, `level`.
- **Server (`server/devices.py`)**: đã nạp `pos` tiếng Việt, trả `pos` trong `lesson` và `review_pos` trong `/api/study-submit`; `35` kiểm thử server đạt.

## 2. Hiện trạng app Android Learning (trước khi chỉnh)

- **Đã có khung cơ bản**: [LockService.kt](../android/app/src/main/java/io/github/blamag999/remotetimerlock/LockService.kt#L628) (nút Học từ vựng), [Protocol.kt](../android/app/src/main/java/io/github/blamag999/remotetimerlock/Protocol.kt#L154) (`/api/study-start`, `/api/study-submit`, buffer `16385` ký tự), [StudyIllustrations.kt](../android/app/src/main/java/io/github/blamag999/remotetimerlock/StudyIllustrations.kt) (tải/cache `art/XXX.png`), [ParentActivity.kt](../android/app/src/main/java/io/github/blamag999/remotetimerlock/ParentActivity.kt#L237-L465) (chạy được 6 dạng bài và xem lại `word · meaning`).
- **Chưa hiển thị dữ liệu mới & các lỗi cần sửa**:
  1. Chưa hiển thị `pos`, `senses` (tách nghĩa theo từ loại), `level`, hình thumbnail trong màn hình kết quả, kết quả đúng/sai từng câu và phát âm TTS.
  2. `pairs` bấm `"?"` nối hình xuống cuối trang (sau nút `"Về màn hình khóa"`); `recall` sau 3,5 giây nối ô nhập xuống cuối trang và không hủy `studyHandler` trong `onDestroy()`.
  3. `word_image` xếp 4 hình dọc kèm nút phụ `"Chọn hình 1..4"` thay vì lưới 2×2 bấm trực tiếp lên thẻ; `35` ảnh PNG có kênh trong suốt hiển thị trực tiếp trên nền tối `#0c1825` thiếu tấm nền sáng.
  4. Chưa có thanh tiến độ 10 đoạn, xác nhận thoát giữa bài, nút `"Học lại"`, cache ảnh đĩa chưa giới hạn/ghi nguyên tử, `worker` đơn luồng tải tuần tự từng ảnh.

## 3. Kế hoạch triển khai phiên sau (7 bước)

1. **`server/devices.py` (mở rộng tối thiểu, tương thích ngược)**:
   - Kiểm tra trường tùy chọn `senses` trong `Learning.parse` (từ điển 1–6 mục, khóa thuộc `POS_LABELS`, giá trị chuỗi 1–120 ký tự); nạp `pos_codes` và `senses` trong `Learning.load`.
   - Trong `Learning.lesson`: gắn `level`, `pos` (trừ `image_word` để không lộ đáp án), `senses`/`meaning` (ở `missing`/`letters`/`recall`; giữ `hint` nguyên ở từ không hình), `word_pos` (ở `pairs`). Lưu `pos_codes`, `senses`, `images`, `levels` trong bản ghi `lesson` nội bộ.
   - Trong `DeviceRegistry.learning_request`: `/api/study-start` trả thêm `bank` (tuyệt đối không trả `answers`); `/api/study-submit` trả thêm `review_items` (10 mục gồm `word`, `correct`, `level`, `pos`, `meaning`, `senses`, `image`, fallback đọc từ `self.study` cho lesson cũ), giữ nguyên `review`, `review_pos`, `reward`, `advance`.
   - Đã đo worst-case với `ensure_ascii=True`: `start` `5.728 B`, `submit` `5.150 B` (an toàn dưới ngưỡng `16.384 B`).
2. **`server/test_learning.py`**: bổ sung test kiểm tra `senses` trong `parse`, metadata 6 dạng câu hỏi, `review_items`, fallback lesson cũ, idempotent replay và kích thước JSON `< 16.384 B`.
3. **Tài nguyên Android & `TimerUi.kt`**:
   - Tạo `android/app/src/main/res/drawable/ic_volume.xml` (vector loa 24×24dp, không emoji).
   - Thêm `<intent><action android:name="android.intent.action.TTS_SERVICE" /></intent>` vào `<queries>` trong `AndroidManifest.xml` (cần cho Android 11–14, `targetSdk 34`).
   - Bổ sung vào `TimerUi.kt` các token `cardBg`, `cardStroke`, `plateBg` (`#f8fafc` cho PNG), `successInk`, `warnInk` và helper `outlinedCard()`.
4. **`StudyData.kt` + `testStandalone/StudyDataCheck.kt`**:
   - `StudyData.kt` thuần Kotlin stdlib (không import `android.*` hay `org.json.*`): ánh xạ 12 mã POS, `levelLabel`/`bankLabel`, `formatWordMeta`, `extractSenseLines` (gộp nghĩa trùng như `late`, fallback regex tách chuỗi phẳng server cũ tôn trọng `;` bên trong nghĩa), `orderReviewItems` (câu sai lên trước), `buildPairsAnswer`.
   - `StudyDataCheck.kt` kiểm tra các trường hợp `watch`, `late`, `so`, `cross`, `bat`, từ B1 thiếu `pos`/`meaning`, `orderReviewItems` và `buildPairsAnswer`.
5. **`StudyIllustrations.kt`**: ghi cache nguyên tử qua tệp `.tmp` → `renameTo`, xóa và tải lại khi tệp cache đĩa hỏng, giới hạn cache đĩa tối đa `160` tệp `study-*.png` (dọn tệp cũ nhất về `120`).
6. **`ParentActivity.kt` (chỉ khu vực Study + `onDestroy`)**:
   - `studyImagePool` tối đa 2 luồng và `TextToSpeech` đều khởi tạo lười khi mở bài học; dọn `studyHandler`, `studyImagePool`, `studyTts` trong `onDestroy()`.
   - Thanh trên (`Đóng` / tiến độ / tên bộ từ), thanh tiến độ 10 đoạn, hộp thoại xác nhận thoát (`confirmExitStudy` + nút Back), thẻ ảnh có tấm nền sáng `plateBg` và fallback nghĩa khi lỗi tải ảnh.
   - Sửa cả 6 dạng bài: `word_image` lưới 2×2 bấm trực tiếp thẻ; `image_word` giữ bí mật `pos`; `missing` làm nổi bật ô `_` + Enter gửi; `recall` khung cố định trước nút `"Bỏ qua"` kèm đếm ngược 3 giây rồi đổi sang ô nhập; `letters` chạm thêm/trả từng chữ; `pairs` 2 cột chạm ghép từ–hình.
   - Màn hình kết quả: giữ logic điểm/thưởng/poll hiện tại, thêm nút `"Học lại"`, danh sách `"Xem lại từ vựng"` từ `review_items` (fallback `review`/`review_pos`) hiển thị thumbnail, đúng/sai, cấp độ, từ loại, nghĩa tách theo từ loại và nút loa.
7. **Kiểm thử & cập nhật tài liệu**:
   - Chạy `python3 -m unittest discover -s server -v`, `python3 learning/art_tool.py audit`, biên dịch AAPT2 + `K2JVMCompiler` SDK 34 và chạy `TimerStateCheck`, `PollPacingCheck`, `StudyDataCheck`.
   - Cập nhật `AGENTS.md`, `learning/README.md`, `VERIFICATION.md`, commit và push lên `main` (không chạy GitHub Actions, không phát hành OTA/APK).

## 4. Lệnh biên dịch & kiểm thử Android cục bộ đã xác nhận trên VM

`gradle` trên VM cần mạng để nạp dependency; dùng pipeline offline của `android/build-offline.ps1` trực tiếp với `/opt/android-sdk` và `/usr/share/gradle/lib/kotlin-stdlib-1.9.22.jar` đã chạy thành công:

```bash
OUT=$(mktemp -d) && trap 'rm -rf "$OUT"' EXIT
SDK=/opt/android-sdk
AAPT2=$SDK/build-tools/34.0.0/aapt2
JAR=$SDK/platforms/android-34/android.jar
LIB=/usr/share/gradle/lib
STDLIB=$LIB/kotlin-stdlib-1.9.22.jar
MAIN=android/app/src/main
mkdir -p "$OUT/classes" "$OUT/gen"
"$AAPT2" compile --dir "$MAIN/res" -o "$OUT/res.zip"
"$AAPT2" link -I "$JAR" --manifest "$MAIN/AndroidManifest.xml" --java "$OUT/gen" -o "$OUT/raw.apk" "$OUT/res.zip"
javac -d "$OUT/classes" $(find "$OUT/gen" -name 'R.java')
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -classpath "$JAR:$STDLIB:$OUT/classes" -d "$OUT/classes" $(find "$MAIN/java" -name '*.kt')
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -classpath "$STDLIB" -d "$OUT/check.jar" \
  "$MAIN/java/io/github/blamag999/remotetimerlock/TimerState.kt" \
  "$MAIN/java/io/github/blamag999/remotetimerlock/Endpoint.kt" \
  android/app/src/testStandalone/TimerStateCheck.kt
java -cp "$OUT/check.jar:$STDLIB" io.github.blamag999.remotetimerlock.TimerStateCheckKt
```
