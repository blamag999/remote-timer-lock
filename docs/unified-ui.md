# Timer Lock · Unified Design System

> **Chuẩn nghiệp vụ đích:** [learning-control-decisions.md](learning-control-decisions.md). Các mô tả cũ về tiến độ riêng theo máy/bộ, cấp thưởng trực tiếp, tiêu toàn bộ ví, timeout lượt học hoặc giới hạn cấp phép khác 60 phút chỉ là hiện trạng/lịch sử, không dùng làm yêu cầu triển khai. EDU-06 và quy tắc UI đã duyệt áp dụng theo hồ sơ quyết định.

Baseline thiết kế đa nền tảng, 17/12/2026. Android giữ chuẩn đã duyệt tại [android-ui.md](android-ui.md). Windows, Server Web và Design System chung đã được người dùng duyệt ngày 17/12/2026; chốt phạm vi thiết kế, sẵn sàng triển khai, chưa nghiệm thu mã nguồn. Khi khác biệt, giữ nghiệp vụ và bảo mật hiện hành; không thay thế chuẩn Android đã duyệt.

Phạm vi triển khai và các thành phần đóng băng: [improvement-plan.md](improvement-plan.md).

## Nhận diện chung
- Minimal EdTech (Android), Minimal Desktop (Windows), Minimal Dashboard (Web). Chung token, biểu tượng, nhãn trạng thái và thứ bậc thao tác; bố cục theo nền tảng.
- Ba theme Soft Blue (mặc định), Indigo, Warm Neutral; Android, Windows và Web có Sáng/Tối/Theo hệ thống. Đối chiếu [chuẩn Android](android-design-standard.md) và token Android trong [TimerUi.kt](../android/app/src/main/java/io/github/blamag999/remotetimerlock/TimerUi.kt). Hoàn thiện sáu bảng token (nền, thẻ, chữ chính/phụ, accent, on-accent, lựa chọn, viền, focus, success, warning, danger) và kiểm tra WCAG AA trước nghiệm thu; không tự chọn bảng tối khác nhau giữa nền tảng.
- Lưu theme cục bộ Android/Windows và theo trình duyệt Web; Windows và Web mặc định theo hệ thống; không đổi giá trị Android đã lưu khi chỉnh giao diện. Không đồng bộ theme qua API, không đổi trạng thái khóa, phiên học hoặc đếm giờ khi đổi theme.
- Spacing 4/8/12/16/24/32; icon 24; bo nút 14, thẻ 16 làm chuẩn tham chiếu (dp Android, DIP Windows, CSS px Web). Vùng chạm 48 trên thiết bị cảm ứng; Windows/Web desktop có thể dùng điều khiển gọn hơn nhưng đủ vùng thao tác. Font hệ thống, số đồng hồ độ rộng cố định, ít bóng, hiệu ứng nhẹ và tôn trọng giảm chuyển động. Android dùng gradient tĩnh tiết chế theo chuẩn hiện hành; không suy rộng phong cách Aero sang Windows/Web.
- Khóa/hết giờ trung tính; sẵn sàng/đang dùng accent; kết nối và thành công xanh lá; mất kết nối xám hoặc cam theo mức độ; cảnh báo cam; lỗi và thao tác phá hủy đỏ. Giữ cảnh báo đồng hồ Android đã duyệt. Không dùng màu làm dấu hiệu duy nhất.
- Không thêm framework/thư viện ngoài, không đổi protocol/API chỉ vì UI. Token tập trung mỗi nền tảng; có thể dùng một bảng dữ liệu chuẩn sinh token lúc build nếu phù hợp, không thêm phụ thuộc runtime.

## Windows
- Giữ WinForms/công nghệ hiện hành, font Segoe UI, vector/native icon; không Acrylic/Mica, không hiệu ứng nặng.
- Khóa: biểu tượng, trạng thái, thao tác hiện có. Sẵn sàng: thời lượng và Bắt đầu. Đang dùng: đồng hồ/cảnh báo nhỏ không che nội dung. Hết giờ: trở lại khóa. Cài đặt phân nhóm Điều khiển, Giao diện, Hệ thống theo chức năng thực có; kết nối, cập nhật, chẩn đoán và xác nhận tắt máy giữ nguyên quyền và luồng hiện có.
- Cài đặt giao diện: ba theme, sáng/tối/hệ thống, xem trước. Đổi theme không restart service, không reset countdown, không làm mất bảo vệ nhiều màn hình. Không bổ sung Learning Windows trong phạm vi này.
- DPI 100–200% và mixed DPI, nhiều màn hình, thay đổi độ phân giải, sleep/resume; Tab/Enter, focus rõ, chữ không cắt. Giữ offline countdown, polling, Task Scheduler, cập nhật và xác thực hiện có.
- Chỉ cập nhật chữ số khi cần; không thêm tác vụ nền vì theme.

## Server Web (TX3)
- Giữ HTML/CSS/JS hiện hành, CSS custom properties, SVG, font system-ui; không framework, CDN font hoặc thư viện biểu đồ mới.
- Năm mục điều hướng: Tổng quan (thiết bị, trạng thái, thời gian, cấp giờ, khóa ngay); Thiết bị (thêm, đổi tên, token, gỡ kết nối); Học tập (bật/tắt, chọn bộ, tiến độ, thưởng theo dữ liệu hiện có); Lịch sử (lệnh, sử dụng ứng dụng); Cài đặt (giao diện, Google Sheets, cập nhật máy chủ).
- Desktop thanh điều hướng trái, tablet thu gọn, mobile điều hướng gọn (ưu tiên không che thao tác); nội dung responsive, bảng có phương án cuộn hoặc thẻ. Giữ thiết bị đang chọn nhất quán giữa các tab, hiển thị rõ tên máy trước thao tác điều khiển.
- Tổng quan ưu tiên trạng thái và điều khiển nhanh, không thêm KPI không có dữ liệu. Cấp giờ dùng lựa chọn nhanh và tùy chỉnh theo giới hạn hiện có; khóa ngay/gỡ kết nối phân biệt rõ, xác nhận thao tác phá hủy theo cơ chế hiện hành. Token ẩn mặc định; không lưu token vào cấu hình theme.
- Learning quản lý theo từng thiết bị; phân biệt bộ Cambridge, từ đã gặp/nhớ tốt, tích lũy/hôm nay nếu API đã cung cấp. Không giả lập số liệu hoặc thêm API trong đợt thiết kế. Ẩn cấu hình phụ thuộc khi không hỗ trợ; vẫn giữ lối bật Learning cho thiết bị hỗ trợ.
- Loading/empty/error/offline/stale rõ ràng; không hiển thị lệnh thành công khi chưa được xác nhận; giữ thông tin cũ có nhãn khi mất mạng. Không tăng polling vì UI, không tải lại toàn trang khi đổi tab/theme. Giữ Google Sheets, OTA và toàn bộ chức năng hiện có.
- Điều hướng bằng bàn phím, focus visible, label/ARIA, thông báo trạng thái phù hợp; kiểm tra viewport hẹp, tablet, desktop, zoom 200%, sáu biến thể màu.

## Nghiệm thu
- Kiểm tra sáu biến thể trên mỗi nền tảng, tương phản WCAG AA, trạng thái, responsive, lưu theme và đổi theme trong lúc hoạt động.
- Kiểm thử local theo AGENTS.md, sau đó thiết bị thật; đo tài nguyên trước/sau, ghi rõ kết quả thực tế và phần chưa kiểm tra. Không tăng đáng kể RAM/CPU hoặc dung lượng gói chỉ vì UI.
- Không chạy workflow, build phát hành hoặc OTA khi chưa có yêu cầu. Tài liệu không phải bằng chứng nghiệm thu mã nguồn.
