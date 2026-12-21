# Ảnh thử Starters–Movers–Flyers · lô 001–030

Đây là **thư mục chờ nghiệm thu trên nhánh rc**, chưa nối vào ứng dụng. Mốc danh mục đối chiếu: `fee9bed7d1a548e1c1fe682bb8396109f1450cf7`.

- **269/577 mục đã rà:** 159 ứng viên hỏi trực tiếp bằng tranh, 109 ảnh chỉ dùng hỗ trợ câu điền khuyết, 1 ảnh `hair` cần vẽ lại. Đã lưu 268 PNG đúng mục, không lưu ảnh bị loại. Từ `file` đã vẽ lại và vẫn chỉ dùng như gợi ý.
- **308 mục chưa rà**, tiếp theo từ bảng 031 và vẽ lại `hair`. Các câu cho bảng 031–038 là nháp soạn trước, không phải bằng chứng đã kiểm ảnh.
- **109 từ từng bỏ tranh** đã rà riêng; bảng đề xuất không nhập các mục này vào số 577. B1-only giữ ngoài phạm vi; cần kiểm mục dùng chung nếu tích hợp.

## Tệp đối chiếu
- `visual-qa.tsv`: từ, cấp độ, bảng và ô, vị trí ảnh gốc, phân loại và nhận xét. `images/`: ảnh AI đã xem ở kích thước nhỏ; tên theo số ảnh gốc chỉ để đối chiếu. `provenance.tsv`: bảng nguồn, ô, kích thước và SHA-256 của PNG.
- `young-scope.tsv`: đủ 577 mục (246 Starters, 150 Movers, 181 Flyers). Các tệp `context-*.tsv` chỉ là bản nháp. Câu dễ có nhiều đáp án phải sửa hoặc bổ sung gợi ý chữ đầu/số chữ phù hợp rồi mới nghiệm thu.
- [Kiểm thử tương thích](COMPATIBILITY-QA.md): tách hoàn toàn ảnh gợi ý khỏi ảnh dùng hỏi trực tiếp. Câu tiếng Anh có một chỗ trống là gợi ý chính; ảnh chỉ hỗ trợ. Đợt này không thay kho đang dùng, Server, Android, ID hay tiến độ học.

Lô sau cập nhật bảng rà, số liệu và chứng cứ cùng ảnh; không chép đè `learning/art/` hoặc `learning/cambridge.json`.
