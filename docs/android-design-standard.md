# Chuẩn thiết kế Remote Timer Lock Android

**Phạm vi:** giao diện Android trên điện thoại và tablet. Đây là nguồn chuẩn hiện hành cho cách trình bày. [Android V6](ui-baseline/RTL-android-preview-v6.html) là bản minh họa luồng, [ảnh kính duyệt](ui-baseline/RTL-android-glass-buttons.png) là tham chiếu vật liệu, không phải yêu cầu chép từng pixel. Khi mâu thuẫn với mô tả thị giác cũ trong [android-ui.md](android-ui.md), dùng tài liệu này. [Quyết định Learning](learning-control-decisions.md) và [từ ngữ UI](ui-copy.md) vẫn quyết định nghiệp vụ và nội dung.

## 1. Chữ, kích thước và bố cục

| Vai trò | Điện thoại | Tablet |
|---|---:|---:|
| Tiêu đề màn Sẵn sàng | 28 sp | 32 sp |
| Thời lượng ở màn cấp giờ | 38 sp | 46 sp |
| CTA kính (Bắt đầu) | 18 sp | 22 sp |
| Đáp án học dạng hàng | 17 sp | 19 sp |
| Nội dung thường | 16 sp | 17 sp |

- Chữ dùng sp và tôn trọng cỡ chữ hệ thống. Không nhân chồng tỉ lệ theo thiết bị hoặc ép nhỏ chữ để nhét vào nút. Khi chữ lớn hoặc cửa sổ hẹp, ưu tiên dồn cột, cuộn trang và cho câu chữ xuống dòng.
- Lấy chiều rộng cửa sổ đang dùng làm mặc định. Cho phép ghi đè Điện thoại/Tablet trong Giao diện, có lựa chọn Tự động. Tablet dùng hai cột cho danh sách kết quả hoặc nhóm Cài đặt khi đủ rộng; màn khóa/Sẵn sàng vẫn một cột. Không kéo nút chính theo toàn bộ bề ngang tablet.
- Dùng khoảng cách 4/8/12/16/24 dp. Nhóm thao tác cùng bề rộng, không có khoảng trống do phần tử ẩn đột ngột. Các điều khiển có vùng chạm tối thiểu 48×48 dp.
- Logo là vòng đếm giờ và lỗ khóa, nền xanh lam trầm, nét trắng, một điểm xanh ngọc. Logo phẳng để không tranh với kính của nút; không dùng logo như nút điều khiển.

## 2. Nút, vật liệu và trạng thái

- Nút kính lớn ở màn khóa/Sẵn sàng/đang dùng và luồng cấp giờ dùng **chữ**, trọng lượng 850 cho động từ chính, phản chiếu mỏng ở mép dưới để chữ vẫn đọc rõ. Canh chữ giữa phần mặt kính, không sát gờ dưới. Nút nhỏ dùng **một icon** và nhãn TalkBack cụ thể. Không lặp dấu +/−, không gắn icon trang trí cạnh nhãn nút.
- Trên màn kính: xanh lá là Bắt đầu; tím là lối vào học; xanh lam là đi tiếp hoặc cộng; xám là thao tác phụ hoặc trừ. Giữ mặt kính trong và viền nổi, củng cố trạng thái bằng chữ, hình hoặc viền chứ không dùng màu một mình. Các đáp án ngang hàng cùng màu trước khi chọn. Nền Sáng/Tối cùng hệ thống thứ bậc.
- **Trong Học và Cài đặt dùng 2D**, nét Aero Windows 7 chỉ qua màu chuyển nhẹ và viền phẳng; không có gờ dày, nét khắc hoặc bóng nổi như nút kính 3D; ưu tiên một điểm nhấn đầy màu mỗi nhóm thao tác, còn lại là chữ/viền mảnh. Đáp án ngang hàng dùng chung kiểu. Dùng `TimerUi.kt`, `AndroidSettingsUi.kt` và giữ 9-patch cho màn kính. Không tạo renderer riêng theo từng màn, không thêm blur trực tiếp hoặc bóng lớn; hỗ trợ trạng thái nhấn, được chọn, tiêu điểm, vô hiệu và giảm chuyển động.
- **Aero Windows 7:** nền chuyển xanh/vệt sáng tĩnh, thẻ có mép sáng và chuyển sắc dịu. Không dùng blur trực tiếp hoặc làm mờ chữ. Giữ nguyên bộ 9-patch, màu theo vai trò, mặt kính và chữ khắc của các nút 3D đã duyệt; thay kiểu nền/viền và nút phẳng, không đổi luồng, hành vi hoặc tùy chọn chủ đề. Cài đặt giữ viền điều khiển rõ và tiêu đề không có mặt nút.
- Thông báo giữ vùng cố định trong cùng một trạng thái: ví thưởng hai dòng dưới cụm nút, nhập mã hai dòng, Cài đặt ba dòng sau Lưu. Nội dung trống khi không cần; không làm thay đổi tọa độ nút. Thông báo có nhãn vai trò đọc được; lỗi không được che nút hoặc xóa thông tin bắt buộc.

## 3. Quy tắc theo luồng

- **Khóa/Sẵn sàng/đang dùng:** bánh răng nhỏ ở đầu, nội dung căn giữa. Phụ huynh cấp giờ: Sẵn sàng → thời lượng riêng → Bắt đầu. Có ví: Sẵn sàng → Hôm nay → Thử thách tiếp → chọn phút/Bắt đầu → Mở khóa. Đồng hồ rõ hơn thông tin phụ; không thêm preset vào ví thưởng.
- **Phụ huynh:** nhập mã và cấp giờ cùng quy tắc vùng trạng thái, biểu tượng và nút. Canh giữa nhãn và nội dung ô nhập mã, giữ mã được che. Enter dùng cùng đường xác nhận. Màn cấp giờ mở ở 30 phút, vẫn chỉnh từng lượt từ 1 đến 60 phút. Không thay mã, quyền hoặc lối xử lý lỗi.
- **Học:** một đề ở trên, một nhóm đáp án ở dưới. Hình, gợi ý và âm thanh không nhét vào nhãn đáp án. Chọn nghĩa: ba nghĩa có tiền tố A/B/C trong một khung chỉ đọc, giãn chiều cao theo nội dung và xuống dòng đầy đủ. Dãy nút A/B/C phẳng, vuông 48 × 48 dp, nằm riêng phía dưới. TalkBack đọc ký hiệu và nghĩa trên nút, không đọc trùng. Lựa chọn chữ ngắn có thể chia cột, lựa chọn dài chuyển một cột. Chọn hình dùng thẻ gọn 2×2 khi đủ chỗ; tải và hiển thị dùng cùng khung, lỗi có phương án đọc được hoặc báo không tải được.
- **Nhập/xếp/ghi nhớ:** ô nhập, ô chữ và nút Nộp/Xác nhận là các thành phần riêng. Enter/Hoàn tất gọi cùng thao tác kiểm tra và nộp như chạm nút; không nộp ô trống hoặc chưa sẵn sàng. Khi chữ cần ghi nhớ biến mất, vị trí điều khiển không nhảy. Giữ sáu dạng hiện hành, không tự chuyển tần suất, không loại hỗ trợ bài ghép cặp cũ. Ghi nhớ→nhập là củng cố, không phải bằng chứng độc lập đã thuộc.
- **Phản hồi/kết quả:** khi trả lời, dùng chữ Đúng, Sai hoặc Bỏ qua. Đáp án đúng và phát âm luôn dễ tìm; chữ Đúng có thể sáng nhẹ khi cho phép hoạt ảnh, không rung hoặc nhuộm đỏ cả trang. Bảng kết quả/xem lại hiện từ tiếng Anh, phiên âm IPA khi có trong kho nội bộ, nghĩa và một nút loa có nhãn theo từng từ. Nút đọc từ tiếng Anh, không đọc nội dung đáp án tiếng Việt. Cả hàng kết quả và số đếm chỉ hiển thị ✓, ×, ↷ cho trạng thái Đúng, Sai, Bỏ qua. Chữ trạng thái dùng làm nhãn trợ năng và chú thích, không đặt cạnh nghĩa từ. Không thêm chỉ số chỉ để trang trí.
- **Cài đặt:** tiêu đề nhóm là chữ phụ nhỏ, không viền, không nhận chạm. Hàng thao tác có mặt phẳng, viền nhìn thấy khi chưa chạm và vùng chạm tối thiểu 48 dp. Hàng mở màn khác có dấu ›; hàng bung danh sách có ▾/▴. Thông tin chỉ đọc không vẽ giống nút; số giữa stepper chỉ hiển thị, chỉ −/+ nhận chạm. Hai tab phẳng Giao diện và Hệ thống; không dùng kính nổi cho tab, lựa chọn hoặc stepper đồng hồ. Bố cục, Chủ đề và Chế độ là hàng tên–giá trị có mũi tên; chạm bung dropdown ngay dưới hàng, đánh dấu mục đang chọn và áp dụng ngay khi chọn. Chỉ mở một dropdown, không dùng hộp thoại Android. Khi chữ hệ thống lớn, xếp tên và giá trị trên hai dòng. Đồng hồ giữ khung xem trước nhỏ, bên cạnh là bốn icon góc 2×2 (chỉ xếp dọc khi cửa sổ hẹp hoặc chữ rất lớn). Cỡ chữ và Độ mờ chỉnh trực tiếp bằng stepper − / giá trị / +; xem trước cập nhật ngay. Hệ thống dùng hàng phẳng theo nhóm, không có mục Thời lượng mặc định. Chỉ đổi phút ở màn cấp giờ. Nút icon có vùng chạm tối thiểu 48 × 48 dp và vô hiệu khi chạm giới hạn; quyền hiển thị tên và Bật/Tắt, không dùng lưới icon. Hệ thống giữ cấp giờ, kết nối cơ bản, mã quản lý, quyền cần thiết và cập nhật thủ công; URL, Wi-Fi trực tiếp, chu kỳ, ngoại lệ và chẩn đoán ở Nâng cao. Thiết lập lần đầu hoặc lỗi phải dẫn đến đúng mục cần thiết, không giấu bước bắt buộc.

## 4. Cổng nghiệm thu

1. Bản xem đầy đủ trước; chạy đúng ứng viên Android khi nghiệm thu thật. APK xem tách package, dữ liệu giả, không xin quyền và không kết nối TX3. Không gọi bản xem là QA overlay thật. Điều hướng “Danh sách màn” là tiện ích của demo, đặt ngoài thẻ và không đóng vai trò nút chính của app.
2. Đối chiếu 320/360 dp dọc, tablet 600–800+ dp ngang, cửa sổ hẹp, Sáng/Tối, chữ hệ thống mặc định và 150–200%. Thử nhãn tiếng Việt dài, bàn phím, TalkBack và giảm chuyển động. Mốc tương phản tham chiếu 4,5:1 cho chữ thường và 3:1 cho chữ lớn hoặc dấu hiệu UI thiết yếu.
3. Thử khóa, Sẵn sàng theo cấp giờ/ví, đang chạy, xác thực, sáu dạng bài, ảnh tải/lỗi, kết quả, thiết lập và mất kết nối. So vị trí nút khi trạng thái trống/có nội dung, và hàng chọn ngắn/dài. Chặn phát hành nếu mất nghĩa, mất vùng chạm, hoặc thay đổi cách chấm điểm/thưởng.
4. Ghi build, thử nghiệm và phần chưa kiểm trong `VERIFICATION.md`. Không tự chạy Actions, merge hoặc OTA. Nếu đổi thiết kế, cập nhật chuẩn này và giải thích điểm đổi; không sửa âm thầm hai mẫu duyệt.
