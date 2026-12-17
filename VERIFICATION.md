# RTL-UNIFIED-FINALIZATION-01 · 17/12/2026 · HOLD

## Kiểm thử local

- Baseline d957dac có 30/30 kiểm thử server đạt. Sau thay đổi, `python3 -m unittest discover -s server` đạt 45/45. Có log cảnh báo Google Web App trong tình huống mô phỏng lỗi. `node google/test.cjs`, `node --check server/web/app.js`, `python3 scripts/sync-core.py --check` và `git diff --check` đạt.
- Mô phỏng hai máy cùng ví, một giao dịch 30/30 thành công, hai giao dịch 15/30 cùng thành công, ACK lặp và thất lạc, nạp lại trạng thái, chuyển máy, chấm lặp, đổi ngày UTC+7, lệnh phụ huynh, lỗi ghi và rollback trước khi thay tệp. Có kiểm thử dữ liệu cũ, Unicode, công thức bảng tính, nhập lặp và không phát thưởng từ JSON.
- Dùng bản sao Cambridge trên main b83e051 bên ngoài repo. Tạo 100 lượt đầu cho mỗi bộ. Cả 200 có 10 từ khác nhau, đáp án xuất hiện đúng một lần trong danh sách lựa chọn. Bộ thiếu nhi đúng mẫu 3/4/3. Cả hai bộ có đủ sáu dạng và chọn nghĩa trong toàn bộ mẫu. Chưa kiểm duyệt ngữ nghĩa từng phương án.
- Chromium headless với dữ liệu mô phỏng, năm tab, viewport 320/768/1200 px, chọn sáu biến thể và kiểm tra lưu sau reload. Không phát hiện nút, ô nhập, select, section hoặc nav vượt cạnh phải. Chromium với server HTTPS tạm trên loopback đã tạo hồ sơ, gán thiết bị mô phỏng, bật học, xuất và nhập JSON, gửi 45 phút và kiểm tra lệnh chờ. Một lần chờ gán máy quá 3,5 giây. Đã khóa lựa chọn lúc tải và lọc phản hồi cũ. Hai lần chạy cuối đạt với timeout kiểm thử 8 giây. Chưa đo độ trễ TX3.
- Sáu bảng màu trùng token cơ bản. test_palette kiểm tra 96 cặp màu, ngưỡng 4,5 cho chữ và 3 cho viền. Chưa xác nhận WCAG AA cho toàn màn hình.
- Android dùng AAPT2 8.2.2, android.jar SDK 34 chính thức, ECJ và K2JVMCompiler 1.9.22, đích JVM 17. Biên dịch tài nguyên và mã đạt, một cảnh báo SOFT_INPUT_ADJUST_RESIZE. TimerStateCheck và PollPacingCheck chạy độc lập đạt, gồm Endpoint và WakeRecovery. Không đóng gói APK.
- Windows chạy `dotnet build windows/TimerLock.Windows.csproj -p:EnableWindowsTargeting=true` trên Linux với .NET SDK 8.0.428, Debug đạt, 0 lỗi và 0 cảnh báo. Không chạy WinForms thực tế.

## Hiệu năng và giới hạn

So sánh d957dac và bản đã cache membership. Mỗi lần dùng tiến trình Python mới, cùng danh mục main và 3 máy chưa gán, gọi DeviceRegistry.list 100 lần. Trung vị 3 lần đo CPU process_time giảm từ 272,95 xuống 106,55 ms. RSS đỉnh trung vị 16.880 và 16.504 KiB. Kích thước tổng server.py, devices.py và ba tệp Web tăng từ 99.032 lên 138.822 byte. Đây là kích thước mã nguồn. Phép đo không bao gồm hồ sơ dài hạn, mạng, tiêu thụ pin hay gói cài đặt.

Mỗi câu ghi tệp nháp nhỏ, hồ sơ đầy đủ vẫn được ghi lại ở đầu và cuối lượt. Cần đo tăng trưởng lịch sử, CPU, RAM và tải nền trên TX3 thật. Chưa có thiết bị Android, Windows hoặc TX3 để nghiệm thu mất điện, màn hình tắt, kết nối lại, TTS, DPI, phóng to, trợ năng, xác thực qua cấu hình quản trị thật và phiên bản client cũ. Xem checklist và quy trình phục hồi trong docs/implementation-handoff.md.
