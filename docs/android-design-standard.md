# Chuẩn giao diện và tương tác Remote Timer Lock Android

**Chuẩn hiện hành, bổ sung Cài đặt sau Android RC9 và bản xem v15.** Dùng cho điện thoại, máy tính bảng và APK xem thử. Đây là chuẩn triển khai, không phải xác nhận đã nghiệm thu trên thiết bị hay phát hành.

## 0. Tài liệu nào quyết định việc gì

| Cần quyết định | Nguồn có hiệu lực |
|---|---|
| Bố cục, vật liệu, tương tác và điều kiện nghiệm thu Android | **Tài liệu này** |
| Câu chữ và tên chức năng | [UI Copy](ui-copy.md) |
| Khóa, cấp giờ, học, chấm, ví và dữ liệu | [Hồ sơ quyết định Learning/điều khiển](learning-control-decisions.md) |
| Đối chiếu khung và hình thái đã duyệt | [Android V6](ui-baseline/RTL-android-preview-v6.html), [nút kính](ui-baseline/RTL-android-glass-buttons.png), [bảng icon](ui-baseline/RTL-android-glass-icons.html) |
| Mốc code, việc còn thiếu và bằng chứng | [Bàn giao](implementation-handoff.md), [Kiểm chứng](../VERIFICATION.md) |

V6 là mốc tham chiếu bố cục. Theo yêu cầu đã duyệt, cập nhật riêng Cài đặt của V6 theo app xem; giữ nguyên [V6 nguyên bản](https://github.com/blamag999/remote-timer-lock/blob/139195310be30831be8ff3bf9c02434bc39c8807/docs/ui-baseline/RTL-android-preview-v6.html), ảnh duyệt và mọi màn khác. Server V5 không phải mẫu Android. Không xem ảnh từ các APK cũ hoặc một APK xem thử là hành vi của ứng viên thực. Với yêu cầu mới chỉ để nhận xét/đề xuất, chờ duyệt trước khi sửa chính thức. Khi đã duyệt thay một quy tắc, cập nhật **đúng mục** trong tài liệu này và ghi mốc bàn giao; không tạo thêm một bản chuẩn song song.

## 1. Hệ thống thị giác và bố cục thích ứng

| Thành phần | Điện thoại | Máy tính bảng |
|---|---:|---:|
| Tiêu đề Sẵn sàng | 28 sp | 32 sp |
| Thời lượng đã cấp ở Sẵn sàng | 38 sp | 46 sp |
| Chữ nút kính chính | 18 sp | 22 sp |
| Đáp án học dạng hàng | 17 sp | 19 sp |
| Nội dung thường | 16 sp | 17 sp |
| Vùng chạm tối thiểu | 48 × 48 dp | 48 × 48 dp |

- Dùng chiều rộng cửa sổ thực và cỡ chữ hệ thống. Không ép chữ nhỏ hơn để nhét vào nút; ưu tiên xuống dòng, dồn cột và cuộn. Màn khóa/Sẵn sàng luôn một cột. Kết quả và Cài đặt chỉ chia cột khi có đủ chỗ; chữ lớn/nửa màn hình dùng một cột khi cần. Với cụm CTA độc lập: căn giữa, tối đa 80% vùng nội dung, trần 336 dp trên điện thoại và 440 dp ở bố cục tablet. Hàng Cài đặt và khung đọc đáp án dùng bề ngang của nhóm nội dung; không áp độ rộng CTA lên chúng.
- Dùng lề/khoảng cách 4/8/12/16/24 dp. Các nút cùng vai trò trong một cụm đồng nhất, nhưng **không** ép các đoạn đọc khác độ dài có cùng chiều cao. Chừa thanh hệ thống và vùng bàn phím; cho cuộn thay vì che nút. Không dùng kích thước của màn tablet để kéo giãn bản điện thoại.
- **Logo mẫu 1:** vòng đếm giờ có lỗ khóa, nét trắng, nền xanh lam trầm và điểm xanh ngọc. Logo phẳng, không là nút.
- **Màu:** dùng [token chung](../android/app/src/main/java/io/github/blamag999/remotetimerlock/TimerUi.kt) của Soft Blue, Indigo, Warm Neutral, mỗi bảng có Sáng/Tối. Bố cục có Tự động/Điện thoại/Máy tính bảng; Chế độ có Theo hệ thống/Sáng/Tối. Áp dụng ngay, bảo toàn lựa chọn đã lưu, không khởi động lại dịch vụ khóa hoặc làm mất tiến độ.

## 2. Quy tắc nhận biết chỗ bấm và kiểu nút

**Mọi ô và đoạn hướng dẫn thao tác phải căn giữa**, kể cả nhãn gợi ý lúc ô nhập còn trống (Nhập mã, Nhập từ, Nhập lại từ, hướng dẫn thiết lập) và gợi ý câu học. Khi xuống dòng, căn giữa từng dòng; không chỉ căn giữa khung. Tiêu đề nhóm, nhãn dữ liệu, danh sách và đoạn nghĩa trong khung A/B/C vẫn căn theo bố cục đọc. Dữ liệu nhập dài như URL có thể căn đầu dòng khi đã có nội dung để dễ chỉnh; gợi ý khi trống vẫn căn giữa.

| Thành phần | Quy tắc |
|---|---|
| Nút kính 3D đã duyệt ở màn chính/luồng phụ huynh | Giữ 9-patch, mặt trong, độ nổi, vệt sáng, màu theo vai trò và chữ khắc; không thay bằng nút Aero phẳng khi chỉnh chỗ khác. Nút lớn chỉ có chữ căn giữa mặt kính, đậm 850; nút nhỏ chỉ có một icon. |
| Nút không thuộc nhóm kính 3D | Aero kiểu Windows 7: chuyển sắc tĩnh nhẹ và viền phẳng. Trong Học/Cài đặt vẫn là 2D, không gờ nổi hoặc bóng đổ dày. Nền xanh lam có vân sáng cong tĩnh kiểu Aero 7 cho cả ba chủ đề, hạ độ sáng ở chế độ Tối; giữ màu accent riêng của từng chủ đề. Nền/thẻ không blur lúc chạy hay làm mờ chữ. |
| Tiêu đề nhóm, thông tin chỉ đọc | Chữ phụ nhỏ, không viền kiểu nút, không nhận chạm. Khung đọc nghĩa và “Hôm nay” không giả làm nút. |
| Hàng/tab thao tác | Bề mặt và viền nhìn được trước khi chạm. **›** mở trang; **▾/▴** bung/thu ngay trong trang. Đây là dấu hiệu tương tác, không phải icon trang trí cạnh nút chữ. |
| Điều khiển icon | Tái sử dụng vector đúng vai trò: bánh răng Cài đặt, loa Phát âm, mũi tên/× cho điều hướng/đóng, bốn icon góc đồng hồ, − và + cho tăng/giảm. Một icon, một chức năng, một vùng chạm; không lặp ký tự cạnh icon. |

- Theo vai trò trên màn kính: xanh lá **Bắt đầu**, tím lối vào học, xanh lam đi tiếp hoặc cộng, xám thứ cấp hoặc trừ. Không tô mỗi đáp án một màu; các lựa chọn ngang vai trò dùng chung kiểu trước khi chọn. Ưu tiên một nút nổi bật trong một nhóm. Trạng thái chọn/nhấn/tiêu điểm/vô hiệu phải phân biệt được không chỉ bằng màu. Icon có nhãn TalkBack theo đúng hành động.
- Thông báo ngắn có chỗ sẵn trong **cùng trạng thái**: hai dòng sau cụm ví, hai dòng nhập mã, ba dòng sau Lưu trong Cài đặt. Khi không có thông báo để trống với cùng chiều cao; không đẩy nút hoặc che lỗi bắt buộc. Không thêm khoảng trống dự phòng vào các màn không có trạng thái thay đổi.

## 3. Bản đồ tương tác theo màn

### Khóa, Sẵn sàng và điều khiển thời lượng

- **Màn chính:** nội dung căn giữa, bánh răng ở đầu bên phải; không thêm nút trang trí. **Sẵn sàng do phụ huynh cấp**: tiêu đề → thời lượng riêng → **Bắt đầu**. **Sẵn sàng do ví thưởng**: tiêu đề → **Hôm nay** (viền tĩnh, số nổi bật) → **Thử thách tiếp** → chọn phút và **Bắt đầu** → lối **Mở khóa** → vùng thông báo. Không đưa thời lượng của luồng này sang luồng kia. Khi Learning tắt, không hiện học và ví.
- **Ví thưởng:** bộ − / số phút / + chỉnh 5 phút, không nhập trực tiếp, không preset hay “Dùng tất cả”; số dư không phải tổng **Hôm nay**. Giữ cách giới hạn, cấp và ACK theo hồ sơ nghiệp vụ. Đồng hồ đang dùng nổi bật hơn thông tin phụ; cảnh báo từ 0:59, ở chế độ giảm chuyển động dùng cảnh báo tĩnh.
- **Nhập mã:** căn giữa cả nhãn gợi ý lẫn mã che trong ô (font sans-serif, viền 1 dp / focus 2 dp). Enter/Hoàn tất dùng đúng đường xác nhận của nút, không gửi hai lần, không bỏ qua xác thực. **Cho phép sử dụng:** mở ở 30 phút, cân giữa dọc, hiển thị đơn vị `phút`, viền 1 dp / focus 2 dp, Enter xác nhận, vô hiệu nút −/+ tại biên 1/60; chỉnh số hoặc −/+15 phút theo lượt, không có cấu hình “Thời lượng mặc định”. Lựa chọn đồng hồ nổi không liên quan đến thời lượng cấp.

### Học từ vựng: một câu, một việc

- Bảy dạng cho lượt Android mới: Từ→hình, Hình→từ, Chọn nghĩa, nhìn tranh gõ từ, điền từ còn thiếu chữ, nhìn nghĩa tiếng Việt gõ từ tiếng Anh, và Xếp chữ. Vẫn 10 câu, không ép có đủ bảy dạng trong mỗi lượt. Không tạo Ghi nhớ; chỉ giữ giao diện cũ để hoàn thành lượt dở. Giữ số câu và thanh tiến độ; đề ở trên, gợi ý/ảnh/loa tách khỏi nhãn đáp án. Các dạng câu hỏi ngắn cân giữa dọc để không nhảy khung qua từng câu.
- **Chọn nghĩa:** một khung **chỉ đọc** chứa các dòng A. … / B. … / C. …, căn trái, giãn theo nội dung, không giới hạn dòng hay cắt nghĩa. Bên dưới là một hàng **A · B · C** gồm ba nút 2D **56 × 56 dp** bằng nhau, cách nhau 12 dp khi đủ chỗ; khi cửa sổ hẹp giảm khe trước, rồi mới giảm bề rộng đến 48 dp; nếu không đủ cho ba nút 48 dp thì xếp dọc để không tràn; tiếp theo là **Bỏ qua**. TalkBack đọc ký hiệu kèm nghĩa tại nút, không lặp cả khung. Nút gửi đúng ID/giá trị gốc, không gửi ký hiệu hoặc nghĩa hiển thị thay ID. Dùng câu **river** có nghĩa B dài để kiểm tra.
- **Chọn từ và Chọn hình:** số câu, đề và đáp án chung một khung giữa màn. Đo bề rộng vùng thật, có lề hai bên; khung tối đa 440 dp trên điện thoại, 520 dp trên tablet. Câu ngắn cân theo chiều dọc, câu dài cuộn được và chừa lề trên/dưới. **Chọn hình** có nút loa cạnh từ tiếng Anh giống **Chọn nghĩa**; khi thiếu giọng tiếng Anh cục bộ hiện thông báo ngắn. Mẫu V6 gốc vẫn là tham chiếu lịch sử.
- **Ảnh trong Chọn từ và Chọn hình:** ảnh đề Chọn từ khoảng 160–200 dp trên điện thoại, 220–260 dp trên tablet, có thể nhỏ hơn nếu khung hẹp. Ảnh đáp án Chọn hình dùng ô bằng nhau, hai cột nếu mỗi ô đủ 96 dp; nếu hẹp hơn dùng một cột. Hàng lẻ căn giữa. Giữ tỷ lệ ảnh, không cắt chủ thể; ảnh tải xong không đổi kích thước ô, nhãn dự phòng được giãn nếu dài. Các lựa chọn chữ dài vẫn dùng một cột và đủ nội dung. Không buộc A/B/C cho mọi dạng.
- **Ba cách Điền chữ:** tranh hoặc nghĩa chỉ đọc; câu còn thiếu hiển thị ô chữ tĩnh, không viền nút. Cụm đề có khoảng cách 16 dp với ô nhập căn giữa (khớp bề rộng nút **Xác nhận**), nền phân biệt, viền trung tính 1 dp và viền màu 2 dp khi focus. Nút **Xác nhận** ngay dưới ô; Enter/Hoàn tất kích hoạt cùng đường nộp và không nộp ô trống. Khung ngắn cân giữa; màn thấp/chữ lớn cuộn tới cuối. Giữ cách chấm chữ thiếu cũ; hai dạng tranh/nghĩa kiểm cả từ. **Xếp chữ** phân biệt rõ ô đáp án trống (nền mềm không viền) với phím chữ cái có viền; nút **Xóa** có viền phụ đồng bộ với **Xác nhận**; **Bỏ qua** không tính đúng.

### Phản hồi và kết quả

- **Ngay sau câu:** nằm trong thẻ trắng căn giữa đồng bộ với màn câu hỏi, **không** lặp chữ trạng thái trên thanh tiêu đề; hiện chữ **Đúng / Sai / Bỏ qua**, rồi từ, IPA/nghĩa và loa khi có; chỉ nhấn nhẹ trạng thái đúng nếu có hoạt ảnh, không rung hay nhuộm đỏ toàn trang. Giữ **Kế tiếp**; không tự chuyển thời điểm chỉ vì đổi giao diện.
- **Kết quả/xem lại:** là trang riêng với thanh đầu có nút đóng, danh sách cuộn ở giữa và cụm **Thử thách tiếp / Đóng** ghim cố định ở đáy. Điểm và thưởng dễ tìm, phân biệt phút Hôm nay và khả dụng; không thêm chỉ số trang trí hay nút ôn lại phần đã bỏ. Mỗi hàng hiện từ tiếng Anh, IPA khi có, nghĩa, loa đặt cạnh từ và cột trạng thái **✓ / × / ↷** cố định bề rộng `28 dp`. Số đếm cũng dùng biểu tượng; chữ Đúng/Sai/Bỏ qua chỉ là nhãn trợ năng/chú thích trong bảng. Nút loa đọc từ tiếng Anh, không đọc nghĩa. Danh sách một cột trên điện thoại, hai cột khi đủ rộng.

### Cài đặt

- **Nút thao tác chỉ có chữ** (Quay lại, Lưu, Hoàn tất, Kiểm tra kết nối khi không kèm tên máy…) căn giữa nhãn trong nút. Mọi `CheckBox` dùng `buttonTintList` theo `accent`/`muted`; mọi `EditText` dùng viền 1 dp / focus 2 dp để rõ ở cả Sáng và Tối. Hàng tên–giá trị, quyền và mục điều hướng vẫn căn theo nội dung; không căn giữa cả biểu mẫu.
- **Chỉ hai tab Giao diện/Hệ thống**, cùng bề rộng nội dung. Không lặp tiêu đề ngay bên dưới tab. Mục **Bố cục, Chủ đề, Chế độ** là hàng tên–giá trị có ▾. Chạm bung ngay dưới hàng, chỉ mở một danh sách, có dấu hiệu đã chọn và áp dụng ngay. Không dùng hộp thoại chọn native cho ba mục này; quyền hệ điều hành và trình cài APK vẫn dùng luồng Android phù hợp.
- **Đồng hồ nổi:** khung xem trước gọn (khoảng 130 dp ở bố cục ngang), bốn icon góc xếp **2×2 ở bên cạnh**; mẫu xem trước và đồng hồ nổi thật dùng chung nền tối bán trong suốt chữ trắng tương phản cao. Chỉ xếp dọc khi cửa sổ quá hẹp hoặc chữ rất lớn. Bấm icon xem đổi góc ngay. **Cỡ chữ** dùng −/+ (12–32 sp, bước 1); **Độ mờ** dùng −/+ (10–100%, bước 5 điểm %). Số giữa chỉ hiển thị; nút ở biên bị vô hiệu. Không biến vị trí thành dropdown hay thay stepper bằng ô nhập/hộp thoại.
- **Hệ thống:** Điều khiển (Cho phép sử dụng), Kết nối (Kiểm tra kết nối kèm dòng trạng thái ngay bên dưới, không tự bung Nâng cao khi chỉ kiểm tra token), Quản lý (Mã quản lý, Quyền và cập nhật). Trong trạng thái dùng bình thường, gấp các biểu mẫu dài. Các mục mở ngay bên dưới bằng mũi tên, không mở trang chọn native. Quyền là hàng tên + Bật/Tắt, không dùng lưới icon. Token/URL/LAN, chu kỳ, ngoại lệ, tạm dừng media, chẩn đoán và Lưu thay đổi thuộc Nâng cao. Thiết lập lần đầu vẫn thấy Token (có gợi ý `Nhập token`), quyền và nút **Hoàn tất**; tự mở phần liên quan khi có lỗi. Không thêm mục Cài đặt Learning hoặc Thời lượng mặc định.
- **Nhập mã quản lý:** lần gõ nhầm đơn lẻ được sửa ngay, không còn buộc chờ 30 giây. Vẫn chặn các lần thử lặp liên tiếp, chỉ xác thực một yêu cầu tại một thời điểm và phải nhập đúng mã. Giữ nguyên hộp thoại, cách xác minh và thông báo không làm xô nút.

## 4. Checklist phải ghi khi bàn giao

| Kiểm tra | Bằng chứng cần có |
|---|---|
| **Bố cục** | 320/360 dp dọc, tablet ngang từ 600–800+ dp, xoay/cửa sổ hẹp, Sáng/Tối, mặc định và chữ 150–200%. Chữ Việt dài và thao tác vẫn đọc/bấm được; chữ thường ≥4,5:1, UI thiết yếu/chữ lớn ≥3:1. |
| **Màn chính** | Thử khóa, hai trạng thái Sẵn sàng riêng, đang dùng và hết giờ trên đúng ứng viên; rà kiểu nút 3D, vị trí nút khi thông báo hiện/ẩn và hành vi mất kết nối. |
| **Nhập và chọn** | Gợi ý trong ô và đoạn hướng dẫn căn giữa cả khi xuống dòng; mã che và căn giữa; Enter/Hoàn tất đúng một lần, không gửi ô trống. Câu river: nghĩa B đọc đủ, A/B/C bằng nhau và dưới khung; ảnh thành công/lỗi không làm mất khả năng trả lời. |
| **Cài đặt** | Phân biệt tiêu đề/nút ngay khi mở trang. Dropdown bung trong trang, chỉ một danh sách mở. Đủ bốn vị trí đồng hồ, hai stepper, tự xem thay đổi; không còn Thời lượng mặc định. |
| **Kết quả và trợ năng** | Từ/IPA/nghĩa/loa đúng hàng; ký hiệu và nhãn TalkBack đúng. Trên app thật, thử loa với giọng tiếng Anh cục bộ khi ngắt mạng và ghi riêng hành vi khi thiếu giọng; âm thanh bản xem không chứng minh app thật. Thử bàn phím cứng, TalkBack và giảm chuyển động. |
| **Giới hạn bản xem/phát hành** | APK xem tách package, dữ liệu giả, không xin quyền, không kết nối TX3. Chỉ bản xem có “Danh sách màn” ngoài thẻ. Ghi phần đã build/test và phần chưa thử thật; ảnh Android chỉ chụp khi được yêu cầu. Không tự chạy Actions, merge hay OTA. |

Nếu một kiểm tra không chạy được, ghi **chưa xác minh** trong [VERIFICATION.md](../VERIFICATION.md). Không coi build hoặc APK xem là thay thế cho nghiệm thu thiết bị, và không đặt lại các quyết định đã chốt để làm cho ảnh/test khớp.
