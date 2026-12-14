# Kiểm thử ngày 14/12/2026

- Sau OTA, chế độ không khóa đạt 19/19 kiểm thử server. Node mô phỏng ghi lỗi và lượt sử dụng không khóa, kiểm tra tương thích HMAC và chạy lại kiểm thử Personal Hub. Chưa triển khai Google thật, chưa phát hành thay đổi này qua OTA.

- Sau OTA, kiểm thử Node xác nhận bộ nhận lưu hơn 100 lượt và vẫn giới hạn 100 lỗi. Mô phỏng lượt cũ qua giao thừa, gửi trùng và dữ liệu Hub 522 lượt trên hai máy. Kiểm thử Chromium 375 và 1280 px với dữ liệu mô phỏng. Chưa triển khai vào tài khoản Google thật.

- Đã phát hành server 2.2.0 và Windows 1.1.0 từ bd00b19, Android 2.2.4 (11) từ c0ab3f0 sau khi thêm cấp thời gian trong Cài đặt. Cả ba release đều immutable và có đủ tệp. APK tải lại khớp SHA-256 trên GitHub, cùng chứng chỉ với 2.2.3 và có hai nhãn cấp thời gian trong DEX. Đã so khớp nội dung gói server với mã nguồn. Quy trình phát hành kiểm tra khóa OTA và chứng chỉ Windows so với bản trước. Chưa cài lên thiết bị thật hay triển khai Apps Script.

- Thời lượng ứng dụng · 18/18 kiểm thử server đạt. Mô phỏng 30 phút mẫu cho lệnh 5 và 10 phút qua hai lượt, gửi trùng và khởi tạo lại server. Đổi ứng dụng, tạm dừng và kết nối lại cho kết quả 8,5 giây và 8 giây. Node kiểm tra giới hạn riêng 100 lượt và 100 lỗi, bản tin cũ và gửi trùng. Biên dịch Android SDK 34 và .NET 8 đạt, TimerStateCheck và PollPacingCheck đạt. Chưa đo sai số trên thiết bị thật hoặc Google Sheets thật.

- Báo cáo lỗi Google Web App · 16/16 kiểm thử server đạt, gồm chữ ký, phản hồi sai, timeout và không lưu ID báo cáo vào tệp trạng thái. Node mô phỏng 105 báo cáo của hai máy, giữ 100 dòng mới nhất, không nhân đôi khi gửi lại, từ chối chữ ký sai và yêu cầu quá hạn. Kiểm tra cú pháp dashboard đạt. Kotlin SDK 34, TimerStateCheck, PollPacingCheck và biên dịch Windows .NET 8 đạt. Chưa triển khai Apps Script hoặc chạy xuyên suốt trên Google và thiết bị thật.
- Sau khi tách trạng thái công tắc trợ năng và kết nối dịch vụ, chạy lại AAPT2, biên dịch Kotlin SDK 34, TimerStateCheck và PollPacingCheck đều đạt. Chưa kiểm tra trực tiếp trên MIUI. Khi tái hiện, đối chiếu giờ mất kết nối với mục Thiết lập → Xem lần dừng ứng dụng gần nhất (Android 11 trở lên). Android có thể ngắt dịch vụ mà tiến trình vẫn chạy.
- AAPT2 xử lý tài nguyên và manifest, Kotlin biên dịch với SDK 34. TimerStateCheck và PollPacingCheck đạt. Mô phỏng khôi phục lượt tạm dừng trước và sau khi bật màn hình, giữ chính xác 12.345 ms rồi hết giờ.
- ADB không thấy thiết bị. Chưa thử ROM thật, mất mạng, dịch vụ bị dừng khi ngủ, xác nhận OTA hoặc thao tác ba nút và cử chỉ.

- Trước khi ký Android 2.2.4 (11), server 2.2.0 và Windows 1.1.0, chạy lại 18 kiểm thử server, kiểm tra cú pháp dashboard, mô phỏng Google và Hub, biên dịch .NET 8, Kotlin SDK 34 và hai bộ kiểm thử Kotlin. Tất cả đạt.
