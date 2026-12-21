# Kho từ vựng dùng chung

**Chuẩn nội dung hiện hành:** [Kiểm duyệt nghĩa và hình minh họa](CONTENT-REVIEW.md). Quyết định mới thay các hạn chế về ảnh tự tạo cũ; danh mục và mã từ giữ tương thích.
**Ảnh Starters–Flyers v1 trên nhánh `rc`:** [kho chính thức](cambridge.json), [nguồn biên tập](young-art-v1.json) và [bảng kiểm ảnh](staging/starters-flyers/README.md). 317 ảnh dùng cho dạng nhận diện; 260 ảnh chỉ đi cùng câu tiếng Anh có một chỗ trống, gợi ý chữ đầu và số chữ.
- TX3 với nguồn mặc định `main` không cần đổi URL khi kho main đã có v1. Chỉ cấu hình `vocabulary_url` sang `https://raw.githubusercontent.com/blamag999/remote-timer-lock/rc/learning/cambridge.json` nếu chủ động thử dữ liệu riêng của nhánh rc. Dùng Server và Android RC11 trở lên cùng hỗ trợ để thấy câu kèm ảnh; cài Server trước.
- `image` là đường dẫn tương thích cũ; TX3 hiểu `young_art` mới và loại cả ảnh cũ của 260 mục khỏi mọi dạng hỏi chỉ bằng tranh. Ảnh mới giữ mã riêng `art/20000.png`–`art/20576.png`; ảnh lưu trong lượt cũ không đổi. Luồng ảnh mới tải từ `rc`, ảnh cũ vẫn từ `main`. Khi chuyển sang stable cần chuyển nguồn ảnh và dữ liệu cùng nhau.
- Sửa câu ở `young-art-v1.json`, chạy `python learning/content_review.py` để đồng bộ vào kho. Hai bộ Young/B1 dùng cùng ID; không đổi từ chỉ thuộc B1. 109 đề xuất ảnh bổ sung vẫn riêng.

> **Chuẩn nghiệp vụ đích:** [learning-control-decisions.md](../docs/learning-control-decisions.md). Các mô tả cũ về tiến độ riêng theo máy/bộ, cấp thưởng trực tiếp, tiêu toàn bộ ví, timeout lượt học hoặc giới hạn cấp phép khác 60 phút chỉ là hiện trạng/lịch sử, không dùng làm yêu cầu triển khai. EDU-06 và quy tắc UI đã duyệt áp dụng theo hồ sơ quyết định.

[Chuẩn giao diện Android](../docs/android-design-standard.md) quyết định bố cục/tương tác; [hồ sơ Learning](../docs/learning-control-decisions.md) và [UI Copy](../docs/ui-copy.md) giữ nghiệp vụ và câu chữ. Phạm vi: [improvement-plan.md](../docs/improvement-plan.md).

Trong dashboard, chọn thiết bị, mở **Học từ vựng**, bật và lưu. Khi máy khóa, chọn **Học từ vựng** để mở bài.

**Bộ 1** gộp Starters, Movers và Flyers. **Bộ 2** dùng B1 Preliminary. Chọn bộ trên dashboard theo từng máy. Báo cáo hiện số từ đã gặp và số từ **Nhớ tốt** cho từng bộ. Nhớ tốt nghĩa là đã đạt bậc ôn với khoảng cách nhắc lại từ 30 ngày.

## Định hướng đã chốt

Khi máy bị khóa, trẻ có thể tự chọn một lượt học ngắn để kiếm thêm thời gian. Trong lúc làm bài, máy vẫn khóa. Phụ huynh bật tính năng, xem tiến độ và tự chọn bộ theo từng máy trên TX3. Giữ tiến độ khi đổi bộ, kể cả khi hai bộ có cùng một từ. Không tự chuyển lên B1. Trộn cả ba cấp thiếu nhi trong bộ 1, không chia theo lớp. Nếu bổ sung lọc chủ đề, lưu riêng theo máy.

**TX3** đồng bộ kho trực tuyến, lưu đệm, chọn từ ngẫu nhiên có ưu tiên ôn tập, tạo đề, chấm điểm và ra lệnh mở khóa. **Android** hiển thị bài và gửi đáp án. Giữ APK nhẹ, chỉ tải hình cần dùng, tránh thêm tác vụ nền. Cập nhật nội dung qua kho trực tuyến độc lập với phát hành APK.

### Một lượt học

Mỗi lượt gồm 10 từ khác nhau, chọn từ bảy dạng theo dữ liệu tại thời điểm tạo lượt. Chỉ luyện từ đơn, không yêu cầu làm câu.

1. Nhìn từ và chọn ảnh đúng.
2. Nhìn ảnh và chọn từ đúng.
3. Nhìn từ và chọn nghĩa tiếng Việt.
4. Nhìn tranh rồi gõ cả từ tiếng Anh.
5. Điền từ có các chữ còn thiếu.
6. Đọc nghĩa tiếng Việt rồi gõ từ tiếng Anh.
7. Sắp xếp chữ cái thành từ.

Không tạo câu Ghi nhớ mới; các lượt đã bắt đầu vẫn làm tiếp theo đề đã lưu.

Dùng hình minh họa sinh động, đúng nghĩa, tránh emoji và đáp án mơ hồ. Có nghĩa tiếng Việt để xem lại sau bài. Mục tiêu là lấy nghĩa và ảnh từ nguồn trực tuyến có quyền sử dụng, kiểm tra theo từ loại và ngữ cảnh trước khi đưa vào kho. Bao gồm động từ, tính từ và các từ loại khác ngoài danh từ.

**Ôn tập** ưu tiên từ đến hạn rồi đến từ mới. Lịch hiện tại là 1, 3, 7, 14, 30 và 60 ngày. Sai thì đưa về ôn sớm. Đúng nhiều lần trong cùng ngày không tăng nhiều bậc. Từ nhớ tốt vẫn xuất hiện lại.

**Thưởng** từ 8/10 trở lên được 5 phút, tối đa 30 phút mỗi máy mỗi ngày UTC+7, dùng chung hạn mức giữa hai bộ. TX3 chỉ thưởng một lần cho mỗi lượt khi có trạng thái khóa gần đây và không có lệnh phụ huynh mới hoặc đang chờ. Gửi lại kết quả không được cộng thêm giờ. Thiết kế đích: TX3 lưu số dư chưa dùng riêng với tổng thưởng trong ngày; chỉ Bắt đầu mới tiêu thụ toàn bộ số dư, chống tiêu thụ trùng; lượt không đạt không mất số dư. Giữ ưu tiên lệnh phụ huynh.

## Hiện trạng và thứ tự làm tiếp

Đã có luồng Android và TX3, chọn bộ, thống kê riêng, ôn tập và thưởng cấp lượt trực tiếp trong mã nguồn; tích lũy số dư theo thiết kế đích chưa triển khai. Chưa phát hành Learning. Đã hoàn thiện kho hình minh họa cho bộ Cambridge thiếu nhi (`686/1.190` từ có hình PNG chuẩn hóa; `504` từ trừu tượng, ngữ pháp, số đếm hoặc trùng nghĩa giữ bài tập dạng chữ; toàn bộ 1.190 từ đều đã rà soát). Chưa phát hành OTA hay kiểm tra thực tế trên thiết bị thật.

1. Rà soát các mục PDF xuống dòng, biến thể Anh–Mỹ và nghĩa đa nghĩa theo ba sách tranh Cambridge khi cần. B1 còn thiếu nghĩa cho các từ riêng.
2. Khi tải ảnh thất bại trên Android, giữ hiển thị nghĩa thay thế và kiểm tra bố cục trên màn hình thật.
3. Kiểm tra trên TX3 và Android thật khi mất mạng, ảnh lỗi, đổi bộ giữa lượt, gửi lại kết quả, có lệnh khóa mới và qua nửa đêm. Xác minh tổng thưởng và thống kê theo từng máy trước khi phát hành.

Mã chính nằm ở `server/devices.py` (Learning, `CONFUSION_GROUPS`, advance, DeviceRegistry), `server/server.py` (đồng bộ, API), `server/web/` (quản lý) và `ParentActivity.kt` (bài học). Chạy `python3 -m unittest discover -s server -v` và `python3 learning/art_tool.py audit` sau khi sửa.

## Tạo lại kho từ và hình minh họa

Danh mục [cambridge.json](cambridge.json) (`326.645 B`) là nguồn TX3 đồng bộ mỗi 6 giờ. Chạy `python3 learning/import_pdf.py young.pdf b1.pdf` với Poppler để tạo lại từ trang 23–30 của danh sách 2025 và trang 4–40 của B1 tháng 8/2025. Chỉ nhập từ đơn viết thường a–z dài 2–24 ký tự.

Bộ thiếu nhi có 1.190 từ, B1 có 2.809 từ. 1.109 từ chung được tính tiến độ riêng.

- `young-vi.json` lưu nghĩa tiếng Việt biên soạn riêng cho 1.190 từ thiếu nhi. Sửa ở đây trước khi tạo lại kho.
- **Ảnh nền tảng & nâng cấp (`001–030`, `101–135`)**: `catalog.json` ánh xạ **30** mã `art/001.png`–`art/030.png` (`27` young + `2` B1 riêng `measure`, `pour` + `1` tệp `microscope` `art/025.png`), đã được **nâng cấp trực tiếp** từ hình tự vẽ sang tranh/biểu tượng nguồn mở trực quan (`Art4Apps` 21, `Mulberry` 5, `Wikimedia` 1, `Openclipart` 1, `Flat Color Icons` 1, `Streamline Plump Color` 1) và ghi công tại `catalog_attributions` trong [illustrations.json](illustrations.json) + [ATTRIBUTIONS.md](ATTRIBUTIONS.md). `fluent.json` ánh xạ **35** hình PNG `101–135` từ Fluent Color ([giấy phép MIT](LICENSE-Fluent.txt)). Giữ nguyên toàn bộ mã tệp vì Android lưu đệm theo tên tệp (`study-XXX.png`).
- **Ảnh bổ sung (`624` ảnh mới, `art/201.png`–`art/824.png`)**: lưu ánh xạ, từ loại và siêu dữ liệu nguồn/tác giả/giấy phép tại [illustrations.json](illustrations.json), phân nhóm tại [word_groups.json](word_groups.json) và bảng ghi công tại [ATTRIBUTIONS.md](ATTRIBUTIONS.md). `import_pdf.py` tự nạp [illustrations.json](illustrations.json) sau `fluent.json` nên tạo lại kho không mất hình đã bổ sung. Đây là các đợt bổ sung trước soát lại. Bản hiện hành có **579** mục có ảnh; xem [báo cáo rà soát](CONTENT-REVIEW.md) để biết phạm vi và số lượng nguồn.
- **Chính sách bản quyền & công cụ**: dùng [art_tool.py](art_tool.py) để tìm, tải, chuẩn hóa PNG (`<= 640×640`, `<= 60 KB` thực tế `< 64 KB`), khử trùng lặp và xuất bảng tiếp xúc duyệt trực quan trước khi duyệt. Chỉ nhận nguồn mở cho phép thương mại (`CC0`, `Public Domain`, `MIT`, `CC BY`, `CC BY-SA`); **loại trừ ARASAAC** vì giấy phép `CC BY-NC-SA 4.0` (cấm thương mại), và không dùng emoji (Twemoji/OpenMoji/Noto/Fluent Emoji) hoặc ảnh có watermark. Từ 20/12/2026 cho phép ảnh tự tạo, kể cả AI, theo [chuẩn kiểm duyệt hình/ nghĩa](CONTENT-REVIEW.md); không nhập ảnh tạo tự động chưa kiểm.

## Nguồn Cambridge và bàn giao

- **Nguồn chính để đối chiếu từ và cấp độ** — [Starters, Movers và Flyers Word List 2025](https://www.cambridgeenglish.org/Images/739104-starters-movers-flyers-word-list-2025.pdf).
- **Tài liệu tham khảo để đối chiếu nghĩa theo chủ đề** — [Movers Picture Book](https://www.cambridgeenglish.org/images/199238-young-learners-movers-word-list-picture-book.pdf), [Movers Picture Book 2018](https://www.cambridgeenglish.org/images/396159-yle-movers-word-list-picture-book-2018.pdf) và [Flyers Picture Book](https://www.cambridgeenglish.org/images/245852-yle-flyers-word-list-picture-book.pdf). Dùng ảnh tự tạo hoặc ảnh có giấy phép phù hợp và lưu nguồn ảnh.
- **Nguồn bộ 2** — [B1 Preliminary Vocabulary List](https://www.cambridgeenglish.org/Images/506887-b1-preliminary-vocabulary-list.pdf).

## Từ loại (`young-pos.json`)
- [young-pos.json](young-pos.json): `từ → [mã từ loại Cambridge]` (n, v, adj, adv, prep, pron, det, conj, excl, int, poss, dis), phủ đủ `1.190` từ Starters/Movers/Flyers, một từ có thể nhiều từ loại (`154` từ). Tạo bằng `python3 learning/pos_tool.py young.pdf` (Poppler); `import_pdf.py` nạp lại thành trường `pos` của `cambridge.json`, tách khỏi `part_of_speech` (chỉ 4 giá trị cho từ có hình).
- Server trả thêm `pos` (nhãn tiếng Việt) trong bài học và `review_pos` trong kết quả; Android hiện tại bỏ qua. Giao diện Android chưa làm, nghiệm thu chờ OTA.
- Nghĩa trong `young-vi.json` đã rà theo từ loại: từ nhiều nghĩa ghi các nghĩa phổ biến, cách nhau bằng `;` (ví dụ `bat`: con dơi; cây gậy). Đã sửa `229` mục; chưa đối chiếu với từ điển ngoài, cần người dùng soát tiếp khi phát hiện sai.
- [young-sense.json](young-sense.json): nghĩa tách theo từ loại cho `130` từ nhiều từ loại (ví dụ `watch`: n. đồng hồ đeo tay; v. xem, theo dõi). Đây là nguồn chính; `pos_tool.py` (không tham số) gộp thành nghĩa phẳng có nhãn trong `young-vi.json` (app cũ vẫn đọc được) và thêm trường `senses` vào `cambridge.json`.

### Phiên âm trên Android

Phiên âm tiếng Anh Mỹ có sẵn ngoại tuyến trong `android/app/src/main/res/raw/study_pronunciation.tsv`. Bảng dùng dữ liệu CMUdict chuyển sang IPA và bổ sung các mục từ còn thiếu của kho hiện tại. Giấy phép nằm cùng bảng. Từ mới có thể phát qua giọng tiếng Anh Mỹ của Android; thêm dòng phiên âm tương ứng khi cập nhật kho từ.
