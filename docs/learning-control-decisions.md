# Learning và điều khiển — hồ sơ quyết định 17/12/2026

## Phạm vi và ưu tiên
Bổ sung/ghi đè các quy định cũ mâu thuẫn trong improvement-plan, android-ui, unified-ui và learning/README. Đây là thiết kế đã duyệt, chưa phải tính năng đã triển khai. Giữ Timer Core, offline countdown, xác thực, OTA, discovery, Task Scheduler, Google Sheets, framework và nhịp polling hiện có. EDU-02: Bộ 1 giữ nguyên dữ liệu đã hoàn thiện. Bổ sung nghĩa tiếng Việt và từ loại còn thiếu cho B1 trong nhiệm vụ dữ liệu độc lập; hình minh họa B1 để phiên khác. Không sửa dữ liệu trong nhiệm vụ UI/logic; trước khi đủ dữ liệu chỉ chọn từ đủ nghĩa cho dạng bài yêu cầu nghĩa.

## EDU-03 — Hồ sơ
TX3 là nguồn dữ liệu chính. learner_id ổn định, một bé nhiều thiết bị, mỗi thiết bị tối đa một hồ sơ. Hồ sơ sở hữu bộ từ, tiến độ từng từ, lịch sử học, lịch ôn, ví thưởng và giới hạn ngày. Thiết bị sở hữu khóa, đếm ngược, token, theme và lịch sử sử dụng. Dashboard Thiết bị gán hồ sơ; Học tập tạo/đổi tên hồ sơ, chọn bộ từ, xem tiến độ và thiết bị. Một lượt học hoạt động mỗi hồ sơ. Chỉ lượt hoàn thành đủ 10 từ mới được chấm, cập nhật tiến độ chính thức và xét thưởng. Bỏ dở ghi trạng thái chưa hoàn thành, không thưởng, không tự đánh dấu các từ chưa trả lời là chưa thuộc. Khi đổi máy, hủy lượt cũ và tạo 10 từ mới theo tiến độ đã ghi nhận; không resume câu cũ. Lượt bị hủy không được submit lại. Không giới hạn thời gian làm bài; khoảng 2 phút chỉ là kỳ vọng UX, không phải timeout. Chấm một lần, replay idempotent. Migration dữ liệu cũ theo thiết bị: bảo toàn bản gốc, nhập/gộp có xác nhận, không cộng trùng lần đúng cùng ngày, không xóa trước khi xác minh.

## EDU-04 — Assessment-first adaptive learning
- Không flashcard trước kiểm tra; không bắt buộc bắt đầu Starters. Mỗi lượt 10 từ khác nhau, câu hỏi trước, sau trả lời hiện đúng/sai, nghĩa và phát âm nếu có. Nút Android dùng nhãn Bỏ qua (trước đây Chưa biết); đáp án trống vẫn không tính là đúng. Học tiếp tạo lượt mới thích ứng, không ép làm lại nguyên bài cũ.
- Ban đầu lấy mẫu phân tầng trong bộ đã chọn (ví dụ 3 Starters/4 Movers/3 Flyers trong bộ 1); điều chỉnh theo bằng chứng, không áp dụng tỷ lệ này cho B1. Sau đó ưu tiên thích ứng: mặc định 4 chưa đánh giá, 3 sai/yếu, 3 đến hạn; linh hoạt theo dữ liệu, không cố định tỷ lệ cấp độ.
- Bảy dạng đã chốt 21/12/2026: từ→hình, hình→từ, chọn nghĩa, tranh→gõ từ, điền từ còn thiếu chữ, nghĩa tiếng Việt→gõ từ tiếng Anh, và xếp chữ. Bỏ Ghi nhớ khỏi lượt mới; các lượt và lịch sử đã lưu vẫn giữ cách chấm cũ. Mỗi bài vẫn 10 từ khác nhau, phối hợp theo dữ liệu đang có. Chỉ dùng câu gõ từ khi có hình hoặc nghĩa tiếng Việt không trùng chính xác với mục khác trong bộ. Android báo khả năng nhận đề mới; TX3 không gửi hai dạng gõ cả từ cho bản Android cũ, và không ghi đè lượt mới đang dở khi hạ phiên bản app. Triển khai Server trước Android; không quay lui Server khi còn lượt gõ từ mới đang dở.
- Chưa đánh giá khác rank 0 chưa thuộc. Rank 0–5, khoảng ôn tương ứng 1/3/7/14/30/60 ngày. Đúng khi đến hạn tăng rank; cùng ngày không tăng nhiều lần; sai/bỏ qua giảm một rank (sàn 0) và ôn sớm. Rank 5 cần bằng chứng nhiều ngày và nhiều dạng, không chỉ nhận diện hình. Từ đã thuộc vẫn ôn. Phân biệt nhận diện nghĩa và chính tả.
- Không replay cùng lượt để kiếm thưởng; server tạo/chấm/ghi tiến độ, Android hiển thị/gửi đáp án. Không Learning trên Windows.

## EDU-01 — Ví thưởng
8/10 trở lên +5 phút, tối đa kiếm 30 phút/bé/ngày UTC+7. Lượt không đạt không mất số dư. Tích lũy và dùng từng phần trên bất kỳ thiết bị được gán, học máy A dùng máy B. Không cấp giờ ngay khi chấm. Server kiểm tra số dư, trừ và ghi lệnh cấp thời gian nguyên tử/bền vững, request ID chống trừ/cấp trùng; lỗi hoặc thiếu số dư không cấp, cập nhật trạng thái qua polling sẵn có. Không cấp từ ví offline. Parent cấp trực tiếp độc lập với ví và giới hạn. Đếm ngược độc lập theo máy, tiếp tục offline; không chuyển phiên đang chạy, không hoàn trả thời gian đã cấp.
- Stepper thưởng: −/+ 5 phút, không nhập trực tiếp, min 5, max số dư, mặc định toàn bộ; bỏ nút chọn nhanh/Dùng tất cả. Số dư 0 ẩn stepper; số dư đổi thì clamp. Bắt đầu dùng đúng số đã chọn. Luôn cho phép Học tiếp, kể cả khi đạt trần thưởng; khi đạt trần vẫn cập nhật tiến độ nhưng không cộng thưởng.
- Đã duyệt: 00:00 UTC+7 đặt lại số dư chưa dùng và tổng thưởng ngày; phiên đã cấp hợp lệ vẫn chạy đến hết.
- Cho phép nhiều thiết bị chạy đồng thời từ ví chung. TX3 xác thực token, learner_id và device_id; kiểm tra thiết bị đủ điều kiện, số dư và lệnh đang chờ dưới cùng khóa/giao dịch bền vững. Mỗi khoản trừ gắn duy nhất với request ID, device ID, số phút và command ID; ghi khoản trừ và lệnh cấp nguyên tử trước khi trả thành công. Thiết bị chỉ bắt đầu theo lệnh hợp lệ dành cho chính nó, xác nhận nhận lệnh bằng cơ chế ACK hiện có; retry/replay trả lại giao dịch cũ, không cấp thêm hoặc khởi động lại đồng hồ. Không coi ACK mất do mạng là lý do tự hoàn tiền. Không tin số dư do client gửi. Không cho phép hai yêu cầu đồng thời mỗi yêu cầu 30 phút từ ví chỉ có 30 phút: tối đa một thành công; nếu hai yêu cầu 15 phút thì cả hai có thể thành công. Kiểm thử cạnh tranh, ACK mất/trùng, restart TX3, token sai, lệnh sai thiết bị, đổi ngày và parent priority.

## EDU-05 — Thống kê
Theo hồ sơ: tổng từ, đã/chưa đánh giá, chưa thuộc, đang củng cố, đã thuộc, đến hạn ôn, phân theo cấp Cambridge; số dư và tổng thưởng hôm nay. Hai bộ Cambridge là phạm vi chọn từ mới, không phải hai kho tiến độ độc lập. Tiến độ lưu theo learner_id và định danh từ chuẩn dùng chung giữa các bộ; 1.109 từ giao nhau kế thừa rank, lịch ôn và lịch sử, không đánh giá lại như từ mới. Khi đổi bộ, chọn từ mới trong bộ đang chọn, đồng thời tiếp tục ôn từ đã học đến hạn hoặc còn yếu kể cả ngoài bộ đang chọn. Thống kê theo bộ dựa trên giao của tiến độ chung với danh mục bộ; tổng toàn hồ sơ đếm từ duy nhất. Không đặt lại ví hoặc hạn mức ngày. Migration tiến độ cũ theo bộ phải hợp nhất bằng chứng, không cộng trùng lượt đúng cùng ngày, bảo toàn lịch sử và lịch ôn; không tự nâng rank do trùng dữ liệu. Quy định này ghi đè mọi mô tả cũ về tiến độ độc lập theo bộ.

## UI chung
Ba theme Soft Blue mặc định, Indigo, Warm Neutral dùng token chung và tùy chọn cục bộ, không restart, WCAG AA. [Chuẩn giao diện Android](android-design-standard.md) quyết định hai tab Giao diện/Hệ thống và cách trình bày/chọn chế độ, không thay hồ sơ hoặc cơ chế điều khiển. Windows và Web giữ Sáng/Tối/Theo hệ thống. Web giữ 5 tab Tổng quan/Thiết bị/Học tập/Lịch sử/Cài đặt; Windows giữ WinForms. Không đưa Học tập hoặc Thời lượng mặc định vào Cài đặt Android.
- Phụ huynh: Editable Stepper −/+15 phút, nhập số trực tiếp, min 1 max 60, mặc định 30 phút (đã duyệt; chỉnh riêng bằng stepper hoặc nhập trực tiếp), clamp/validate, bàn phím số, giữ cấu trúc API và xác thực; đồng bộ kiểm tra giới hạn 1–60 phút mỗi lần cấp phép ở client và server, từ chối yêu cầu ngoài phạm vi. Nhãn Cho phép sử dụng; Mã quản lý. Vùng chạm tối thiểu 48dp, nhãn trợ năng cho +/-.
- Text bắt buộc theo docs/ui-copy.md; không tự thêm/đổi, chức năng mới đề xuất duyệt trước. Không rút gọn cảnh báo cần thiết.

## EDU-06 — Khả chuyển dữ liệu học tập (bắt buộc)
- JSON UTF-8 có schema_version, algorithm_version, catalog_version, export_id, thời điểm UTC; lưu hồ sơ học, word_id ổn định độc lập bộ, sense_id ổn định khi có nghĩa riêng, từ/nghĩa/POS/levels, rank, bằng chứng nhận diện/chính tả, số đúng/sai, first_seen/last_review/next_review/interval_days và lịch sử sự kiện có event_id, round_id, dạng câu, kết quả, thời điểm. Không tự tạo lịch sử còn thiếu khi migration. Bộ mới B2/C1/C2 hoặc chủ đề chỉ thêm membership; nghĩa mới không mặc nhiên đã thuộc.
- Lưu lịch sử đầy đủ của lượt hoàn thành; phân biệt câu củng cố có lộ đáp án với đánh giá độc lập. SRS 6 bậc hiện tại, không triển khai FSRS trong đợt này. Dữ liệu đủ để chuyển đổi sau; không phụ thuộc dịch vụ ngoài.
- Xuất JSON toàn bộ hồ sơ học, CSV/TSV UTF-8 danh sách từ/nghĩa/POS và tiến độ tóm tắt; lựa chọn toàn bộ/đã thuộc/cần ôn. TSV hai cột từ-nghĩa cho Quizlet/Anki; không cam kết nhập được tiến độ qua TSV. APKG và ánh xạ lịch ôn Anki/FSRS là giai đoạn sau, cần test nhập thực tế.
- Nhập JSON RTL: chỉ phụ huynh đã xác thực; kiểm tra schema, kích thước, kiểu, giới hạn và định danh; preview và xác nhận hồ sơ đích; merge theo event_id, idempotent, không cộng trùng cùng ngày, không nâng rank giả; ghi nguyên tử, backup trước, rollback khi lỗi. Không nhập ví thưởng, token, mã quản lý, thiết bị, lệnh hoặc lịch sử sử dụng; import không phát thưởng. CSV/TSV escape công thức bảng tính; không thực thi dữ liệu nhập. Không xuất thông tin nhận dạng không cần thiết.
- Test round-trip JSON, import lặp, dữ liệu hỏng/phiên bản không hỗ trợ, lỗi ghi, cách ly hồ sơ, không tạo thưởng, Unicode, CSV/TSV và mở rộng bộ. Nhãn EDU-06 đã duyệt trong ui-copy.md.

## Thứ tự và QA
EDU-03 trước EDU-01/04, sau đó EDU-05/06; UI đồng bộ song song, EDU-02 triển khai độc lập với UI/logic. Test local: migration, cách ly hồ sơ, chuyển thiết bị, replay, cạnh tranh ví, mất mạng, lỗi ghi, giới hạn ngày, rank/ôn, đúng 10 từ, parent priority, stepper, theme, text và hồi quy timer. Không Actions, merge, release, OTA khi chưa được yêu cầu. Ghi kết quả thật, commit theo module. Chưa nghiệm thu runtime.

## Quyết định bổ sung — đã duyệt toàn bộ
R01–R04 đã duyệt trước; R05–R10 và L01–L12 được duyệt ngày 17/12/2026.
- R05: chưa gán hồ sơ không học hoặc dùng ví; phụ huynh vẫn điều khiển bình thường.
- R06: cấp phép khi đang đếm ngược thay thế thời gian còn lại, không cộng dồn.
- R07: khóa trước hạn không hoàn thưởng.
- R08: chỉ đổi hồ sơ thiết bị khi đã khóa.
- R09: mất mạng giữ câu trả lời, gửi khi kết nối lại nếu lượt còn hợp lệ; lượt đã hủy không được phục hồi.
- R10: Android Text-to-Speech, không thêm kho âm thanh; thiếu TTS không chặn bài.
- L01–L08: không kết luận thuộc sau một lần đúng; ghi nhớ rồi nhập chỉ củng cố; không nhiều đáp án đúng; sai hiện đáp án và ưu tiên ôn; từ thuộc vẫn ôn; chỉ chọn dạng đủ dữ liệu; nghĩa theo ngữ cảnh; chính tả không phân biệt hoa/thường, trim khoảng trắng.
- L09–L12: theo dõi riêng hiểu nghĩa và chính tả; tăng độ khó theo năng lực; tỷ lệ từ mới/yếu/đến hạn linh hoạt; giữ SRS 6 bậc và lịch sử để nâng cấp FSRS sau.
- Lượt bỏ dở không cập nhật tiến độ chính thức. Nhãn EDU-06 N35–N39 đã duyệt (N10 dùng lại).

## DESIGN FREEZE — 17/12/2026
Toàn bộ đề xuất trên đã được người dùng duyệt. Không mở rộng tính năng trong chu kỳ này; chỉ triển khai theo hợp đồng, kiểm thử và sửa lỗi có bằng chứng. Thay đổi nghiệp vụ mới cần duyệt riêng. Chưa phải nghiệm thu mã nguồn.

### Điều chỉnh sau RC3

Bài tương tác mới thay ba lượt ghép cặp bằng các câu Chọn nghĩa trộn vào bài. Mỗi câu có một nghĩa đúng và hai nghĩa nhiễu lấy trong kho đang dùng, trộn vị trí và không lặp nghĩa giữa các câu Chọn nghĩa cùng bài. Kho thiếu nghĩa phân biệt thì giảm số câu dạng này. Vẫn có thể thêm câu Chọn nghĩa khi ôn tập. Giữ nguyên đề đã lưu, giao thức, điểm và thưởng. Bài không tương tác vẫn hỗ trợ ghép nhóm.

### Điền chữ với câu và ảnh Starters–Flyers trên rc

- Biến thể của Điền chữ: câu tiếng Anh chỉ có một chỗ trống, cho chữ đầu và số chữ; chấm cả từ. Có thể làm kể cả khi ảnh không tải. Không dùng ảnh ngữ cảnh làm đề/đáp án cho dạng chỉ có hình.
- TX3 chỉ gửi câu/ảnh mới khi Android báo hỗ trợ `young_art_v1`; từ dùng chung Young/B1 không tách ID. Bản cũ không ghi đè lượt đang lưu khi chỉ mở lại. Không thay giới hạn, chấm điểm, lịch học hay thưởng.

### Điền chữ trên Android sau RC3

Nhập toàn bộ từ rồi xác nhận. Ẩn khoảng một nửa số chữ (làm tròn lên), giữ ít nhất một chữ gợi ý với từ từ hai chữ trở lên. Vị trí phụ thay đổi theo mã bài và số câu, giữ nguyên khi quay lại. Android kiểm tra các vị trí đã biết trong đề gốc, bao gồm các chữ ẩn thêm. Nếu khớp thì gửi ký tự ở vị trí Server cần chấm. Nếu sai ở vị trí khác thì gửi nguyên từ sai để không thể khớp đáp án một ký tự. Không đổi giao thức, dữ liệu bài hoặc thưởng.

## Giới hạn lặp trong ngày · Đã duyệt

- TX3 tính theo hồ sơ và ngày UTC+7, dùng chung giữa thiết bị và bộ từ. Mỗi lượt giữ 10 từ khác nhau. Tối đa hai câu hỏi được trả lời cho cùng một từ trong ngày. Chỉ ôn lần hai nếu lần đầu sai hoặc Bỏ qua và đã hoàn thành ít nhất một bài xen giữa.
- Giữ tỷ lệ thích ứng 4 từ mới / 3 từ yếu / 3 đến hạn làm mặc định sau lượt khảo sát. Ưu tiên từ hợp lệ còn lại nếu một nhóm thiếu. Chỉ lấy từ chưa xuất hiện hôm nay nhưng chưa đến hạn khi cần đủ 10. Nếu vẫn thiếu, hiện Đã hết từ phù hợp hôm nay. Từ dùng làm đáp án nhiễu không tính là câu hỏi riêng.
- Câu đã trả lời trong bài bỏ dở vẫn tính vào giới hạn lặp. Câu chưa trả lời, yêu cầu lặp và việc mở lại bài đang làm không tăng số lần. Bài bỏ dở không cập nhật rank, thống kê bài hoàn thành hay thưởng. Đáp án tương tác tính theo ngày Server ghi nhận. Lượt chấm xong tính vào ngày nộp.
- Thống kê Hôm nay gồm bài hoàn thành, từ duy nhất đã đánh giá trong bài hoàn thành, từ có lần ôn lại trong bài hoàn thành và tỉ lệ đúng lần đầu. Tỉ lệ dùng các câu đánh giá độc lập ở lần xuất hiện đầu tiên, loại dạng Ghi nhớ. Giữ nguyên ngưỡng 8/10 và tối đa 30 phút thưởng/ngày.
