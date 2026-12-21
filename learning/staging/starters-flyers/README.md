# Ảnh thử Starters–Movers–Flyers · lô 001–036

Đây là **thư mục chờ nghiệm thu trên nhánh rc**, chưa nối vào ứng dụng. Mốc danh mục đối chiếu: `fee9bed7d1a548e1c1fe682bb8396109f1450cf7`.

- **55,8% (322/577 mục đã rà):** 191 ứng viên hỏi trực tiếp bằng tranh và 131 ảnh chỉ hỗ trợ câu điền khuyết. Đã lưu 322 ảnh thử; bản vẽ lại `hair` cho thấy tóc mọc trên đầu và đã qua rà trực quan, dùng kèm câu.
- **255 mục chưa rà**, tiếp theo từ bảng 037. Các câu soạn trước cho bảng 037–038 không phải bằng chứng đã rà ảnh.
- **109 từ từng bỏ tranh** đã rà riêng; bảng đề xuất không nhập các mục này vào số 577. B1-only giữ ngoài phạm vi; cần kiểm mục dùng chung nếu tích hợp.

## Tệp đối chiếu
- `visual-qa.tsv`: từ, cấp độ, bảng và ô, vị trí ảnh gốc, phân loại và nhận xét. `images/`: ảnh AI đã xem ở kích thước nhỏ; tên theo số ảnh gốc chỉ để đối chiếu. `provenance.tsv`: bảng nguồn, ô, kích thước và SHA-256 của PNG.
- `young-scope.tsv`: đủ 577 mục (246 Starters, 150 Movers, 181 Flyers). Các tệp `context-*.tsv` chỉ là bản nháp. Câu dễ có nhiều đáp án phải sửa hoặc bổ sung gợi ý chữ đầu/số chữ phù hợp rồi mới nghiệm thu.
- [Kiểm thử tương thích](COMPATIBILITY-QA.md): tách hoàn toàn ảnh gợi ý khỏi ảnh dùng hỏi trực tiếp. Câu tiếng Anh có một chỗ trống là gợi ý chính; ảnh chỉ hỗ trợ. Đợt này không thay kho đang dùng, Server, Android, ID hay tiến độ học.

Lô sau cập nhật bảng rà, số liệu và chứng cứ cùng ảnh; không chép đè `learning/art/` hoặc `learning/cambridge.json`.
