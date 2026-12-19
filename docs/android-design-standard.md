# Chuẩn thiết kế Remote Timer Lock Android

**Phạm vi:** giao diện Android trên điện thoại và tablet. Đây là nguồn chuẩn hiện hành cho cách trình bày. [Android V6](ui-baseline/RTL-android-preview-v6.html) là bản minh họa luồng, [ảnh kính duyệt](ui-baseline/RTL-android-glass-buttons.png) là tham chiếu vật liệu, không phải yêu cầu chép từng pixel. Khi mâu thuẫn với mô tả thị giác cũ trong [android-ui.md](android-ui.md), dùng tài liệu này. [Quyết định Learning](learning-control-decisions.md) và [từ ngữ UI](ui-copy.md) vẫn quyết định nghiệp vụ và nội dung.

## 1. Chữ, kích thước và bố cục

| Vai trò | Điện thoại | Tablet |
|---|---:|---:|
| Tiêu đề màn Sẵn sàng | 28 sp | 32 sp |
| Thời lượng ở màn cấp giờ | 38 sp | 46 sp |
| CTA chính (Bắt đầu, Kế tiếp) | 18 sp | 22 sp |
| Đáp án dạng hàng | 17 sp | 19 sp |
| Nội dung thường | 16 sp | 17 sp |

- Chữ dùng sp và tôn trọng cỡ chữ hệ thống. Không nhân chồng tỉ lệ theo thiết bị hoặc ép nhỏ chữ để nhét vào nút. Khi chữ lớn hoặc cửa sổ hẹp, ưu tiên dồn cột, cuộn trang và cho câu chữ xuống dòng.
- Lấy chiều rộng cửa sổ đang dùng làm mặc định. Cho phép ghi đè Điện thoại/Tablet trong Giao diện, có lựa chọn Tự động. Tablet dùng hai cột cho danh sách kết quả hoặc nhóm Cài đặt khi đủ rộng; màn khóa/Sẵn sàng vẫn một cột. Không kéo nút chính theo toàn bộ bề ngang tablet.
- Dùng khoảng cách 4/8/12/16/24 dp. Nhóm thao tác cùng bề rộng, không có khoảng trống do phần tử ẩn đột ngột. Các điều khiển có vùng chạm tối thiểu 48×48 dp.
- Logo là vòng đếm giờ và lỗ khóa, nền xanh lam trầm, nét trắng, một điểm xanh ngọc. Logo phẳng để không tranh với kính của nút; không dùng logo như nút điều khiển.

## 2. Nút, vật liệu và trạng thái

- Nút lớn dùng **chữ**, trọng lượng 850 cho động từ chính, phản chiếu mỏng ở mép dưới để chữ vẫn đọc rõ. Canh chữ giữa phần mặt kính, không sát gờ dưới. Nút nhỏ dùng **một icon** và nhãn TalkBack cụ thể. Không lặp dấu +/−, không gắn icon trang trí cạnh nhãn nút.
- Xanh lá là Bắt đầu; tím là học; xanh lam là đi tiếp hoặc cộng; xám là thao tác phụ hoặc trừ. Giữ mặt kính trong và viền nổi, củng cố trạng thái bằng chữ, hình hoặc viền chứ không dùng màu một mình. Các đáp án ngang hàng cùng màu trước khi chọn. Nền Sáng/Tối cùng hệ thống thứ bậc.
- Dùng `TimerUi.kt`, `ReadyStartGlass.kt` và bộ 9-patch hiện có. Không tạo renderer riêng theo từng màn, không thêm blur trực tiếp hoặc bóng lớn; hỗ trợ trạng thái nhấn, được chọn, tiêu điểm, vô hiệu và giảm chuyển động.
- Thông báo giữ vùng cố định trong cùng một trạng thái: ví thưởng hai dòng dưới cụm nút, nhập mã hai dòng, Cài đặt ba dòng sau Lưu. Nội dung trống khi không cần; không làm thay đổi tọa độ nút. Thông báo có nhãn vai trò đọc được; lỗi không được che nút hoặc xóa thông tin bắt buộc.

## 3. Quy tắc theo luồng

- **Khóa/Sẵn sàng/đang dùng:** bánh răng nhỏ ở đầu, nội dung căn giữa. Phụ huynh cấp giờ: Sẵn sàng → thời lượng riêng → Bắt đầu. Có ví: Sẵn sàng → Hôm nay → Thử thách tiếp → chọn phút/Bắt đầu → Mở khóa. Đồng hồ rõ hơn thông tin phụ; không thêm preset vào ví thưởng.
- **Phụ huynh:** nhập mã và cấp giờ cùng quy tắc vùng trạng thái, biểu tượng và nút. Nhấn Enter vẫn giữ ngữ nghĩa hiện hành. Cho đặt thời lượng cấp mặc định, không thay mã, quyền, giới hạn hoặc lối xử lý lỗi.
- **Học:** một đề ở trên, một nhóm đáp án ở dưới. Hình, gợi ý và âm thanh không nhét vào nhãn đáp án. Chọn nghĩa: ký hiệu A/B/C nhỏ bên trái, nội dung căn trái và không lược nghĩa; chỉ hàng dài tăng chiều cao. Lựa chọn chữ ngắn có thể chia cột, lựa chọn dài chuyển một cột. Chọn hình dùng thẻ gọn 2×2 khi đủ chỗ; tải và hiển thị dùng cùng khung, lỗi có phương án đọc được hoặc báo không tải được.
- **Nhập/xếp/ghi nhớ:** ô nhập, ô chữ và nút Nộp/Xác nhận là các thành phần riêng. Khi chữ cần ghi nhớ biến mất, vị trí điều khiển không nhảy. Giữ sáu dạng hiện hành, không tự chuyển tần suất, không loại hỗ trợ bài ghép cặp cũ. Ghi nhớ→nhập là củng cố, không phải bằng chứng độc lập đã thuộc.
- **Phản hồi/kết quả:** khi trả lời, dùng chữ Đúng, Sai hoặc Chưa biết. Đáp án đúng và phát âm luôn dễ tìm; chữ Đúng có thể sáng nhẹ khi cho phép hoạt ảnh, không rung hoặc nhuộm đỏ cả trang. Kết quả và xem lại dùng điểm, thưởng, đúng/sai/chưa biết rõ ràng; ✓/× chỉ dùng trong danh sách gọn và có nhãn trợ năng. Không thêm chỉ số chỉ để trang trí.
- **Cài đặt:** hai tab phẳng Giao diện và Hệ thống; không dùng kính nổi cho tab, lựa chọn hoặc stepper đồng hồ. Bố cục, Chủ đề, Chế độ là hàng tên–giá trị; chạm mở danh sách lựa chọn, không nhét ba nút dài cạnh nhau. Khi chữ hệ thống lớn, xếp tên và giá trị trên hai dòng. Đồng hồ có khung nhỏ và bộ chọn góc 2×2 cạnh bên; ở cửa sổ rất hẹp đặt khung phía trên. +/− điều chỉnh ngay; chạm giá trị để nhập trực tiếp. Giữ xem trước vị trí, cỡ và độ mờ ngay tại chỗ. Hệ thống giữ cấp giờ, kết nối cơ bản, mã quản lý, quyền cần thiết và cập nhật thủ công; URL, Wi-Fi trực tiếp, chu kỳ, ngoại lệ và chẩn đoán ở Nâng cao. Thiết lập lần đầu hoặc lỗi phải dẫn đến đúng mục cần thiết, không giấu bước bắt buộc.

## 4. Cổng nghiệm thu

1. Bản xem đầy đủ trước; chạy đúng ứng viên Android khi nghiệm thu thật. APK xem tách package, dữ liệu giả, không xin quyền và không kết nối TX3. Không gọi bản xem là QA overlay thật. Điều hướng “Danh sách màn” là tiện ích của demo, đặt ngoài thẻ và không đóng vai trò nút chính của app.
2. Đối chiếu 320/360 dp dọc, tablet 600–800+ dp ngang, cửa sổ hẹp, Sáng/Tối, chữ hệ thống mặc định và 150–200%. Thử nhãn tiếng Việt dài, bàn phím, TalkBack và giảm chuyển động. Mốc tương phản tham chiếu 4,5:1 cho chữ thường và 3:1 cho chữ lớn hoặc dấu hiệu UI thiết yếu.
3. Thử khóa, Sẵn sàng theo cấp giờ/ví, đang chạy, xác thực, sáu dạng bài, ảnh tải/lỗi, kết quả, thiết lập và mất kết nối. So vị trí nút khi trạng thái trống/có nội dung, và hàng chọn ngắn/dài. Chặn phát hành nếu mất nghĩa, mất vùng chạm, hoặc thay đổi cách chấm điểm/thưởng.
4. Ghi build, thử nghiệm và phần chưa kiểm trong `VERIFICATION.md`. Không tự chạy Actions, merge hoặc OTA. Nếu đổi thiết kế, cập nhật chuẩn này và giải thích điểm đổi; không sửa âm thầm hai mẫu duyệt.
