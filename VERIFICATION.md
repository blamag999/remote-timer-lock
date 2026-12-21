# Android RC6 · 2.3.96

Bản RC6 Android tiếp nối RC5 (`ab2f2f5`) với nền nút kính 3D trong suốt, nhóm nút giới hạn chiều ngang và biểu tượng đã duyệt. Cổng OTA Android và mã ứng dụng giữ như RC5. Version code là 20. Thay đổi Server chỉ là metadata phiên bản dùng chung cho workflow.

- `scripts/rc-version.sh`, `:app:assembleDebug` và `git diff --check` đạt. AAPT xác nhận phiên bản 2.3.96, version code 20.
- Android 14 ở 320 dp cài và mở được APK debug. Kiểm tra bằng cây giao diện: Sáng và Tối cùng chiều rộng và chiều cao, nhóm nằm giữa. Nút Quay lại rộng 230 dp, căn giữa.
- Bộ 21 vector theo bảng duyệt được liên kết trong mã nguồn, cùng bốn hình vị trí đồng hồ V6.
- Không kiểm thử bằng ảnh theo yêu cầu chủ dự án. Chưa đo tọa độ bố cục máy tính bảng của RC6 vì phiên máy ảo kết thúc trong lần kiểm tra.

## Nhánh hoàn thiện kính sau RC6

- `:app:compileDebugKotlin`, kiểm thử bảng màu dùng chung, `scripts/sync-core.py --check` và `git diff --check` đạt.
- Đối chiếu mã nguồn xác nhận giữ nguyên bộ vector đã duyệt, mã ứng dụng và cấu hình phiên bản. Chưa kiểm tra hiệu ứng trực tiếp trên thiết bị. Không chạy kiểm thử ảnh và chưa phát hành OTA.

## Android RC7 · 2.3.97

- Bản OTA Android lấy thay đổi kính, nền, thẻ và hộp thoại từ `acb65a8`. Giữ mã ứng dụng và kênh OTA RC6. Version code tăng lên 21. Server chỉ đổi metadata phiên bản để workflow xác minh.
- `scripts/rc-version.sh`, `:app:assembleDebug`, `scripts/sync-core.py --check` và kiểm thử bảng màu đạt. AAPT xác nhận Android 2.3.97, version code 21.
- Không chạy kiểm thử ảnh theo yêu cầu. Kiểm tra hiệu ứng trên điện thoại và máy tính bảng được dành cho đợt thử OTA. PIN và Remote Server nằm ngoài bản này.

## TX3 sau Android RC7 · Giới hạn lặp từ

- 48 bài kiểm thử Server ngoài nhóm OTA đạt. Bài hồi quy kiểm tra trần hai lần, bài xen giữa, hai thiết bị cùng hồ sơ, khôi phục draft sau khởi động lại, phát lại yêu cầu, đổi ngày UTC+7 và dữ liệu hồ sơ cũ. Bài kiểm thử thưởng vẫn đạt ngưỡng 8/10, thưởng 5 phút và trần 30 phút/ngày.
- `node --check server/web/app.js` và `git diff --check` đạt. Chưa triển khai trên TX3 thật hoặc phát hành OTA.

## Server RC8 · 2.3.98 (chưa phát hành)

- Tích hợp `server-daily-study` (`6cb4747`) vào `rc`: giới hạn lặp từ và báo cáo học theo ngày. Remote Server online và luồng đổi PIN trực tiếp chưa được đưa vào đợt này.
- Kiểm tra local trên Linux: 52/52 bài Server (gồm OTA), `node --check server/web/app.js`, `git diff --check` và `scripts/rc-version.sh` đạt. Metadata Android đồng bộ theo workflow; không build Android.
- Bước tiếp theo sau duyệt phát hành: chạy `01 - TEST` trên `rc`, `component=server`. Chưa chạy workflow và chưa nghiệm thu trên TX3 thật.

## Server RC9 · 2.3.99

- Tách cột nội dung khỏi menu, thu khoảng trống tab Học tập; Glass nhẹ trên nút, bộ chọn và hộp thoại. Không đổi API, học tập hay dữ liệu.
- Linux: 52/52 bài Server, `node --check server/web/app.js`, `git diff --check` và `scripts/rc-version.sh` đạt. Không build Android.
- Chromium qua HTTPS cục bộ với trạng thái thử: 5 tab ở 320/768/1200 CSS px không tràn toàn trang; khoảng cách trên Học tập 14 px. Đối chiếu cấu trúc 1200 px sáng: [V5 đã duyệt](docs/qa/server-rc9/approved-v5-learning-1200.png) và [Server RC9 chạy cục bộ](docs/qa/server-rc9/rc9-server-v5-learning-1200.png).
- Chưa nghiệm thu TX3 thực. Chỉ phát hành Server; trạng thái gói xem GitHub Releases.

## Android · Thử lớp kính nút Bắt đầu theo ảnh duyệt

- Đối chiếu tài nguyên 9-patch đã đóng gói trong APK với vùng ảnh duyệt 744 × 144 px, nền kiểm tra #F7F8FA: sai khác trung bình 0,091/255 trên 55.100 pixel mặt kính; loại chữ/icon gốc và vùng bán trong suốt. Đây là phép đo lớp kính, không phải so khớp toàn bộ nút.
- `android/tools/ready-glass-reference.py --check`, SDK 34 build, chữ ký thử, TimerState/Endpoint, PollPacing/WakeRecovery, Spelling, `scripts/sync-core.py --check` và `git diff --check` đạt.
- APK xem thử dùng package `io.github.blamag999.remotetimerlock.glasspreview2`, một Activity, không quyền, cài song song. Chưa nghiệm thu màn khóa thật, chế độ tối dùng nền cũ. Không đổi Server/release/OTA.
- Chưa có ảnh chụp runtime đạt điều kiện từ emulator API 28 chạy phần mềm; không dùng ảnh đối chiếu tài nguyên thay cho ảnh runtime. Cần đối chiếu cả hai trạng thái Sẵn sàng sau khi duyệt vật liệu.

## Android · Tinh chỉnh mặt kính trong

- Tài nguyên 9-patch: alpha trung bình ở vùng giữa giảm từ 94% xuống 43%; pixel ở mép ngoài, vệt sáng phía trên và gờ/bóng đáy giữ nguyên. Tái tạo asset byte-pixel khớp kiểm tra `--check`; `sync-core.py --check` và `git diff --check` đạt.
- So tài nguyên trên nền trắng và xanh nhạt. Ước tính tương phản chữ tối thiểu 5,28:1 trên nền thử, khoảng 4,88:1 khi giả lập trạng thái nhấn trên nền xanh. Đây là phép đo composite, không phải ảnh overlay chạy.
- Build local SDK 34 và xác minh chữ ký thử đạt cho cả app chính và APK xem thử; 9-patch đóng gói bảo toàn alpha và pixel nhìn thấy. APK `io.github.blamag999.remotetimerlock.glasspreview3` có một Activity và không xin quyền. Không chạy emulator ở lượt này; không merge, Actions hay OTA.

## Android · Bộ nút kính, phân vai và chữ khắc

- Nguồn nút xanh giữ nguyên; tái tạo bộ 9-patch cho màu và kích thước còn lại đạt. Đối chiếu tài nguyên nền sáng/tối với hai trạng thái thường/nhấn: tương phản chữ thấp nhất ước tính 5,07:1 trên các nền thử. Đây là phép đo composite, không phải đo ảnh runtime.
- +/− ở ví thưởng, cấp giờ và cài đặt đồng hồ dùng một vector, giữ nhãn trợ năng và callback. Các nút chữ không nối icon; điều khiển nhỏ giữ vùng chạm tối thiểu 48 dp. Chữ trọng lượng 750, phản chiếu hẹp dưới nét; lựa chọn/tiêu điểm có viền.
- Đối chiếu mã nguồn với Android V6: bánh răng được đưa lên thanh đầu, thời lượng cấp hiển thị riêng, các nút chính dùng chung bề rộng. Giữ Hôm nay ngay dưới tiêu đề khi có phút thưởng; dòng phản hồi rỗng không lấy chỗ. Chưa xác minh kích thước bằng ảnh overlay trên máy thật. Server V5 không đổi.
- Build local ứng viên và APK xem riêng bằng SDK 34, xác minh cùng chữ ký thử của preview trước và toàn bộ tám tài nguyên 9-patch đóng gói. TimerState/Endpoint, PollPacing/WakeRecovery, Spelling và đồng bộ lõi đạt. Tính bề rộng trên cấu hình 320–1024 dp cho cụm nút 208–440 dp; chưa chụp overlay thật hay kiểm TalkBack trên máy. APK xem riêng không quyền, không OTA.

## Android · Chữ rõ hơn và thông báo không đẩy nút

- Chữ nút tăng 2 sp ở màn thao tác, 18 sp trên điện thoại và 22 sp trên tablet; độ đậm 850. Giữ mặt kính và bố cục V6. Không sửa logo hoặc bộ nút icon nhỏ.
- Kiểm tra cấu trúc vùng thông báo cố định: ví thưởng hai dòng dưới toàn bộ nút; Cài đặt ba dòng sau nút Lưu; nhập mã hai dòng. Chỉ thay nội dung, không bật/tắt vùng. Kiểm tra đồng bộ lõi và `git diff --check` đạt.
- Build local SDK 34 app chính và bản xem riêng; bản xem thử version code 7, cùng package và chữ ký với bản xem thử trước, chỉ một Activity và không xin quyền. Chưa đo vị trí trên thiết bị thật, không merge/Actions/OTA.

## Android · Logo mẫu 1, cài đặt tinh gọn và bản xem đủ luồng

- So mã nguồn: tự động theo bề rộng và chế độ hệ thống; giữ tương thích giá trị Điện thoại/Tablet và Sáng/Tối đã lưu. Vùng Nâng cao không xóa cấu hình; thiếu token lần đầu vẫn hiện trường nhập. Quyền và kiểm tra OTA tiếp tục dùng luồng hiện hành.
- Logo vector trên thanh đầu và adaptive launcher. Bản xem tách khỏi gói chính, điều hướng qua khóa, cấp giờ, ví thưởng, đang dùng, sáu dạng bài mô phỏng, phản hồi/kết quả/xem lại và hai trang cài đặt; không kết nối TX3 hay đổi dữ liệu thật.
- Phương án Chọn nghĩa căn trái, A/B/C ở cột nhỏ, hàng dài chỉ tăng chiều cao của chính nó được thử trong bản xem; chưa thay cách sinh câu, lựa chọn dạng bài hoặc chấm điểm của app chính.
- Android SDK 34 build APK app chính và APK xem riêng đạt; xác minh chữ ký thử và bản xem dùng cùng package/chữ ký với preview trước, version code 8. Manifest bản xem: một Activity, không quyền, không dịch vụ. Bốn hình trích từ kho Fluent có giấy phép MIT kèm APK; app chính không đóng gói dữ liệu preview.
- `sync-core.py --check`, kiểm tra cấu trúc chế độ tự động/Nâng cao và `git diff --check` đạt. Không ghi nhận nghiệm thu trên thiết bị thật; không merge, Actions hoặc OTA.

## Android · Rà luồng V6 và chuẩn thiết kế

- Đối chiếu mã khóa/Sẵn sàng/đang dùng, nhập mã/cấp giờ, sáu dạng bài, phản hồi/kết quả/xem lại, Giao diện và Hệ thống. Khóa, xác thực, cài đặt, logo và Server giữ bản trước. Chỉ sửa trình bày phần học trong lượt này.
- Kiểm tra cấu trúc: hàng Chọn nghĩa vừa nội dung, tải ảnh và Ghi nhớ dành sẵn khung, tiến độ có nhãn gọn. Kiểm tra đối chiếu xác nhận thân hàm gửi đáp án và ô nhập không đổi; giữ đủ sáu dạng, nhánh ghép cặp cũ, nội dung đầy đủ và ID gửi đi.
- Build app chính SDK 34 đạt. TimerState/Endpoint, PollPacing/WakeRecovery, Spelling, `sync-core.py --check`, hai bộ tái tạo ảnh kính và `git diff --check` đạt. Chưa chạy overlay thật, chữ 150–200% hay TalkBack trên thiết bị; không merge, Actions hoặc OTA.
- Phản hồi ảnh điện thoại: ba cột nút kính trong Cài đặt làm chữ tràn; tab/hàng phẳng và danh sách chọn thay phần này ở app/preview. Clock dùng khung gọn và lưới góc 2×2; vẫn chỉnh số trực tiếp được. Kiểm tra cấu trúc cùng khối cài đặt app/preview và chế độ xếp dọc khi chữ lớn.
- Ảnh các màn demo cho thấy điều hướng demo lấn hành động chính và tạo khoảng trống. Đưa điều hướng ra ngoài thẻ, chỉ dành dòng thông báo ở màn có thông báo, gọn tiêu đề/tiến độ và ô Chọn hình, thêm nghĩa mẫu trong phản hồi. Không sửa mẫu duyệt hoặc lưu ảnh người dùng vào repo.
- Build cuối cùng SDK 34, xác minh chữ ký app chính và preview cùng khóa thử preview trước. Preview version code 10: một Activity, không quyền, đủ sáu dạng mô phỏng và một câu Chọn nghĩa dài. Chưa thử chạy trên thiết bị thật; các ảnh điện thoại được dùng để chẩn đoán phiên trước, không phải bằng chứng cho bản mới.

## Android · Học 2D, Cài đặt theo hàng và âm thanh kết quả

- Đối chiếu bảy ảnh phiên trước: bỏ nút kính trong câu hỏi, ô xếp chữ, phản hồi, kết quả và Cài đặt; không thay tài nguyên kính ở màn chính. Chọn nghĩa: nút A/B/C 48 × 48 dp, nghĩa riêng và đọc chung với nút qua nhãn trợ năng; giữ nguyên giá trị đáp án gửi đi. Sáu dạng bài, khóa, API, chấm và thưởng không đổi.
- Cài đặt: tab và hàng phẳng; vị trí đồng hồ ở danh sách, cỡ chữ/độ mờ/thời lượng mở hộp thoại số; quyền hiện tên và Bật/Tắt. Xem kết quả dùng chung hàng từ, IPA, nghĩa, trạng thái bằng ✓/×/↷ và loa 48 dp; “Bỏ qua” vẫn gửi đáp án trống; app dùng TTS hiện có, bản xem chỉ chọn giọng tiếng Anh cài trên máy không yêu cầu mạng. Đối chiếu kho IPA: 2.890/2.890 mục từ Cambridge và đủ 10 từ mẫu.
- Build local SDK 34 và xác minh chữ ký thử cho app và APK xem. Preview 11 dùng package riêng, một Activity, không xin quyền; giữ mã app chính và rc. TimerState/Endpoint, PollPacing/WakeRecovery, Spelling, sync-core và git diff check đạt.
- Chưa chạy giao diện, âm thanh và TalkBack trên thiết bị thật. Bản xem không kết nối TX3, không thay app chính và không phải OTA.

## Android · Dropdown, stepper và cụm đồng hồ gọn

- Hai ảnh v11 cho thấy phần học 2D và trang Cài đặt thiếu stepper/cụm góc. Chỉ đổi Cài đặt trong app và bản xem. Bố cục, Chủ đề, Chế độ dùng một dropdown mở ngay dưới hàng, không có hộp thoại native. Cụm đồng hồ gồm khung xem trước 130 dp và bốn nút vị trí 48 dp dạng 2×2 ở bên cạnh trên màn đủ rộng.
- Kiểm tra cấu trúc điều khiển dùng chung, chỉ một dropdown mở và có đánh dấu mục chọn. Chín kiểm tra bước tăng/giảm và giới hạn đạt: cỡ chữ 12–32 sp bước 1, độ mờ 10–100% bước 5, thời lượng mặc định 1–60 phút bước 1. `sync-core.py --check` và `git diff --check` đạt.
- Build SDK 34 thành công cho app và APK xem. Preview 12 cùng package và chứng thư thử của preview 11, một Activity, không xin quyền; không đổi phiên bản app chính. Chưa nghiệm thu chạm, chữ lớn, xoay và TalkBack trên thiết bị thật. Không merge, Actions hay OTA.

## Android · Tiêu đề nhóm khác với hàng bấm được

- Ảnh tab Hệ thống cho thấy tiêu đề và thao tác giống chữ tĩnh. Tách tiêu đề nhỏ, không viền khỏi hàng bấm được có viền 2D; › cho điều hướng, ▾/▴ cho bung/thu, không thêm icon trang trí vào lệnh. Cả hai tab và các nút trong Cài đặt giữ trạng thái nhấn, chọn, tiêu điểm và nhãn trợ năng. Giữ stepper, dropdown và cụm vị trí đồng hồ 2×2.
- Kiểm tra tĩnh cách dùng chung trên app/preview, nhãn trợ năng, phạm vi 48 dp, và viền mặc định trên sáu biến thể màu: tương phản tính được tối thiểu 3,54:1 so với mặt thẻ/nền. Không đo từ ảnh thiết bị; `sync-core.py --check` và `git diff --check` đạt.
- Build local SDK 34 cho app và APK xem. Preview 13 cùng package/chữ ký thử với v12, một Activity, không xin quyền. Chưa nghiệm thu trên máy thật. Aero là đề xuất riêng, không có trong bản này; không merge, Actions hoặc OTA.

## Android · Bản thử Aero Windows 7

- Nền/thẻ và nút phẳng dùng các dải màu tĩnh; không dùng ảnh chụp nền hoặc blur lúc chạy. Nút học vẫn 2D. Cài đặt giữ viền tương tác, dấu điều hướng, stepper/dropdown và cụm đồng hồ 2×2.
- Đối chiếu mã: hàm dựng nút kính 3D, nét chữ khắc, hàm dựng 3D dự phòng và các tệp tài nguyên bảo toàn; cả hai bộ tái tạo 9-patch `--check`, `sync-core.py --check` và `git diff --check` đạt. Mô hình màu ở các điểm gradient trên sáu biến thể: chữ nút chính tối thiểu 4,88:1, nút nhẹ 4,54:1, viền Cài đặt 3,42:1. Không phải phép đo ảnh trên thiết bị.
- Build SDK 34 cho app và bản xem. APK xem 14 giữ package/chữ ký thử của v12, một Activity, không xin quyền, không đổi mã/phiên bản app chính. Chưa kiểm chứng nhìn/chạm trên thiết bị thật, không merge, Actions hoặc OTA.

## Android · Khung nghĩa riêng và nộp bằng Enter

- Ba ảnh v14 xác nhận nghĩa dài bị cắt ở hàng B, nhãn PIN lệch trái và cấu hình thời lượng bị dư. Cả app/bản xem tách khung nghĩa tự giãn khỏi dãy A/B/C 48 dp; giữ giá trị gửi đi và hỗ trợ hình đời cũ. Canh giữa nhãn/giá trị PIN. Bỏ cấu hình Thời lượng mặc định, màn cấp giờ vẫn bắt đầu ở 30 phút và cho chỉnh 1–60 phút theo từng lượt.
- Mười hai kiểm tra phân luồng Enter/Hoàn tất đạt, gồm bàn phím số, sự kiện nhấn/nhả, hủy và phím không liên quan. Kiểm tra cấu trúc hai giao diện dùng cùng khung, Enter đi cùng thao tác nộp, và thân hàm gửi đáp án không thay đổi. `sync-core.py --check` và `git diff --check` đạt.
- Build local SDK 34 app chính và APK xem 15; xác minh package/chữ ký với v14, một Activity, không xin quyền. Chưa xác nhận trực tiếp bàn phím và xuống dòng trên thiết bị thật. Không merge, Actions hoặc OTA.

## Tài liệu · Một chuẩn Android hiện hành

- Hợp nhất quy tắc thị giác, luồng và các cổng nghiệm thu tại `docs/android-design-standard.md`. Tệp Android cũ là chỉ mục và liên kết lịch sử; AGENTS, README, Design System, UI Copy và hồ sơ Learning trỏ đúng vai trò.
- Kiểm tra liên kết tương đối, các quy tắc mấu chốt và diff chỉ Markdown. Không đổi mã, ảnh, mẫu V6 hoặc APK v15; không build lại. Cổng thiết bị thật vẫn mở, gồm phân biệt nút kính trong overlay so với bản xem và loa trong Results khi offline.

## Android 2.3.99 RC9 · Hướng dẫn căn giữa và nền xanh Aero

- Ảnh Điền chữ cho thấy nhãn “Nhập từ” ở đầu ô. App chính và bản xem dùng căn giữa cho nhãn gợi ý/hướng dẫn; phần nghĩa, tiêu đề nhóm và thông tin chỉ đọc không đổi cách căn. Nền dùng vân xanh lam tĩnh, không blur hoặc lấy hình nền thiết bị.
- Hai CTA overlay dùng lại nút kính 3D chung; đối chiếu chỉ thay bộ dựng, callback không đổi. Tệp kính đã duyệt và hàm dựng 9-patch giữ nguyên so với ứng viên; hai bộ kiểm tra ảnh `--check` đạt. Giữ nội dung và tương tác v15.
- Android: build SDK 34 app và preview, TimerState/Endpoint, PollPacing/WakeRecovery, Spelling và 12 tình huống Enter đạt. Server: 52/52 test đạt. Version guard xác nhận RC9/2.3.99; không có diff Server/Windows/workflow/metadata phiên bản so với RC Server 9. `sync-core.py --check`, `git diff --check` đạt.
- APK local là bản ký thử, không dùng để cài đè APK chính thức. Chưa có Android OTA 2.3.99; chưa kiểm tra nền, overlay, bàn phím và loa offline trên máy thật. Không chạy GitHub Actions hoặc phát hành.

## Android sau RC9 · Cài đặt gọn theo bản xem

- Đã build kiểm tra app chính bằng SDK 34, xác minh APK ký thử và metadata 2.3.99 / code 23. Đây không phải APK nâng cấp. 7 kiểm tra nhịp thử mã, `scripts/rc-version.sh`, `sync-core.py --check` và `git diff --check` đạt.
- V6 chạy Chromium tại 320, 390 và 820 px: kiểm tra hai tab, chỉ một dropdown mở, đổi chủ đề/chế độ, bốn góc đồng hồ, hai stepper, nhóm ẩn/mở và trạng thái lưu; Enter cho phép sửa hai lần gõ nhầm, nhiều lần sai kích hoạt giới hạn. Không lỗi JavaScript hoặc cuộn ngang trong kịch bản.
- Chưa thử APK trên thiết bị thật (bao gồm lần đầu/cấp quyền, bàn phím, TalkBack và lỗi ghép nối thực). Không đổi version, không chạy GitHub Actions hoặc OTA.

## Android RC10 · Mã OTA 2.3.100

- Kiểm tra local: AAPT đọc đúng package, versionName `2.3.100` và versionCode `24`; trình kiểm tra suy ra `android-v2.3.100` / RC10 và `server-v2.3.99` / RC9 độc lập. Tag/release Android mới chưa tồn tại trên GitHub lúc kiểm tra.
- Test giả lập: tag mới qua; trùng tag hoặc release nháp dừng; lỗi API dừng; lệch Gradle/manifest bị chặn mà không ảnh hưởng Server. Cấu trúc YAML vẫn chỉ chạy thủ công, kiểm tra tag trước bước build; `git diff --check` đạt.
- Chỉ kiểm tra metadata/resources Android, không tạo APK phát hành. Chưa chạy workflow, ký gói phát hành hoặc nghiệm thu OTA trên Android thật.

## Android sau RC10 · Cân giữa Chọn từ / Chọn hình

- Build local SDK 34 đạt; xác minh APK ký thử, giữ package, versionName 2.3.100 / code 24. Không phải gói nâng cấp.
- 14 kiểm tra Kotlin về kích thước ảnh theo chiều rộng thực và ngưỡng một/hai cột đạt. Đối chiếu đường gửi đáp án và dữ liệu nguồn không đổi. `sync-core.py --check` và `git diff --check` đạt.
- Mô phỏng Chromium 360 dp kiểm tra hai khung cân giữa và ảnh tải được; không phải ảnh APK. Lần chạy máy ảo đầu chưa hoàn tất khởi động Android, chưa đo trên máy ảo hoặc thiết bị thật. Không chạy GitHub Actions hay phát hành OTA.

## Gom nhánh RC · Kho từ và hồ sơ lịch sử

- Đối chiếu danh mục với nguồn đang dùng trên `main`: cùng blob; 2.890 mục, 2.888 có nghĩa và 579 có ảnh. `content_review.py --check` và `art_tool.py audit` đạt, không lỗi tài nguyên.
- 52/52 bài Server local đạt. `git diff --check` đạt; nội dung Android, Server, Windows và workflow không đổi. Nhánh Remote Online Server và mã PIN không được nhập vào RC.
- Không chạy Actions/OTA hoặc kiểm tra ứng dụng trên máy thật; không thay đổi `main` và các bản phát hành hiện có.

## Đối chiếu Chọn từ / Chọn hình qua Android API 34

- Nguồn `1825e5f`; biên dịch mã Kotlin của app và tài nguyên AAPT2, kiểm tra metadata APK local 2.3.100 / code 24. Dùng cùng mã và tài nguyên để chạy `ParentActivity` qua Robolectric (native graphics), nạp câu sun và đúng bốn ảnh từ kho đã gom. Đây là ảnh dựng bằng UI Android thật trong kiểm thử, không phải HTML và không phải ảnh từ APK đã cài.
- Điện thoại 360×720 dp: khung rộng 328 dp, lề ngang 16 dp mỗi bên; ảnh đề cao 200 dp, bốn ô ảnh 148×136 dp. Tablet 820×1.000 dp: khung rộng 520 dp, ảnh đề cao 260 dp, bốn ô 244×182 dp. Hai màn ngắn căn theo chiều dọc; ở 320×390 dp / chữ 150% cả hai cuộn đến đáy. 3 kịch bản, mỗi kịch bản kiểm cả hai dạng; giữ tỷ lệ ảnh, hai cột đồng đều và ảnh đáp án có thao tác chạm.
- Bố cục đạt các tiêu chí đã duyệt. Màu thẻ trắng và nền lam nhẹ hơn bản HTML; không tuyên bố trùng pixel. Chưa kiểm APK đã cài, thiết bị thật hoặc OTA; không phát hành và không thay mã/chức năng.

## Bảy dạng học · Ba màn Điền chữ

- 54/54 bài Server local đạt: 10 từ duy nhất, bảy dạng mới theo dữ liệu, không sinh Ghi nhớ, giữ Xếp chữ và lượt cũ. Android cũ không nhận hai dạng gõ cả từ; thử hạ phiên bản khi có lượt dở không ghi đè câu trả lời. Hai dạng mới chấm đủ từ, dùng bằng chứng chính tả, giữ ngưỡng thưởng và cách chấm chữ thiếu đã lưu.
- Kotlin app và bản xem biên dịch được. APK local SDK 34 ký thử và kiểm tra package/version, không phải bản nâng cấp. Không đổi metadata, kho từ, Windows hoặc workflow.
- Đối chiếu ba trạng thái giữ ảnh mặt trời, gợi ý “quyển sách” và nghĩa “dòng sông” qua UI Android API 34 với mã app thật: 360×720 dp và 320×440 dp/chữ 150%, đủ 16 dp giữa đề và ô, ô trống khóa Xác nhận, nhập hợp lệ mở nút, màn thấp cuộn tới cuối. Ảnh Robolectric không được tính là ảnh từ APK đã cài.
- Khi phát hành cần mã mới cho cả Server và Android. Không chạy Actions hoặc OTA.

## Ảnh từ APK đã cài trên máy ảo Android 9

- APK thử ký local từ `4be7b378` đã cài bằng trình cài Android trên emulator x86, API 28, cửa sổ app 360×756 px (mdpi). Bộ kiểm thử nạp dữ liệu mẫu vào đúng màn app; cả chín ảnh lấy từ surface của cửa sổ APK đang chạy bằng PixelCopy, không dùng HTML hay Robolectric. Chụp riêng vùng app để không lấy hộp thoại System UI của emulator; không sửa chính sách screenshot trong mã phát hành.
- Ba màn Điền chữ (tranh, chữ thiếu, nghĩa Việt) đều cách đề 16 dp; ô 288×52 dp. Xác nhận tắt khi trống, bật sau khi nhập từ mẫu. Không gọi TX3 thật để nộp bài. Đủ ảnh Xếp chữ, Chọn nghĩa, Kết quả, Cài đặt/Giao diện, Cài đặt/Hệ thống và Cho phép sử dụng.
- Rà ảnh: Xếp chữ còn giống nhau giữa ô hiển thị và nút chọn; Xếp chữ và Chọn nghĩa vẫn đặt cụm ở phía trên. Câu nghĩa dài tự xuống dòng, ba nút A/B/C không bị ép. Kết quả có IPA/nghĩa/loa nhưng cần cuộn mới thấy Đóng. Cho phép sử dụng có khoảng rỗng lớn trước Xác nhận. Hai tab Cài đặt không tràn ngang ở 360 dp. Đây là đề xuất rà soát, chưa sửa các mục mới.
- Chưa kiểm overlay Khóa/Sẵn sàng, đồng hồ nổi, phát âm offline hoặc lượt học với TX3 thật. Android 2.3.100 công khai không phải APK thử này; rollout cần phiên bản mới cho cả Server và Android. Không chạy Actions hoặc phát hành.

## Sửa căn Cài đặt và vùng chạm A/B/C

- Nút chữ ở Giao diện/Hệ thống căn giữa; hàng tên–giá trị và các lựa chọn trong dropdown vẫn giữ lối đọc từ trái sang phải. Hàng ô nhập chu kỳ và nút Lưu được căn giữa như một nhóm.
- A/B/C mặc định 56×56 dp, khe 12 dp. Ba nút bằng nhau; giảm khe/bề rộng đến 48 dp trước khi xếp dọc trên vùng quá hẹp. Không đổi nội dung đáp án, nhãn TalkBack hoặc cách chấm.
- 20 kiểm tra Kotlin cho kích thước ô, ảnh, cột và điểm gãy A/B/C đạt. Biên dịch Kotlin app và tài nguyên AAPT2 SDK 34 đạt; kiểm tra core và diff đạt. Chưa thử thay đổi này trên APK đã cài; không chạy Actions, không phát hành.


## Starters–Flyers · lô ảnh thử 001–030

- 269/577 mục được rà trực quan; kiểm tra PNG và đối chiếu nguồn/SHA-256 cho 268 ảnh lưu trên rc. Bản `hair` bị loại; bản `file` vẽ lại đã được rà. Các câu ngữ cảnh còn ở dạng nháp.
- `python -m unittest test_learning -q`: 8/8. Kiểm thử 384 lượt Server cách ly trên nguồn `53c49fa`: catalog thử tách ảnh ngữ cảnh khỏi trường ảnh trực tiếp, loại ảnh gợi ý khỏi đề/đáp án chỉ có tranh trong cả young và B1; `sun` vẫn sinh đề bằng tranh. Server hiện tại chưa sinh câu tiếng Anh kèm ảnh.
- Chưa kiểm dạng này trên APK cài đặt, chưa sửa kho chạy thật, không thay Server/Android, không chạy Actions hoặc OTA. Xem [tiêu chí nghiệm thu](learning/staging/starters-flyers/COMPATIBILITY-QA.md).

## Starters–Flyers · lô ảnh thử 031–032

- Rà 18 ảnh mới và bản vẽ lại `hair` ở 144 px. Tổng 287/577 mục; 170 ảnh ứng viên hỏi trực tiếp, 117 ảnh chỉ gợi ý kèm câu. Kiểm 19 PNG mới, kích thước 256 × 256, khớp SHA-256 và ánh xạ từ.
- Chưa nối dữ liệu vào app, chưa nghiệm thu APK, không chạy Actions/OTA. Kế thừa kiểm thử Server của lô trước.

## Starters–Flyers · lô ảnh thử 033–036

- Rà trực quan ở 144 px và kiểm ảnh PNG 256 × 256, SHA-256 và ánh xạ gốc: thêm 35 mục (21 hỏi trực tiếp, 14 chỉ kèm câu). Tổng 322/577 mục (55,8%), không tính ô B1 riêng bỏ trống ở bảng 033.
- 14 mẫu câu có gợi ý dạng từ vẫn là nháp; không đổi kho đang chạy, chưa kiểm tích hợp trên APK, không chạy Actions/OTA.

## Starters–Flyers · lô ảnh thử 037–042

- Rà 54 ảnh ở 144 px, đối chiếu từ và nghĩa, kiểm PNG 256 × 256, ánh xạ và SHA-256. Thêm 27 ứng viên hỏi trực tiếp và 27 ảnh chỉ kèm câu; tổng 376/577 (65,2%).
- Câu điền khuyết còn ở dạng nháp, không đổi kho đang chạy, chưa kiểm APK, không chạy Actions/OTA.

## Starters–Flyers · lô ảnh thử 043–048

- Rà 54 ảnh ở 144 px, đối chiếu từ và nghĩa, kiểm PNG 256 × 256, ánh xạ và SHA-256. Thêm 30 ứng viên hỏi trực tiếp và 24 ảnh chỉ kèm câu; tổng 430/577 (74,5%).
- Câu điền khuyết còn ở dạng nháp, không đổi kho đang chạy, chưa kiểm APK, không chạy Actions/OTA.

## Starters–Flyers · lô ảnh thử 049–054

- Rà 54 ảnh ở 144 px, đối chiếu từ và nghĩa, kiểm PNG 256 × 256, ánh xạ và SHA-256. Thêm 23 ứng viên hỏi trực tiếp và 31 ảnh chỉ kèm câu; tổng 484/577 (83,9%).
- Câu điền khuyết còn dạng nháp. Không đổi kho đang chạy, chưa kiểm APK, không chạy Actions/OTA.


### Ảnh thử Starters–Flyers · lô 055–060 · 21/12/2026

- Đã so từ, nghĩa và ô của 54 ảnh ở 144 px; kiểm PNG 256 × 256, ánh xạ không trùng và SHA-256. Lô mới: 34 ảnh nhận diện, 20 ảnh kèm câu; tổng 538/577 (93,2%).
- Câu gợi ý là bản nháp, chưa xác nhận trên APK/Server. Không đổi kho ứng dụng, không chạy Actions/OTA.


### Ảnh thử Starters–Flyers · lô 061–065 · 21/12/2026

- Đã so từ, nghĩa và ô của 39 ảnh ở 144 px; kiểm PNG 256 × 256, ánh xạ không trùng và SHA-256. Lô mới: 12 ảnh nhận diện, 27 ảnh kèm câu; tổng 577/577 (100%).
- Câu gợi ý là bản nháp, chưa xác nhận trên APK/Server. Không đổi kho ứng dụng, không chạy Actions/OTA.
- Đối soát toàn bộ 577 mục: 246 Starters, 150 Movers, 181 Flyers; 317 ứng viên hỏi trực tiếp và 260 chỉ kèm câu. SHA-256 và định dạng PNG khớp bảng nguồn. Bổ sung 50 câu nháp còn thiếu để đủ 260 mục ngữ cảnh; chưa duyệt phát hành.

### Tích hợp kho ảnh và câu Starters–Flyers v1 · 21/12/2026

- `python learning/content_review.py --check`: kho chính thức khớp nguồn biên tập. Đối soát 577 PNG v1 với SHA-256 đã rà: 317 ảnh nhận diện, 260 ảnh kèm câu, trong đó cả bộ có 516 mục dùng chung B1. Các trường cũ của 2.890 mục không đổi.
- Tại `server/`, `python -m unittest discover -q`: 58/58. Luồng mới trả câu và ảnh đúng nhóm; Android cũ không nhận đề mới/không ghi đè lượt dở. Từ ôn đến hạn ngoài bộ vẫn giữ quy tắc ảnh; câu điền chấm cả từ, chấp nhận hoa/thường và khoảng trắng đầu/cuối.
- `android/build-local-rc.sh`: build APK Android 2.3.100 (24) cục bộ, chữ ký thử đã xác minh. Chưa cài lên máy thật, chưa kiểm hiển thị trên điện thoại/tablet hoặc TX3 thật. Không đổi mặc định nguồn Server, không chạy Actions/OTA.

## Android · Hoàn thiện UI/UX sau rà ảnh thật APK 2.3.100

- Triển khai đủ các đề xuất P0, P1, P2 và bổ sung đã được duyệt (giữ nguyên nút kính 3D ở màn khóa/phụ huynh và nút phẳng 2D ở Cài đặt/Học): `themedCheckBox` có `buttonTintList` cho mọi `CheckBox`; `inputSurface` viền 1 dp / focus 2 dp và font sans-serif cho mọi ô nhập; đồng bộ nền tối bán trong suốt chữ trắng của đồng hồ nổi giữa `LockService` và khung xem trước Cài đặt; `Cho phép sử dụng` cân giữa dọc, thêm đơn vị `phút`, gắn Enter và vô hiệu `−`/`+` ở biên `1`/`60`; `Kiểm tra kết nối` đặt dòng trạng thái ngay dưới nút không tự bung `Nâng cao`; rút gọn nút thiết lập thành `Hoàn tất` và thêm gợi ý `Nhập token`; căn giữa dọc đủ 7 dạng học; thêm nút loa ở `Chọn hình` và thông báo ngắn khi TTS cục bộ không phát được; khớp bề rộng ô nhập với nút `Xác nhận` ở `Điền chữ`; tách ô đáp án trống với phím chữ cái và thêm viền phụ cho `Xóa` ở `Xếp chữ`; bọc `Phản hồi` trong thẻ trắng căn giữa không lặp tiêu đề; ghim thanh hành động `Thử thách tiếp`/`Đóng` ở đáy `Kết quả`, thêm nút đóng ở thanh đầu và cố định cột trạng thái `28 dp`.
- Kiểm tra local: `gradle -p android :app:assembleDebug`, `scripts/sync-core.py --check`, `git diff --check` đạt; `aapt dump badging` xác nhận `io.github.blamag999.remotetimerlock`, `2.3.100`, `versionCode=24`.
- Chụp lại ảnh runtime thật trên emulator Android 9 (API 28, `360×720 dp xhdpi`) bằng `PixelCopy` (không HTML/Robolectric): xác nhận các màn đã sửa ở Chế độ Sáng 100% và cỡ chữ 150% (`Chọn nghĩa`, `Kết quả`). Chưa chụp được overlay `LockService` (System UI ANR trên emulator phần mềm), Chế độ Tối thật trên emulator (harness cần khởi chạy riêng ở chế độ Tối), tablet hoặc TX3 thật. Không chạy Actions/OTA.

### RC11 · 2.3.101 (Android versionCode 25) · 21/12/2026

- Server: 58/58 test cục bộ; sinh 40 lượt với danh mục main sau đồng bộ, xác nhận có đề điền từ kèm tranh. Tạo thử gói Server/Bootstrap và kiểm chữ ký thử, tên gói và manifest đúng 2.3.101.
- Android: build cục bộ bằng Android SDK 34, APK ký khóa thử xác minh được; AAPT xác nhận package gốc, 2.3.101 và versionCode 25. Không dùng APK ký thử để nâng cấp thiết bị.
- Preflight cả hai thành phần ra RC11 và các tag `server-v2.3.101`, `android-v2.3.101` chưa tồn tại khi kiểm tra. Bản ký phát hành cần workflow thủ công `01 - TEST` trên `rc`. Chưa nghiệm thu TX3/Android thật cho RC11.
