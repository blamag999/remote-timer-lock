# Android sau 2.3.0 · Chưa phát hành

- AAPT2 và Kotlin với SDK 34 biên dịch đạt. Còn cảnh báo SOFT_INPUT_ADJUST_RESIZE. Kiểm tra đồng bộ lõi đạt.
- TimerStateCheck và PollPacingCheck đạt. Mô phỏng khóa màn hình kéo dài quá 3,75 giây, dừng kiểm tra khi màn hình tắt, cửa sổ bị ẩn, chọn Wi-Fi khi VPN là mạng mặc định, nhiều Wi-Fi và sai mạng con.
- Chưa chạy trên Lenovo hoặc WARP thật. Cần thử mở khóa chậm, trở về cùng ứng dụng, tắt bật WARP giữa lượt và đối chiếu Lần cuối trên TX3. Chưa đo pin hay thử chính sách chặn LAN.

- Android 2.3.1: biên dịch Kotlin và tài nguyên SDK 34, kiểm thử TimerState, Endpoint và PollPacing đạt. Chưa kiểm tra bố cục trên thiết bị thật.

- Learning Cambridge · 30 kiểm thử server đạt. Mô phỏng trả lời đúng 119 lượt cùng ngày với random.seed(1) đã gặp đủ 1.190 từ khác nhau, có cả sáu dạng trong toàn bộ lượt. Chạy trực tiếp Learning.lesson và advance, không mô phỏng cấp giờ trong phép đo này.
- AAPT2 và Kotlin với Android SDK 34 đạt sau thay đổi gợi ý, còn cảnh báo SOFT_INPUT_ADJUST_RESIZE. Chưa thử trên TX3 hoặc Android thật, chưa kiểm tra thủ công từng nghĩa.
