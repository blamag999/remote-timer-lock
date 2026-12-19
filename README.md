# Remote Timer Lock

Cấp thời gian sử dụng Android và Windows từ bảng điều khiển trên TX3. Đồng hồ chỉ chạy khi người dùng bấm **Bắt đầu** trên thiết bị. Máy tự khóa khi hết giờ, kể cả khi mất mạng.

## Tải xuống

<!-- downloads:start -->

| Thành phần | Bản ổn định | Tải xuống |
| --- | --- | --- |
| [📱 Android](https://github.com/blamag999/remote-timer-lock/releases?q=android-v) | [v2.3.0](https://github.com/blamag999/remote-timer-lock/releases/tag/android-v2.3.0) | [APK](https://github.com/blamag999/remote-timer-lock/releases/download/android-v2.3.0/timer-lock-android-v2.3.0.apk) |
| [🖥️ Windows Lite](https://github.com/blamag999/remote-timer-lock/releases?q=windows-v) | [v2.3.0](https://github.com/blamag999/remote-timer-lock/releases/tag/windows-v2.3.0) | [ZIP x64](https://github.com/blamag999/remote-timer-lock/releases/download/windows-v2.3.0/timer-lock-windows-v2.3.0-win-x64.zip) |
| [🖧 Server TX3](https://github.com/blamag999/remote-timer-lock/releases?q=server-v) | [v2.3.0](https://github.com/blamag999/remote-timer-lock/releases/tag/server-v2.3.0) | [TAR.GZ cài mới](https://github.com/blamag999/remote-timer-lock/releases/download/server-v2.3.0/timer-lock-dashboard-bootstrap-v2.3.0.tar.gz) |

<!-- downloads:end -->

Chọn tên thành phần để xem lịch sử hoặc số phiên bản để đọc ghi chú. Hướng dẫn bên dưới áp dụng cho mã nguồn trên `main`.

## Mục lục

[Cài TX3](#cài-tx3) · [Ghép thiết bị](#ghép-thiết-bị) · [Cấp giờ và khóa máy](#cấp-giờ-và-khóa-máy) · [Personal Hub](#personal-hub) · [Xử lý sự cố](#xử-lý-sự-cố) · [Phát triển](#phát-triển)

## Cài TX3

Cần Armbian, Python 3.8+, systemd 247+ và Tailscale. Từ thư mục chứa `server/`, thay `IP_LAN_CUA_BAN` bằng IPv4 LAN hiện tại của TX3.

```sh
sudo RTL_DEVICE_BIND=IP_LAN_CUA_BAN sh server/install.sh
systemctl status remote-timer-lock --no-pager
sudo tailscale serve status
```

Nếu chưa có đường dẫn quản trị, chọn một cổng HTTPS còn trống mà Tailscale Serve hỗ trợ.

```sh
sudo tailscale serve --bg --https=CONG_HTTPS_CUA_BAN http://127.0.0.1:8765
sudo tailscale serve status
```

| Địa chỉ mặc định | Dùng cho |
| --- | --- |
| `127.0.0.1:8765` | Trang quản trị qua URL HTTPS do Tailscale Serve trả về |
| `http://IP_LAN_CUA_BAN:8766` | API cho ứng dụng Android và Windows |

**Trang quản trị không có mật khẩu.** Chỉ cấp quyền truy cập cổng quản trị cho thiết bị của phụ huynh trong Tailscale.

## Ghép thiết bị

1. Trên trang quản trị, mở **Quản lý thiết bị**. Đặt tên dễ nhận biết và tạo token ngẫu nhiên dài, riêng cho từng máy.
2. Kết nối máy vào cùng mạng LAN với TX3 và mở ứng dụng theo bảng dưới.
3. Nhập token, **để trống URL** để tự tìm TX3 rồi lưu. Kiểm tra tên máy và thời điểm **Lần cuối** trên trang quản trị.

| Thiết bị | Thiết lập lần đầu |
| --- | --- |
| Android 9+ | Cài APK, bật **Dịch vụ trợ năng**, vào **Cài đặt → Điều khiển từ xa**. Chọn **Hoàn tất cài đặt**. |
| [Windows Lite x64](windows/README.md) | Giải nén ZIP vào thư mục được quản trị trong Program Files. Chạy `Start-Timer-Lock.cmd` bằng tài khoản sử dụng máy. Chọn **Lưu và hoàn tất**. |

Windows dùng .NET Desktop Runtime 8 x64 cài riêng. Trình khởi động hỗ trợ cài nếu thiếu. Ứng dụng tự lưu cấu hình theo tài khoản Windows.

Chế độ tự động dùng mDNS và xác minh TX3 bằng token mà không gửi token gốc. HTTP vẫn để lộ nội dung báo cáo. Chỉ dùng trên LAN tin cậy hoặc nhập URL HTTPS của API thiết bị.

## Cấp giờ và khóa máy

- **Cấp từ xa** — Chọn máy, nhập số phút và bấm **Bắt đầu** trên web. Máy chờ người dùng bấm **Bắt đầu**. Lệnh cấp chưa đến máy sau 30 phút sẽ bị hủy.
- **Cấp tại máy Android** — Vào **Cài đặt → Cấp thời gian mở khóa**. Chọn 5, 15, 30, 60 phút hoặc nhập 1–1440 phút. Xác nhận sẽ thay lượt hiện tại.
- **Tạm dừng** — Tắt màn hình hoặc khóa phiên Windows. Khi bật lại, đồng hồ tiếp tục. Khởi động lại Android sẽ khóa máy.
- **Khóa ngay** — Máy nhận lệnh ở lần liên lạc tiếp theo. Nếu mất mạng, lượt hiện tại vẫn đếm đến hết giờ.
- **Xem Hôm nay** — Mở ứng dụng Android hoặc bấm biểu tượng Timer Lock ở khay hệ thống Windows. Có thể đặt mã quản lý 8–32 ký tự để bảo vệ Cài đặt.

Để thử nhanh, cấp 1 phút, mở một ứng dụng, tắt rồi bật màn hình. Kiểm tra thời gian còn lại và việc tự khóa khi hết giờ.

**Học từ vựng trên Android** có trong mã nguồn. Xem [cách bật học và cập nhật kho từ](learning/README.md).

## Personal Hub

Tùy chọn này lưu thống kê theo từng thiết bị và ứng dụng trên Google Sheets. Xem theo ngày, tháng hoặc năm, múi giờ Việt Nam.

| Trang tính | Dữ liệu |
| --- | --- |
| `Devices` | Tên và mã thiết bị đồng bộ từ TX3 |
| `Usage` | Lịch sử sử dụng lâu dài, cập nhật theo lượt trong giới hạn Google Sheets |
| `Errors` | 100 báo cáo lỗi gần nhất của tất cả thiết bị. TX3 chỉ chuyển tiếp qua RAM |

<details>
<summary>Thiết lập Google Sheets, Timer Lock Receiver và Personal Hub</summary>

1. Tạo Google Sheet riêng tư. Sao chép ID giữa `/d/` và `/edit`. Mở **Tiện ích mở rộng → Apps Script** và dán [Code.gs](google/Code.gs).
2. Trong **Project Settings → Script properties**, đặt `SHEET_ID` bằng ID vừa sao chép. Bỏ `ERROR_SECRET` khi dùng chế độ không khóa.
3. Chọn **Deploy → New deployment → Web app**, chạy với quyền **Me**, cho phép **Anyone**. Nếu cập nhật bản cũ, chọn **Manage deployments → Edit → New version → Deploy** để giữ URL.
4. Trên TX3, mở **Nâng cao → Báo cáo Google Sheets**, dán URL Receiver kết thúc bằng `/exec`, chọn **Gửi thử và lưu**. Dòng `TEST` trong `Errors` xác nhận TX3 liên lạc được với Google.
5. Trong dự án Personal Hub riêng, đặt `TIMERLOCK_SHEET_ID` bằng cùng ID, cấu hình `OWNER_EMAIL` và giới hạn quyền xem **Only myself**. `TIMERLOCK_URL` dành cho trang quản trị Tailscale.

**Giữ kín URL Receiver và bảng tính.** Khi không dùng khóa, ai biết URL cũng có thể gửi dữ liệu giả. Lưu URL từ dashboard sẽ bật chế độ không khóa. Hệ thống HMAC cũ cần giữ cùng khóa ít nhất 32 ký tự trong `ERROR_SECRET` và `error_secret`.

</details>

<details>
<summary>Đồng bộ lịch sử và cách tính thời gian</summary>

- **Đồng bộ thiết bị ngay** cập nhật danh sách máy. **Đồng bộ lại lịch sử** đối chiếu tối đa 200 lượt còn lưu trên TX3 mỗi máy. Gửi lại cùng lượt không tạo dòng trùng.
- TX3 tự đối chiếu khi khởi động hoặc lưu URL. Khi có dữ liệu mới, máy chủ thường gửi sau khoảng hai phút và khi kết thúc lượt.
- Thời gian từng ứng dụng là ước tính. Màn hình chính, ứng dụng bị loại trừ hoặc thiếu mốc có thể làm tổng thấp hơn thời gian lượt. Khoảng qua nửa đêm được tính vào ngày của mốc sau.
- Mỗi máy giữ tối đa 100 lỗi chưa xác nhận. Receiver gộp lỗi cùng mã trên cùng máy trong 30 phút. Ứng dụng bỏ qua lỗi đồng bộ mạng.

</details>

## Xử lý sự cố

| Hiện tượng | Cách kiểm tra |
| --- | --- |
| Không tìm thấy TX3 | Kiểm tra cùng LAN và mDNS UDP 5353. Thử nhập URL API cổng 8766. HTTP thủ công gửi token dạng rõ. |
| Bật WARP thì mất kết nối | Trên Wi-Fi tin cậy, vào **Cài đặt → Điều khiển từ xa**, bật **Dùng Wi-Fi trực tiếp cho TX3 trong LAN** rồi chọn **Hoàn tất cài đặt**. WARP hoặc Android có thể chặn LAN dù đã bật tùy chọn này. |
| TX3 đổi IP | TX3 kiểm tra giao diện LAN đã ghi nhớ mỗi 15 giây. Nếu đổi card mạng, chạy lại lệnh cài với IP mới. Nếu dùng URL thủ công, sửa URL trên thiết bị. |
| Token đã được dùng | Khi cài lại ứng dụng, chọn **Gỡ kết nối** cho đúng máy trên web rồi ghép lại. |
| Gửi thử thành công nhưng thiếu thống kê | Kiểm tra **Lần cuối**, cấp một lượt và mở ứng dụng. Xem trạng thái gửi thật trên TX3, sau đó thử **Đồng bộ lại lịch sử**. |

<details>
<summary>Kiểm tra LAN khi dùng WARP trên Android</summary>

Trong bản nguồn sau 2.3.0, **Kiểm tra kết nối LAN** hỗ trợ cả IP thủ công với server 2.3.0 trở lên. Nếu tìm tự động thất bại, thử IP LAN hiện tại của TX3 và cổng API. Nếu chỉ IP hoạt động, multicast có thể bị chặn. Nếu cả hai chỉ hoạt động khi tắt WARP, kiểm tra quyền LAN trong VPN. Wi-Fi trực tiếp chỉ áp dụng cho tìm máy và API HTTP cùng mạng, không thay đổi VPN toàn hệ thống. Nhập lại token khi đổi URL thủ công.

</details>

<details>
<summary>Bảo trì TX3 và Android</summary>

- Cập nhật TX3 bằng `sudo sh server/install.sh`. Xem nhật ký bằng `sudo journalctl -u remote-timer-lock -n 50`. Gỡ bằng `sudo sh server/uninstall.sh`.
- Android mặc định liên lạc mỗi 30 giây, chỉnh từ 10–120 giây. Khi nghỉ, client giãn chu kỳ lên 120 giây.
- Trong **Khi máy khóa**, chọn ứng dụng ngoại lệ hoặc tạm dừng media. Nếu đã bật bảo vệ chống gỡ, chọn **Chuẩn bị gỡ** trước khi gỡ ứng dụng.
- Nếu Android dừng tiến trình, đồng hồ khôi phục khi trợ năng kết nối lại trong cùng lần khởi động. Nếu dịch vụ dừng khi đang đếm, thời gian gián đoạn vẫn tính vào lượt.

</details>

## Phát triển

[Quy tắc dự án](AGENTS.md) · [Kết quả kiểm thử](VERIFICATION.md) · [Ký và phát hành](docs/release.md)

<details>
<summary>Lệnh kiểm thử và đồng bộ lõi Android, Windows</summary>

Android cần JDK 17, Gradle 8.9 và SDK 34. Windows dùng .NET SDK 8. Khi sửa `TimerState.kt`, chạy `python3 scripts/sync-core.py` rồi lưu cả `windows/TimerState.g.cs` vào Git.

```sh
python3 -m unittest discover -s server -v
python3 scripts/sync-core.py --check --test-dir /tmp/timer-check
dotnet run --project /tmp/timer-check
gradle -p android :app:compilePhoneDebugKotlin :app:compileTabletDebugKotlin
dotnet build windows/TimerLock.Windows.csproj
```

`android/app/src/main` chứa mã dùng chung. `android/app/src/tablet` chứa cấu hình riêng của bản máy tính bảng.

- Điện thoại dùng mã ứng dụng hiện tại và luồng cập nhật `android-vX.Y.Z`. Tác vụ đóng gói là `:app:assemblePhoneRelease`.
- Máy tính bảng dùng mã ứng dụng kết thúc bằng `.tablet`, có phiên bản riêng. Tác vụ đóng gói là `:app:assembleTabletRelease`. Bản phát hành tablet dùng tag `android-tablet-vX.Y.Z` và gói `timer-lock-android-tablet-vX.Y.Z.apk`, ký bằng cùng chứng thư qua các lần cập nhật tablet.
- Khi chuyển từ RC4 sang ứng dụng tablet, đăng ký thiết bị và cấp lại quyền cho ứng dụng mới. Chọn hồ sơ học trên Server để tiếp tục tiến độ. Chỉ kích hoạt dịch vụ khóa của một bản trên mỗi thiết bị.

Trên Windows có thể dùng `android/build-offline.ps1` để đóng gói bản điện thoại. Thiết kế đích đã duyệt: [phạm vi cải tiến](docs/improvement-plan.md), [Design System đa nền tảng](docs/unified-ui.md), [Android và Learning](docs/android-ui.md). Đây là chuẩn triển khai, không phải mô tả tính năng đã phát hành. Mockup HTML cũ không còn là nguồn chuẩn.

</details>
