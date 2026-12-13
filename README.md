# Nốt — nghe nhạc YouTube không quảng cáo

App Android dùng cá nhân: tìm và nghe nhạc từ YouTube, không quảng cáo, phát tiếp khi tắt màn hình.

## Tính năng

- **Trang chủ**: nhạc nghe gần đây, gợi ý theo thể loại (V-Pop, Lo-fi, Acoustic, Rap Việt…).
- **Tìm kiếm**: lọc theo Bài hát / Video / Tất cả, hoặc dán thẳng link YouTube.
- **Trình phát**: tua, lặp, phát ngẫu nhiên, hẹn giờ tắt.
- **Phát nền**: nhạc chạy khi tắt màn hình, có nút điều khiển trên màn hình khoá và thanh thông báo.
- **Không quảng cáo**: app chỉ tải luồng âm thanh nên không có quảng cáo của YouTube. Đoạn tài trợ trong video được bỏ qua tự động nhờ SponsorBlock.
- **Chia sẻ từ YouTube**: trong app YouTube bấm Chia sẻ → Nốt để nghe bài đó.

## Build

Mỗi lần đẩy code lên nhánh `main`, GitHub Actions tự build. File APK nằm trong mục **Actions → lần chạy mới nhất → Artifacts**.

Build trên máy: mở thư mục này bằng Android Studio, hoặc chạy `./gradlew assembleRelease` (cần JDK 21).

## Ghi chú

- Dựa trên [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPLv3) và [SponsorBlock](https://sponsor.ajay.app).
- YouTube thay đổi thường xuyên; nếu app không phát được, cập nhật phiên bản NewPipe Extractor trong `app/build.gradle.kts` rồi build lại.
- Chỉ dùng cho mục đích cá nhân.
