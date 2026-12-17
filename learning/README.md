# Kho từ vựng dùng chung

Trong dashboard, chọn thiết bị, mở **Học từ vựng**, bật và lưu. Khi máy khóa, chọn **Học từ vựng** để mở bài.

[Danh mục](catalog.json) có 30 từ tuyển chọn, gồm 10 từ mỗi nhóm Starters, Movers và Flyers. Các nhãn cấp độ chỉ để quản lý nội dung. TX3 trộn cả ba nhóm trong cùng một kho, ưu tiên từ đến hạn ôn. Đây là danh mục khởi đầu tự biên soạn và chưa đối chiếu đầy đủ với bảng từ Cambridge.

Mỗi mục có từ tiếng Anh, nghĩa tiếng Việt, từ loại, cấp độ và hình PNG do dự án tự vẽ. Android tải hình cần dùng từ thư mục `learning/art` trên GitHub, lưu đệm và hiện nghĩa khi nộp bài. Khi thay hình, dùng tên tệp mới để thiết bị nhận đúng phiên bản. Danh mục emoji cũ vẫn đọc được khi nâng cấp. Cần cả mã TX3 và Android có hỗ trợ hình PNG để dùng danh mục mới.

TX3 đồng bộ danh mục mỗi 6 giờ và giữ bản hợp lệ gần nhất. Quản trị viên có thể đặt `vocabulary_url` thành URL HTTPS trên raw.githubusercontent.com. Đường dẫn hình phải có dạng `art/001.png` trong repo Timer Lock. Mỗi từ dùng hình riêng.

Mỗi bài gồm 10 từ và đủ 6 dạng. Đúng 8/10 câu nhận 5 phút nếu máy đang khóa và chưa có lệnh mới từ phụ huynh. Hạn mức 30 phút mỗi máy đặt lại theo ngày Việt Nam.

## Nguồn Cambridge và bàn giao

- **Nguồn chính để đối chiếu từ và cấp độ** — [Starters, Movers và Flyers Word List 2025](https://www.cambridgeenglish.org/Images/739104-starters-movers-flyers-word-list-2025.pdf).
- **Tài liệu tham khảo để đối chiếu nghĩa theo chủ đề** — [Movers Picture Book](https://www.cambridgeenglish.org/images/199238-young-learners-movers-word-list-picture-book.pdf), [Movers Picture Book 2018](https://www.cambridgeenglish.org/images/396159-yle-movers-word-list-picture-book-2018.pdf) và [Flyers Picture Book](https://www.cambridgeenglish.org/images/245852-yle-flyers-word-list-picture-book.pdf). Dùng ảnh tự tạo hoặc ảnh có giấy phép phù hợp và lưu nguồn ảnh.
- **Tham khảo khi mở rộng cấp độ** — [B1 Preliminary Vocabulary List](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf) nằm ngoài phạm vi kho ba cấp hiện tại.

Môi trường làm việc trả HTTP 403 khi thử tải cả năm PDF. Chưa có PDF cục bộ và chưa đối chiếu 30 mục hiện có. Khi truy cập được tài liệu 2025 hoặc nhận PDF đính kèm, đối chiếu từng mục trong `catalog.json` theo từ, từ loại, nghĩa và cấp độ. Sau đó bổ sung các mục đã rà, ưu tiên nghĩa tiếng Việt rõ và hình dễ phân biệt. Kho vẫn dùng chung cho cả ba cấp. Chạy `python3 -m unittest discover -s server -p test_learning.py` để kiểm tra dữ liệu và luồng tạo bài.
