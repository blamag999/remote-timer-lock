# Kho từ vựng dùng chung · RC4

Trong **Học tập** trên TX3, tạo hồ sơ. Trong **Thiết bị**, gán máy Android đang khóa cho hồ sơ, bật **Học từ vựng**, chọn bộ và lưu. Trên máy khóa, chọn **Thử thách từ vựng** hoặc **Thử thách tiếp**.

Bộ 1 gồm Starters, Movers và Flyers. Bộ 2 dùng B1 Preliminary. Bộ từ, tiến độ và ví dùng chung cho các máy thuộc một hồ sơ. Đổi bộ vẫn giữ tiến độ của từ đã học. TX3 tạo đề và chấm điểm, Android hiển thị, phát âm và gửi đáp án.

## Một lượt học

Mỗi lượt có 10 từ khác nhau. Dạng bài tùy dữ liệu và lịch ôn.

1. Chọn hình phù hợp với từ.
2. Chọn từ phù hợp với hình.
3. Điền chữ bằng cách gõ cả từ dựa trên các chữ còn hiện.
4. Ghi nhớ rồi gõ lại từ sau khi từ ẩn.
5. Xếp chữ rồi xác nhận.
6. Chọn nghĩa đúng trong ba đáp án tiếng Việt. Nhấn loa để nghe từ tiếng Anh.

## Thưởng và sử dụng

Từ 8/10 được 5 phút, tối đa 30 phút mỗi hồ sơ mỗi ngày UTC+7. Gửi lại kết quả không cộng trùng. Chọn số phút theo bước 5 phút rồi bấm **Bắt đầu** khi kết nối TX3. Có thể dùng một phần số dư trên máy khác cùng hồ sơ. Lượt chưa đạt không làm mất số dư. Lúc 00:00 UTC+7, số dư chưa dùng và tổng đã kiếm trong ngày được đặt lại. Phiên đã cấp tiếp tục đếm ngược khi mất mạng.

Xem [quy tắc ôn tập và ví](../docs/learning-control-decisions.md) và [bàn giao Android](../docs/learning-android-handoff.md). Kho từ vẫn cần rà soát biến thể Anh–Mỹ, nghĩa theo ngữ cảnh và độ phủ ảnh có giấy phép.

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
