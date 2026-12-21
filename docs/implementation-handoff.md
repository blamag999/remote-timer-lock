# Bàn giao triển khai Remote Timer Lock

## Trạng thái phiên gần nhất

- **Mốc làm việc:** đồng bộ riêng [kho học liệu](../learning/README.md) lên `main`; không hợp nhất mã `rc`.
- **Đã làm và quyết định:** lưu 577 ảnh v1 và 260 câu; 317 ảnh nhận diện có PNG tương thích nối vào kho hiện tại. Câu và ảnh ngữ cảnh vẫn tách khỏi ảnh hỏi trực tiếp; giữ đường dẫn ảnh cũ và ID từ.
- **Kiểm chứng:** xem [VERIFICATION.md](../VERIFICATION.md); thử với bộ đọc Server 2.3.99 và bộ đọc `rc`.
- **Việc tiếp theo và trở ngại:** TX3 mặc định tải lại theo chu kỳ 6 giờ; chưa xác nhận cấu hình ghi đè hoặc vòng tải trên TX3 thật. Không build hay phát hành APK/OTA cho đợt dữ liệu này.
