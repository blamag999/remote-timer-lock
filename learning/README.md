# Danh mục học từ vựng

Trong dashboard, chọn thiết bị rồi mở **Học từ vựng**. Nhập mã lớp–Unit, chẳng hạn `3-8`, rồi lưu. Khi máy bị khóa, mở **Học từ vựng** để làm bài. Cần cập nhật cả TX3 và Android khi tính năng phát hành.

Danh mục mẫu trong [catalog.json](catalog.json) gồm đồ dùng học tập cho lớp 3, Unit 8. Có một số từ mở rộng cùng chủ đề. Cần đối chiếu danh mục với đúng ấn bản Global Success trước khi áp dụng cho cả lớp. Lớp 4 và 5 chưa có dữ liệu. Hình mẫu dùng emoji hệ thống.

TX3 đọc danh mục từ nhánh main mỗi 6 giờ và giữ bản hợp lệ gần nhất. Có thể đặt `vocabulary_url` trong cấu hình TX3 để dùng một tệp khác trên raw.githubusercontent.com. Dùng chuỗi rỗng để ngừng tải online. Mỗi mục JSON gồm `unit` dạng `3-8`, `word` là một từ tiếng Anh viết thường, và `image` là ký tự minh họa. Các Unit đã chọn cần tổng cộng ít nhất 10 từ và 4 hình khác nhau.

Đúng 8/10 câu nhận 5 phút nếu máy đang khóa và chưa có lệnh mới từ phụ huynh. Hạn mức 30 phút mỗi máy đặt lại theo ngày Việt Nam. Có thể tiếp tục học sau khi chạm hạn mức. Từ đủ hạn và từ từng sai được ưu tiên. Các mốc nhắc lại sau khi nhớ đúng là 1, 3, 7, 14, 30 và 60 ngày.
