# Kho từ vựng dùng chung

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

**Thưởng** từ 8/10 trở lên được 5 phút, tối đa 30 phút mỗi máy mỗi ngày UTC+7, dùng chung hạn mức giữa hai bộ. TX3 chỉ thưởng một lần cho mỗi lượt khi có trạng thái khóa gần đây và không có lệnh phụ huynh mới hoặc đang chờ. Gửi lại kết quả không được cộng thêm giờ.

## Hiện trạng và thứ tự làm tiếp

Đã có luồng Android và TX3, chọn bộ, thống kê riêng, ôn tập và thưởng trong mã nguồn. Chưa phát hành Learning. Số từ dưới đây là kết quả lọc tự động, chưa đối chiếu thủ công toàn bộ.

1. Rà soát các mục PDF xuống dòng, biến thể Anh–Mỹ và từ bị lọc. Dùng ba sách tranh để đối chiếu chủ đề. Giữ Cambridge làm nguồn danh mục, không quay lại kho mẫu.
2. Bổ sung nghĩa và ảnh theo từng đợt. Tách dữ liệu bổ sung khỏi kết quả sinh tự động để nhập lại PDF không làm mất nội dung đã duyệt. Đo độ phủ từng bộ.
3. Cải thiện độ đa dạng của bài khi thiếu hình. Hiện nhiều câu là gõ lại từ. Giữ ưu tiên ôn đúng hạn, tránh lặp đi lặp lại nhóm ít từ có ảnh.
4. Kiểm tra trên TX3 và Android thật khi mất mạng, ảnh lỗi, đổi bộ giữa lượt, gửi lại kết quả, có lệnh khóa mới và qua nửa đêm. Xác minh tổng thưởng và thống kê theo từng máy trước khi phát hành.

Mã chính nằm ở `server/devices.py` (Learning, advance, DeviceRegistry), `server/server.py` (đồng bộ, API), `server/web/` (quản lý) và `ParentActivity.kt` (bài học). Chạy `python3 -m unittest discover -s server` sau khi sửa.

## Tạo lại kho từ

Danh mục [cambridge.json](cambridge.json) là nguồn TX3 đồng bộ mỗi 6 giờ. Chạy `python3 learning/import_pdf.py young.pdf b1.pdf` với Poppler để tạo lại từ trang 23–30 của danh sách 2025 và trang 4–40 của B1 tháng 8/2025. Chỉ nhập từ đơn viết thường a–z dài 2–24 ký tự. Cụm từ, tên riêng và một số biến thể chưa được nhập.

Bộ thiếu nhi có 1.190 từ, B1 có 2.809 từ. 1.109 từ chung được tính tiến độ riêng. `catalog.json` chỉ bổ sung ảnh và nghĩa cho 29 từ khớp và phục vụ kiểm thử. Từ chưa có ảnh chỉ dùng bài nhìn rồi gõ lại. Còn cần bổ sung nghĩa, ảnh và đối chiếu các dòng PDF bị ngắt.

## Nguồn Cambridge và bàn giao

- **Nguồn chính để đối chiếu từ và cấp độ** — [Starters, Movers và Flyers Word List 2025](https://www.cambridgeenglish.org/Images/739104-starters-movers-flyers-word-list-2025.pdf).
- **Tài liệu tham khảo để đối chiếu nghĩa theo chủ đề** — [Movers Picture Book](https://www.cambridgeenglish.org/images/199238-young-learners-movers-word-list-picture-book.pdf), [Movers Picture Book 2018](https://www.cambridgeenglish.org/images/396159-yle-movers-word-list-picture-book-2018.pdf) và [Flyers Picture Book](https://www.cambridgeenglish.org/images/245852-yle-flyers-word-list-picture-book.pdf). Dùng ảnh tự tạo hoặc ảnh có giấy phép phù hợp và lưu nguồn ảnh.
- **Nguồn bộ 2** — [B1 Preliminary Vocabulary List](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf).
