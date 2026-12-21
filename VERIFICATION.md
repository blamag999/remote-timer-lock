# Android sau 2.3.0 · Chưa phát hành

- AAPT2 và Kotlin với SDK 34 biên dịch đạt. Còn cảnh báo SOFT_INPUT_ADJUST_RESIZE. Kiểm tra đồng bộ lõi đạt.
- TimerStateCheck và PollPacingCheck đạt. Mô phỏng khóa màn hình kéo dài quá 3,75 giây, dừng kiểm tra khi màn hình tắt, cửa sổ bị ẩn, chọn Wi-Fi khi VPN là mạng mặc định, nhiều Wi-Fi và sai mạng con.
- Chưa chạy trên Lenovo hoặc WARP thật. Cần thử mở khóa chậm, trở về cùng ứng dụng, tắt bật WARP giữa lượt và đối chiếu Lần cuối trên TX3. Chưa đo pin hay thử chính sách chặn LAN.

- Android 2.3.1: biên dịch Kotlin và tài nguyên SDK 34, kiểm thử TimerState, Endpoint và PollPacing đạt. Chưa kiểm tra bố cục trên thiết bị thật.

- Learning Cambridge · 30 kiểm thử server đạt. Mô phỏng trả lời đúng 119 lượt cùng ngày với random.seed(1) đã gặp đủ 1.190 từ khác nhau, có cả sáu dạng trong toàn bộ lượt. Chạy trực tiếp Learning.lesson và advance, không mô phỏng cấp giờ trong phép đo này.
- AAPT2 và Kotlin với Android SDK 34 đạt sau thay đổi gợi ý, còn cảnh báo SOFT_INPUT_ADJUST_RESIZE. Chưa thử trên TX3 hoặc Android thật, chưa kiểm tra thủ công từng nghĩa.
- Kho hình minh họa Learning: `python3 learning/art_tool.py audit` đạt (0 lỗi) cho 1.190 từ thiếu nhi (`62` gốc + `624` bổ sung `art/201–824` = `686` từ có hình, `504` từ trừu tượng/ngữ pháp/trùng nghĩa giữ chữ; đồng thời nâng cấp trực quan toàn bộ 30 hình `art/001–030` sang nguồn mở; `689` tệp PNG trong `learning/art/`, `12.450.970 B` / `11,87 MB`; `cambridge.json` `208.335 B`). Toàn bộ 689 PNG đạt kích thước `1..640`, dung lượng `<= 64 KB`, duy nhất SHA-256, đủ tác giả/nguồn/giấy phép thương mại (`CC0`, `PD`, `MIT`, `CC BY`, `CC BY-SA`, loại trừ `ARASAAC CC BY-NC-SA 4.0`).
- `python3 -m unittest discover -s server -v` đạt **33** kiểm thử (gồm kiểm tra toàn vẹn toàn bộ 689 PNG/IHDR/SHA-256, `catalog_attributions` cho `001–030`, bảo toàn khi chạy `learning/import_pdf.catalog` tổng hợp, 200 lượt sinh đề không trùng `CONFUSION_GROUPS` và cả 6 dạng bài, 119 lượt bao phủ đủ 1.190 từ với `advance`). Chưa kiểm tra hiển thị thực tế và tải/cache ảnh trên TX3 và Android thật.


- Từ loại & nghĩa tách theo từ loại (tại `2b8d9bb`, chưa sửa UI Android): `python3 -m unittest discover -s server` **35** test OK (gồm `test_senses_match_pos_and_flat_meaning`); `python3 learning/art_tool.py audit` 0 lỗi; `1.190/1.190` từ có `pos`, `130` từ có `senses` (`cambridge.json` `239.841 B`). Baseline Android AAPT2 + Kotlin SDK 34 và `TimerStateCheck` đạt trước khi lập kế hoạch UI Learning; tài liệu bàn giao phiên sau tại `docs/learning-android-handoff.md`. Android chưa kiểm thử trên thiết bị thật, chờ triển khai UI và OTA.

## Rà soát học liệu (đã cập nhật kho chính)

- Đối chiếu bảng ảnh của toàn bộ 688 mục có hình hiện tại. 84 ảnh mới dùng mã riêng và có hash/nguồn gốc; 109 mục chuyển sang bài chữ; tệp ảnh cũ còn nguyên. Danh mục còn 579 mục có hình.
- Giữ đủ 2.890 ID và phân bộ, 2.888 mục có nghĩa; bổ sung 1.696 nghĩa B1-only và chỉnh 58 nghĩa có sẵn. `spite` là mục trong cụm và `suprising` sai chính tả trong nguồn. Đối chiếu POS theo PDF B1 khi dòng gốc khớp; dùng nghĩa biên soạn tiếng Việt, không tự nhận là dịch chính thức.
- `content_review.py --check`, `art_tool.py audit` và 36/36 bài kiểm thử Server đạt, gồm mô phỏng nhập lại catalog, xác thực PNG, mới/cũ/từ chữ và tạo lượt. Đã hợp nhất vào main sau khi người dùng duyệt; chưa thử trực tiếp trên thiết bị/TX3 thật; không đổi Android/RC, không Actions hoặc OTA.

### Đồng bộ kho main Starters–Flyers v1 · 21/12/2026

- `python learning/content_review.py --check`: danh mục tái tạo khớp; giữ 2.890 ID, nghĩa, cấp độ và thành viên các bộ. 577 PNG v1 khớp byte với nguồn rc. 317 ảnh nhận diện tương thích có mã riêng, kích thước dưới 64 KiB, hash khớp; đối chiếu mẫu nén ở 144 px.
- Server main: 36/36 kiểm thử. Dùng bộ đọc phát hành Server 2.3.99 thử 96 lượt Young/B1: nhận PNG tương thích, không phát câu hoặc ảnh gợi ý v1. Dùng bộ đọc rc thử 32 lượt Young: nhận được câu và ảnh ngữ cảnh. Không đưa dạng câu mới vào client chưa hỗ trợ.
- Chỉ cập nhật kho, trình tạo dữ liệu, bài kiểm thử và tài liệu. Không thay mã chạy, không build/phát hành APK, không chạy Actions/OTA, chưa xác nhận lần tải trên TX3 thật.
