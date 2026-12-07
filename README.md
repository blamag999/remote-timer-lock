# Remote Timer Lock

Đóng góp vào dự án: xem [quy tắc làm việc](AGENTS.md) và [kết quả kiểm thử](VERIFICATION.md).

Mở [mockup bố cục đề xuất cho APK 2.0.1](docs/android-mockup.html) trong trình duyệt để xem vùng nội dung căn giữa trên khung 10 inch dọc/ngang và khung nhỏ dọc. Chọn trạng thái, tăng cỡ chữ hoặc thử bàn phím mẫu ở màn hình xác nhận.

Trong **Cài đặt phụ huynh**, tab **Thiết lập** có mục chỉnh chu kỳ 10–120 giây. Tab **Khóa & Cập nhật** có danh sách ứng dụng để thêm hoặc xóa ngoại lệ, tùy chọn tạm dừng media và OTA theo yêu cầu. Các thao tác dùng dữ liệu mô phỏng.

Mockup Android và luồng thao tác đã được chốt tại commit `f3aca64`. Mở trực tiếp [mockup dashboard web](docs/web-mockup.html) trong trình duyệt để duyệt thông tin thiết bị và **Cập nhật máy chủ**. CSS và JavaScript được nhúng trong tệp HTML. Mục **Kịch bản mô phỏng** cho phép thử cập nhật thành công hoặc khôi phục bản trước.

Web phụ huynh cấp thời gian cho những máy tính bảng Android 9 trở lên đã đăng ký. Khi nhận lượt, máy hiện **Bạn được dùng trong … phút**. Bộ đếm chỉ chạy sau khi người dùng bấm **Bắt đầu**. Trong lượt dùng, đồng hồ thu nhỏ ở góc trên. Khi hết giờ hoặc nhận **Khóa ngay**, máy hiện **Hết thời gian** và khóa.

## Tính năng nguồn 2.1.0

- Trên APK, **Thiết lập → Điều khiển từ xa** có chu kỳ mặc định 30 giây, tùy chỉnh 10–120 giây theo từng máy. Dashboard hiển thị bản APK, chu kỳ và lần liên lạc cuối. Máy dùng APK cũ vẫn kết nối với chu kỳ đang có.
- Trong **Khóa & Cập nhật**, chọn ứng dụng ngoại lệ từ danh sách ứng dụng trên máy. Tạm dừng media khi khóa cần cấp quyền truy cập thông báo, chỉ áp dụng cho phiên media hỗ trợ lệnh tạm dừng và không tự phát lại.
- Cả APK và server chỉ tìm bản phát hành khi người quản trị bấm **Kiểm tra cập nhật**. APK tìm `timer-lock-android-vX.Y.Z.apk` trong bản Release ổn định mới hơn và còn hỗ trợ tên cũ `remote-timer-lock.apk`. APK kiểm tra tên gói và chữ ký, sau đó yêu cầu xác nhận cài đặt trên Android.
- Trên TX3, lần cài đầu có thể truyền `RTL_RELEASE_PUBLIC_KEY` trỏ đến PEM khóa công khai. Server đọc `rtl-server.json`, `rtl-server.json.sig` và `timer-lock-dashboard-vX.Y.Z.tar.gz` (tên cũ `rtl-server.tar.gz` vẫn được hỗ trợ). Manifest gồm `tag`, `version` và `sha256`. Chữ ký rời dùng OpenSSL SHA-256. Gói chứa `server.py`, `controller.py`, `devices.py`, `updates.py`, `VERSION` và ba tệp `web/index.html`, `web/app.js`, `web/style.css`. Bản OTA phải giữ tương thích định dạng trạng thái để có thể khôi phục.
- Worker systemd chỉ chạy khi dashboard gửi yêu cầu. Sau khi xác minh và đổi phiên bản, worker khởi động lại, kiểm tra phiên bản và API thiết bị. Khi kiểm tra lỗi, worker chuyển lại phiên bản trước. Cấu hình và trạng thái nằm ngoài thư mục phiên bản.

## Thời lượng ứng dụng ước tính

- Mỗi lần liên lạc định kỳ, client Android hoặc Windows gửi mã lượt, mã báo cáo, mốc lấy mẫu và tên ứng dụng đang hiển thị nếu màn hình đang bật và lượt đang chạy. Dùng nhịp liên lạc sẵn có. Client không cần đo thời lượng từng ứng dụng hay lưu mọi lần chuyển cửa sổ.
- Máy chủ cộng khoảng giữa hai mốc hợp lệ liên tiếp của cùng thiết bị và lượt vào ứng dụng ở mốc trước. Ví dụ, nhịp 30 giây báo YouTube từ 00:00 đến 09:30, rồi báo Chrome ở 10:00, thì chốt YouTube khoảng 10 phút và bắt đầu tính Chrome từ 10:00. Những lần chuyển ứng dụng giữa hai mốc có thể bị bỏ qua.
- Mốc đầu tiên chỉ mở khoảng tính. Chỉ cộng tối đa một chu kỳ cho mỗi cặp báo cáo. Ngắt khoảng tính khi mất liên lạc, tắt màn hình, khóa hoặc kết thúc lượt. Khi nhận lại báo cáo trùng, máy chủ xác nhận theo cùng mã và không cộng lại. Nếu phải gửi lại, giữ mốc lấy mẫu gốc để thời gian chờ gửi không làm tăng thống kê.
- Dashboard hiển thị **thời lượng ước tính theo lượt**. Dữ liệu chỉ gồm tên ứng dụng và thời lượng ước tính, không thu thập URL, tên video, nội dung màn hình hoặc thời gian phát nền. Hàng đợi cục bộ giữ tối đa 128 mốc và gửi tối đa 16 mốc mỗi lần. Khi mất mạng quá lâu, mốc cũ nhất có thể bị bỏ. Máy chủ không nối thời lượng qua mốc bị thiếu.

## Windows

Mã nguồn client ở [windows/](windows/README.md). Dùng cùng URL API thiết bị và một token riêng cho mỗi PC. APK và Windows cảnh báo trước 5 phút và 1 phút. Màn hình chặn Windows có thêm nút **Tắt máy**.

## Thiết lập ký và phát hành chung

Nếu đã cài GitHub CLI, JDK và OpenSSL trên máy cá nhân, cách nhanh nhất là đăng nhập bằng tài khoản quản trị repo (`gh auth login --hostname github.com --web`), rồi chạy từ checkout:

```sh
bash scripts/setup-release-secrets.sh "$HOME/TimerLockSigning"
```

Script kiểm tra quyền trước khi tạo khóa, tạo `release-signing` giới hạn vào `main` nếu chưa có, rồi tải bốn secret ký lên GitHub. Script dừng nếu phát hiện một trong bốn secret đã tồn tại. Giữ thư mục sao lưu mới ở nơi riêng tư, vì GitHub không trả lại giá trị các secret đã nạp.

Trên máy tin cậy, chạy `sh scripts/create-release-keys.sh DUONG_DAN_THU_MUC_MOI` với JDK, OpenSSL và Git. Chọn thư mục ngoài repo và sao lưu khóa riêng cùng mật khẩu. Android dùng khóa `android-signing.p12`. Máy chủ và Windows dùng chung khóa ký manifest `release-private.pem`. Bản cài nhận phần công khai tương ứng.

- **Android:** cài thủ công APK đầu tiên ký bằng khóa mới. Thiết bị đang dùng APK ký bằng khóa khác cần gỡ bản cũ và ghép lại nếu không tìm được khóa cũ. Các bản OTA tiếp theo dùng lại khóa mới.
- **Máy chủ:** dùng gói `dashboard-bootstrap` để cài lần đầu có OTA. Khi cài, truyền `RTL_RELEASE_PUBLIC_KEY` trỏ tới `release-public.pem` trong gói sau khi đối chiếu với khóa công khai trên máy tạo khóa. Khi nâng cấp máy đang dùng, chỉ truyền `RTL_DEVICE_BIND` nếu muốn đổi địa chỉ nghe API.
- **Windows:** dùng ZIP chung chứa `release-public.cer`, script và EXE. Giữ CER trong thư mục cài đặt được admin bảo vệ. CER chỉ dùng để kiểm tra manifest OTA, không cần nhập vào kho chứng chỉ tin cậy Windows. So sánh khóa công khai trong CER với `release-public.pem` gốc trước khi cài.

Trong GitHub Environment `release-signing`, đặt `ANDROID_SIGNING_P12_B64` và `RELEASE_SIGNING_KEY_B64` là Base64 của hai tệp khóa riêng, cùng `ANDROID_SIGNING_PASSWORD` và `RELEASE_SIGNING_PASSWORD`. Chỉ khi cần workflow tự Publish, thêm `RELEASE_POLICY_TOKEN` có quyền **Administration: Read** cho repo để xác nhận Immutable Releases trước khi phát hành. Giới hạn môi trường vào `main`.

Chạy **Package or publish all components** trên `main`. Mặc định workflow tạo artifact `timer-lock-all` để kiểm tra. Chọn **publish** khi đã cho phép tạo Release bất biến chứa cả ba thành phần. Tag dùng phiên bản Android và server, hiện cùng `2.1.0`. Windows có phiên bản riêng, hiện `1.0.0`. Khi phát hành bản mới, tăng phiên bản và `versionCode` của APK, tăng phiên bản server và tăng phiên bản Windows nếu muốn Windows nhận cập nhật. Giữ cùng khóa ký xuyên các lần phát hành.

## 1. Cài máy chủ trên Armbian TX3 Mini

Cần Python 3.8 trở lên, systemd 247 trở lên và Tailscale đã đăng nhập trên TX3. Giải nén gói trên TX3, vào thư mục có `server`, rồi chạy. Thay các giá trị viết hoa bằng cấu hình của bạn trước khi chạy.

```sh
sudo RTL_DEVICE_BIND=IP_LAN_CUA_BAN sh server/install.sh
systemctl status remote-timer-lock --no-pager
sudo ss -ltnp
sudo tailscale serve status
```

Cổng web phải nghe tại `127.0.0.1:8765`, còn API thiết bị nghe tại `IP_LAN_CUA_BAN:8766`. Tập lệnh giữ cấu hình, token, lịch sử và bộ đếm lệnh hiện có. Nếu đã có Tailscale Serve trỏ đến `127.0.0.1:8765`, giữ cấu hình đó. Khi thiết lập mới, chọn một cổng HTTPS còn trống:

```sh
sudo tailscale serve --bg --https=CONG_HTTPS_CUA_BAN http://127.0.0.1:8765
sudo tailscale serve status
```

Mở URL HTTPS quản trị của bạn trên thiết bị phụ huynh đã kết nối Tailscale. Giới hạn cổng quản trị cho thiết bị của phụ huynh vì web không yêu cầu mật khẩu. Máy tính bảng dùng Wi-Fi LAN và truy cập API HTTP cổng 8766.  [Quyền Tailscale theo cổng](https://tailscale.com/docs/features/access-control/grants/grants-explained) [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve)

Trong **Quản lý thiết bị**, đặt tên tối đa 32 ký tự và tự đặt token gồm chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang. Một token chỉ được ghép với một bản cài APK tại một thời điểm. APK chỉ chấp nhận HTTP khi máy chủ là địa chỉ IPv4 LAN riêng dạng số. Token truyền qua kết nối LAN HTTP không được mã hóa. Nếu cần dùng HTTPS cho APK, ứng dụng vẫn hỗ trợ URL HTTPS.

**Xem token** chỉ có trên web quản trị. Server lưu token để có thể hiện lại, trong thư mục trạng thái systemd chỉ dành cho dịch vụ và quản trị hệ thống. Bảo vệ quyền truy cập dashboard và bản sao lưu. Khi cần cài lại APK sau khi xóa dữ liệu, chọn thiết bị, bấm **Gỡ kết nối**, xác nhận, rồi nhập lại token trên bản cài mới. Lệnh chờ bị hủy. Một lượt đã bắt đầu trên máy đang ngoại tuyến có thể tiếp tục đến hạn hoặc đến khi máy liên lạc lại. Biểu tượng liên kết xanh/đỏ cạnh ô chọn cho biết token đã/chưa được ghép. **Trực tuyến / Ngoại tuyến** cạnh **Khóa ngay** là trạng thái liên lạc.

Cập nhật bằng cách chạy lại `sudo sh server/install.sh` từ bản mã mới. Nâng cấp từ 1.1.0 nhập token cũ vào thiết bị mặc định và giữ bộ đếm lệnh. Cài APK 2.0.1, đổi URL sang cổng thiết bị LAN và bấm **Hoàn tất cài đặt** để ghép token. Nếu giữ URL cũ, máy vẫn khóa và không nhận lệnh mới. Có thể xem nhật ký bằng `sudo journalctl -u remote-timer-lock -n 50`.

Gỡ bằng `sudo sh server/uninstall.sh`. Tập lệnh giữ cấu hình, file trạng thái và cấu hình Tailscale. Tắt riêng từng đích Serve sau khi chắc chắn đích đó chỉ phục vụ Remote Timer Lock. Khi khôi phục máy chủ từ file trạng thái mất hoặc cũ, tạo lại mục thiết bị với token mới và lưu lại trên máy tính bảng để đặt lại ghép nối.

## 2. Cài APK trên Fire HD 10

1. Kết nối máy tính bảng vào cùng mạng LAN với TX3.
2. Cài APK trực tiếp hoặc dùng `adb install -r remote-timer-lock-debug.apk` nếu đã bật gỡ lỗi USB. APK bàn giao dùng cùng khóa ký thử với 1.1.0.
3. Mở ứng dụng vào **Thiết lập nguyên tắc**, bật **Dịch vụ trợ năng**, rồi nhập URL LAN theo mẫu `http://IP_LAN_CUA_BAN:8766` và token thiết bị. Nếu đã có PIN từ 1.1.0, nhập PIN cũ để vào.
4. Có thể đặt mã xác nhận từ 8 đến 128 ký tự, toàn số hoặc có chữ. Nếu để trống ở lần đầu, người có máy có thể dùng nút **Mở khóa** hoặc **Cài đặt** mà không cần mã. Bấm **Hoàn tất cài đặt**.
5. Nếu muốn ngăn gỡ trực tiếp, bật **Bảo vệ chống gỡ trực tiếp**. Fire OS vẫn quản lý việc thu hồi Device Admin và Trợ năng. Nút **Chuẩn bị gỡ** đi qua xác thực nếu đã tạo mã. [Android Device Admin](https://developer.android.com/work/device-admin)

Có thể cấp giờ tại chỗ qua **Mở khóa** và xác nhận mã khi mất mạng. Bộ đếm dùng `SystemClock.elapsedRealtime()`, tính cả thời gian ngủ. Khởi động lại quay về khóa và lượt đã nhận trước đó không tự phát lại. Những cửa sổ thiết yếu như Cài đặt, giao diện hệ thống và gọi khẩn cấp do hệ điều hành quản lý. Fire HD 10 đời 2021 dùng Fire OS 7/API 28. Khả năng hiển thị lớp đếm và đánh thức dịch vụ còn phụ thuộc firmware. [Thông số Fire HD 10](https://www.developer.amazon.com/docs/device-specs/ft-identify-tablet-devices)

## 3. Thử nghiệm trên thiết bị

1. Mở dashboard. Chọn **Tùy chỉnh**, nhập **1** và bấm **Bắt đầu** trên web. Chờ máy nhận trong tối đa khoảng 1 phút khi thức. Đối chiếu trạng thái **Chờ bắt đầu** và kiểm tra máy chưa đếm ngược.
2. Bấm **Bắt đầu** trên máy tính bảng. Mở một ứng dụng và kiểm tra ô đếm ở góc trên. Ô đếm cần cho thao tác chạm đi xuyên qua.
3. Tắt Wi-Fi, cho máy ngủ quá thời hạn rồi đánh thức. Máy phải khóa và hiện **Hết thời gian**. Bật mạng lại, kiểm tra báo cáo web.
4. Khi máy ngoại tuyến, cấp một lượt mới. Cho máy vào mạng trước 30 phút và kiểm tra máy nhận lượt. Lặp lại nhưng giữ máy ngoại tuyến quá 30 phút để kiểm tra **Không gửi được · Đã hủy** và máy không nhận lại lệnh đó. Lịch sử giữ tối đa 30 ngày.
5. Thử **Khóa ngay** trong lúc máy chờ bắt đầu và trong lúc đang đếm. Khi mất mạng, lệnh khóa chờ tới lần máy liên lạc tiếp theo.
6. Lúc đang khóa, bấm **Mở khóa**, chạm ô mã xác nhận và kiểm tra bàn phím hiện bình thường. Sau đó thử hỏi mã sai, cấp một lượt tại chỗ, chọn số phút tùy chỉnh và khởi động lại khi lượt còn thời gian.
7. Tạo hai tên và hai token trên web. Dùng hai thiết bị hoặc bản cài thử khác nhau để xác nhận token trùng bị từ chối. Kiểm tra gửi lệnh chỉ tác động máy đang chọn, xem lịch sử theo máy và ghép lại sau khi gỡ kết nối.

## Build lại

Cần JDK 17, Gradle 8.9 và Android SDK Platform/Build-Tools 34.

```sh
gradle -p android :app:assembleDebug
python3 -m unittest discover -s server -v
```

Trên Windows có thể dùng `android/build-offline.ps1` với SDK 34 và trình biên dịch Kotlin trong Gradle 8.9. Bản nâng cấp tại chỗ cần cùng khóa ký. Chi tiết kiểm thử ở `VERIFICATION.md`.
