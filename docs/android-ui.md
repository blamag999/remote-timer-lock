# Timer Lock Android · Chuẩn giao diện đã duyệt

> **Chuẩn thị giác và nghiệm thu hiện hành:** [android-design-standard.md](android-design-standard.md). Nếu chi tiết thị giác cũ bên dưới mâu thuẫn, áp dụng chuẩn hiện hành.

> **Chuẩn nghiệp vụ đích:** [learning-control-decisions.md](learning-control-decisions.md). Các mô tả cũ về tiến độ riêng theo máy/bộ, cấp thưởng trực tiếp, tiêu toàn bộ ví, timeout lượt học hoặc giới hạn cấp phép khác 60 phút chỉ là hiện trạng/lịch sử, không dùng làm yêu cầu triển khai. EDU-06 và quy tắc UI đã duyệt áp dụng theo hồ sơ quyết định.

Phạm vi triển khai: [improvement-plan.md](improvement-plan.md); chuẩn chung: [unified-ui.md](unified-ui.md).

Áp dụng cho điện thoại và máy tính bảng, gồm cả Learning. Đây là thiết kế đích. Một số luồng như cộng dồn thưởng còn cần triển khai trên TX3 và Android. Mẫu cũ chỉ dùng tham khảo. Khi người dùng duyệt thay đổi, cập nhật đúng mục tại đây.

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

Mỗi theme có biến thể sáng và tối (tổng sáu bảng màu). Soft Blue là mặc định khi cài mới; chế độ hiển thị mặc định là Sáng. Bản Android trước đây dùng Theo hệ thống sẽ chuyển sang Sáng. Lựa chọn Sáng hoặc Tối đã lưu vẫn được dùng. Bảng token tối, chữ phụ, đường viền và màu ngữ nghĩa cần hoàn thiện và kiểm tra tương phản trước nghiệm thu.

- Cài đặt → Giao diện: Bố cục (Điện thoại / Máy tính bảng), Chủ đề (Soft Blue / Indigo / Warm Neutral), Chế độ hiển thị (Sáng / Tối), xem trước bảng màu và nút mẫu.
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

Căn giữa cụm nội dung, giới hạn chiều rộng. Nút chính rộng khoảng 70–80% vùng nội dung. Nút phụ dùng viền theo token màu chủ đạo. Điều chỉnh theo vùng hiển thị, cỡ chữ hệ thống và hướng xoay. Chừa chỗ cho thanh hệ thống và bàn phím. Cho phép cuộn khi thiếu chỗ.

## Khóa và sử dụng

Thứ tự trong mỗi dòng là từ trên xuống. Cài đặt ở góc trên phải trên màn hình khóa, đang dùng, bài học và kết quả. Cài đặt và mở khóa thủ công đều yêu cầu xác thực phụ huynh.

| Trạng thái | Nội dung và thao tác |
|---|---|
| Chưa có giờ | Timer Lock → Đã khóa → **Học từ vựng** → Mở khóa → 8/10 câu · +5 phút → Hôm nay 10/30 phút và thanh tiến độ |
| Còn thưởng chưa dùng | Sẵn sàng → 15:00 → **Bắt đầu** → Học tiếp → Mở khóa bằng mã → Hôm nay 15/30 phút |
| Phụ huynh cấp giờ | Sẵn sàng → thời lượng → **Bắt đầu**. Giữ lối vào Cài đặt |
| Đang dùng | Còn lại → 24:35 → thanh tiến độ → **Tiếp tục** → Hôm nay, tổng thời gian và danh sách ứng dụng kèm thời lượng |

Ẩn phần học và thưởng khi Learning tắt. Ẩn Học tiếp khi đủ hạn mức ngày. Khi đồng hồ chạy, mở app vào thẳng màn hình đang dùng, không hỏi mã. Hôm nay nằm cùng trang. Đồng hồ nổi chỉ hiện mm:ss. Dưới một phút, dùng cảnh báo tại mục Thiết kế nút kính trong đã duyệt.

## Học từ vựng

Thanh trên có Đóng bên trái, tiến độ 3/10 ở giữa, Cài đặt bên phải. Bên dưới là thanh tiến độ, yêu cầu, nội dung, đáp án và Bỏ qua. Đóng về màn hình khóa. Dùng biểu tượng loa để nghe từ.

| Nhãn | Trình bày |
|---|---|
| Chọn hình | Một từ, bốn ảnh 2×2 |
| Chọn từ | Một ảnh, bốn từ |
| Điền chữ | Gợi ý ẩn nhiều chữ, nhập toàn bộ từ rồi xác nhận |
| Ghi nhớ → Nhập từ | Hiện từ khoảng 3 giây, ẩn rồi cho nhập |
| Xếp chữ | Chạm lần lượt, có Xóa và Xác nhận |
| Chọn nghĩa | Một từ tiếng Anh ở giữa, ba nút nghĩa tiếng Việt xếp dọc, chọn để chấm ngay |

Chỉ dùng hình học từ nguồn trực tuyến có quyền sử dụng, không dùng ảnh AI hoặc emoji. Thiếu hình thì dùng nghĩa tiếng Việt phù hợp. Sau mỗi câu hiện Chính xác! hoặc Chưa đúng, đáp án dạng Apple · Quả táo, loa và **Tiếp**. Câu cuối dùng **Kết quả**.

### Kết quả và thưởng

| Trạng thái | Nội dung và thứ tự nút |
|---|---|
| Đạt | Hoàn thành → 9/10 → +5 phút → thẻ Tích lũy và thanh tiến độ → Học tiếp → **Bắt đầu** → Xem lại |
| Đủ 30 phút trong ngày | Hiện Đã đủ thưởng hôm nay. Ẩn Học tiếp, giữ **Bắt đầu** ở cùng vị trí và liên kết Xem lại |
| Chưa đạt | Thử lại nhé! → 6/10 → Cần 8 câu đúng → **Học lại** → Xem lại. Nếu còn phút đã tích lũy, thêm Bắt đầu |

Từ 8/10 cộng 5 phút mỗi lượt hợp lệ. Học tiếp giữ máy khóa. Chỉ Bắt đầu mới dùng toàn bộ số phút đang có và chạy đồng hồ. Lượt không đạt không làm mất phút đã tích lũy. TX3 lưu số dư qua thoát app và khởi động lại. Tách **Tích lũy** (phút chưa dùng) khỏi **Hôm nay** (tổng đã nhận, tối đa 30 phút mỗi máy mỗi ngày UTC+7). Ví dụ đã nhận 20 phút và dùng 15 phút thì còn 5 phút để bắt đầu, hạn mức hiển thị 20/30 phút. Giữ ưu tiên lệnh phụ huynh.

## Phụ huynh

- **Xác thực** → Mã phụ huynh → Xác nhận. Báo sai bằng Mã không đúng.
- **Cấp giờ** → 5, 15, 30, 60 phút trên một hàng, bốn ô bằng nhau, lựa chọn dùng token nền lựa chọn → Tùy chỉnh (phút) → Xác nhận. Khi có lượt, hiện Thay thế lượt hiện tại. Chỉ báo giới hạn 1–1.440 phút khi nhập sai.
- **Cài đặt** → tên thiết bị và trạng thái kết nối → Cấp giờ → các nhóm theo mục Cải tiến UX đã duyệt bên dưới. Màn hình hẹp mở trang riêng cho từng mục. Màn hình rộng chia hai cột, danh mục trái và nội dung phải, đánh dấu mục đang chọn. Giữ đầy đủ chức năng hiện có.

| Nhóm | Mục | Nội dung |
|---|---|---|
| Điều khiển | Cấp giờ | Thời lượng nhanh, tùy chỉnh, xác nhận |
| | Đồng hồ | Xem trước, cỡ chữ, độ hiển thị, vị trí |
| | Khi khóa | Ứng dụng ngoại lệ, dừng phát media |
| Học tập | Learning | Trạng thái, bộ từ, tiến độ; cấu hình do TX3 quản lý |
| Giao diện | Chủ đề | Chủ đề, chế độ hiển thị, xem trước |
| Hệ thống | Kết nối | Thiết bị, máy chủ, token, tự động tìm, Wi-Fi trực tiếp; URL thủ công, chu kỳ và cảnh báo trong nâng cao |
| | Bảo mật | Mã phụ huynh, chống gỡ cài đặt, bật bảo vệ, chuẩn bị gỡ |
| | Quyền truy cập | Trợ năng, hiển thị nổi, điều khiển media |
| | Chẩn đoán | Trạng thái, kết nối, lỗi gần nhất, lần dừng gần nhất |
| | Cập nhật | Phiên bản, kiểm tra, tải xuống, cài đặt |


## Thông báo

- Kết nối — Đang kết nối… / Đã kết nối / Mất kết nối / Token không hợp lệ
- Lưu — Đã lưu / Lưu thất bại
- Cập nhật — Đang kiểm tra… / Đã cập nhật
- Trạng thái — Chưa có dữ liệu / Đã đủ thưởng / Hết giờ / Trợ năng gián đoạn
- Khi cần xử lý, thêm Thử lại, Cấp quyền hoặc Kiểm tra theo ngữ cảnh.

## Đối chiếu khi sửa

Kiểm tra nhãn, thứ tự nút, lối vào của phụ huynh, trạng thái có và không có thưởng, giới hạn ngày và Learning tắt. Kiểm tra màn hình hẹp, máy tính bảng, xoay ngang, chữ lớn và thanh điều hướng. Ghi rõ phần đã kiểm tra thực tế và phần còn thiếu.

## Cải tiến UX đã duyệt (17/12/2026)

Định hướng Minimal EdTech, giữ nghiệp vụ và kiến trúc hiện hành. Các yêu cầu dưới đây bổ sung chuẩn thiết kế, chưa xác nhận đã lập trình.

- Khóa: tiêu đề Timer Lock ít nổi bật, biểu tượng khóa đơn giản; Học từ vựng là nút chính, Mở khóa là nút viền; điều kiện thưởng dưới nút học. Tiến độ ngày chia sáu đoạn 5 phút, có số liệu bằng chữ. Đồng hồ dùng chữ số độ rộng cố định; thống kê ứng dụng thu gọn mặc định, mở rộng khi cần.
- Learning: giữ vị trí thanh tiến độ, nút Tiếp và phát âm nhất quán. Chọn hình dùng bốn thẻ bằng nhau; chọn từ không cần A/B/C/D; điền chữ nổi bật ô thiếu; ghi nhớ có chỉ báo 3 giây; xếp chữ chạm thêm/trả chữ; ghép cặp bằng chạm hai đối tượng, không bắt buộc kéo. Sau khi trả lời, màn hình phản hồi hiện Đúng, Sai hoặc Bỏ qua, kèm từ, phiên âm, nghĩa và nút phát âm. Bấm Kế tiếp để chuyển câu hoặc xem kết quả cuối bài. Ô nhập chính tả có viền rõ, nhấn Enter hoặc Xác nhận để nộp khi đáp án hợp lệ. Bố cục Máy tính bảng dùng khung nội dung rộng hơn, chữ và vùng chạm lớn hơn.
- Kết quả: điểm và phần thưởng nổi bật, phân biệt Tích lũy/Hôm nay; Bắt đầu là nút chính, giữ thứ tự nút đã duyệt. Xem lại câu sai gồm từ, nghĩa, ảnh nếu có và phát âm.
- Responsive theo chiều rộng khả dụng: khóa một cột giới hạn chiều rộng; chọn hình 2×2; chọn từ có thể chia ảnh/đáp án hai cột; ghép cặp hai cột; kết quả có thể chia hai vùng; cài đặt hai cột khi đủ rộng.
- Cài đặt tổ chức bốn nhóm Điều khiển (Cấp giờ, Đồng hồ, Khi khóa), Học tập (Learning, bộ từ, tiến độ), Giao diện (Chủ đề, Chế độ hiển thị, Xem trước), Hệ thống (Kết nối, Bảo mật, Quyền truy cập, Chẩn đoán, Cập nhật). Cấu hình Learning do dashboard quản lý; Android chỉ hiển thị thông tin nếu không có quyền chỉnh sửa. Giữ xác thực phụ huynh và đầy đủ mục hiện có.
- Design token: spacing 4/8/12/16/24/32dp, nút bo 14dp, thẻ 16dp, vùng chạm tối thiểu 48×48dp, viền 1dp, icon 24dp đồng nhất, font hệ thống, chuyển cảnh nhẹ 150–200ms, ít bóng, không gradient, không thêm thư viện UI. Giữ kích thước tablet đã quy định khi phù hợp.

## Yêu cầu UX bổ sung đã duyệt (17/12/2026)

- Trạng thái mất mạng, tải kho/ảnh/âm thanh lỗi, đồng bộ kết quả, thoát giữa bài, lệnh phụ huynh đến khi học, hết giờ. Không che nội dung nếu vẫn có thể tiếp tục an toàn; không tự cấp thưởng khi TX3 chưa xác nhận.
- Tiến độ bài 10 đoạn, phân biệt đúng/sai/hiện tại/chưa làm bằng màu và dấu hiệu bổ sung. Khóa gửi đáp án lặp; hạn chế gợi ý/tự sửa chính tả khi nhập từ nếu IME hỗ trợ. Không thêm gamification ngoài thưởng thời gian.
- Hộp thoại xác thực/cấp giờ/xác nhận thoát; snackbar lưu; trang riêng xem lại và nâng cao. Mã phụ huynh ẩn, Enter xác nhận.
- Trợ năng: nhãn icon, chữ lớn, giảm chuyển động, bàn phím vật lý, không dựa duy nhất vào màu; kiểm tra Material 3, Android Accessibility và WCAG 2.2.
- Hiệu năng: vector icon, font hệ thống, cache ảnh giới hạn, chỉ cập nhật phần đồng hồ cần thiết, đổi theme không restart service khóa, Learning tắt không khởi tạo tài nguyên không cần thiết. Không đổi framework.

## Chốt phạm vi thiết kế

Toàn bộ cải tiến UX và yêu cầu bổ sung trên đã được người dùng duyệt ngày 17/12/2026. Bảng Cài đặt đã thống nhất bốn nhóm; giữ đầy đủ chức năng và quyền xác thực. Không mở rộng nghiệp vụ Learning, không đổi framework. Chuyển sang triển khai và kiểm thử local, kiểm thử thiết bị thật; ghi nhận kết quả và các sai lệch. Không tự chạy workflow, phát hành hoặc OTA khi chưa có yêu cầu. Đây là baseline thiết kế, chưa phải nghiệm thu mã nguồn.

## Baseline Android Preview V6 — 18/12/2026
Thay thế quy tắc bố cục/feedback cũ: Thử thách từ vựng / Thử thách tiếp; đáp án lựa chọn gửi ngay, điền chữ/xếp chữ/ghép cặp cần xác nhận; chờ bấm Kế tiếp sau phản hồi đúng, sai hoặc bỏ qua. Màn kết quả độc lập, một thẻ điểm/thưởng/số đúng-sai-bỏ qua, danh sách 10 từ 2 cột khi đủ rộng và 1 cột trên điện thoại; nút cuối căn giữa. Không thêm tổng quan, thời gian, phần trăm, nút ôn câu sai. Cài đặt hai trang Giao diện (chủ đề, chế độ icon, đồng hồ xem trước, vị trí 2×2, cỡ chữ/độ mờ stepper, mã quản lý) và Hệ thống (kết nối, điều khiển, quyền và chẩn đoán, cập nhật). Không đưa Học tập vào Cài đặt. Giữ nghiệp vụ và quyền hiện hành. Dùng UI Copy đã duyệt; không thêm nhãn.

### Điều chỉnh sau RC3 được duyệt riêng cho Chọn nghĩa

Quy tắc này thay phần ghép cặp trong V6 và các mô tả trước đó cho bài Android tương tác mới. Ba nghĩa A/B/C hiển thị đầy đủ trong một khung chỉ đọc tối đa 440 dp, với một hàng nút A/B/C 48 × 48 dp bên dưới. Nghĩa dài xuống dòng chỉ tăng chiều cao hàng đó; giữ nút Bỏ qua riêng ở dưới. Bài cũ có một từ và ba mã ảnh dùng chú thích nếu có và gửi lại đúng mã ảnh.

### Nút, bảng nội dung và phản hồi sau RC3

- Nút chính chuyển sắc, có cạnh dưới và hiệu ứng nhấn lún. Nút phụ có viền màu. Nút xếp dọc cùng nhóm theo chiều cao lớn nhất sau khi xuống dòng.
- Màn hình đồng hồ và từng trang cài đặt dùng nền chung với đường chia theo hướng bố cục. Danh sách kết quả có đường chia cột trên màn hình rộng.
- Chọn nghĩa có mũi tên đóng, tiến độ bên phải và nút loa 64 dp cạnh từ. Nút loa nhún nhẹ khi mở câu nếu hệ thống bật hoạt ảnh. Phản hồi và danh sách kết quả dùng chung biểu tượng loa với vùng chạm 60 dp và 48 dp. Cả ba dùng hiệu ứng gợn khi chạm.
- Thay thời gian V6 cho mọi câu. Đúng hiện dấu ✓ xanh lá 0,5 giây, sai hiện dấu × đỏ 1,5 giây, bỏ qua hiện dấu hỏi 2 giây. Hiện từ và nghĩa dưới thông báo. Chỉ phóng nhẹ khi hệ thống bật hoạt ảnh.

## Tinh gọn cài đặt V6 sau duyệt

- Nút chính 18 sp điện thoại, 22 sp tablet; chữ nội dung theo vai trò, không nhân tỉ lệ theo bề rộng. Bố cục tự động theo bề rộng cửa sổ, có ghi đè Điện thoại/Tablet. Theo hệ thống/Sáng/Tối giữ tương thích lựa chọn cũ.
- Cài đặt phân biệt tiêu đề nhóm nhỏ, không viền với hàng bấm được có viền 2D; › mở trang, ▾/▴ bung/thu. Cài đặt giữ Giao diện và Hệ thống dưới dạng tab phẳng; Bố cục, Chủ đề và Chế độ mở dropdown ngay trong trang, không bật hộp thoại. Đồng hồ nổi giữ ô xem trước nhỏ và bốn icon góc 2×2 kế bên; Cỡ chữ và Độ mờ dùng stepper − / giá trị / +. Hệ thống giữ kết nối cơ bản, quyền, cập nhật thủ công và lối vào cấp giờ; không có mục Thời lượng mặc định. URL thủ công, tùy chọn mạng, chu kỳ, ngoại lệ và chẩn đoán nằm trong Nâng cao.
- Logo mẫu 1 là vòng đếm giờ có lỗ khóa. `android/preview/` dùng dữ liệu giả lập, không xin quyền hoặc kết nối TX3. Chọn nghĩa ở app và bản xem dùng khung nghĩa riêng và hàng nút phẳng A/B/C cùng cỡ bên dưới. Giữ nguyên logic học.

## Thiết kế nút kính trong đã duyệt

Bản thử Aero giữ nguyên các nút kính 3D. Dùng nền chuyển sắc tĩnh và mặt phẳng có viền cho những điều khiển còn lại, theo [chuẩn hiện hành](android-design-standard.md).

> Phạm vi hiện tại: màn chính và luồng cấp giờ. Học và Cài đặt dùng 2D theo [chuẩn thiết kế Android](android-design-standard.md); các mô tả dùng kính ở hai khu vực đó bên dưới là lịch sử.

[Ảnh duyệt nút kính trong](ui-baseline/RTL-android-glass-buttons.png) bổ sung [Preview V6](ui-baseline/RTL-android-preview-v6.html). Áp dụng ảnh duyệt cho vật liệu nút, bảng màu theo chức năng và khung Hôm nay. Dùng V6 để đối chiếu các hình dạng điều khiển, trong đó có cụm vị trí đồng hồ.

- Nút có mặt kính màu bán trong suốt, vệt phản chiếu sáng ở mép trên, cạnh dưới có chiều sâu và bóng nhẹ. Khi nhấn, cạnh dưới mỏng lại và mặt kính sẫm hơn. Khi có tiêu điểm bàn phím, dùng viền riêng. Giữ nhãn dễ đọc ở cả chế độ sáng và tối.
- Nút hành động lớn chỉ có **chữ căn giữa**, độ đậm 850 và phản chiếu mảnh dưới nét. Nút chức năng nhỏ chỉ có **một biểu tượng** căn giữa, vùng chạm tối thiểu 48 dp và nhãn trợ năng. Không thay chữ/số có ý nghĩa của ô ghép chữ hoặc đáp án bằng icon.
- Nút +/− dùng vector, không lặp ký tự bên cạnh; cộng xanh lam nhạt và trừ xám, cùng kích thước. Các lựa chọn ngang hàng dùng cùng màu trừ lựa chọn đang được đánh dấu, giữ viền/trạng thái không chỉ dựa vào màu.
- Màn Sẵn sàng theo V6: bánh răng ở đầu bên phải; nếu phụ huynh cấp giờ, hiển thị thời lượng riêng dưới tiêu đề, rồi nút Bắt đầu. Nếu có phút thưởng, giữ Hôm nay ngay dưới tiêu đề, tiếp theo Thử thách tiếp và bộ chọn phút/Bắt đầu. Các nút chính căn giữa, cùng bề rộng. Dành sẵn hai dòng cho phản hồi ví thưởng phía dưới cụm nút; nội dung trống khi không có thông báo. Không để thanh phản hồi đẩy vị trí nút khi hiện/ẩn.
- Tím dùng cho học từ vựng và phát âm, xanh lá cho Bắt đầu, xanh dương cho Kế tiếp và hành động tiến tới, xám cho Cài đặt và Đóng. Các trạng thái đúng, sai và bỏ qua luôn kèm dấu hiệu hình dạng hoặc nhãn chữ.
- Khung Hôm nay chỉ có viền mỏng 1 dp, nền trong, căn giữa. Số **xx/30** lớn và đậm hơn phần chữ cùng dòng. Khung là thông tin tĩnh.
- Từ **0:59**, đồng hồ đổi pha cảnh báo mỗi giây đến hết giờ. Đồng hồ nổi luân phiên nền đỏ trầm và nền cam có viền vàng, giữ số dễ đọc. Đồng hồ toàn màn hình đổi màu cả số và vòng tiến độ. Khi hệ thống tắt hoạt ảnh, giữ màu cảnh báo tĩnh.
- Bốn vị trí đồng hồ theo đúng hình học V6. Mỗi nút có hình khung màn hình 24 dp và một ô nhỏ nằm ở góc tương ứng. Bố trí 2×2, vùng chạm tối thiểu 48×48 dp và có nhãn trợ năng theo từng góc.

### Chuẩn cho nút chức năng mới

Dùng [bảng nút và biểu tượng tương tác](ui-baseline/RTL-android-glass-icons.html) để đối chiếu hình dạng, màu và trạng thái. Khi dùng nút chỉ có biểu tượng, tái sử dụng biểu tượng cho cùng một chức năng. Nút mới dùng màu theo vai trò đã định, nhãn ngắn và vùng chạm tối thiểu 48×48 dp. Nút chỉ có biểu tượng phải có nhãn trợ năng. Kiểm tra tương phản trên cả nền Sáng và Tối, viền tiêu điểm bàn phím và trạng thái nhấn. Giữ trạng thái chọn bằng viền hoặc dấu hiệu hình dạng, kể cả khi tắt hoạt ảnh.

### Danh mục biểu tượng Android

| Màn hình | Biểu tượng và ý nghĩa |
| --- | --- |
| Màn hình chính và đồng hồ | Khóa (Đã khóa), cuốn sách (Thử thách từ vựng), bánh răng (Cài đặt), đồng hồ màu cam (Sắp hết giờ) |
| Câu hỏi và phản hồi | Mũi tên trái (Quay lại), loa (Phát âm), dấu ✓ (Đúng), dấu × trong huy hiệu (Sai), dấu ? (Bỏ qua), mũi tên phải (Kế tiếp), dấu × trung tính (Đóng) |
| Giao diện | Mặt trời (Sáng), mặt trăng (Tối) |
| Đồng hồ nổi | Màn hình có dấu ở góc Trên trái, Trên phải, Dưới trái và Dưới phải. Dấu cộng và trừ dùng cho cỡ chữ, độ mờ và các bước tăng giảm thời gian |
| Hệ thống | Trợ năng, Media, Bảo mật, tải xuống (Cập nhật) và thùng rác (Xóa mục đã chọn) |

### Triển khai ở Android RC6

Các nút Android dùng bộ dựng nền kính chung trong `TimerUi.kt` và `ReadyStartGlass.kt`. Lớp kính dùng alpha trên nền hiện tại, có gờ dưới, vệt phản chiếu ở mép trên và trạng thái lún khi nhấn. Nút phát âm và bốn nút vị trí đồng hồ dùng cùng nền kính. Nút chức năng mới gán màu theo vai trò qua `GlassRole`.

Theo yêu cầu của chủ dự án, các bản Android sau RC5 kiểm tra bằng biên dịch và kiểm thử chức năng liên quan. Chỉ chụp ảnh kiểm thử giao diện khi được yêu cầu riêng.

- Căn giữa các nút thao tác, kể cả Quay lại, với nhóm rộng tối đa 80% vùng nội dung và có trần theo bố cục. Nút cùng nhóm dùng cùng chiều rộng và chiều cao sau khi xuống dòng. Nút biểu tượng nhỏ giữ vùng chạm theo chuẩn. Nhãn, hình và màu phân biệt chức năng.
- Chuyển hình trong bảng tương tác đã duyệt thành vector dùng trong ứng dụng. Các nút chỉ dùng biểu tượng phải dùng đúng hình trong bảng. Giữ bốn hình vị trí đồng hồ theo V6.

### Dựng lớp kính và bề mặt sau RC6

`ReadyStartGlass.kt` dùng nền 9-patch trong suốt, chuyển màu theo vai trò, giữ cùng viền, bóng đáy và bố cục. Khi nhấn, mặt kính hạ nhẹ. Tiêu điểm bàn phím và lựa chọn có viền riêng. Màn tối dùng cùng chất liệu với mức sáng thấp hơn. Không thêm blur nền thời gian thực.

Màn hình chính, thẻ học tập, thẻ cài đặt và thẻ đồng hồ dùng nền cùng bảng màu. Hộp thoại của ứng dụng dùng cùng kiểu thẻ và nút, với nhóm thao tác căn giữa. Hộp thoại do Android quản lý (quyền hệ thống và cài đặt APK) tuân theo giao diện hệ điều hành.
