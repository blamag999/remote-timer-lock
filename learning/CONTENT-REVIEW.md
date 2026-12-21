# Kiểm duyệt nghĩa và hình minh họa · 20/12/2026

## Quy tắc đang áp dụng

- Xác định nghĩa và từ loại được dạy trước khi chọn hình. Ảnh chỉ cần thể hiện **nghĩa đang minh họa**, không gộp các nghĩa khác vào cùng một tranh. Ví dụ: `sun` là mặt trời, không dùng cảnh bình minh; `picnic` là buổi đi ăn uống ngoài trời, không dùng ảnh chiếc giỏ riêng.
- Ảnh phải nhận ra được ở kích thước nhỏ trên điện thoại: một chủ thể rõ, đường nét dứt khoát, ít chi tiết nền, không có chữ gợi đáp án, logo, watermark hoặc hình trang trí như emoji. Hình rộng được chừa chủ thể đủ lớn và không cắt mất chi tiết phân biệt.
- Đã cho phép dùng hình **tự tạo, kể cả AI**, nếu đã xem đối chiếu từng ô với từ và nghĩa. Ghi rõ phương thức tạo, tấm gốc/băm của tấm, ô đã trích và băm PNG. Ảnh nguồn ngoài vẫn phải có giấy phép phù hợp theo [ATTRIBUTIONS.md](ATTRIBUTIONS.md). Không lấy ảnh sách Cambridge đưa vào kho.
- Nếu hình chỉ gợi một từ khác, một nhóm quá rộng, một nghĩa mơ hồ, ký hiệu cần học trước hoặc phụ thuộc định kiến, dùng bài chữ. Chỉ gỡ hình khỏi danh mục hoạt động, không xóa nghĩa, từ, ID hoặc tệp ảnh cũ. Ảnh thay luôn cấp mã mới để thiết bị không đọc lại ảnh cũ từ cache, và lượt đã tạo vẫn truy cập được mã trước.
- Viết tiếng Việt tự nhiên, ngắn, đúng từ loại và ngữ cảnh học; không sửa nghĩa thật chỉ để khớp một hình. Nếu nghĩa vẫn có thể mơ hồ, ưu tiên thêm cụm làm rõ hoặc giữ ở bài chữ. Nghĩa B1 mới là bản biên soạn tiếng Việt cho dự án, không phải bản dịch chính thức Cambridge.

## Đợt thử Starters–Flyers · 21/12/2026

Dùng 2D nét rõ làm mặc định, 3D mềm chỉ khi chiều sâu làm rõ nghĩa. Với từ khó, câu tiếng Anh có một chỗ trống là gợi ý chính; ảnh chỉ bổ trợ, không dùng làm đề hoặc phương án nhiễu chỉ có ảnh. Các PNG và câu nháp nằm riêng trong [kho thử](staging/starters-flyers/README.md), chưa thay các quy tắc của kho đang chạy.

## Phạm vi đợt này

| Hạng mục | Trước | Sau |
|---|---:|---:|
| Mục từ, mã không đổi | 2.890 | 2.890 |
| Có nghĩa tiếng Việt | 1.192 | 2.888 |
| Mục có hình hoạt động | 688 | 579 |

Đối chiếu trực quan 688 hình qua bảng thu nhỏ; thay 84 hình, chuyển 109 mục sang bài chữ, giữ 495 hình vẫn rõ/nghĩa phù hợp. Sửa 58 nghĩa đang có, bổ sung 1.696 mục B1-only có nghĩa tiếng Việt. Kiểm tra từ loại của các mục B1 mới theo các dòng khớp được trong danh sách Cambridge; mục lẻ, dị bản và nghĩa đa nghĩa vẫn cần nghiệm thu sư phạm khi dùng đề trên thiết bị. Các bộ, lịch ôn, ví thưởng và schema dữ liệu tiến độ không thay đổi.

Hai ID chưa hiện nghĩa: `suprising` là mục viết sai trong danh sách nguồn và không nên đưa vào câu chính tả; `spite` được nguồn nêu trong cụm `in spite of`, ngoài phạm vi bài từ đơn hiện tại. Giữ ID để không làm hỏng dữ liệu, không suy diễn nghĩa nhằm lấp đủ số lượng.

## Nguồn và cập nhật

- [Danh sách B1 Preliminary của Cambridge, tháng 8/2025](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf) dùng đối chiếu mục từ, ngữ cảnh và mã từ loại, không sao chép các mục dịch. Giữ `solve` là động từ dù tài liệu liệt kê nhầm danh từ.
- [b1-reviewed-vi.tsv](b1-reviewed-vi.tsv) giữ nghĩa B1 mới; [young-vi.json](young-vi.json) và [young-sense.json](young-sense.json) giữ nghĩa thiếu nhi. [content-review.json](content-review.json) ghi quyết định thay hình/gỡ hình và nghĩa chỉnh trong đợt này. [content_review.py](content_review.py) áp dụng quyết định trong đồng bộ ảnh hoặc nhập lại danh mục, không nhập nghĩa tự động từ AI vào lúc chạy app.
- Bộ nội dung đã được duyệt và đưa vào `main/learning/` tại `ffb0b4e`; ảnh và danh mục cập nhật cùng commit. TX3 dùng đường dẫn này theo cấu hình mặc định và kiểm tra lại mỗi 6 giờ. Không cần build APK, không xác nhận máy thật đã đồng bộ. Lượt đang làm vẫn dùng dữ liệu đã tạo; mã ảnh cũ vẫn truy cập được.
- Nghiệm thu: `python3 learning/content_review.py --check`, `python3 learning/art_tool.py audit`, `python3 -m unittest discover -s server`; thử trực tiếp đề hình, câu chữ và màn kết quả trên điện thoại khi cập nhật kho chính thức.
