# Nghiệm thu ảnh gợi ý Starters–Flyers (chưa phát hành)

Mốc đối chiếu: `rc` 53c49fade9c9df3748902bad3e57444e38acbb61. Không đổi nhánh, kho từ, OTA hoặc Actions. Tách khỏi các bảng vẽ đang chạy.

## Đã kiểm tra
- `cd server && python -m unittest test_learning -q`: 8/8.
- `python check-context-baseline.py <checkout>`: 384 lượt sinh đề qua API nội bộ của registry, trong fixture 10 từ, 32 seed × 2 bộ (young/B1) × 3 client giả lập × 2 catalog. Với catalog gốc, mọi nhóm đều chọn ảnh inside làm câu hỏi/đáp án nhiễu chỉ bằng hình. Trong catalog thử, tách ảnh của inside và heavy khỏi trường image loại ảnh gợi ý khỏi tất cả đề cũ, sun vẫn xuất hiện như câu hỏi ảnh. Số đề câu điền khuyết có ảnh vẫn bằng 0: Server cũ chưa đọc metadata thử. Đây không phải ảnh chụp từ APK.
- App đang tải ảnh từ main bằng đường dẫn cố định trong StudyIllustrations.kt. Chỉ trỏ catalog Server sang nhánh thử không đổi nguồn ảnh Android. Dùng bản debug với ảnh fixture local (không đổi endpoint bản phát hành) để nghiệm thu.

## Điều kiện trước khi dùng chính thức
1. Dùng metadata riêng cho ảnh ngữ cảnh, không đặt lại đường dẫn trong image. Chỉ cho client báo hỗ trợ riêng (khác writing_prompts) nhận biến thể câu điền cả từ; bản cũ, hoặc ảnh lỗi, vẫn có dạng chữ phù hợp. Không để hình ngữ cảnh lọt vào Từ→hình, Hình→từ, tranh→gõ hoặc ghép cặp cũ, kể cả từ đến từ lịch sử ôn tập hoặc có b1:true. Giữ ID/chấm/tiến độ/lượt dở. Không đè PNG theo đường dẫn đang được APK hoặc lượt lưu dùng trước khi có kế hoạch cache/rollback.
2. Fixture tối thiểu trên Server thử + APK đã cài: sun hỏi bằng tranh; heavy hiện “The box weighs 30 kilos. It is too ___ for me to lift.” trước hình hỗ trợ, không tiết lộ đáp án trong nhãn hình; gõ Heavy và Enter chấm đúng. Thử mất ảnh: câu và nút vẫn dùng được. Thử trên bề rộng 360 dp và tablet, cả font lớn.
3. Kiểm tra bản Android cũ không nhận câu mới và không để mất lượt đang dở khi hạ bản. Kiểm tra kho young và B1 đúng mục chia sẻ. Nếu visual QA đạt trước, báo “gói ảnh đã xong; chưa đưa vào ứng dụng”, không gộp thành nghiệm thu APK.
