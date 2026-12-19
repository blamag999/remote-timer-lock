# Android và TX3 sau RC4 · PIN mở khóa

Nguồn thử nghiệm dựa trên RC4 (2.3.94).

- Gradle 8.9 chạy thành công `:app:compileDebugKotlin` sau khi thêm PIN cấp giờ, Ra ngoài, PIN dự phòng, hàng đợi thống kê và URL HTTPS ngoài mạng. `scripts/sync-core.py --check` đạt.
- 45 bài kiểm thử Server ngoài bộ OTA đạt với Python UTF-8. Kiểm tra HTTP cho phân tách cổng quản trị/thiết bị, mã ghép, tạo và xác thực PIN, và xác nhận đường HTTPS. Kiểm tra lưu mã qua khởi động lại, gửi lại yêu cầu, ưu tiên khóa từ xa và sử dụng không giới hạn trong chế độ Ra ngoài.
- `node --check server/web/app.js` và `git diff --check` đạt. Biểu thức đường dẫn mẫu Cloudflare chỉ khớp ba API thiết bị khi thử cục bộ.
- BLOCKED_VISUAL_QA. Chưa cài thử trên Android, chưa thử mất mạng hoặc dùng 4G/5G với TX3 thật, chưa cấu hình Tunnel trên hạ tầng thật. Chưa đóng gói hay phát hành OTA.
