# Kho từ vựng dùng chung

Trong dashboard, chọn thiết bị, mở **Học từ vựng**, bật và lưu. Khi máy khóa, chọn **Học từ vựng** để mở bài.

**Bộ 1** gộp Starters, Movers và Flyers. **Bộ 2** dùng B1 Preliminary. Chọn bộ trên dashboard theo từng máy. Báo cáo hiện số từ đã gặp và số từ **Nhớ tốt** cho từng bộ. Nhớ tốt nghĩa là đã đạt bậc ôn với khoảng cách nhắc lại từ 30 ngày.

Danh mục [cambridge.json](cambridge.json) là nguồn TX3 đồng bộ mỗi 6 giờ. Hiện nguồn này trống trong lúc chờ nhập dữ liệu PDF. `catalog.json` giữ 30 mục minh họa cũ để chạy kiểm thử. Nguồn mặc định và bộ nhớ đệm mới của TX3 không dùng danh mục mẫu này.

Mỗi bài gồm 10 từ và đủ 6 dạng. Đúng 8/10 câu nhận 5 phút nếu máy đang khóa và chưa có lệnh mới từ phụ huynh. Hạn mức 30 phút mỗi máy đặt lại theo ngày Việt Nam.

## Nguồn Cambridge và bàn giao

- **Nguồn chính để đối chiếu từ và cấp độ** — [Starters, Movers và Flyers Word List 2025](https://www.cambridgeenglish.org/Images/739104-starters-movers-flyers-word-list-2025.pdf).
- **Tài liệu tham khảo để đối chiếu nghĩa theo chủ đề** — [Movers Picture Book](https://www.cambridgeenglish.org/images/199238-young-learners-movers-word-list-picture-book.pdf), [Movers Picture Book 2018](https://www.cambridgeenglish.org/images/396159-yle-movers-word-list-picture-book-2018.pdf) và [Flyers Picture Book](https://www.cambridgeenglish.org/images/245852-yle-flyers-word-list-picture-book.pdf). Dùng ảnh tự tạo hoặc ảnh có giấy phép phù hợp và lưu nguồn ảnh.
- **Tham khảo khi mở rộng cấp độ** — [B1 Preliminary Vocabulary List](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf) nằm ngoài phạm vi kho ba cấp hiện tại.

Phiên trước môi trường trả HTTP 403 khi tải từ Cambridge. Người dùng đã đính kèm năm PDF trong phiên sau, nhưng các tệp chưa được ánh xạ vào thư mục làm việc. Khi đọc được tệp, lấy danh sách 2025 cho bộ 1 và danh sách B1 cho bộ 2. Ba sách tranh dùng để đối chiếu chủ đề và nghĩa. Cần nhập từ và nghĩa vào `cambridge.json`, đối chiếu hình và mở rộng hỗ trợ cụm từ hoặc từ trừu tượng trước khi đưa chúng vào bài có thưởng. Chạy `python3 -m unittest discover -s server -p test_learning.py` để kiểm tra dữ liệu và luồng tạo bài.
