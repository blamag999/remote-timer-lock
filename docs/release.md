# Thiết lập ký và phát hành chung

## Kênh thử nghiệm RC

[RC4 2.3.94 đã phát hành](../VERIFICATION.md). Các bước bên dưới dành cho lần phát hành mới được duyệt. Giữ nguyên khóa hiện có và tag đã công bố.

1. Dùng nhánh `rc`. Kiểm tra phiên bản ở `server/VERSION`, Gradle và manifest Android bằng `bash scripts/rc-version.sh`. Tăng versionCode khi phát hành APK. Kiểm thử local trước khi ký.
2. Sau khi được phép cập nhật nhánh và phát hành, xác minh SHA trên GitHub. Chọn `package-rc.yml` trên `rc`, với `component` là `server`, `android` hoặc `all`. Workflow này ký **và công bố ngay** từng thành phần. Nếu một job lỗi, kiểm tra tag đã tồn tại trước khi chạy lại riêng phần thiếu.
3. Xác minh release bất biến, không đánh dấu prerelease, giữ Latest cũ. Tải lại và đối chiếu SOURCE-COMMIT, SHA256SUMS, chứng thư APK, chữ ký và mã băm manifest Server. Kiểm tra cập nhật thủ công trên máy thử sau khi sao lưu. Không dùng bootstrap để thay gói OTA.
4. Giữ riêng luồng stable trên `main`. Quy trình thiết lập khóa bên dưới dành cho khởi tạo. Môi trường ký RC phải cho phép nhánh `rc`.

## Thiết lập ban đầu

Nếu đã cài GitHub CLI, JDK và OpenSSL trên máy cá nhân, cách nhanh nhất là đăng nhập bằng tài khoản quản trị repo (`gh auth login --hostname github.com --web`), rồi chạy từ checkout:

```sh
bash scripts/setup-release-secrets.sh "$HOME/TimerLockSigning"
```

Script kiểm tra quyền trước khi tạo khóa, tạo `release-signing` giới hạn vào `main` nếu chưa có, rồi tải bốn secret ký lên GitHub. Script dừng nếu phát hiện một trong bốn secret đã tồn tại. Giữ thư mục sao lưu mới ở nơi riêng tư, vì GitHub không trả lại giá trị các secret đã nạp.

Trên máy tin cậy, sao lưu khóa riêng và mật khẩu ngoài repo. Android dùng khóa hiện tại của APK 2.0.1, nhập vào PKCS12 với alias `timer-lock-android`. Server dùng khóa riêng `release-private.pem` để ký manifest OTA.

- **Android:** APK phát hành giữ chứng chỉ ký của 2.0.1.
- **Máy chủ:** dùng gói `dashboard-bootstrap` để cài lần đầu có OTA. Khi cài, truyền `RTL_RELEASE_PUBLIC_KEY` trỏ tới `release-public.pem` trong gói sau khi đối chiếu với khóa công khai trên máy tạo khóa. Khi nâng cấp máy đang dùng, chỉ truyền `RTL_DEVICE_BIND` nếu muốn đổi địa chỉ nghe API.
- **Windows Lite** dùng duy nhất dự án `windows/TimerLock.Windows.csproj`. EXE win-x64 dùng `--self-contained false`. ZIP cài đặt cần có `Start-Timer-Lock.cmd` và `check-runtime.ps1`. EXE mang theo các script hỗ trợ để khôi phục khi nâng cấp. Giữ riêng chứng chỉ tin cậy. Xem [điều kiện cài đặt và chuyển từ bản kèm runtime](../windows/README.md). Workflow **Package Windows client** ký EXE bằng Authenticode. Release chung ký cả manifest Windows để `autoupdate.bat` kiểm tra khi bạn chạy thủ công. Certificate `windows-signing-public.cer` xác minh EXE, còn `release-public.cer` xác minh manifest. Chứng chỉ Authenticode này tự ký.

Trong GitHub Environment `release-signing`, đặt `ANDROID_SIGNING_P12_B64` và `RELEASE_SIGNING_KEY_B64` là Base64 của hai tệp khóa riêng, cùng `ANDROID_SIGNING_PASSWORD` và `RELEASE_SIGNING_PASSWORD`. Chỉ khi cần workflow tự Publish, thêm `RELEASE_POLICY_TOKEN` có quyền **Administration: Read** cho repo để xác nhận Immutable Releases trước khi phát hành. Giới hạn môi trường vào `main`.

Thêm `WINDOWS_SIGNING_PFX_B64` và `WINDOWS_SIGNING_PASSWORD` vào cùng môi trường ký Windows.

## Kênh ổn định

Chạy **02 - STABLE: Build packages** trên `main` và chọn `android`, `server`, `windows` hoặc `all`. Các gói được build độc lập. Phát hành artifact đã xác minh thành Release bất biến theo tag `android-vX.Y.Z`, `server-vX.Y.Z` hoặc `windows-vX.Y.Z` tương ứng. Hai trình OTA chỉ tìm tag của chính mình. Khi chỉ sửa một thành phần, chỉ tăng phiên bản thành phần đó và chạy lại mục đó. Với Android, tăng cả `versionCode`.

Với Windows, bật **Settings → General → Releases → Enable release immutability** trước khi phát hành. Trình cập nhật yêu cầu Release bất biến với đúng một EXE Windows có tên theo phiên bản và digest SHA-256.

Để công bố gói server và Windows đã ký từ một lần đóng gói thành công trên main, chạy thủ công **03 - STABLE: Publish OTA Server / Windows** cho từng thành phần với `run_id` của **Package Timer Lock components**. Quy trình kiểm tra nguồn gói, khóa công khai, chữ ký manifest và SHA-256 trước khi tạo release từ commit đóng gói. Khi thay khóa ký cần xem xét khả năng nâng cấp từ phiên bản cũ và cập nhật dấu vân tay đã xác minh trong workflow.

## Bảng tải trên README

Sau khi tạo Release, hai workflow phát hành chạy `scripts/downloads.py` để cập nhật riêng vùng `downloads` trên `main`. Script chọn phiên bản ổn định cao nhất có đúng gói cài đặt từng thành phần. Nếu bước này lỗi sau khi Release đã tạo hoặc khi đăng thủ công, dùng GitHub CLI đã đăng nhập có quyền ghi vào repo để làm mới bảng. Thay tag ví dụ bằng tag đã phát hành.

```sh
GITHUB_REPOSITORY=blamag999/remote-timer-lock PUBLISHED_TAG=android-v2.2.5 python3 scripts/downloads.py
```
