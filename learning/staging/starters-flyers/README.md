# Ảnh thử Starters–Movers–Flyers · lô 001–065

Đây là **hồ sơ ảnh thử trên nhánh rc**. Kho chính thức trên rc dùng [ảnh và câu v1 đã biên tập](../../young-art-v1.json); các tệp TSV ở đây giữ lịch sử bản nháp. Mốc danh mục đối chiếu: `fee9bed7d1a548e1c1fe682bb8396109f1450cf7`.

- **100% (577/577 mục đã rà):** 317 ứng viên hỏi trực tiếp bằng tranh và 260 ảnh chỉ hỗ trợ câu điền khuyết. Đã lưu 577 ảnh thử; bản vẽ lại `hair` đã qua rà trực quan, dùng kèm câu.
- **Đã hoàn tất rà 577 ảnh.** Cả 260 mục ngữ cảnh đã có câu biên tập trong kho v1 trên rc; kho main và OTA chưa đổi.
- **109 từ từng bỏ tranh** đã rà riêng; bảng đề xuất không nhập các mục này vào số 577. B1-only giữ ngoài phạm vi; cần kiểm mục dùng chung nếu tích hợp.

## Tệp đối chiếu
- `visual-qa.tsv`: từ, cấp độ, bảng và ô, vị trí ảnh gốc, phân loại và nhận xét. `images/`: ảnh AI đã xem ở kích thước nhỏ; tên theo số ảnh gốc chỉ để đối chiếu. `provenance.tsv`: bảng nguồn, ô, kích thước và SHA-256 của PNG.
- `young-scope.tsv`: đủ 577 mục (246 Starters, 150 Movers, 181 Flyers). Các tệp `context-*.tsv` chỉ là bản nháp. Câu dễ có nhiều đáp án phải sửa hoặc bổ sung gợi ý chữ đầu/số chữ phù hợp rồi mới nghiệm thu.
- [Kiểm thử tương thích](COMPATIBILITY-QA.md): tách hoàn toàn ảnh gợi ý khỏi ảnh dùng hỏi trực tiếp. Câu tiếng Anh có một chỗ trống là gợi ý chính; ảnh chỉ hỗ trợ. Kết quả kiểm thử trong tệp này thuộc giai đoạn ảnh thử; xem VERIFICATION.md ở gốc repo cho phần tích hợp rc.

Ảnh v1 trong `learning/art/` có mã mới, không ghi đè ảnh cũ; danh mục chính thức nằm ở `learning/cambridge.json`.
