# Timer Lock Android · Chuẩn giao diện đã duyệt

> **Chuẩn nghiệp vụ đích:** [learning-control-decisions.md](learning-control-decisions.md). Các mô tả cũ về tiến độ riêng theo máy/bộ, cấp thưởng trực tiếp, tiêu toàn bộ ví, timeout lượt học hoặc giới hạn cấp phép khác 60 phút chỉ là hiện trạng/lịch sử, không dùng làm yêu cầu triển khai. EDU-06 và quy tắc UI đã duyệt áp dụng theo hồ sơ quyết định.

Phạm vi triển khai: [improvement-plan.md](improvement-plan.md); chuẩn chung: [unified-ui.md](unified-ui.md).

Áp dụng cho điện thoại và máy tính bảng. [Android Preview V6](ui-baseline/RTL-android-preview-v6.html) là mốc gốc. Các điều chỉnh RC4 dưới đây có ưu tiên khi khác V6. Xem [kiểm chứng thực tế](../VERIFICATION.md).

## Bố cục và màu

Mỗi màn hình có một nhiệm vụ chính. Tiêu đề ngắn, nút ưu tiên 1–3 từ. Chỉ hiện hướng dẫn khi cần. Dùng biểu tượng có nhãn trợ năng cho Cài đặt, Quay lại, Đóng và Phát âm. Tránh emoji và thông tin lặp. Đưa chi tiết kỹ thuật vào Chẩn đoán.

### Chủ đề giao diện (quyết định 17/12/2026)

Thay bảng màu navy/mint cố định bằng ba theme dùng chung cho Timer Lock và Learning. Đây là yêu cầu thiết kế đã chốt, chưa phải xác nhận triển khai.

| Token | Soft Blue sáng | Indigo sáng | Warm Neutral sáng |
|---|---|---|---|
| Nền | #F5F7FB | #F7F7FC | #FAF9F6 |
| Thẻ | #FFFFFF | #FFFFFF | #FFFFFF |
| Nút chính | #2563EB | #5145CD | #34665C |
| Chữ trên nút | #FFFFFF | #FFFFFF | #FFFFFF |
| Chữ chính | #1E293B | #242438 | #292D32 |
| Nền lựa chọn | #E8EFFC | #EEECFC | #E8EFEB |

Mỗi theme có biến thể sáng và tối (tổng sáu bảng màu). Soft Blue là mặc định khi cài mới; chế độ hiển thị mặc định theo hệ thống. Bảng token tối, chữ phụ, đường viền và màu ngữ nghĩa cần hoàn thiện và kiểm tra tương phản trước nghiệm thu.

- Cài đặt → Giao diện: Chủ đề (Soft Blue / Indigo / Warm Neutral), Chế độ hiển thị (Sáng / Tối / Theo hệ thống), xem trước bảng màu và nút mẫu.
- Lưu lựa chọn cục bộ theo thiết bị; đổi ngay không cần khởi động lại, không làm gián đoạn bài học, đồng hồ, số dư thưởng hoặc trạng thái khóa.
- Một ThemeManager (hoặc cơ chế token tập trung tương đương phù hợp kiến trúc hiện hành), không nhân bản màn hình, không thêm thư viện ngoài, không hardcode màu trong từng màn hình.
- Token ngữ nghĩa riêng cho thành công/đáp án đúng (xanh lá), cảnh báo (cam), lỗi/đáp án sai (đỏ); không dùng màu làm tín hiệu duy nhất. Giữ quy tắc cảnh báo đồng hồ dưới một phút.
- Áp dụng cho khóa, sẵn sàng, đang dùng, đồng hồ nổi, sáu dạng bài, phản hồi, kết quả, tích lũy, xác thực, cấp giờ, cài đặt và hộp thoại. Giữ bố cục, câu chữ, thứ tự nút và nghiệp vụ đã duyệt.
- Windows và Web đồng bộ bảng màu ở giai đoạn sau, ngoài phạm vi triển khai Android hiện tại.
- Nghiệm thu cả sáu biến thể trên điện thoại/tablet, dọc/ngang, chữ lớn; WCAG AA (chữ thường 4,5:1, chữ lớn và thành phần UI cần nhận biết 3:1); kiểm tra lưu qua khởi động lại, đổi theme khi đang học/đếm giờ, Learning tắt, xác thực và trạng thái thưởng. Kiểm thử local trước; không tự chạy workflow hoặc phát hành OTA.

| Thành phần | Điện thoại | Máy tính bảng |
|---|---|---|
| Tiêu đề | 20–24sp | 24–28sp |
| Nội dung | 15–16sp | 16–18sp |
| Chữ nút | 16sp | 18sp |
| Đồng hồ chính | 48–60sp | 64–80sp |
| Từ vựng | 28–34sp | 36–44sp |
| Chiều cao nút | 48–52dp | 52–56dp |
| Bo góc | 14dp | 16dp |

Căn giữa cụm nội dung, giới hạn chiều rộng. Các nút xếp dọc cùng nhóm dùng chung chiều rộng. Nút phụ dùng viền theo token màu chủ đạo. Điều chỉnh theo vùng hiển thị, cỡ chữ hệ thống và hướng xoay. Chừa chỗ cho thanh hệ thống và bàn phím. Cho phép cuộn khi thiếu chỗ.

## Khóa và sử dụng

Cài đặt và mở khóa thủ công cần xác thực. Khi học tập được bật và có hồ sơ, máy khóa có **Thử thách từ vựng** hoặc **Thử thách tiếp**. Khi có số dư, chọn phút rồi bấm **Bắt đầu**. Khi đang dùng, hiện đồng hồ, thời gian còn lại, Tiếp tục, Cài đặt và thống kê Hôm nay.

## Thử thách từ vựng

Mũi tên quay lại mở xác nhận thoát. Loại câu ở bên trái, tiến độ bên phải và thanh tiến độ bên dưới. Có nút Chưa biết. Đáp án lựa chọn gửi ngay.

| Nhãn | Trình bày |
|---|---|
| Chọn hình | Một từ, bốn ảnh 2×2 |
| Chọn từ | Một ảnh, bốn từ |
| Điền chữ | Gợi ý ẩn nhiều chữ, nhập toàn bộ từ rồi xác nhận |
| Ghi nhớ → Nhập từ | Hiện từ khoảng 3 giây, ẩn rồi cho nhập |
| Xếp chữ | Chạm lần lượt, có Xóa và Xác nhận |
| Chọn nghĩa | Một từ tiếng Anh ở giữa, ba nút nghĩa tiếng Việt xếp dọc, chọn để chấm ngay |

Chỉ dùng hình có quyền sử dụng, không dùng ảnh AI hoặc emoji. Nếu thiếu hình, dùng nghĩa tiếng Việt khi có. Phản hồi hiện từ, từ loại và nghĩa nếu có, kèm nút loa. Tự chuyển sau thời gian ở mục phản hồi RC4.

### Kết quả và thưởng

Hiện điểm, thưởng, số đúng/sai/chưa biết và danh sách 10 từ với nghĩa và loa. Bố cục một cột trên điện thoại, hai cột trên màn hình đủ rộng. Thử thách tiếp và Đóng nằm cuối trang.

Đạt từ 8/10 nhận 5 phút khi còn hạn mức. Tối đa 30 phút mỗi hồ sơ mỗi ngày UTC+7. Phân biệt số đã kiếm và số dư khả dụng. Bắt đầu dùng số phút đã chọn, tăng giảm theo bước 5 phút. Giữ ưu tiên lệnh phụ huynh.

## Phụ huynh

Mã quản lý dùng để xác thực. Cấp giờ trực tiếp từ 1 đến 60 phút, mặc định 30, bước 15, có thể nhập số.

- **Giao diện** gồm chủ đề, chế độ, đồng hồ nổi và mã quản lý.
- **Hệ thống** gồm kết nối, điều khiển, quyền, chẩn đoán và cập nhật.
- Chia cột khi đủ rộng. Cấu hình học tập trên TX3.

## Thông báo

- Kết nối — Đang kết nối… / Đã kết nối / Mất kết nối / Token không hợp lệ
- Lưu — Đã lưu / Lưu thất bại
- Cập nhật — Đang kiểm tra… / Đã cập nhật
- Trạng thái — Chưa có dữ liệu / Đã đủ thưởng / Hết giờ / Trợ năng gián đoạn
- Khi cần xử lý, thêm Thử lại, Cấp quyền hoặc Kiểm tra theo ngữ cảnh.

## Đối chiếu khi sửa

Kiểm tra nhãn, thứ tự nút, lối vào của phụ huynh, trạng thái có và không có thưởng, giới hạn ngày và Learning tắt. Kiểm tra màn hình hẹp, máy tính bảng, xoay ngang, chữ lớn và thanh điều hướng. Ghi rõ phần đã kiểm tra thực tế và phần còn thiếu.

## Bố cục thích ứng

Chọn hình 2×2. Các ô chữ có kích thước cố định, tự xuống dòng và căn giữa hàng cuối. Nút cùng nhóm có kích thước bằng nhau. Bảo đảm vùng chạm từ 48 dp, hỗ trợ cuộn khi mở bàn phím và chữ lớn.

## Yêu cầu UX bổ sung đã duyệt (17/12/2026)

- Trạng thái mất mạng, tải kho/ảnh/âm thanh lỗi, đồng bộ kết quả, thoát giữa bài, lệnh phụ huynh đến khi học, hết giờ. Không che nội dung nếu vẫn có thể tiếp tục an toàn; không tự cấp thưởng khi TX3 chưa xác nhận.
- Hộp thoại xác thực/cấp giờ/xác nhận thoát; snackbar lưu; trang riêng xem lại và nâng cao. Mã phụ huynh ẩn, Enter xác nhận.
- Trợ năng: nhãn icon, chữ lớn, giảm chuyển động, bàn phím vật lý, không dựa duy nhất vào màu; kiểm tra Material 3, Android Accessibility và WCAG 2.2.
- Hiệu năng: vector icon, font hệ thống, cache ảnh giới hạn, chỉ cập nhật phần đồng hồ cần thiết, đổi theme không restart service khóa, Learning tắt không khởi tạo tài nguyên không cần thiết. Không đổi framework.

## Chọn nghĩa RC4

Quy tắc này thay phần ghép cặp trong V6 và các mô tả trước đó cho bài Android tương tác mới. Ba nút A/B/C và nút Chưa biết cùng chiều rộng tối đa 440 dp, cao tối thiểu 72 dp, cách nhau 14 dp. Nghĩa dài xuống dòng, cả nhóm theo chiều cao nút lớn nhất. Bài cũ có một từ và ba mã ảnh dùng chú thích nếu có và gửi lại đúng mã ảnh.

### Nút, bảng nội dung và phản hồi RC4

- Nút chính chuyển sắc, có cạnh dưới và hiệu ứng nhấn lún. Nút phụ có viền màu. Nút xếp dọc cùng nhóm theo chiều cao lớn nhất sau khi xuống dòng.
- Màn hình đồng hồ và từng trang cài đặt dùng nền chung với đường chia theo hướng bố cục. Danh sách kết quả có đường chia cột trên màn hình rộng.
- Chọn nghĩa có mũi tên đóng, tiến độ bên phải và nút loa 64 dp cạnh từ. Nút loa nhún nhẹ khi mở câu nếu hệ thống bật hoạt ảnh. Phản hồi và danh sách kết quả dùng chung biểu tượng loa với vùng chạm 60 dp và 48 dp. Cả ba dùng hiệu ứng gợn khi chạm.
- Thay thời gian V6 cho mọi câu. Đúng hiện dấu ✓ xanh lá 0,5 giây, sai hiện dấu × đỏ 1,5 giây, chưa biết hiện dấu hỏi 2 giây. Hiện từ và nghĩa dưới thông báo. Chỉ phóng nhẹ khi hệ thống bật hoạt ảnh.
