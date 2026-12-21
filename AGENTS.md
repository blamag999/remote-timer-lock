# Quy tắc làm việc

## Hai quy tắc bắt buộc cho mọi phiên

1. **Bàn giao sau mỗi phiên.** Đầu phiên đọc mục “Trạng thái phiên gần nhất” trong [bàn giao](docs/implementation-handoff.md), đối chiếu nhánh, HEAD và thay đổi chưa commit bằng Git. Trước khi kết thúc, kể cả khi bị chặn, cập nhật mục này theo bốn dòng có sẵn. Giữ việc còn dở, quyết định và giới hạn phê duyệt. Nếu không có thay đổi chức năng, ghi rõ. Cập nhật [kết quả kiểm chứng](VERIFICATION.md) khi có kết quả mới. Commit và push bàn giao lên nhánh đang làm, xác minh SHA từ xa. Nếu chưa lưu được, nêu rõ phần còn ở local và cách tiếp tục trong trả lời cuối.
2. **Tối ưu token trong suốt phiên.** Tìm đúng vị trí rồi chỉ đọc phần liên quan. Tận dụng kết quả đã xác minh còn hiệu lực, giới hạn đầu ra lệnh, chỉ trích lỗi cần xử lý. Trả lời ngắn gọn, dẫn liên kết thay vì chép lại tài liệu hoặc log. Không bỏ qua kiểm thử cần thiết, yêu cầu an toàn hay bước bàn giao để tiết kiệm token.

## Trao đổi và duyệt phương án
- Khi người dùng yêu cầu rà soát, trao đổi hoặc đề xuất để duyệt, chỉ phân tích hiện trạng, mô phỏng khi cần và trình bày phương án cùng đánh đổi. Chờ người dùng duyệt trước khi sửa mã, dữ liệu, nghiệp vụ hoặc giao diện của phần đang bàn.
- Phạm vi đã được duyệt trước đó có thể tiếp tục độc lập trong khi một đề xuất khác đang chờ duyệt.

## Kiểm thử & phát hành
- Chạy test trực tiếp trên máy làm việc (kể cả Codex Cloud); cấm chạy test qua GitHub Actions.
- GitHub Actions (`.github/workflows/`) chỉ chạy thủ công (`workflow_dispatch`) để build/đóng gói/phát hành khi người dùng cho phép rõ ràng từng thao tác. Quyền chạy test ≠ quyền build APK/gói bàn giao.
- Tên gói phát hành: `timer-lock-android-vX.Y.Z.apk`, `timer-lock-dashboard-vX.Y.Z.tar.gz`, `timer-lock-windows-vX.Y.Z.exe`.

## Hiệu năng & tài nguyên
- Giữ Android/Windows nhẹ khi chạy nền: ưu tiên sự kiện có sẵn, hẹn đúng thời điểm, chỉ cập nhật đồng hồ mỗi giây khi đang hiển thị, gộp dữ liệu vào nhịp liên lạc sẵn có.
- Giới hạn tác vụ mạng đồng thời, đặt timeout, giãn retry khi lỗi liên tiếp; giải phóng timer/callback/luồng/kết nối/lớp phủ khi kết thúc vòng đời.
- Kiểm tra lúc ngủ, tắt màn hình, mất mạng; ghi rõ phần đã đo thật vs mô phỏng/đọc mã.

## Tài liệu & bảo mật
- Không đưa cấu hình thật (IP LAN, URL, tên máy, token, mật khẩu, khóa) vào repo/mockup/test; dùng placeholder (`IP_LAN_CUA_BAN`, `URL_API_CUA_BAN`).
- Viết ngắn gọn, không lặp lại. `README.md` cho cài đặt/sử dụng, `VERIFICATION.md` cho kết quả test mới nhất & giới hạn (chỉ ghi việc đã chạy thật). Commit và push thay đổi + ghi chú bàn giao lên GitHub.

## Chuẩn câu chữ UI bắt buộc (Android, Learning, Windows, Server Web)
- Ngắn, rõ, chuyên nghiệp; ưu tiên nhãn 1–3 từ, câu trạng thái một dòng. Không lặp tiêu đề, trạng thái, đơn vị hoặc hướng dẫn đã thể hiện bằng bố cục.
- Dùng thuật ngữ nhất quán: Sẵn sàng, Đã khóa, Còn lại, Bắt đầu, Học tiếp, Bỏ qua, Hôm nay. Nút dùng động từ trực tiếp; không thêm lời dẫn, khẩu hiệu hoặc văn phong quảng cáo.
- Ưu tiên điều khiển gọn: bộ tăng/giảm thời gian thưởng bước 5 phút thay cho nhiều nút chọn nhanh; không thêm nút Dùng tất cả khi mặc định đã chọn toàn bộ số dư.
- Không rút gọn làm mất nghĩa, cảnh báo bảo mật, thông tin lỗi hoặc khả năng truy cập. Biểu tượng +/- cần nhãn trợ năng rõ ràng; không dựa riêng vào màu sắc.
- Rà soát toàn bộ text UI thay đổi trước bàn giao; loại bỏ nội dung dư thừa, kiểm tra xuống dòng trên màn hình nhỏ. Khi đổi câu chữ đã duyệt, đồng bộ tài liệu thiết kế liên quan.

- CTA độc lập Android phải căn giữa, chừa lề hai bên và có chiều rộng giới hạn. Các nút cùng nhóm có cùng kích thước; không ép khung nội dung nhiều dòng bằng chiều cao nút. Hàng Cài đặt không dùng giới hạn bề rộng CTA.
- Nút ở màn chính Android dùng nền kính bán trong suốt và màu theo vai trò. Trong Học và Cài đặt dùng nút phẳng theo chuẩn thiết kế Android; nội dung Chọn nghĩa nằm ngoài nút A/B/C. Dùng biểu tượng vector trong bảng chuẩn cho chức năng đã có. Giữ nhãn trợ năng và dấu hiệu chọn hoặc tiêu điểm bên cạnh màu.

## Tối ưu token
- Tìm vị trí bằng `rg`/tìm kiếm trước khi mở tệp; chỉ đọc đúng khoảng dòng cần sửa, không đọc toàn bộ tệp lớn (>200 dòng) hoặc `README.md` khi bản đồ và lệnh dưới đây đã đủ.
- Không đọc `docs/*-mockup.html` hoặc `docs/verification-archive.md` trừ khi được yêu cầu sửa mockup/tra cứu lịch sử; luôn giữ chúng trong `.ignore`, `.cursorignore`, `.claudeignore`.
- Chỉ giữ kết quả kiểm thử phiên bản mới nhất trong `VERIFICATION.md`; chuyển bản cũ sang `docs/verification-archive.md` khi sang chu kỳ phát hành mới.
- Viết ngắn gọn; khi thêm/đổi vị trí tệp chính, cập nhật lại mục **Bản đồ mã nguồn**.

## Hồ sơ quyết định bắt buộc
- Đọc `docs/learning-control-decisions.md` và `docs/ui-copy.md` trước mọi thay đổi Learning/UI. Quyết định mới tại đây ưu tiên hơn nội dung cũ mâu thuẫn. Không tự thêm/đổi text; xin duyệt trước. Các mục chưa xác nhận riêng phải xin duyệt trước triển khai. EDU-06 bắt buộc: schema học tập có phiên bản, lịch sử sự kiện, xuất JSON/CSV/TSV và nhập JSON an toàn; không nhập/xuất bí mật hoặc ví. Không tự đổi thuật toán, schema, API hay phạm vi đã chốt; migration và test hồi quy trước mọi thay đổi.

## Bản đồ mã nguồn (tránh dò file)

- Ảnh/câu Starters–Flyers v1: `learning/young-art-v1.json`, tạo lại `learning/cambridge.json` bằng `learning/content_review.py`; kiểm bằng `server/test_young_art.py`. Không dùng ảnh kèm câu làm ảnh nhận diện. Xem cấu hình RC ở `learning/README.md`.
- Phạm vi cải tiến đã chốt: `docs/improvement-plan.md`. Đọc trước khi triển khai; không mở rộng phạm vi hoặc sửa lõi đang hoạt động nếu không có bằng chứng lỗi hay yêu cầu thưởng bắt buộc.
- Trước khi sửa UI Android, Windows hoặc Server Web, đọc `docs/unified-ui.md` để đồng nhất Design System. Android tiếp tục tuân theo chuẩn chi tiết đã duyệt; phần Windows/Web và Design System chung đã được duyệt, dùng làm baseline triển khai.
- **Trước mọi sửa đổi Android UI (kể cả bản xem):** đọc [chuẩn Android](docs/android-design-standard.md) và xác định màn/luồng tác động. Đây là nguồn hiện hành duy nhất cho bố cục, tương tác, vật liệu và checklist. [android-ui.md](docs/android-ui.md) chỉ là chỉ mục; V6 và bảng nút/icon là tham chiếu giữ nguyên, không ghi đè các quyết định mới. Hồ sơ Learning giữ nghiệp vụ; UI Copy giữ câu chữ.
- Khi có quyết định UI mới được người dùng duyệt, cập nhật đúng mục trong chuẩn Android và ghi mốc bàn giao cùng thay đổi. Trước khi bàn giao, đối chiếu từng mục checklist liên quan, ghi rõ kiểm thử đã chạy/chưa chạy. Không tự thay đổi mẫu duyệt, nghiệp vụ, hoặc phát hành.
- Trước khi sửa Learning, đọc `learning/README.md` để nắm định hướng và phần còn thiếu. Tài liệu bàn giao phiên làm tiếp Android Learning: `docs/learning-android-handoff.md`. `learning/import_pdf.py` tạo `learning/cambridge.json` từ hai PDF Cambridge và tự giữ ánh xạ từ `learning/illustrations.json`; `learning/young-pos.json` + `learning/young-sense.json` + `learning/pos_tool.py` (từ loại Cambridge), `learning/art_tool.py`, `learning/word_groups.json`, `learning/ATTRIBUTIONS.md` phục vụ rà soát và ghi công hình minh họa trong `learning/art/`.
- `google/`: `Code.gs` (Web App nhận báo cáo), `test.cjs` (mô phỏng).
- `server/`: `server.py` (HTTP), `controller.py` (lượt/thống kê), `devices.py` (thiết bị, hồ sơ, ví và dữ liệu học), `test_profiles.py`, `test_palette.py`, `updates.py` & `server-update.py` (OTA), `web/` (`index.html`, `app.js`, `style.css`), `test_server.py`, `test_updates.py`.
- `android/app/src/main/java/.../remotetimerlock/`: `ParentActivity.kt`, `TimerUi.kt`, `Today.kt`, `LockService.kt`, `WakeRecovery.kt`, `Protocol.kt`, `Discovery.kt`, `TimerState.kt`, `PollPacing.kt`, `UsageOutbox.kt`, `Diagnostics.kt`, `ApkUpdate.kt`, `Endpoint.kt`; test: `android/app/src/testStandalone/`.
- `windows/` (Windows Lite, .NET Desktop Runtime 8 x64 cài riêng): `Start-Timer-Lock.cmd`, `SupportFiles.cs`, `check-runtime.ps1`, `TimerApplication.cs`, `DeviceClient.cs`, `SetupForm.cs`, `Discovery.cs`, `GateForm.cs`, `SessionForm.cs`, `UpdateForm.cs`, `WindowsUpdate.cs`, `WindowsScreen.cs`, `update-client.ps1`.
- `scripts/sync-core.py` sinh `windows/TimerState.g.cs` từ `TimerState.kt`. Sau khi sửa lõi, chạy bộ sinh rồi kiểm tra với `--check`.
- `scripts/`: `downloads.py` cập nhật bảng tải README sau khi phát hành, `create-release-keys.sh`, `setup-release-secrets.sh`, `prepare-release.sh`.

## Lệnh kiểm thử nhanh
- Server: `python3 -m unittest discover -s server -v`
- Android: `gradle -p android :app:assembleDebug` (hoặc `android/build-offline.ps1` trên Windows)
- Windows: `dotnet build windows/TimerLock.Windows.csproj`

## Design Freeze cuối cùng
R05–R10, L01–L12 và nhãn EDU-06 đã duyệt; không hỏi lại các quyết định đã chốt. Chỉ xin duyệt thay đổi mới ngoài hợp đồng. Không tự merge/release/OTA/Actions.


## Mandatory Web UI standard
Read and follow `docs/web-ui-standard.md` before any Web UI change. Owner-approved Preview V5 is the visual baseline; its approval does not authorize release. The standard takes precedence over older Web layout guidance.

## RC & versioning
- Baseline tính năng mới là `rc`, không lấy `main` thay thế. RC1 lịch sử Server/Android 2.3.90 đã phát hành, không sửa tag/release.
- RC dùng nhánh phiên bản 2.3 với số patch = 90 + số RC (RC2 là 2.3.92, RC10 là 2.3.100). Giữ 2.4.0 cho bản chính thức sau nghiệm thu. Server và Android tăng phiên bản độc lập; versionName/versionCode Android phải khớp giữa Gradle và manifest, versionCode tăng đơn điệu.
- Workflow RC tự đọc/kiểm tra phiên bản nguồn qua `scripts/rc-version.sh`, suy ra tag, tên gói, số RC. Kiểm tra tag/release đã tồn tại của riêng thành phần được chọn trước khi build. Không ghi cứng phiên bản trong workflow. Chỉ dispatch khi người dùng duyệt sau kiểm thử local; không đổi Latest, không merge/stable/Windows. OTA hiện hành chỉ nhận release immutable không phải prerelease, vì vậy RC dùng cùng cách phát hành RC1 (Latest=false); chỉ kiểm tra cập nhật thủ công trên máy thử.

## Approved UI baselines — mandatory visual acceptance

- Server: `docs/ui-baseline/RTL-server-preview-v5.html`.
- Android: `docs/ui-baseline/RTL-android-preview-v6.html`.
- Preserve these approved HTML files; replace only with explicit user approval. Do not derive the reference from the implementation or substitute an older preview.
- Follow `docs/ui-copy.md` for approved terminology. For Android, the owner waived screenshot-based visual QA for future releases. Use the approved design references for implementation and run relevant build and behavior checks. Capture Android screenshots only when requested. For Server releases, compare running browser screenshots against the approved HTML at matching viewport, theme and state. Archive Server screenshots and findings, or report `BLOCKED_VISUAL_QA` if capture is unavailable.
