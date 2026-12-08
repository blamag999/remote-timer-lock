# RTL-WINDOWS-LITE-01 — 08/12/2026

Baseline main: fa98f0ddd23ac6a767b56891781c71ad9eb0b81c. Windows release 1.0.0: EXE 161.772.448 bytes; ZIP 65.803.597 bytes. Lịch sử: [verification-archive](docs/verification-archive.md).

Candidate 1.1.0: chuyển net48 x64, dùng thư viện Framework, giữ giao thức, state schema, updater PowerShell và tên EXE. Kiểm tra tĩnh các điểm API được chuyển và quy tắc dung lượng; chưa phải kết quả biên dịch.

| AC | Kết quả |
| --- | --- |
| 01 EXE / 02 ZIP | NOT TESTED — giới hạn 500.000 / 1.000.000 bytes trong packaging |
| 03 runtime tích hợp | NOT TESTED — target net48, cần chạy chỉ EXE trên Windows |
| 04 UI và chức năng | NOT TESTED |
| 05 OTA từ 1.0.0 | NOT TESTED — chưa thử end-to-end |
| 06 mất mạng, sleep/reboot, nhiều màn hình | NOT TESTED |
| 07 chữ ký/checksum/rollback | NOT TESTED — giữ script xác minh hiện tại |
| 08 RAM/CPU/startup | NOT TESTED |
| 09 Release build/local tests | NOT TESTED — Linux hiện tại không có dotnet/Mono/MSBuild, không clone trực tiếp được |
| 10 bảo mật/khôi phục | NOT TESTED — cần review độc lập và test thực tế |

Đã đối chiếu diff candidate với baseline: không đổi mã Android/Server, chỉ phần Windows và tài liệu/packaging. Quét tĩnh các API .NET 8 đã biết; nhánh có 0 workflow runs tại lần đọc sau commit đầu. Chưa chạy GitHub Actions, chưa ký, chưa tạo Release, chưa merge. HOLD MERGE/RELEASE. Bước tiếp theo: chạy windows/build-local.ps1 trên Windows x64; test riêng các hành vi thực tế, ghi số đo và kết quả; chỉ phát hành khi Owner duyệt.
