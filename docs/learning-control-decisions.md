# Learning và điều khiển — hồ sơ quyết định 17/12/2026

## Phạm vi và ưu tiên
Bổ sung/ghi đè các quy định cũ mâu thuẫn trong improvement-plan, android-ui, unified-ui và learning/README. Đây là thiết kế đã duyệt, chưa phải tính năng đã triển khai. Giữ Timer Core, offline countdown, xác thực, OTA, discovery, Task Scheduler, Google Sheets, framework và nhịp polling hiện có. EDU-02 dữ liệu từ vựng do người khác thực hiện; không sửa dữ liệu trong nhiệm vụ này.

## EDU-03 — Hồ sơ
TX3 là nguồn dữ liệu chính. learner_id ổn định, một bé nhiều thiết bị, mỗi thiết bị tối đa một hồ sơ. Hồ sơ sở hữu bộ từ, tiến độ từng từ, lịch sử học, lịch ôn, ví thưởng và giới hạn ngày. Thiết bị sở hữu khóa, đếm ngược, token, theme và lịch sử sử dụng. Dashboard Thiết bị gán hồ sơ; Học tập tạo/đổi tên hồ sơ, chọn bộ từ, xem tiến độ và thiết bị. Một lượt học hoạt động mỗi hồ sơ; chuyển máy tiếp tục lượt hoặc hủy rõ ràng rồi tạo lượt mới. Chấm một lần, replay idempotent. Migration dữ liệu cũ theo thiết bị: bảo toàn bản gốc, nhập/gộp có xác nhận, không cộng trùng lần đúng cùng ngày, không xóa trước khi xác minh.

## EDU-04 — Assessment-first adaptive learning
- Không flashcard trước kiểm tra; không bắt buộc bắt đầu Starters. Mỗi lượt 10 từ khác nhau, câu hỏi trước, sau trả lời hiện đúng/sai, nghĩa và phát âm nếu có. Có Chưa biết; không tính đoán/skip là đúng. Học tiếp tạo lượt mới thích ứng, không ép làm lại nguyên bài cũ.
- Ban đầu lấy mẫu phân tầng trong bộ đã chọn (ví dụ 3 Starters/4 Movers/3 Flyers trong bộ 1); điều chỉnh theo bằng chứng, không áp dụng tỷ lệ này cho B1. Sau đó ưu tiên thích ứng: mặc định 4 chưa đánh giá, 3 sai/yếu, 3 đến hạn; linh hoạt theo dữ liệu, không cố định tỷ lệ cấp độ.
- Sáu dạng: từ→hình, hình→từ, điền chữ, ghi nhớ→nhập từ, xếp chữ, ghép cặp. Chọn nghĩa tiếng Việt là fallback khi thiếu hình, không phụ thuộc dịch vụ ngoài. Ghi nhớ→nhập từ chỉ củng cố, không chứng minh kiến thức trước đó. Ghép cặp tính theo từng từ, tổng mẫu số đúng 10 từ. Dùng từ đơn, hình có nguồn hợp lệ, nghĩa/từ loại theo dữ liệu đã rà soát.
- Chưa đánh giá khác rank 0 chưa thuộc. Rank 0–5, khoảng ôn tương ứng 1/3/7/14/30/60 ngày. Đúng khi đến hạn tăng rank; cùng ngày không tăng nhiều lần; sai/chưa biết giảm một rank (sàn 0) và ôn sớm. Rank 5 cần bằng chứng nhiều ngày và nhiều dạng, không chỉ nhận diện hình. Từ đã thuộc vẫn ôn. Phân biệt nhận diện nghĩa và chính tả.
- Không replay cùng lượt để kiếm thưởng; server tạo/chấm/ghi tiến độ, Android hiển thị/gửi đáp án. Không Learning trên Windows.

## EDU-01 — Ví thưởng
8/10 trở lên +5 phút, tối đa kiếm 30 phút/bé/ngày UTC+7. Lượt không đạt không mất số dư. Tích lũy và dùng từng phần trên bất kỳ thiết bị được gán, học máy A dùng máy B. Không cấp giờ ngay khi chấm. Server kiểm tra số dư, trừ và ghi lệnh cấp thời gian nguyên tử/bền vững, request ID chống trừ/cấp trùng; lỗi hoặc thiếu số dư không cấp, cập nhật trạng thái qua polling sẵn có. Không cấp từ ví offline. Parent cấp trực tiếp độc lập với ví và giới hạn. Đếm ngược độc lập theo máy, tiếp tục offline; không chuyển phiên đang chạy, không hoàn trả thời gian đã cấp.
- Stepper thưởng: −/+ 5 phút, không nhập trực tiếp, min 5, max số dư, mặc định toàn bộ; bỏ nút chọn nhanh/Dùng tất cả. Số dư 0 ẩn stepper; số dư đổi thì clamp. Bắt đầu dùng đúng số đã chọn. Học tiếp ẩn khi đạt trần thưởng theo thiết kế hiện tại.
- Đã duyệt: 00:00 UTC+7 đặt lại số dư chưa dùng và tổng thưởng ngày; phiên đã cấp hợp lệ vẫn chạy đến hết.
- Cho phép nhiều thiết bị chạy đồng thời từ ví chung. TX3 xác thực token, learner_id và device_id; kiểm tra thiết bị đủ điều kiện, số dư và lệnh đang chờ dưới cùng khóa/giao dịch bền vững. Mỗi khoản trừ gắn duy nhất với request ID, device ID, số phút và command ID; ghi khoản trừ và lệnh cấp nguyên tử trước khi trả thành công. Thiết bị chỉ bắt đầu theo lệnh hợp lệ dành cho chính nó, xác nhận nhận lệnh bằng cơ chế ACK hiện có; retry/replay trả lại giao dịch cũ, không cấp thêm hoặc khởi động lại đồng hồ. Không coi ACK mất do mạng là lý do tự hoàn tiền. Không tin số dư do client gửi. Không cho phép hai yêu cầu đồng thời mỗi yêu cầu 30 phút từ ví chỉ có 30 phút: tối đa một thành công; nếu hai yêu cầu 15 phút thì cả hai có thể thành công. Kiểm thử cạnh tranh, ACK mất/trùng, restart TX3, token sai, lệnh sai thiết bị, đổi ngày và parent priority.

## EDU-05 — Thống kê
Theo hồ sơ: tổng từ, đã/chưa đánh giá, chưa thuộc, đang củng cố, đã thuộc, đến hạn ôn, phân theo cấp Cambridge; số dư và tổng thưởng hôm nay. Hai bộ Cambridge độc lập: Starters–Flyers và B1 Preliminary; không gộp tiến độ từ trùng giữa hai bộ.

## UI chung
Ba theme Soft Blue mặc định, Indigo, Warm Neutral; Sáng/Tối/Theo hệ thống; token chung, tùy chọn cục bộ từng máy, không restart, WCAG AA. Android 4 nhóm Điều khiển/Học tập/Giao diện/Hệ thống; Web 5 tab Tổng quan/Thiết bị/Học tập/Lịch sử/Cài đặt; Windows giữ WinForms. Bỏ nhóm Khi máy khóa, đưa ứng dụng ngoại lệ và tạm dừng media vào Điều khiển.
- Phụ huynh: Editable Stepper −/+15 phút, nhập số trực tiếp, min 1 max 60, mặc định 30 phút (đã duyệt; chỉnh riêng bằng stepper hoặc nhập trực tiếp), clamp/validate, bàn phím số, giữ cấu trúc API và xác thực; đồng bộ kiểm tra giới hạn 1–60 phút mỗi lần cấp phép ở client và server, từ chối yêu cầu ngoài phạm vi. Nhãn Cho phép sử dụng; Mã quản lý. Vùng chạm tối thiểu 48dp, nhãn trợ năng cho +/-.
- Text bắt buộc theo docs/ui-copy.md; không tự thêm/đổi, chức năng mới đề xuất duyệt trước. Không rút gọn cảnh báo cần thiết.

## Thứ tự và QA
EDU-03 trước EDU-01/04, sau đó EDU-05; UI đồng bộ song song, EDU-02 ngoài phạm vi. Test local: migration, cách ly hồ sơ, chuyển thiết bị, replay, cạnh tranh ví, mất mạng, lỗi ghi, giới hạn ngày, rank/ôn, đúng 10 từ, parent priority, stepper, theme, text và hồi quy timer. Không Actions, merge, release, OTA khi chưa được yêu cầu. Ghi kết quả thật, commit theo module. Chưa nghiệm thu runtime.
