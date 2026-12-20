# Kho từ vựng dùng chung

[Chuẩn giao diện Android](../docs/android-design-standard.md) quyết định bố cục/tương tác; [hồ sơ Learning](../docs/learning-control-decisions.md) và [UI Copy](../docs/ui-copy.md) giữ nghiệp vụ và câu chữ. Phạm vi: [improvement-plan.md](../docs/improvement-plan.md).

Trong dashboard, chọn thiết bị, mở **Học từ vựng**, bật và lưu. Khi máy khóa, chọn **Học từ vựng** để mở bài.

**Bộ 1** gộp Starters, Movers và Flyers. **Bộ 2** dùng B1 Preliminary. Chọn bộ trên dashboard theo từng máy. Báo cáo hiện số từ đã gặp và số từ **Nhớ tốt** cho từng bộ. Nhớ tốt nghĩa là đã đạt bậc ôn với khoảng cách nhắc lại từ 30 ngày.

## Định hướng đã chốt

Khi máy bị khóa, trẻ có thể tự chọn một lượt học ngắn để kiếm thêm thời gian. Trong lúc làm bài, máy vẫn khóa. Phụ huynh bật tính năng, xem tiến độ và tự chọn bộ theo từng máy trên TX3. Giữ tiến độ khi đổi bộ, kể cả khi hai bộ có cùng một từ. Không tự chuyển lên B1. Trộn cả ba cấp thiếu nhi trong bộ 1, không chia theo lớp. Nếu bổ sung lọc chủ đề, lưu riêng theo máy.

**TX3** đồng bộ kho trực tuyến, lưu đệm, chọn từ ngẫu nhiên có ưu tiên ôn tập, tạo đề, chấm điểm và ra lệnh mở khóa. **Android** hiển thị bài và gửi đáp án. Giữ APK nhẹ, chỉ tải hình cần dùng, tránh thêm tác vụ nền. Cập nhật nội dung qua kho trực tuyến độc lập với phát hành APK.

### Một lượt học

Mục tiêu là 10 từ khác nhau, có đủ sáu dạng khi đủ dữ liệu. Chỉ luyện từ đơn, không yêu cầu làm câu.

1. Nhìn từ và chọn ảnh đúng.
2. Nhìn ảnh và chọn từ đúng.
3. Điền một chữ cái còn thiếu trong từ.
4. Nhìn từ, chờ từ ẩn rồi gõ lại toàn bộ.
5. Sắp xếp chữ cái thành từ.
6. Ghép các cặp từ và ảnh.

Dùng hình minh họa sinh động, đúng nghĩa, tránh emoji và đáp án mơ hồ. Có nghĩa tiếng Việt để xem lại sau bài. Mục tiêu là lấy nghĩa và ảnh từ nguồn trực tuyến có quyền sử dụng, kiểm tra theo từ loại và ngữ cảnh trước khi đưa vào kho. Bao gồm động từ, tính từ và các từ loại khác ngoài danh từ.

**Ôn tập** ưu tiên từ đến hạn rồi đến từ mới. Lịch hiện tại là 1, 3, 7, 14, 30 và 60 ngày. Sai thì đưa về ôn sớm. Đúng nhiều lần trong cùng ngày không tăng nhiều bậc. Từ nhớ tốt vẫn xuất hiện lại.

**Thưởng** từ 8/10 trở lên được 5 phút, tối đa 30 phút mỗi máy mỗi ngày UTC+7, dùng chung hạn mức giữa hai bộ. TX3 chỉ thưởng một lần cho mỗi lượt khi có trạng thái khóa gần đây và không có lệnh phụ huynh mới hoặc đang chờ. Gửi lại kết quả không được cộng thêm giờ. Thiết kế đích: TX3 lưu số dư chưa dùng riêng với tổng thưởng trong ngày; chỉ Bắt đầu mới tiêu thụ toàn bộ số dư, chống tiêu thụ trùng; lượt không đạt không mất số dư. Giữ ưu tiên lệnh phụ huynh.

## Hiện trạng và thứ tự làm tiếp

Đã có luồng Android và TX3, chọn bộ, thống kê riêng, ôn tập và thưởng cấp lượt trực tiếp trong mã nguồn. Tích lũy số dư theo thiết kế đích chưa triển khai. Chưa phát hành Learning. Số từ dưới đây là kết quả lọc tự động, chưa đối chiếu thủ công toàn bộ.

1. Rà soát các mục PDF xuống dòng, biến thể Anh–Mỹ và từ bị lọc. Dùng ba sách tranh để đối chiếu chủ đề. Giữ Cambridge làm nguồn danh mục, không quay lại kho mẫu.
2. Mở rộng ảnh có giấy phép cho từ cụ thể, ưu tiên các chủ đề ít ảnh. Xem lại nghĩa đa nghĩa theo ngữ cảnh Cambridge. B1 còn thiếu nghĩa cho các từ riêng.
3. Với từ có hình, ưu tiên ba dạng chọn và ghép nếu không lấn lượt từ đến hạn. Không ép đủ sáu dạng bằng cách hỏi lại từ chưa đến hạn khi còn từ mới. Với từ chỉ có nghĩa, luân phiên điền chữ, xếp chữ và gõ lại. Khi tải ảnh thất bại, Android hiện nghĩa thay thế.
4. Kiểm tra trên TX3 và Android thật khi mất mạng, ảnh lỗi, đổi bộ giữa lượt, gửi lại kết quả, có lệnh khóa mới và qua nửa đêm. Xác minh tổng thưởng và thống kê theo từng máy trước khi phát hành.

Mã chính nằm ở `server/devices.py` (Learning, advance, DeviceRegistry), `server/server.py` (đồng bộ, API), `server/web/` (quản lý) và `ParentActivity.kt` (bài học). Chạy `python3 -m unittest discover -s server` sau khi sửa.

## Tạo lại kho từ

Danh mục [cambridge.json](cambridge.json) là nguồn TX3 đồng bộ mỗi 6 giờ. Chạy `python3 learning/import_pdf.py young.pdf b1.pdf` với Poppler để tạo lại từ trang 23–30 của danh sách 2025 và trang 4–40 của B1 tháng 8/2025. Chỉ nhập từ đơn viết thường a–z dài 2–24 ký tự. Cụm từ, tên riêng và một số biến thể chưa được nhập.

Bộ thiếu nhi có 1.190 từ, B1 có 2.809 từ. 1.109 từ chung được tính tiến độ riêng.

- `young-vi.json` lưu nghĩa tiếng Việt biên soạn riêng cho 1.190 từ thiếu nhi. Sửa ở đây trước khi tạo lại kho. Trình nhập sẽ báo nếu danh sách từ khác danh sách nghĩa.
- 64 từ có hình. `catalog.json` cung cấp 29 hình khớp và dữ liệu kiểm thử. `fluent.json` ánh xạ 35 hình PNG 101–135 từ [Microsoft Fluent UI System Icons](https://github.com/microsoft/fluentui-system-icons) qua `@iconify-json/fluent-color` 1.2.21, [giấy phép MIT](LICENSE-Fluent.txt). Giữ nguyên mã ảnh cũ vì Android lưu đệm theo tên tệp.
- Hình và nghĩa được TX3/Android tải từ kho đã biên soạn. Chưa có dịch vụ tự tìm hình hoặc dịch từ mới.

## Nguồn Cambridge và bàn giao

- **Nguồn chính để đối chiếu từ và cấp độ** — [Starters, Movers và Flyers Word List 2025](https://www.cambridgeenglish.org/Images/739104-starters-movers-flyers-word-list-2025.pdf).
- **Tài liệu tham khảo để đối chiếu nghĩa theo chủ đề** — [Movers Picture Book](https://www.cambridgeenglish.org/images/199238-young-learners-movers-word-list-picture-book.pdf), [Movers Picture Book 2018](https://www.cambridgeenglish.org/images/396159-yle-movers-word-list-picture-book-2018.pdf) và [Flyers Picture Book](https://www.cambridgeenglish.org/images/245852-yle-flyers-word-list-picture-book.pdf). Dùng ảnh tự tạo hoặc ảnh có giấy phép phù hợp và lưu nguồn ảnh.
- **Nguồn bộ 2** — [B1 Preliminary Vocabulary List](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf).

### Phiên âm trên Android

Phiên âm tiếng Anh Mỹ có sẵn ngoại tuyến trong `android/app/src/main/res/raw/study_pronunciation.tsv`. Bảng dùng dữ liệu CMUdict chuyển sang IPA và bổ sung các mục từ còn thiếu của kho hiện tại. Giấy phép nằm cùng bảng. Từ mới có thể phát qua giọng tiếng Anh Mỹ của Android; thêm dòng phiên âm tương ứng khi cập nhật kho từ.
