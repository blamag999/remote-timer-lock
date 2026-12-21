# Bàn giao triển khai Remote Timer Lock

## Trạng thái phiên gần nhất

- **Mốc làm việc:** nhánh `rc`, hoàn thiện UI/UX Android 2.3.100 (`versionCode=24`) sau rà ảnh chụp thật trên nền tích hợp ảnh Starters–Flyers v1 (`577` ảnh trong [kho Cambridge](../learning/cambridge.json)).
- **Đã làm và quyết định:** triển khai đủ các cải tiến P0/P1/P2 và bổ sung đã duyệt (`TimerUi.kt`, `ParentActivity.kt`, `LockService.kt`, `AndroidSettingsUi.kt`, đồng bộ `docs/android-design-standard.md`), giữ nguyên nút kính 3D ở màn khóa/phụ huynh và nút 2D ở Cài đặt/Học; giữ nguyên tích hợp 577 ảnh Starters–Flyers v1, không đổi API, chấm điểm, thưởng hay metadata phiên bản.
- **Kiểm chứng:** `:app:assembleDebug`, `sync-core.py --check`, `git diff --check` đạt; đã chụp lại ảnh runtime `PixelCopy` thật trên Android 9 (`360×720 dp`) cho Sáng 100% và chữ 150%. Chưa chụp được overlay `LockService`, Chế độ Tối thực tế, tablet, TalkBack hay TX3 thật. Xem [VERIFICATION.md](../VERIFICATION.md).
- **Việc tiếp theo và trở ngại:** kiểm overlay `LockService`, Chế độ Tối, kho ảnh Starters–Flyers v1 trên TX3 nguồn `rc` và Android tương ứng trước khi phát hành. Chưa đổi nguồn trên TX3 đang chạy, không chạy Actions/OTA.

### Mốc trước: sửa căn nút Cài đặt và A/B/C

- **Mốc làm việc:** chỉnh căn nút Cài đặt và vùng chạm A/B/C trên `rc` sau đợt ảnh Android 9 (`4279692`); giữ luồng bảy dạng câu hỏi.
- **Đã làm và quyết định:** căn giữa nút chữ trên hai tab Cài đặt; tăng A/B/C lên 56 dp và khe 12 dp khi đủ chỗ. Giữ bảy dạng/10 câu; giữ lịch sử và lượt dở. TX3 chỉ cấp dạng gõ cả từ cho Android hỗ trợ. Ô nhập tách khỏi đề 16 dp, viền nhẹ, Enter giữ thao tác Xác nhận. Không đổi kho từ, giới hạn lặp, thưởng hoặc khóa.
- **Kiểm chứng:** xem [VERIFICATION.md](../VERIFICATION.md). Đã cài APK thử và chụp 9 màn bằng PixelCopy trên Android 9; ba đề Điền chữ đúng bố cục, Xác nhận đổi trạng thái đúng.
- **Việc tiếp theo và trở ngại:** chờ duyệt các đề xuất cho Xếp chữ, Kết quả và Cho phép sử dụng; chưa kiểm overlay và TX3 thật. Nếu phát hành, cần mã mới cho cả Server và Android, cập nhật Server trước. Không quay lui Server khi còn lượt dùng đề mới đang dở. Chưa chạy Actions hoặc OTA.

## Bắt đầu phiên mới

1. Chạy `git status -sb`, `git fetch origin refs/heads/rc:refs/remotes/origin/rc` và `git log -1 --oneline origin/rc`. Đối chiếu nhánh đang làm, HEAD từ xa và thay đổi chưa commit trước khi tiếp tục.
2. Chỉ mở tài liệu liên quan trong bản đồ của [AGENTS.md](../AGENTS.md). Dùng [VERIFICATION.md](../VERIFICATION.md) để kế thừa kết quả còn đúng mốc; không dùng kết quả build thay cho nghiệm thu thiết bị.
3. Cuối phiên cập nhật đúng bốn dòng ở trên, lưu và xác minh commit trên nhánh đang làm.

## Bối cảnh lịch sử · 17/12/2026

**Trạng thái ở mốc cũ: HOLD** · Nhánh `task/RTL-UNIFIED-UI-FINALIZATION-01`. Mốc đầu `d957dac`, đối chiếu main `b83e051`. Đã lấy tài liệu đã duyệt và logic POS, nhóm ảnh dễ nhầm từ main. Giữ riêng EDU-02. Không đổi dữ liệu trong learning/. Quyết định mới trong learning-control-decisions.md ưu tiên hơn hướng dẫn cũ.

## Checklist bàn giao

| Mục | Đã triển khai | Còn phải xác minh |
|---|---|---|
| EDU-03 | Hồ sơ, gán nhiều máy khi khóa, một lượt đang làm, hủy khi chuyển máy, lưu nháp, chấm một lần | Sao lưu và đối chiếu trên bản sao dữ liệu TX3 thực |
| EDU-01 | +5 khi đạt 8/10, trần 30, ví theo hồ sơ, trừ từng phần khi Bắt đầu, chống lặp bằng request ID và command ID | ACK mất trên Wi-Fi thật, chồng lệnh từ phụ huynh, máy ngủ và mất điện |
| EDU-04 | 10 từ, 6 dạng, chọn nghĩa dự phòng, chấm từng từ ghép, SRS 0–5, phản hồi và Android TTS | Kiểm tra hình, nghĩa và phát âm thực tế. Chưa có lịch riêng từng nghĩa của từ đa nghĩa |
| EDU-05 | Thống kê hợp theo từ, giao theo bộ và cấp độ, tách số đã kiếm và số dư | Đối chiếu lịch sử thực qua đổi bộ |
| EDU-06 | JSON có phiên bản, CSV, TSV, xem trước, hợp nhất event_id, bản sao trước khi nhập | Thử phục hồi toàn bộ trên TX3, kiểm tra hồ sơ dài hạn vượt giới hạn nhập |
| UI-01 | Sáu bảng màu, lưu cục bộ, kiểm tra cặp màu tự động | Kiểm toán đầy đủ WCAG AA, focus và phóng to |
| UI-02 | Khóa, sẵn sàng, đồng hồ, stepper, bốn nhóm cài đặt, học và kết quả | Điện thoại và tablet, xoay, font lớn, TalkBack, phục hồi mạng và overlay |
| UI-03 | WinForms .NET 8, chủ đề, chế độ hệ thống, đồng hồ, câu chữ | DPI 100–200%, nhiều màn hình, bàn phím và sleep/resume |
| UI-04 | Năm tab, gán máy, quản lý hồ sơ, tiến độ, ví, nhập/xuất và điều khiển | Rà soát toàn bộ câu chữ và trợ năng, kiểm tra trên TX3 |
| QA-01 | Xem VERIFICATION.md | Chưa nghiệm thu thiết bị thật |

## Dữ liệu và vận hành

- Trong Học tập, thêm hồ sơ. Trong Thiết bị, chọn máy Android đang khóa có báo cáo gần đây, chọn hồ sơ rồi Gán thiết bị. Bật Học từ vựng và chọn bộ từ. Đổi bộ áp dụng cho các máy cùng hồ sơ.
- Nhập dữ liệu trong Thiết bị dùng tiến độ cũ của máy đã gán, cần xác nhận. Giữ nguyên progress và b1_progress cũ. Ưu tiên lần ghi nhận gần nhất, cùng ngày giữ lịch sớm hơn. Dữ liệu cũ thiếu sự kiện không được tạo lịch sử giả. Thưởng đã cấp trước đây không chuyển thành số dư mới.
- Trong Học tập, chọn đúng hồ sơ đích trước khi nhập JSON. Xem số từ thay đổi rồi xác nhận. Phải dùng cổng quản trị có xác thực hiện hành. API thiết bị không nhận thao tác quản trị. Nhập tối đa 8 MiB cho toàn yêu cầu và 40.000 sự kiện. Cần danh mục chứa các từ đã xuất. TSV chỉ gồm từ và nghĩa. Không có APKG/FSRS.
- learners.json chứa hồ sơ, vòng đời lượt và lịch sử. draft-<id>.json chứa câu trả lời chưa chấm, chỉ dùng nếu ID lượt còn khớp. Khoản trừ nằm trong learning.debits của tệp trạng thái máy cùng lệnh cấp giờ. Ví tính từ tổng kiếm và các khoản trừ trong ngày UTC+7. Không phục hồi tệp máy đơn lẻ vì có thể làm sai số dư hoặc ACK.
- Trước migration thật, dừng ghi và sao lưu nhất quán cả thư mục trạng thái vào nơi riêng có bảo vệ. learners.bak chỉ giữ bản hồ sơ trước lần nhập gần nhất. Nếu lỗi, ngừng dịch vụ và giữ nguyên bản lỗi để đối chiếu. Chỉ khôi phục learners.bak riêng khi không phát sinh giao dịch sau mốc sao lưu. Nếu có, phải đối chiếu cả lịch sử lệnh, khoản trừ và ACK trước khi phục hồi. Thử trên thư mục tách biệt trước, kiểm tra hồ sơ, lịch ôn, ví, lệnh chờ và số thứ tự từng máy.
- Client cũ vẫn có đường start/submit cũ nhưng không có nút dùng ví mới. Cần nghiệm thu phối hợp phiên bản trước khi triển khai. Không thay Timer Core, discovery, Task Scheduler, Google Sheets hoặc OTA. Không chạy Actions, phát hành, merge hay OTA.

## Commit triển khai

- f25ce39 Sync approved UI references and Android learning handoff without touching EDU-02
- 2e60816 Integrate upstream POS labels and illustration disambiguation for EDU-04
- 84c6ac1 EDU-03/01 persist learner assignments, round lifecycle and atomic device debits
- 30122bf EDU-04/05 stratify assessments, schedule weak and due words and record skill evidence
- 4b59864 EDU-06 export study records and merge validated event history with atomic backup
- 56d8ae3 UI-04 connect learner management, progress and portability to dashboard and bound grants
- 04339f1 UI-03 persist six WinForms palettes and repaint open forms in place
- 3942f71 UI-01/02 share Android palette tokens and group settings without resetting countdown
- 618bddf QA cover wallet races, ACK recovery, profile migration, transfer rollback and grant bounds
- d0f8d5a UI-02 use accessible grant and reward steppers, wallet transactions, repeat study and TTS
- bc3d5f2 EDU-04 bind immutable answers to each round, score matches per word and restore drafts
- bfc0d57 EDU-03/05/06 retain legacy schedules in JSON, cache catalog membership and test failures
- 7f325fa UI-03 refresh system colors on activation and align timer and settings copy
- 6d49fe7 UI-02 render image choices in two columns, bound cache and cancel incomplete rounds
- a6370a7 UI-04 align study selectors, mobile controls and approved dashboard labels
- da861ab UI-01/02 share reward stepper on lock and results, strengthen small text contrast
- b1361ae EDU-04 persist small round drafts separately and keep Windows outside study flows
- 5683f3e QA verify six palettes, cancellation, expiry, Unicode and distinct reinforcement tasks
- ffa163e UI-04 guard learner selection during refresh and hide study controls for Windows
- 3533e10 UI-02 restore progress marks and retry pending answers after successful polls

