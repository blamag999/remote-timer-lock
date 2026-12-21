# Lưu trữ kiểm thử trước đây

## RTL RC2 · 18/12/2026 · LOCAL VERIFIED / DEVICE ACCEPTANCE PENDING

- Base: rc `578a6368e623d073bd6916bf0ad04e03f16f4ab5`. Server Preview V5 and Android Preview V6; native UI and existing APIs retained, Windows untouched. RC2 both 2.3.92, Android versionCode 16. Historical RC1 release 2.3.90 remains unchanged.
- Server: 45/45 unittest pass (including assignment with pending command preservation). Google simulation, JS syntax, generated core sync and git diff checks pass. Expected warnings from simulated Google service failures.
- Local Chromium HTTPS: device token generation, rename, profile creation/assignment, 45-minute grant, five tabs at 320/768/1200 px and six theme variants/persistence; no page errors or tested horizontal overflow.
- Android: compiled resources and all Kotlin sources against SDK 34; D8 and zipalign complete; signed local APK with test-only certificate; apksigner verification and aapt version/package metadata pass. Standalone TimerStateCheck and PollPacingCheck pass. Existing deprecated input-mode warning. Local manual build is not the production Gradle-signed OTA APK.
- Server package locally packed and extracted; Python module compilation passes. Production signing and immutable release are performed by manual authorized workflow, not test keys.
- Limits: no physical Android, TX3 or Windows runtime; no Android visual screenshot comparison, actual accessibility permission/lock, TTS, OTA upgrade/rollback or production signing validation locally. Web viewport coverage is automated, not pixel-identical preview comparison; native UI controls retain platform behavior. Windows files unchanged, no new Windows runtime test.

## Mockup dashboard web

- Dựa trên dashboard hiện hành. Thêm phiên bản APK, chu kỳ và lần liên lạc cuối theo từng thiết bị, cùng luồng cập nhật máy chủ theo yêu cầu.
- Chromium đã qua 8 tổ hợp chiều rộng và giao diện sáng/tối. Đã thử tạo, đổi tên, xem token, gỡ kết nối, cấp giờ, khóa, lọc lịch sử, hủy cập nhật, cập nhật thành công và khôi phục bản trước. Các thao tác dùng dữ liệu trong bộ nhớ và không gọi API thật.
- Sau khi nhúng CSS và JavaScript, Chromium đã đối chiếu kích thước và kiểu hiển thị các khối cũ với `server/web` ở 390 px và 1280 px, chế độ sáng và tối. Đã thử cấp giờ và OTA từ thư mục chỉ có tệp HTML, không tải tài nguyên phụ.
- Sau khi rút gọn nhãn và dành chỗ cho phản hồi, Chromium đã so sánh vị trí và kích thước các khối ở 320, 390, 768 và 1280 px, cả sáng và tối. Đã thử đổi thiết bị, tên dài, hiện/ẩn token và lỗi, lọc lịch sử, hộp xác nhận, cập nhật thành công và khôi phục. Các khối được đo giữ nguyên vị trí.

## Mockup giao diện hiện hành của APK 2.0.1

- Xác nhận APK có sẵn là 2.0.1 (versionCode 4) và đối chiếu nhãn trong DEX với `TimerUi.kt`, `LockService.kt` và `ParentActivity.kt`. Mockup dùng màu, kích thước và thứ tự thành phần từ mã Android.
- Bản đề xuất sau đối chiếu giữ màu, nhãn và luồng thao tác. Nội dung có lề hai bên và giới hạn chiều rộng 380–560 dp tùy màn hình. Nút trong giao diện chính cao tối thiểu 48 dp. Đây là thay đổi trong mockup.
- Chromium đã qua 84 tổ hợp mô phỏng: 3 cấu hình, 7 trạng thái, 2 cỡ chữ và 2 chiều rộng trình duyệt. Đã kiểm tra chỉ một màn hình hiển thị, căn giữa, lề hai bên, không tràn ngang, bàn phím mẫu, luồng cấp giờ và bộ đếm.
- Sau khi đổi bố cục, Chromium đã qua 84 tổ hợp trên ba khung màn hình. Đã kiểm tra nút Cài đặt bằng kích thước nút chính, lỗi khi bỏ trống Tùy chỉnh, biên chu kỳ 10–120 giây, chuyển tab bằng bàn phím, thêm và xóa ngoại lệ, báo thức và OTA thủ công. Danh sách ứng dụng là dữ liệu mẫu. Chưa triển khai vào APK hoặc server.
- Chromium đã qua 12 tổ hợp cho màn hình mã xác nhận và ô Tùy chỉnh đặt cùng hàng với nút chọn giờ. Đã kiểm tra căn thẳng cột, nhập số không làm dịch nút xác nhận, phản hồi khi nhập sai và ba dòng hướng dẫn đã rút gọn.
- Chromium đã qua 6 tổ hợp kiểm tra vị trí nút khi hiện hoặc ẩn phản hồi. Đã thử đặt và đổi mã ở biên 8–32 ký tự, từ chối mã ngoài biên hoặc toàn khoảng trắng, và bỏ trống khi giữ mã hiện tại trong mockup.
- Khung mô phỏng: 720 × 1152 dp, 1152 × 720 dp và 360 × 780 dp. ADB không thấy thiết bị kết nối, nên vị trí thanh hệ thống, kiểu nút gốc và bàn phím Fire OS còn cần đối chiếu trên máy thật.

## APK và server 2.0.1 — 07/12/2026

- Build và xác minh chữ ký APK 2.0.1, versionCode 4, minSdk 28. SHA-256 là `095cbffb1be63d0aa48cc09696ec44d67609dec863f5663677bd727c90c3b86a`.
- Kiểm thử Kotlin đã qua cho bộ đếm và URL máy chủ, gồm chấp nhận HTTP chỉ với IPv4 LAN riêng dạng số và tiếp tục chấp nhận HTTPS.
- Bảy kiểm thử Python và kiểm tra cú pháp Bash đã đạt. Server kiểm tra địa chỉ thiết bị trước khi mở cổng, còn web luôn nghe loopback.
- Chưa cập nhật trên TX3 hoặc thử HTTP LAN trên Fire HD 10 thật.

## APK và server 2.0.0 — 07/12/2026

- Build APK ngoại tuyến bằng JDK 17, Kotlin 1.9.23 và Android SDK/Build-Tools 34. Android SDK xác nhận versionCode 3, minSdk 28 và chữ ký v3 hợp lệ.
- SHA-256 của APK là `8c72543e5d3e878f9a24282af33c63e0f6caf602000400089d8c327be9b28e58`.
- Kiểm thử Kotlin xác nhận lượt chờ không đếm trước khi bấm bắt đầu, lượt chỉ bắt đầu một lần, đồng hồ hết hạn và khóa hủy lượt chờ.
- Sáu kiểm thử Python đạt, gồm giữ lệnh qua restart, trễ tối đa 30 phút, xóa lịch sử sau 30 ngày, nhận lại xác nhận, tách lệnh theo thiết bị, kiểm tra trùng token, gỡ ghép và ghép lại.
- Chrome qua HTTPS nội bộ với trình giả lập API thiết bị: tạo máy, xem token, từ chối token trùng, cấp khi ngoại tuyến, bắt đầu đếm, khóa, xem cập nhật lịch sử và ghép lại. Kiểm tra chiều ngang ở kích thước 390 px. Đã kiểm tra cú pháp JavaScript và tập lệnh cài/gỡ.
- Chưa cài trên TX3 và chưa có Fire HD 10 kết nối để xác minh bàn phím, lớp nổi, firmware, Tailscale Serve hoặc service trên phần cứng. Gói cài được bàn giao để chủ thiết bị tự cài.

## APK 1.1.0

- Build ngoại tuyến thành công. Kiểm thử bộ đếm Kotlin tiếp tục đạt.
- Android SDK xác nhận versionCode 2, minSdk 28 và chữ ký hợp lệ. APK dùng cùng chứng chỉ với 1.0.0 để cập nhật tại chỗ.
- Đã kiểm tra manifest và XML biên dịch trong APK. Receiver yêu cầu `BIND_DEVICE_ADMIN` và không khai báo chính sách quản trị bổ sung.
- SHA-256 là `c5d2989c78288aacac05f05e8391e83bcfb0d0e800d8e2f061143eef65e65659`.
- Chưa xác minh thao tác bật quyền, gỡ và thu hồi trên Fire HD 10 thật. Server không thay đổi trong bản này.

## APK 1.0.0 và server

- APK 1.0.0 được biên dịch ngoại tuyến bằng JDK 17, Kotlin 1.9.23 và Android SDK/Build-Tools 34. Android SDK xác nhận minSdk 28, targetSdk 34 và chữ ký APK v3 hợp lệ. Đây là chữ ký kiểm thử.
- SHA-256 của APK bàn giao là `24c1afa424bf41b56aca9ebe3a1f023186840674bb9b1f94cb158735c74533fe`.
- Kiểm thử Kotlin với đồng hồ giả đã qua các trường hợp khóa mặc định, cấp giờ, giây cuối, hết hạn sau bước nhảy thời gian, cấp lại, phiên mới và khóa ngay.
- Bốn kiểm thử Python đã qua, gồm HTTP loopback thực, phân quyền token, kiểm tra đầu vào, trạng thái online/offline và xác nhận, lệnh hết hạn/đổi phiên, khôi phục máy chủ và không phát lại lệnh cấp giờ.
- Đã kiểm tra cú pháp JavaScript, script cài/cập nhật và script gỡ máy chủ.
- Gradle thông thường sử dụng plugin Kotlin khai báo trong mã nguồn. Bản bàn giao dùng quy trình build ngoại tuyến vì máy thiếu plugin này trong cache.
- ADB không phát hiện thiết bị Android kết nối. Chưa cài và kiểm thử tương tác trên Fire HD 10, chưa chạy systemd hoặc Tailscale Serve trên TX3 Mini. Chưa triển khai vào TX3.


# Kiểm thử ngày 13/12/2026

- Biên dịch toàn bộ mã Kotlin Android bằng SDK 34. Bộ kiểm tra độc lập đạt các tình huống giữ thời gian khi tắt màn hình, tiếp tục đếm, hết giờ đúng lúc tắt và khóa khi đang tạm dừng.
- Chạy bộ kiểm thử máy chủ trên Windows. 13/14 đạt, gồm kiểm tra dashboard giữ nguyên thời gian khi nhận báo cáo tạm dừng và tương thích client cũ. Kiểm thử khôi phục bản OTA dừng vì Windows thiếu quyền tạo symlink (WinError 1314). `node --check server/web/app.js` đạt.
- ADB chưa thấy thiết bị. Chưa kiểm thử lớp chặn, nút Home và Đa nhiệm ở chế độ ba nút hoặc cử chỉ trên Poco X3. Chưa đóng gói hoặc phát hành.

## Build và kiểm thử ngày 08/12/2026 (RTL-ANDROID-UI-02)

> Bản lưu cũ (1.0.0–2.0.1 và mockup): xem [docs/verification-archive.md](docs/verification-archive.md).

## Android UI, UX & App Branding (`task/RTL-ANDROID-UI-02`)

- **Build APK local**: `gradle -p android :app:assembleDebug` thành công (`BUILD SUCCESSFUL in 59s`, 35 tác vụ thực thi, 0 lỗi), tạo ra `android/app/build/outputs/apk/debug/app-debug.apk` dung lượng `2.5 MB`.
- **Server regression tests**: `python3 -m unittest discover -s server -v` đạt `13/13` (`OK`).
- **Tài nguyên logo & icon**: đã chuẩn hóa mẫu số 2 thành SVG (`docs/branding/logo-sample-2.svg`, `logo-sample-2-foreground.svg`), Android Vector Drawable (`ic_app_logo.xml`, `ic_launcher_background.xml`, `ic_launcher_foreground.xml`), Adaptive Icon (`mipmap-anydpi-v26/`) và legacy PNG (`mdpi` → `xxxhdpi`), gắn vào `AndroidManifest.xml`, `ParentActivity`, và `LockService`.
- **Giới hạn môi trường kiểm thử**: VM không có `/dev/kvm` và chưa cài Android emulator system image, nên chưa chạy live UI/IME/animation/RAM/CPU trên thiết bị hoặc emulator Android thật. Ảnh đối chiếu và GIF animation trong `docs/ui-preview/` là bản render minh họa theo thông số bố cục thực tế trong mã nguồn.

## Phát hành chung (06/12/2026)

- Đã kiểm tra cú pháp hai workflow và chạy thử script đóng gói với tệp giả. OpenSSL xác minh cả hai manifest, PowerShell kiểm tra chữ ký Windows và từ chối SHA-256 khác manifest. 12 kiểm thử Python đạt. Chưa tạo khóa phát hành thật, build APK mới, kích hoạt workflow hoặc phát hành ba thành phần.

## Windows x64 xem thử và OTA

- Kiểm tra mã WinForms và PowerShell cho OTA bất biến: nhận đúng một EXE hợp lệ, từ chối Release có thể sửa, nhiều EXE, thiếu SHA-256, sai repo và tệp bị sửa. Chưa chạy OTA đầu cuối trên Windows. API GitHub trả 403 khi bật cài đặt bất biến từ kết nối Codex.
- Đã kiểm tra mockup ở 390, 768 và 1280 px. Đã thử cảnh báo, xác nhận hoặc hủy cập nhật và hộp xác nhận tắt máy trên Chromium.
- Đã kiểm tra cú pháp PowerShell và 12 kiểm thử Python. Đã tạo client Windows x64 dạng một tệp thực thi kèm runtime, đóng ZIP cùng `autoupdate.bat`, script OTA, cấu hình mẫu và tài liệu.
- ZIP chưa ký Authenticode. Chưa chạy client, UAC, Task Scheduler hoặc OTA và khôi phục đầu cuối trên Windows thật. Chưa đăng GitHub Release.

## Windows 1.0.0 và thống kê ứng dụng

- Kiểm tra biên dịch mã WinForms với .NET 8 và mã Kotlin với SDK 34. Bộ kiểm tra Kotlin về đồng hồ, URL và nhịp thử lại đều đạt. Chưa tạo tệp cài hoặc phát hành.
- 12 kiểm thử Python đạt, gồm phép tính YouTube khoảng 10 phút, đổi ứng dụng, bỏ qua khoảng mất dữ liệu, xác nhận trùng và khôi phục trạng thái sau khi máy chủ khởi động lại.
- Đã dùng client giao thức C# báo cáo vào máy chủ loopback, mở lại hàng đợi từ đĩa, xác nhận xóa đúng mốc đã lưu và xem kết quả trên dashboard Chromium. Chưa chạy WinForms, tác vụ đăng nhập, nhiều màn hình và tắt máy trên Windows thật. Chưa đo RAM/CPU hoặc xác minh cảnh báo trên thiết bị Android thật.

## Mã nguồn 2.1.0

- Rà lại tài nguyên Android: chỉ cập nhật mỗi giây khi ô đếm đang hiện, dùng một lịch hết giờ khi ô đếm bị ẩn, gửi một yêu cầu tại một thời điểm và giãn thử lại tối đa 240 giây khi mạng lỗi. Luồng I/O cài đặt dừng theo vòng đời màn hình. Kiểm tra Kotlin, `PollPacingCheck`, bộ kiểm thử đồng hồ/URL và 11 kiểm thử Python đều đạt. `aapt` xác nhận APK có sẵn vẫn là 2.0.1 (versionCode 4), còn thay đổi này nằm trong nguồn 2.1.0 (versionCode 5). ADB không có thiết bị kết nối để đo RAM, CPU hoặc kiểm tra rò rỉ lúc chạy.
- Đã chạy 11 kiểm thử Python, gồm chu kỳ liên lạc tương thích APK cũ, hàng đợi OTA, từ chối đường dẫn lạ trong gói và khôi phục phiên bản khi kiểm tra sức khỏe thất bại.
- Đã chạy máy chủ loopback và Chromium với thiết bị mô phỏng ghép nối qua HTTP. Dashboard nhận bản APK và chu kỳ 30 giây, từ chối yêu cầu OTA sai origin và hiển thị trạng thái thiếu khóa cấu hình.
- Đã kiểm tra mã Kotlin bằng SDK 34 và chạy bộ kiểm thử độc lập cho đồng hồ và URL. Chưa tạo APK, gói phát hành hoặc GitHub Release. Chưa xác minh trình cài Android, cảnh báo Đồng hồ, lệnh tạm dừng media và hướng màn hình trên thiết bị thật. Chưa chạy cập nhật có chữ ký trên TX3.


# Kiểm thử ngày 14/12/2026

- Sau OTA, chế độ không khóa đạt 19/19 kiểm thử server. Node mô phỏng ghi lỗi và lượt sử dụng không khóa, kiểm tra tương thích HMAC và chạy lại kiểm thử Personal Hub. Chưa triển khai Google thật, chưa phát hành thay đổi này qua OTA.

- Sau OTA, kiểm thử Node xác nhận bộ nhận lưu hơn 100 lượt và vẫn giới hạn 100 lỗi. Mô phỏng lượt cũ qua giao thừa, gửi trùng và dữ liệu Hub 522 lượt trên hai máy. Kiểm thử Chromium 375 và 1280 px với dữ liệu mô phỏng. Chưa triển khai vào tài khoản Google thật.

- Đã phát hành server 2.2.0 và Windows 1.1.0 từ bd00b19, Android 2.2.4 (11) từ c0ab3f0 sau khi thêm cấp thời gian trong Cài đặt. Cả ba release đều immutable và có đủ tệp. APK tải lại khớp SHA-256 trên GitHub, cùng chứng chỉ với 2.2.3 và có hai nhãn cấp thời gian trong DEX. Đã so khớp nội dung gói server với mã nguồn. Quy trình phát hành kiểm tra khóa OTA và chứng chỉ Windows so với bản trước. Chưa cài lên thiết bị thật hay triển khai Apps Script.

- Thời lượng ứng dụng · 18/18 kiểm thử server đạt. Mô phỏng 30 phút mẫu cho lệnh 5 và 10 phút qua hai lượt, gửi trùng và khởi tạo lại server. Đổi ứng dụng, tạm dừng và kết nối lại cho kết quả 8,5 giây và 8 giây. Node kiểm tra giới hạn riêng 100 lượt và 100 lỗi, bản tin cũ và gửi trùng. Biên dịch Android SDK 34 và .NET 8 đạt, TimerStateCheck và PollPacingCheck đạt. Chưa đo sai số trên thiết bị thật hoặc Google Sheets thật.

- Báo cáo lỗi Google Web App · 16/16 kiểm thử server đạt, gồm chữ ký, phản hồi sai, timeout và không lưu ID báo cáo vào tệp trạng thái. Node mô phỏng 105 báo cáo của hai máy, giữ 100 dòng mới nhất, không nhân đôi khi gửi lại, từ chối chữ ký sai và yêu cầu quá hạn. Kiểm tra cú pháp dashboard đạt. Kotlin SDK 34, TimerStateCheck, PollPacingCheck và biên dịch Windows .NET 8 đạt. Chưa triển khai Apps Script hoặc chạy xuyên suốt trên Google và thiết bị thật.
- Sau khi tách trạng thái công tắc trợ năng và kết nối dịch vụ, chạy lại AAPT2, biên dịch Kotlin SDK 34, TimerStateCheck và PollPacingCheck đều đạt. Chưa kiểm tra trực tiếp trên MIUI. Khi tái hiện, đối chiếu giờ mất kết nối với mục Thiết lập → Xem lần dừng ứng dụng gần nhất (Android 11 trở lên). Android có thể ngắt dịch vụ mà tiến trình vẫn chạy.
- AAPT2 xử lý tài nguyên và manifest, Kotlin biên dịch với SDK 34. TimerStateCheck và PollPacingCheck đạt. Mô phỏng khôi phục lượt tạm dừng trước và sau khi bật màn hình, giữ chính xác 12.345 ms rồi hết giờ.
- ADB không thấy thiết bị. Chưa thử ROM thật, mất mạng, dịch vụ bị dừng khi ngủ, xác nhận OTA hoặc thao tác ba nút và cử chỉ.

- Trước khi ký Android 2.2.4 (11), server 2.2.0 và Windows 1.1.0, chạy lại 18 kiểm thử server, kiểm tra cú pháp dashboard, mô phỏng Google và Hub, biên dịch .NET 8, Kotlin SDK 34 và hai bộ kiểm thử Kotlin. Tất cả đạt.


# Android sau 2.2.4 · 14/12/2026

- Kotlin và tài nguyên Android biên dịch với SDK 34. TimerStateCheck và PollPacingCheck đạt. Mô phỏng mạng con IPv4 /24 và /30, địa chỉ khác mạng, IPv6, HTTPS, đổi mạng sau lỗi liên tiếp và lỗi của yêu cầu đang chạy khi đổi mạng. Có kiểm tra tạm dừng đồng hồ khi tắt màn hình.
- Chưa thử đường truyền thực tế qua VPN, Wi-Fi, chế độ chặn kết nối ngoài VPN hoặc nhận lệnh khóa trên thiết bị. Chưa đóng gói APK hay phát hành thay đổi này.

# Server 2.2.1 · 14/12/2026

- 19/19 kiểm thử server đạt, gồm chuyển tiếp không khóa, chữ ký HMAC khi đã cấu hình, gửi lại sau timeout và xác nhận phản hồi. Kiểm tra cú pháp dashboard đạt.
- Mô phỏng Node của Google Apps Script và Personal Hub đạt, gồm giới hạn 100 lỗi, lưu hơn 100 lượt, kiểm tra 522 lượt trên hai máy và thống kê qua giao thừa theo giờ Việt Nam.
- Chưa kiểm tra thực tế trên TX3 và tài khoản Google. Android và Windows không thay đổi.
# Server 2.2.2 và Android 2.2.5 · 14/12/2026

- OTA server 2.2.2 và Android 2.2.5 (12) từ 996e9bf đã công bố dưới dạng immutable. Đã tải lại, đối chiếu mã băm và chữ ký với khóa cũ, so sánh đủ 8 tệp server và kiểm tra hai nhãn đồng hồ, Wi-Fi trong APK.
- Server đạt 20/20 kiểm thử. Mô phỏng xác nhận Google, timeout, gửi sai URL, giữ cấu hình cũ, lưu qua khởi động lại, tắt chuyển tiếp và giới hạn API theo cổng, Origin.
- Chromium ở 375 và 1280 px với API mô phỏng kiểm tra lỗi, lưu, gửi thử, tắt và chiều rộng trang. Kiểm tra cú pháp JavaScript đạt.
- Biên dịch Kotlin SDK 34, TimerStateCheck và PollPacingCheck đạt, gồm tắt màn hình, kết nối lại, đổi tuyến khi yêu cầu đang chạy và chọn mạng con IPv4.
- Chưa kiểm tra trực tiếp với Google Sheets, TX3, WARP, màn hình đồng hồ và hộp thoại nhập mã trên thiết bị thật.
# Server 2.2.3 · 14/12/2026

- 20 kiểm thử Python đạt. Node kiểm tra cú pháp dashboard và mô phỏng Receiver, gồm tên máy, dữ liệu cũ, giới hạn lỗi, lượt gửi lại và qua nửa đêm.
- Chromium 375 và 1280 px với API giả lập chuyển giữa hai máy có cùng số lượt và thời lượng, kiểm tra tên trong bảng và thao tác Google Sheets.
- Chưa thử trên máy thật hoặc tài khoản Google của người dùng.
# Lõi chung và báo cáo theo thiết bị · Chưa phát hành

- 21 kiểm thử Python đạt. Receiver Node kiểm tra xác thực, gộp lỗi, nhận lại cùng ID, bỏ lỗi mạng, vượt giờ, giới hạn 100 dòng lỗi và dữ liệu qua nửa đêm.
- Kotlin SDK 34 biên dịch đạt, còn cảnh báo SOFT_INPUT_ADJUST_RESIZE. TimerStateCheck, PollPacingCheck và cùng nhóm kiểm thử lõi trên .NET 8 đạt. Windows Debug biên dịch đạt. Đã kiểm tra đồng bộ mã sinh.
- Chromium dùng dữ liệu giả ở 375 và 1280 px cho TX3 và Hub. Hub kiểm thử Node với 522 lượt, 2 máy và ranh giới năm.
- Chưa thử trên thiết bị, WinForms thực tế hay triển khai tới tài khoản Google. Dịch vụ bị dừng hoàn toàn chỉ báo được khi kết nối lại. Chưa đóng gói, ký hoặc phát hành OTA.

# Server 2.2.4 · Đồng bộ thiết bị và lịch sử

- 23 kiểm thử Python đạt. Dùng bộ nhận giả lập để thử tự gửi tên máy khi khởi động, đổi tên ngoại tuyến, đọc lại 12 lượt từ ổ đĩa sau khởi động, lỗi mạng rồi gửi lại theo đợt 5, 5, 2 và kiểm tra không có token trong dữ liệu.
- Node kiểm thử Receiver với cùng mã lượt trên hai máy, nhận trùng, thứ tự cũ, đổi tên, số phút cấp và thời điểm gốc. Kiểm thử Hub xác nhận tên Devices ưu tiên cho lịch sử và máy ngoại tuyến.
- Chromium tại 375 và 1280 px với API giả lập kiểm tra hai nút đồng bộ, bộ đếm tiến độ, lưu URL, gửi thử và tắt. Kiểm tra cú pháp app.js đạt.
- Chưa vận hành trên TX3 và Google Sheets thật, chưa đo chu kỳ 6 giờ thực tế. Không thay đổi Android hoặc Windows trong lần này.

# Giao diện client Android và Windows · Chưa phát hành

- Android SDK 34, JDK 17, aapt2 và Kotlin biên dịch tài nguyên và mã nguồn thành công. TimerStateCheck và PollPacingCheck đạt. Có cảnh báo API SOFT_INPUT_ADJUST_RESIZE cũ.
- Windows WinForms .NET 8 Debug biên dịch trên Linux, không lỗi hoặc cảnh báo. Kiểm tra đồng bộ mã sinh và chạy bộ test lõi C# đạt. Hai nền tảng kiểm tra mốc trùng, giảm, cắt qua nửa đêm và chu kỳ khi ngủ.
- Kiểm thử .NET tạm với lớp DailyUsage và thư mục dữ liệu trống qua hai lượt, khoảng không có ứng dụng và mốc trùng. Sau khi đọc lại, hai ứng dụng đạt lần lượt 50 và 10 giây như dự kiến.
- Chưa chạy giao diện native, đo pin, kiểm tra tắt mở màn hình, VPN, trợ năng hoặc OTA trên thiết bị thật. Chưa đóng gói, ký hay phát hành.

## Windows Lite chính dùng Desktop Runtime 8 x64 cài riêng

- Biên dịch Debug .NET 8 và kiểm thử lõi C# đạt. Đọc YAML và phân tích cú pháp PowerShell thành công.
- PowerShell với thư mục runtime giả lập từ chối bốn trường hợp thiếu runtime, chỉ có Core, Desktop 9 và Desktop 8 preview. Chấp nhận Core và Desktop 8.0.5.
- Chưa kiểm tra registry, Task Scheduler và chuyển bản OTA trên Windows thật. Chưa đóng gói hoặc đo kích thước EXE.

# Ghép tự động qua LAN · Chưa phát hành

- 23 kiểm thử Python đạt, gồm nhận diện, chữ ký, chống phát lại, trả tên máy và tương thích Bearer. Đã đối chiếu hai gói truy vấn SRV của client với hàm trả lời mDNS.
- Android SDK 34 biên dịch Kotlin và tài nguyên, TimerStateCheck và PollPacingCheck đạt. Có cảnh báo SOFT_INPUT_ADJUST_RESIZE cũ.
- Windows .NET 8 Debug và kiểm thử lõi C# đạt. Thử lớp Discovery C# với địa chỉ loopback đã biết và server Python thật, xác minh và ghép máy thành công.
- PowerShell kiểm tra cú pháp và mô phỏng lưu, hoàn tác khi đăng ký tác vụ lỗi với cấu hình mới và cũ.
- Chưa thử multicast qua router, TX3, WARP, giao diện native, UAC, DPAPI, Task Scheduler và OTA trên máy thật.

# 2.3.0 · Kiểm thử mã nguồn, chưa phát hành

- 25 kiểm thử Python đạt, gồm mô phỏng đổi IP, mất giao diện LAN, tên máy sau đổi, mã xác thực hết hạn và chống phát lại.
- Thử lớp Discovery C# với server Python qua loopback 3 lần. Mỗi lần ghép và đồng bộ 4 lượt, nhận tên mới và ghi nhận 2 yêu cầu identify. Sau khi tái hiện lỗi dùng lại kết nối đã đóng, server gửi Connection close rõ ràng.
- Kotlin, tài nguyên Android SDK 34, TimerStateCheck và PollPacingCheck đạt. Cảnh báo SOFT_INPUT_ADJUST_RESIZE cũ. Lõi chung đã thử mất tiến trình, hết hạn, tạm dừng và khác lần khởi động.
- Windows .NET 8 Debug biên dịch không lỗi hoặc cảnh báo. Kiểm tra mã sinh, kiểm thử lõi C# và kiểm tra tên 5 tài nguyên nhúng đạt.
- PowerShell phân tích cú pháp và mô phỏng 5 trường hợp runtime, lưu và hoàn tác cấu hình, tác vụ thiếu, có sẵn và sai đường dẫn.
- Chưa chạy trên TX3, MIUI, Lenovo hay Windows thật. Chưa đo pin hoặc kiểm tra multicast, WARP, DPI, DPAPI, UAC, WinGet, Task Scheduler, nâng cấp và rollback thật. Chưa đóng gói hoặc ký.

- Dashboard trên Chromium 375 và 1280 px với API giả lập đạt kiểm tra mở và thu gọn Nâng cao, giữ URL, hủy hộp thoại cập nhật và khôi phục phiên bản sau lỗi HTTP 503.


# RTL-UNIFIED-FINALIZATION-01 · 17/12/2026 · HOLD

## Kiểm thử local

- Baseline d957dac có 30/30 kiểm thử server đạt. Sau thay đổi, `python3 -m unittest discover -s server` đạt 45/45. Có log cảnh báo Google Web App trong tình huống mô phỏng lỗi. `node google/test.cjs`, `node --check server/web/app.js`, `python3 scripts/sync-core.py --check` và `git diff --check` đạt.
- Mô phỏng hai máy cùng ví, một giao dịch 30/30 thành công, hai giao dịch 15/30 cùng thành công, ACK lặp và thất lạc, nạp lại trạng thái, chuyển máy, chấm lặp, đổi ngày UTC+7, lệnh phụ huynh, lỗi ghi và rollback trước khi thay tệp. Có kiểm thử dữ liệu cũ, Unicode, công thức bảng tính, nhập lặp và không phát thưởng từ JSON.
- Dùng bản sao Cambridge trên main b83e051 bên ngoài repo. Tạo 100 lượt đầu cho mỗi bộ. Cả 200 có 10 từ khác nhau, đáp án xuất hiện đúng một lần trong danh sách lựa chọn. Bộ thiếu nhi đúng mẫu 3/4/3. Cả hai bộ có đủ sáu dạng và chọn nghĩa trong toàn bộ mẫu. Chưa kiểm duyệt ngữ nghĩa từng phương án.
- Chromium headless với dữ liệu mô phỏng, năm tab, viewport 320/768/1200 px, chọn sáu biến thể và kiểm tra lưu sau reload. Không phát hiện nút, ô nhập, select, section hoặc nav vượt cạnh phải. Chromium với server HTTPS tạm trên loopback đã tạo hồ sơ, gán thiết bị mô phỏng, bật học, xuất và nhập JSON, gửi 45 phút và kiểm tra lệnh chờ. Một lần chờ gán máy quá 3,5 giây. Đã khóa lựa chọn lúc tải và lọc phản hồi cũ. Hai lần chạy cuối đạt với timeout kiểm thử 8 giây. Chưa đo độ trễ TX3.
- Sáu bảng màu trùng token cơ bản. test_palette kiểm tra 96 cặp màu, ngưỡng 4,5 cho chữ và 3 cho viền. Chưa xác nhận WCAG AA cho toàn màn hình.
- Android dùng AAPT2 8.2.2, android.jar SDK 34 chính thức, ECJ và K2JVMCompiler 1.9.22, đích JVM 17. Biên dịch tài nguyên và mã đạt, một cảnh báo SOFT_INPUT_ADJUST_RESIZE. TimerStateCheck và PollPacingCheck chạy độc lập đạt, gồm Endpoint và WakeRecovery. Không đóng gói APK.
- Windows chạy `dotnet build windows/TimerLock.Windows.csproj -p:EnableWindowsTargeting=true` trên Linux với .NET SDK 8.0.428, Debug đạt, 0 lỗi và 0 cảnh báo. Không chạy WinForms thực tế.

## Hiệu năng và giới hạn

So sánh d957dac và bản đã cache membership. Mỗi lần dùng tiến trình Python mới, cùng danh mục main và 3 máy chưa gán, gọi DeviceRegistry.list 100 lần. Trung vị 3 lần đo CPU process_time giảm từ 272,95 xuống 106,55 ms. RSS đỉnh trung vị 16.880 và 16.504 KiB. Kích thước tổng server.py, devices.py và ba tệp Web tăng từ 99.032 lên 138.822 byte. Đây là kích thước mã nguồn. Phép đo không bao gồm hồ sơ dài hạn, mạng, tiêu thụ pin hay gói cài đặt.

Mỗi câu ghi tệp nháp nhỏ, hồ sơ đầy đủ vẫn được ghi lại ở đầu và cuối lượt. Cần đo tăng trưởng lịch sử, CPU, RAM và tải nền trên TX3 thật. Chưa có thiết bị Android, Windows hoặc TX3 để nghiệm thu mất điện, màn hình tắt, kết nối lại, TTS, DPI, phóng to, trợ năng, xác thực qua cấu hình quản trị thật và phiên bản client cũ. Xem checklist và quy trình phục hồi trong docs/implementation-handoff.md.

# Android RC3 · 2.3.93 · Chưa nghiệm thu giao diện

Bản tích hợp `c627c93` trên `task/RTL-RC3-UI-FIDELITY` kết hợp `rc` tại `6e947ec` với phần kết quả từ `92d11e3`. So với rc, chỉ mã trong `ParentActivity.finishStudy()` thay đổi. Giữ bản sửa đồng bộ thưởng và poll `08420f5`.

## Điều chỉnh tiếp theo trên `task/RTL-RC3-ANDROID-UI-CORRECTION-02`

Từ `8e79dcf`, Android và phần tạo đề tương tác Server chuyển ghép cặp sang Chọn nghĩa. Kiểm tra đề 10 từ, ba lựa chọn không trùng, kho nhỏ, tiếp tục bài, trả lời sai, gửi lại và số dư thưởng. Không chụp ảnh theo yêu cầu mới.

Sau `9013dae`, chỉ thay Android và tài liệu. Nút nổi, bảng liền mạch, Chọn nghĩa A/B/C, Điền chữ nhập đủ từ và thông báo phản hồi mới. Chưa kiểm chứng hiển thị và thời lượng thực tế trên thiết bị.

## Phạm vi

- Điểm và thưởng cùng nhóm, số lượng tách khỏi nhãn thống kê. Từ và nghĩa trên hai dòng. Tablet đọc theo hàng 1–2, 3–4. Nút cuối xếp dọc nếu không đủ chiều rộng.
- Android và Server 2.3.93, Android versionCode 17. Không sửa HTML, API, workflow hay logic chấm điểm.
- [Hồ sơ QA cũ](docs/qa/rc3-android-ui/VISUAL-QA.md) thuộc bản trước tích hợp. Chưa kiểm tra trực quan APK tích hợp. Chưa xác minh toàn bộ hành trình TX3, trợ năng, media và OTA trên thiết bị.
- [Lịch sử RC2](docs/verification-archive.md)

## Kiểm tra local

Sau `92c2c5e`, cập nhật nút phát âm. Đã build lại APK, chạy lại kiểm thử Kotlin và kiểm tra tài nguyên loa trong APK. Chưa kiểm tra phát âm trên thiết bị. Kết quả Server bên dưới từ lần trước.

- Build bằng `android/build-local-rc.sh` với SDK 34, xác minh chữ ký thử nghiệm v3 và metadata APK đạt. Còn cảnh báo SOFT_INPUT_ADJUST_RESIZE đã lỗi thời.
- SHA-256 APK thử nghiệm `208821c52cee8053a0dcff15d30ed3090ad4eae6c0a157c9a1ca0378098b0bd7`.
- 200 đề ngẫu nhiên trên young và b1, gồm cả hồ sơ có từ đến hạn ôn, đều đủ 10 câu và không lặp lựa chọn giữa các câu Chọn nghĩa.
- SpellingCheck đạt với từ ngắn, dài, sai từng vị trí, 100 giá trị khởi tạo gợi ý và các mốc 500/1500/2000 ms.
- TimerStateCheck, PollPacingCheck, 47/47 kiểm thử Server, `scripts/sync-core.py --check`, `scripts/rc-version.sh` và `git diff --check` đạt.

## Android và Server RC4 · 2.3.94

- Hồ sơ lịch sử từ nhánh `docs/rc4-handoff`: [kiểm chứng bản RC4](https://github.com/blamag999/remote-timer-lock/blob/928dedc5b613c751d0d0fe3e9bcaf28b3eb969b2/VERIFICATION.md), [bàn giao và quy tắc tài liệu](https://github.com/blamag999/remote-timer-lock/blob/928dedc5b613c751d0d0fe3e9bcaf28b3eb969b2/docs/implementation-handoff.md).
- Workflow 50428100490, nguồn `8e512bb5`: phát hành Android code 18 và Server. Hồ sơ RC4 không có Visual PASS trên thiết bị. Không dùng chính sách phiên bản hoặc câu chữ cũ tại mốc này thay cho chuẩn hiện hành.
