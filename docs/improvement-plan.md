# RTL-UNIFIED-UI-FINALIZATION-01

Phạm vi gốc được giữ để tra cứu. Tiến độ hiện tại, thay đổi đã duyệt và việc còn lại nằm trong [bàn giao RC4](implementation-handoff.md) và [VERIFICATION.md](../VERIFICATION.md).

**APPROVED / DESIGN FREEZE — 17/12/2026.** Baseline kiểm toán tĩnh có chọn lọc: `d7cc5b73497cd0aeecb9a2b0bfb5be793a9f6ab4`. Đây là nguồn chuẩn phạm vi triển khai, không phải chứng nhận đã hoàn thành hoặc đã kiểm thử.

## Phạm vi bắt buộc
| Mã | Công việc | Nguồn chuẩn |
|---|---|---|
| UI-01 | Ba theme, sáu bảng token, lưu lựa chọn cục bộ | [Unified UI](unified-ui.md) |
| UI-02 | Android và Learning | [Android UI](android-ui.md) |
| UI-03 | Windows WinForms, tận dụng Theme hiện có | [Unified UI](unified-ui.md) |
| UI-04 | Dashboard năm mục, giữ API hiện có | [Unified UI](unified-ui.md) |
| EDU-01 | Tích lũy và sử dụng thưởng trên TX3/Android | [Learning](../learning/README.md), [Android UI](android-ui.md) |
| EDU-02 | Nghĩa và ảnh có giấy phép còn thiếu, cập nhật dữ liệu độc lập | [Learning](../learning/README.md) |
| EDU-03 | Hồ sơ và migration | [Quyết định](learning-control-decisions.md) |
| EDU-04 | Học thích ứng, tiến độ chung xuyên bộ | [Quyết định](learning-control-decisions.md) |
| EDU-05 | Thống kê cá nhân | [Quyết định](learning-control-decisions.md) |
| EDU-06 | JSON/CSV/TSV và nhập JSON RTL | [Quyết định](learning-control-decisions.md) |
| QA-01 | Kiểm thử hồi quy, đo tài nguyên, sửa lỗi có bằng chứng | [AGENTS](../AGENTS.md) |

## Bằng chứng kiểm toán
- TimerState.kt có deadline, pause, prepare/start/lock/expire và TimerRules.accepts kiểm tra ID/thời hạn; Windows có TimerState.g.cs và sync-core.py. Giữ nguyên lõi.
- TimerUi.kt có token màu và helper UI; GateForm.cs có màu cố định và tham chiếu Theme; server/web/style.css có CSS variables và light-dark. Mở rộng cơ chế hiện có, không đổi framework.
- server/devices.py:515–565 hiện cấp thưởng trực tiếp qua controller.issue(reward); ParentActivity.kt:272–296 chờ lượt cấp; test_learning.py:110–151 kiểm tra nghiệp vụ cũ. Cần thay bằng số dư lưu bền vững, tiêu thụ số phút đã chọn khi Bắt đầu, chống trùng cả submit và consume, giữ ưu tiên phụ huynh, hạn mức 30 phút/ngày UTC+7 và tương thích client cũ. Không thiết kế lại API; chỉ mở rộng tối thiểu cần thiết cho thưởng.
- server/server-update.py có xác minh chữ ký và SHA-256. Không viết lại OTA.
- Kiểm toán chọn lọc chưa chứng minh toàn bộ mã nguồn an toàn hoặc ổn định; chưa chạy test mới, chưa đo thiết bị thật.

## Đóng băng
Timer core, lock service, offline countdown, discovery, Task Scheduler, OTA, Google Sheets, xác thực, kiến trúc server ngoài các thay đổi Learning đã duyệt. Chỉ thay đổi tối thiểu nếu EDU-01/03/04/05/06 bắt buộc hoặc có lỗi tái hiện/bằng chứng rõ. Không thêm Learning Windows, gói chẩn đoán mới, framework, API version mới hoặc tái cấu trúc diện rộng. Không dọn mã ngoài phạm vi.

## Triển khai và nghiệm thu
Chia UI Android, Windows, Web, EDU-01, EDU-02 và QA thành nhóm kiểm thử độc lập; thống nhất token trước. Kiểm tra baseline local trước sửa, chạy lại test liên quan và tích hợp sau sửa; kiểm tra sáu biến thể, mất mạng, khởi động lại, sleep, lệnh phụ huynh, thưởng trùng, qua nửa đêm, Learning tắt. Đo RAM/CPU/dung lượng trước-sau cùng điều kiện; chỉ tối ưu khi có bất thường. Ghi kết quả thực tế vào VERIFICATION.md, phân biệt mô phỏng và thiết bị thật. Không chạy GitHub Actions, phát hành hoặc OTA nếu chưa được yêu cầu.

## Nguồn tài liệu
Tài liệu này quyết định phạm vi; unified-ui.md quyết định chuẩn chung; android-ui.md quyết định chi tiết Android; learning-control-decisions.md quyết định nghiệp vụ đích; learning/README.md mô tả dữ liệu Learning và phân biệt hiện trạng với đích. README hướng dẫn bản đang sử dụng; mockup HTML là lịch sử, không dùng làm chuẩn. Không sửa kết quả kiểm thử lịch sử để phản ánh thiết kế chưa triển khai.


## Bổ sung quyết định 17/12/2026
Áp dụng `docs/learning-control-decisions.md` và `docs/ui-copy.md` làm chuẩn ưu tiên cho Learning, ví thưởng, hồ sơ, stepper và câu chữ. EDU-03/04/05/06 bổ sung phạm vi; EDU-02 thực hiện độc lập (B1 nghĩa/POS, ảnh phiên sau). Không coi tài liệu là kết quả triển khai.

## Design Freeze cuối cùng — 17/12/2026
R05–R10, L01–L12 và nhãn EDU-06 đã được duyệt. Thực hiện theo learning-control-decisions.md và ui-copy.md; không mở rộng phạm vi. Chưa nghiệm thu runtime.
