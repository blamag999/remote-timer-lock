# Remote Timer Lock

Quy tắc làm việc: [AGENTS.md](AGENTS.md) · Kiểm thử mới nhất: [VERIFICATION.md](VERIFICATION.md) · Ký & phát hành: [docs/release.md](docs/release.md) · Mockup HTML: [Android](docs/android-mockup.html), [Web](docs/web-mockup.html), [Windows](docs/windows-mockup.html).

Web phụ huynh cấp thời gian cho máy tính bảng Android 9+ và PC Windows đã đăng ký. Khi nhận lượt, máy hiện **Bạn được dùng trong … phút** và chỉ đếm ngược sau khi bấm **Bắt đầu**. Khi hết giờ hoặc nhận **Khóa ngay**, máy hiện **Hết thời gian** và khóa.

## Mục lục

| Chủ đề | Xem nhanh |
| --- | --- |
| Bắt đầu | [Tính năng](#tính-năng-chính) · [Máy chủ TX3](#1-cài-máy-chủ-trên-armbian-tx3-mini) · [Ghép máy qua LAN](#ghép-máy-tự-động-trong-lan) |
| Thiết bị | [Android](#2-cài-apk-trên-android) · [Windows Lite](windows/README.md) · [VPN và WARP](#android-dùng-vpn-và-máy-chủ-lan) · [Thử trên thiết bị](#3-thử-nghiệm-nhanh-trên-thiết-bị) |
| Báo cáo | [Google Apps Script](#báo-cáo-lỗi-qua-google-apps-script-tùy-chọn) · [Thời gian dùng app](#thời-gian-dùng-ứng-dụng-trên-personal-hub) · [Tên thiết bị](#tên-máy-trong-báo-cáo-từ-server-223) · [Đồng bộ lịch sử](#đồng-bộ-thiết-bị-và-lịch-sử-từ-tx3-server-224) |
| Phát triển | [Build và kiểm thử](#build--kiểm-thử) · [Lõi dùng chung](#lõi-dùng-chung-android-và-windows) · [Phát hành](docs/release.md) |

## Tính năng chính
- **Android:** Chu kỳ liên lạc mặc định 30s (chỉnh 10–120s trong **Cài đặt → Điều khiển từ xa**). **Khi máy khóa** và **Cập nhật ứng dụng** hỗ trợ chọn ứng dụng ngoại lệ, tạm dừng media (cần quyền truy cập thông báo) và OTA thủ công (`timer-lock-android-vX.Y.Z.apk` / `remote-timer-lock.apk`).
- **Server:** Worker systemd chỉ chạy khi bấm **Kiểm tra cập nhật**, xác minh `rtl-server.json`, chữ ký OpenSSL SHA-256 (`rtl-server.json.sig`) và gói `timer-lock-dashboard-vX.Y.Z.tar.gz`; tự khôi phục bản trước nếu health check lỗi.
- **Thống kê thời lượng ước tính:** Android ghi mốc khi ứng dụng đổi và dùng thời gian đã tiêu thụ của đồng hồ. Windows kiểm tra ứng dụng theo nhịp hiện bộ đếm. Hai client gửi mốc theo nhịp liên lạc sẵn có (hàng đợi tối đa 128 mốc, gửi tối đa 16 mốc/lần). Server cộng khoảng giữa 2 mốc liên tiếp hợp lệ; không thu thập URL/nội dung màn hình.
- **Windows Lite:** Dùng .NET Desktop Runtime 8 x64 cài riêng trên máy. Chi tiết ở [windows/README.md](windows/README.md). Dùng cùng URL API thiết bị, token riêng mỗi PC, cảnh báo trước 5 phút/1 phút và nút **Tắt máy** trên màn hình chặn.

## 1. Cài máy chủ trên Armbian TX3 Mini

Cần Python 3.8+, systemd 247+ và Tailscale. Giải nén gói, vào thư mục chứa `server` và chạy (thay chữ viết hoa bằng cấu hình thật):

```sh
sudo RTL_DEVICE_BIND=IP_LAN_CUA_BAN sh server/install.sh
systemctl status remote-timer-lock --no-pager
sudo ss -ltnp
sudo tailscale serve status
```

Web nghe tại `127.0.0.1:8765`, API thiết bị nghe tại `IP_LAN_CUA_BAN:8766`. Nếu chưa cấu hình Tailscale Serve:

```sh
sudo tailscale serve --bg --https=CONG_HTTPS_CUA_BAN http://127.0.0.1:8765
sudo tailscale serve status
```

- Giới hạn cổng HTTPS quản trị cho thiết bị phụ huynh qua Tailscale vì web không yêu cầu mật khẩu.
- Trong **Quản lý thiết bị**, đặt tên (≤32 ký tự) và token (chữ không dấu, số, `.`, `_`, `-`). Một token chỉ ghép với 1 thiết bị; khi cài lại, bấm **Gỡ kết nối** trên web trước khi nhập lại token.
- APK chỉ chấp nhận HTTP với IPv4 LAN riêng dạng số (hoặc dùng HTTPS).
- Cập nhật: chạy lại `sudo sh server/install.sh` (giữ cấu hình, token, lịch sử). Xem log: `sudo journalctl -u remote-timer-lock -n 50`. Gỡ: `sudo sh server/uninstall.sh`.

### Ghép máy tự động trong LAN

Cập nhật server trước. Trên dashboard, tạo một token ngẫu nhiên dài riêng cho từng máy. Trong app, nhập token, để trống URL rồi lưu. Khi ghép thành công, app hiện tên đã đặt trên TX3. **Kiểm tra kết nối** chỉ xác minh server, chưa chiếm lượt ghép.

- Client tìm dịch vụ qua mDNS (UDP 5353) khi cần, thử lại địa chỉ đã tìm được trước. Lần đầu chạy 2.3.0, TX3 cần có đúng IP LAN đã cấu hình để ghi nhớ giao diện mạng. Khi DHCP đổi IP trên cùng giao diện, server kiểm tra mỗi 15 giây và mở lại API trên IP riêng mới. Nếu đổi card mạng, cấu hình lại `RTL_DEVICE_BIND`. URL thủ công không tự đổi.
- Chế độ tự động xác minh địa chỉ và ký yêu cầu, phản hồi bằng HMAC với mã dùng một lần. Mỗi phản hồi đồng bộ đã xác minh cấp mã cho lần kế tiếp, hết hạn sau 5 phút. Tên thiết bị cập nhật ở lần đồng bộ thành công tiếp theo. Token gốc không đi qua mạng. HTTP vẫn để lộ nội dung như tên ứng dụng. Chỉ dùng LAN tin cậy và tránh token dễ đoán.
- Nếu mạng chặn multicast hoặc server cũ, nhập URL API thiết bị thủ công, ví dụ `http://IP_LAN_CUA_BAN:8766` hoặc URL HTTPS qua Tailscale. HTTP thủ công gửi token dạng rõ. Không dùng URL quản trị.

## 2. Cài APK trên Android

1. Kết nối máy tính bảng vào cùng Wi-Fi LAN với TX3, cài APK (hoặc `adb install -r remote-timer-lock-debug.apk`).
2. Mở app → **Cài đặt** → bật **Dịch vụ trợ năng**, vào **Điều khiển từ xa** và nhập token.
3. Đặt mã xác nhận (8–32 ký tự; bỏ trống ở lần đầu nếu không cần khóa thao tác **Mở khóa**/**Cài đặt**) → **Hoàn tất cài đặt**.
4. Tùy chọn bật **Bảo vệ chống gỡ trực tiếp** (dùng **Chuẩn bị gỡ** khi cần gỡ).

Bộ đếm Android chỉ trừ giờ khi màn hình bật, kể cả khi đang ở màn hình khóa. Tắt màn hình giữ nguyên thời gian còn lại. Nếu Android dừng tiến trình, khi trợ năng kết nối lại trong cùng lần khởi động, app khôi phục thời lượng còn lại theo đồng hồ hệ thống đơn điệu. Nếu dịch vụ ngừng lúc máy đang dùng, khoảng gián đoạn vẫn tính vào lượt. Khởi động lại máy quay về trạng thái khóa. Có thể cấp giờ tại chỗ qua **Mở khóa** khi mất mạng.

Trong lượt đang chạy, mở biểu tượng ứng dụng để xem **Đang dùng** và **Hôm nay** cùng màn hình. Trong **Cài đặt → Đồng hồ nổi**, chọn góc, cỡ chữ và độ hiển thị. Các lựa chọn này lưu ngay. Chọn **Cài đặt** để nhập mã nếu đã đặt.

**Hôm nay** cộng thời lượng ứng dụng được nhận diện trên thiết bị từ khi dùng mã nguồn mới, theo UTC+7. Tổng có thể thấp hơn thời gian lượt do loại trừ màn hình chính Android, màn hình Timer Lock và khoảng không xác định được ứng dụng. Không tải lịch sử từ Hub. Hai client dùng lại mốc chuyển ứng dụng và đồng bộ, giãn liên lạc định kỳ lên 120 giây khi tắt màn hình hoặc khóa phiên Windows và yêu cầu đồng bộ khi trở lại. Khi lỗi mạng vẫn áp dụng thời gian chờ thử lại.

Sau khi xác thực, chọn **Cấp thời gian mở khóa** trong Cài đặt hoặc tích **Cấp thời gian mở khóa sau khi lưu** khi thiết lập lần đầu. Chọn 5, 15, 30, 60 phút hoặc nhập 1–1440 phút. Xác nhận thay thế lượt hiện tại. Đồng hồ chạy khi bấm **Bắt đầu**.

### Android dùng VPN và máy chủ LAN

Nếu bật VPN khiến thiết bị mất liên lạc, hãy cho phép truy cập LAN trong cấu hình VPN khi chính sách mạng cho phép. Kiểm tra **Lần cuối** trên dashboard trước và sau khi bật VPN. Khi mất kết nối, máy vẫn tự khóa khi hết giờ của lượt đang chạy. Lệnh từ xa phải đợi máy liên lạc lại.

Từ Android 2.2.5, có thể bật **Cài đặt → Điều khiển từ xa → Dùng Wi-Fi trực tiếp cho máy chủ LAN khi bật VPN** rồi chọn **Hoàn tất cài đặt**. Tùy chọn mặc định tắt. Chỉ dùng với Wi-Fi tin cậy vì HTTP thủ công truyền token không mã hóa, mạng khác có thể trùng địa chỉ. Khi VPN hoạt động và có đúng một kết nối Wi-Fi phù hợp, app yêu cầu Android gửi riêng thao tác ghép nối và đồng bộ đến IPv4 riêng cùng mạng qua Wi-Fi. Các URL HTTPS và cập nhật OTA vẫn dùng mạng mặc định. VPN chặn LAN hoặc chính sách bắt buộc VPN có thể khiến thao tác này thất bại. Khi ở ngoài mạng nhà, cần đường kết nối hợp lệ đến API thiết bị.

## 3. Thử nghiệm nhanh trên thiết bị

1. Trên web: chọn **Tùy chỉnh** → nhập **1** → **Bắt đầu**, kiểm tra máy nhận ở trạng thái **Chờ bắt đầu** (chưa đếm).
2. Bấm **Bắt đầu** trên máy, mở app khác để kiểm tra ô đếm góc trên cho phép chạm xuyên qua.
3. Tắt Wi-Fi và tắt màn hình lâu hơn thời lượng còn lại. Bật màn hình để kiểm tra bộ đếm tiếp tục với số giây còn lại lúc tắt, rồi để máy hết giờ khi màn hình đang bật. Bật mạng lại để kiểm tra báo cáo.
4. Cấp lượt khi ngoại tuyến: vào mạng trước 30 phút phải nhận được; quá 30 phút thành **Không gửi được · Đã hủy**.
5. Thử **Khóa ngay**, **Mở khóa** bằng mã, cấp giờ tại chỗ và khởi động lại khi còn giờ; kiểm tra từ chối token trùng khi ghép 2 thiết bị.

## Build & kiểm thử

Cần JDK 17, Gradle 8.9 và Android SDK Platform/Build-Tools 34.

```sh
gradle -p android :app:assembleDebug
python3 -m unittest discover -s server -v
```

Trên Windows có thể dùng `android/build-offline.ps1`. Chi tiết kết quả kiểm thử xem ở [VERIFICATION.md](VERIFICATION.md).

## Báo cáo lỗi qua Google Apps Script (tùy chọn)

Android và Windows gửi mã lỗi theo nhịp liên lạc hiện có. Server chuyển tiếp trong RAM, không ghi báo cáo vào tệp trạng thái. Google Sheets giữ tối đa **100 báo cáo nhận gần nhất của tất cả thiết bị** trong trang tính `Errors`. Giới hạn áp dụng cho các dòng dữ liệu đang hiển thị trong bảng, không kiểm soát lịch sử phiên bản của Google. Không cần mở dashboard.

1. Tạo Google Sheet riêng tư mới. Sao chép ID nằm giữa `/d/` và `/edit` trên thanh địa chỉ. Mở **Tiện ích mở rộng → Apps Script** và dán nội dung [Code.gs](google/Code.gs).
2. Trong **Project Settings → Script properties**, đặt `SHEET_ID` bằng ID vừa lấy. Để gửi không khóa, bỏ `ERROR_SECRET` nếu đã tạo. Không cần OAuth trên TX3.
3. Chọn **Deploy → New deployment → Web app**. Chạy với tư cách **Me**, quyền **Anyone** để TX3 gửi POST. Cấp quyền Google Sheets khi được hỏi. Với deployment hiện có, chọn **Manage deployments → Edit → New version → Deploy** để giữ URL. Không công khai bảng tính. Personal Hub chạy trong project riêng với **Only myself** và `OWNER_EMAIL`.
4. Cập nhật server lên 2.2.2. Trong dashboard TX3, mở **Báo cáo Google Sheets**, dán URL triển khai của **Timer Lock Receiver** kết thúc bằng `/exec` và chọn **Gửi thử và lưu**. Mỗi lần thử tạo một dòng chẩn đoán có phiên bản `TEST`, loại `network` và mã máy toàn số 0 trong trang `Errors`. Đây là dòng thử kết nối của server, không phải lỗi Android. Nút **Thử URL đã lưu** dùng lại địa chỉ hiện tại.
5. Khi Google xác nhận, URL mới có hiệu lực ngay. Cấu hình từ dashboard nằm trong `webapp.json` ở thư mục trạng thái riêng của dịch vụ, được ưu tiên hơn cấu hình SSH. **Tắt gửi** xóa URL trên dashboard và tiếp tục vô hiệu hóa chuyển tiếp sau khi khởi động lại, dù cấu hình cũ còn trong `config.json`. Lưu URL mới qua dashboard luôn dùng chế độ không khóa.
6. Kiểm tra **Lần cuối** trên thiết bị, cấp một lượt và dùng ứng dụng vài phút. Dòng trạng thái gửi thật hiển thị thời gian, loại dữ liệu và kết quả gần nhất kể từ khi bật hoặc khởi động lại. Gửi thử thành công chỉ xác nhận đường TX3 đến Google. Khi máy không liên lạc với TX3, kiểm tra Wi-Fi, VPN và dịch vụ trợ năng. Khi Google từ chối, kiểm tra `SHEET_ID`, quyền **Anyone**, phiên bản đã triển khai, đồng hồ hệ thống và cấu hình khóa.

**Giữ kín URL nhận.** Bất kỳ ai biết URL đều có thể gửi dữ liệu giả hoặc làm cạn hạn mức Apps Script khi dùng chế độ không khóa. Bộ nhận chỉ phản hồi mã xác nhận, không cung cấp lịch sử. Trong Personal Hub, đặt `TIMERLOCK_SHEET_ID` bằng ID trên. Không dùng URL nhận làm `TIMERLOCK_URL`. Trường này chỉ dành cho trang quản trị Tailscale.

Hệ thống cũ có thể tiếp tục dùng HMAC bằng cách giữ cùng khóa ít nhất 32 ký tự ở cả `ERROR_SECRET` và `error_secret`. Bộ nhận có khóa sẽ từ chối yêu cầu thiếu chữ ký.

Mỗi máy giữ tối đa 100 sự kiện chưa xác nhận, bỏ sự kiện cũ nhất khi đầy. Khi không có cấu hình Google hoặc Google không phản hồi, máy vẫn giữ hàng đợi. Khi đổi máy chủ hoặc token, hàng đợi cũ bị xóa. Ứng dụng bỏ qua lỗi đồng bộ mạng và chặn lặp liên tiếp trong 10 giây. Receiver gộp cùng thiết bị và mã lỗi trong 30 phút, hiển thị số lần đã nhận và loại bản gửi lại theo ID. Dòng TEST của thao tác gửi thử vẫn có trong Errors. Không gửi token, PIN, URL hoặc nội dung ngoại lệ.

Báo cáo có tên và mã thiết bị, phiên bản ứng dụng, thời điểm và mã lỗi. Nếu có, kèm bản dựng Windows hoặc cấp API Android, trạng thái tương tác, đồng hồ và trợ năng tại lúc ghi nhận. Android báo sự cố tiến trình, lỗi lớp phủ, khôi phục thất bại, ngắt trợ năng ảnh hưởng lượt hoặc kéo dài từ 60 giây khi dịch vụ kết nối lại. Lỗi ghép nối, OTA và vượt giờ cấp được giữ. Trạng thái cần kiểm tra kết nối chỉ là suy đoán từ lần cuối đang hoạt động và thời gian mất liên lạc.

### Lõi dùng chung Android và Windows

Sửa TimerState.kt trong Android cho đồng hồ, lệnh, cảnh báo, mốc sử dụng và quy tắc lọc lỗi. Chạy `python3 scripts/sync-core.py` và lưu cả windows/TimerState.g.cs vào Git. Bộ sinh chỉ hỗ trợ cú pháp giới hạn dùng trong tệp này. Kiểm tra bằng `python3 scripts/sync-core.py --check --test-dir /tmp/timer-check` rồi `dotnet run --project /tmp/timer-check` và chạy TimerStateCheck trên Kotlin. Ứng dụng chạy độc lập, không cần Python trên thiết bị.

### Thời gian dùng ứng dụng trên Personal Hub

Cập nhật bộ nhận [Code.gs](google/Code.gs) trước, sau đó cập nhật server, client và Personal Hub. Khi đã cấu hình chuyển tiếp Google, cùng bảng tính có thêm trang `Usage` lưu các lượt lâu dài, không tự xóa lượt cũ. Chỉ trang `Errors` giới hạn 100 báo cáo lỗi. Dữ liệu gồm mã thiết bị, nền tảng, phiên bản, mốc đồng bộ, mã lượt, số phút cấp từ xa, tên ứng dụng và thời gian dùng ước tính. Không chia sẻ bảng tính công khai.

Server gửi tổng lũy kế theo mã lượt, thường mỗi hai phút nếu có dữ liệu mới và khi nhận mốc kết thúc. Gửi lại cùng lượt sẽ cập nhật dòng cũ. Không tạo tệp hàng đợi mới trên server. Khi khởi động lại, bản nguồn mới đối chiếu các lượt còn lưu với Google. Dashboard Timer Lock vẫn dùng lịch sử cục bộ sẵn có.

Với lệnh cấp từ xa còn trong lịch sử, tổng thời gian mới ghi nhận của các ứng dụng trong cùng lệnh không vượt số phút cấp. Lượt cấp tại máy dùng đồng hồ của client. Thời gian ở màn hình chính, ứng dụng bị loại trừ, mất mốc hoặc đổi app quá nhanh có thể làm tổng thấp hơn thời gian cấp. Báo cáo cũ vượt giới hạn được đánh dấu để kiểm tra, không sửa ngược dữ liệu.

Với server 2.2.1 trở lên, cập nhật bản triển khai Apps Script của bộ nhận và các tệp `Config.gs`, `TimerLock.gs`, `Hub.html` trong Personal Hub. Giữ nguyên URL, khóa và bảng tính. Bộ nhận thêm cột K vào `Usage` để lưu phần tăng theo ngày (UTC+7). Lượt cũ còn trong bảng được tính theo ngày cập nhật cuối. Không khôi phục được lượt đã bị ghi đè. Giới hạn dung lượng Google Sheets vẫn áp dụng.

Các kỳ ngày, tháng, năm tính theo giờ Việt Nam tại mốc đồng bộ server. Khi mất mạng hoặc qua nửa đêm, phần phát sinh giữa hai mốc được tính vào ngày của mốc sau. Dữ liệu được tổng hợp riêng từng máy và ứng dụng.

### Tên máy trong báo cáo từ server 2.2.3

Khi bật chuyển tiếp, tên đã đặt trên TX3 đi cùng mã thiết bị trong báo cáo mới. Cập nhật triển khai Receiver bằng google/Code.gs để thêm cột Tên máy ở Errors (I) và Usage (L). Trong Personal Hub cập nhật TimerLock.gs và Hub.html. Hub dùng tên mới nhất đã nhận theo mã máy cho cả lịch sử. Bộ chọn máy trong bảng sử dụng TX3 cũng đổi máy đang điều khiển.


### Đồng bộ thiết bị và lịch sử từ TX3 (server 2.2.4)

Triển khai lại Receiver với `google/Code.gs`, cập nhật `TimerLock.gs` của Personal Hub rồi cập nhật server. Khi đã bật chuyển tiếp, khởi động TX3 hoặc lưu URL sẽ tự gửi danh sách máy vào `Devices`, sau đó đối chiếu tối đa 200 lượt sử dụng còn lưu mỗi máy với `Usage`. Có thể chạy lại bằng **Đồng bộ lại lịch sử**. Kiểm tra đúng URL trước khi lưu vì URL này sẽ nhận cả tên máy và lịch sử ứng dụng. Không gửi token, mã khách hoặc PIN.

**Đồng bộ thiết bị ngay** chỉ cập nhật danh sách. TX3 cũng đồng bộ khi thêm, đổi tên, đổi phiên bản, nhận báo cáo và đối chiếu định kỳ 6 giờ. Không đánh thức máy. Khi mất mạng, thử lại sau 10 giây và tăng dần đến 10 phút. Nếu Google từ chối, kiểm tra bản triển khai Receiver và quyền ghi. Bộ đếm lượt gồm cả các lượt đã có trên Google. Nếu có lượt bị bỏ qua, kiểm tra rồi chạy lại.

Lượt được nhận diện bằng mã máy và mã lượt. Bản đã có cùng thứ tự hoặc mới hơn giữ nguyên. Phần thời lượng còn thiếu được tính theo ngày cập nhật cuối tại TX3 (UTC+7). Lượt ngoại tuyến có thể không còn thông tin phiên bản, nền tảng hoặc phút cấp. Không thể phục hồi lượt đã xóa khỏi cả hai nơi hoặc suy ra từng ngày từ một tổng duy nhất. Lịch sử lệnh không có thời lượng ứng dụng không được đưa vào Usage.
