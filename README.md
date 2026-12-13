# My Work Time – app iOS & Android

Ứng dụng chấm công, tính lương theo giờ cho nhiều công việc, thống kê, quy đổi tiền tệ, khuôn mẫu ca làm và quản lý nghỉ phép. Project này dùng Capacitor để đóng gói giao diện web (`www/index.html`) thành app iOS thật.

## Trong thư mục có gì

| Thư mục / file | Nội dung |
|---|---|
| `www/index.html` | Toàn bộ app (giao diện + logic), chạy offline |
| `ios/` | Project Xcode đã tạo sẵn (icon, màn hình khởi động, quyền thông báo) |
| `assets/` | Icon 1024×1024 và ảnh splash gốc |
| `capacitor.config.json` | Tên app, Bundle ID, màu khởi động |

Tính năng trên bản iOS:

- Dữ liệu lưu trên máy (Capacitor Preferences), không mất khi tắt app
- Nhắc giờ: thông báo 15 phút trước mỗi ca chưa chấm công (14 ngày tới)
- Tỷ giá tự cập nhật trực tuyến mỗi ngày (open.er-api.com), có thể tự sửa
- Sao lưu: xuất file `.json` qua bảng Chia sẻ của iOS (lưu vào Tệp, gửi Zalo, email…), khôi phục từ file

## Build và cài lên iPhone

Bạn cần: một máy **Mac** có **Xcode** (bản mới, cài từ App Store), **Node.js 24 trở lên** (https://nodejs.org), và một **Apple ID**.

1. Giải nén, mở Terminal tại thư mục này.
2. Cài thư viện:
   ```bash
   npm install
   ```
3. Đồng bộ project iOS:
   ```bash
   npx cap sync ios
   ```
4. Mở Xcode:
   ```bash
   npx cap open ios
   ```
5. Trong Xcode, chọn target **App** → tab **Signing & Capabilities**:
   - **Team**: chọn Apple ID của bạn (Add Account nếu chưa có).
   - **Bundle Identifier**: đổi `com.myworktime.app` thành tên riêng, ví dụ `com.tenban.myworktime` (bắt buộc nếu bị báo trùng).
6. Cắm iPhone vào Mac, trên iPhone bật **Cài đặt → Quyền riêng tư & Bảo mật → Chế độ nhà phát triển**, rồi chọn iPhone ở thanh trên cùng của Xcode và bấm nút ▶ (Run).
7. Lần đầu mở app, vào **Cài đặt → Cài đặt chung → Quản lý VPN & Thiết bị** để tin cậy chứng chỉ nhà phát triển.

### Lưu ý về chữ ký

- **Apple ID miễn phí**: app chạy được trên máy của bạn nhưng hết hạn sau 7 ngày, phải bấm Run lại từ Xcode.
- **Tài khoản Apple Developer (trả phí)**: dùng **Product → Archive → Distribute App** để đưa lên **TestFlight / App Store**, hoặc xuất file `.ipa` (Ad Hoc) cài cho các máy đã đăng ký.
- **Không có Mac**: có thể build trên dịch vụ đám mây có máy macOS (Codemagic, GitHub Actions, Ionic Appflow). Vẫn cần tài khoản Apple Developer để ký app.

## Không có Mac? Tạo file .ipa trên GitHub rồi cài từ máy Windows

Apple chỉ cho build app iOS trên macOS. Project này có sẵn quy trình `.github/workflows/build-app.yml`. Quy trình này dùng máy Mac đám mây của GitHub để build ra file **MyWorkTime.ipa**, bạn không cần có Mac.

### Bước 1: Build file .ipa trên GitHub

1. Đăng nhập https://github.com (tạo tài khoản miễn phí nếu chưa có), bấm **New repository**, đặt tên `my-work-time`, rồi bấm **Create repository**.
2. Giải nén `My-Work-Time-iOS.zip`. Trong repo vừa tạo, bấm **uploading an existing file**. Kéo **toàn bộ nội dung bên trong** thư mục `My-Work-Time-iOS` vào (gồm `.github`, `ios`, `www`, `assets`, `package.json`, `package-lock.json`, `capacitor.config.json`…), rồi bấm **Commit changes**.
   - Nếu thư mục `.github` không lên được: bấm **Add file → Create new file**, đặt tên `.github/workflows/build-app.yml`, rồi dán nội dung file đó vào.
3. Mở tab **Actions**. Quy trình **Build iOS app (.ipa)** sẽ tự chạy, mất khoảng 10–20 phút. Nếu nó không tự chạy, chọn quy trình này và bấm **Run workflow**.
4. Khi có dấu tích xanh, về trang chính của repo, mở mục **Releases** và tải file **MyWorkTime.ipa**.

### Bước 2: Cài file .ipa lên iPhone bằng Sideloadly (Windows)

1. Cài **iTunes** và **iCloud** tải từ trang của Apple. Không dùng bản trên Microsoft Store.
2. Cài **Sideloadly** từ https://sideloadly.io
3. Cắm iPhone vào máy tính bằng cáp, mở khóa iPhone, rồi chọn **Tin cậy** máy tính này.
4. Mở Sideloadly, kéo `MyWorkTime.ipa` vào, nhập Apple ID, bấm **Start**, rồi nhập mật khẩu Apple ID.
5. Trên iPhone, vào **Cài đặt → Cài đặt chung → Quản lý VPN & Thiết bị**, chọn Apple ID của bạn và bấm **Tin cậy**. Nếu iPhone yêu cầu, bật **Cài đặt → Quyền riêng tư & Bảo mật → Chế độ nhà phát triển**.
6. Với Apple ID miễn phí, app chạy được 7 ngày. Hết hạn thì mở Sideloadly cài lại cùng file đó. Đừng xóa app trước khi cài lại, để giữ dữ liệu. Apple ID miễn phí cài được tối đa 3 app tự ký cùng lúc.

## TestFlight (cài app iPhone bằng link)

Cần tài khoản **Apple Developer Program**. Làm một lần:

1. Trong **App Store Connect**, tạo app với Bundle ID `com.myworktime.app`.
2. Vào **Users and Access → Integrations → App Store Connect API**, tạo một key với quyền **App Manager**. Tải file `.p8` về, ghi lại **Key ID** và **Issuer ID**. Team ID xem ở developer.apple.com → Membership.
3. Trong repo GitHub, vào **Settings → Secrets and variables → Actions → New repository secret** và tạo 4 secret:
   - `APPSTORE_KEY_ID`: Key ID
   - `APPSTORE_ISSUER_ID`: Issuer ID
   - `APPSTORE_API_KEY`: toàn bộ nội dung file `.p8`, mở bằng Notepad rồi chép hết
   - `APPLE_TEAM_ID`: Team ID
4. Vào tab **Actions**, chọn quy trình build rồi bấm **Run workflow**, hoặc đẩy code mới lên. Bước `testflight` sẽ build bản có ký và tải lên App Store Connect.
5. Trong **TestFlight**, tạo nhóm **External**, thêm bản build vào nhóm, rồi bật **Public Link**. Bản build đầu tiên phải được Apple duyệt. Sau khi duyệt, ai có link cũng cài được qua app TestFlight.

## Bản Android

Thư mục `android/` là project Android (Capacitor 9, Android 8.0 trở lên). Mỗi lần đẩy code lên nhánh `main`, GitHub Actions sẽ build và đưa file lên mục **Releases**:

- **MyWorkTime.apk**: cài thẳng lên điện thoại Android. Tải file về máy, mở file, cho phép **Cài ứng dụng không rõ nguồn gốc** khi được hỏi, rồi bấm **Cài đặt**.
- **MyWorkTime.aab**: file để tải lên Google Play. Chỉ có khi repo đã có khóa ký. Bạn cần tạo 4 secret trong *Settings → Secrets and variables → Actions*: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

Build trên máy có Android Studio: chạy `npm install`, `npx cap sync android`, rồi `npx cap open android`.

## Sửa app

Mọi giao diện và logic nằm trong `www/index.html`. Sau khi sửa, chạy:

```bash
npx cap copy ios
npx cap copy android
```

rồi bấm Run lại trong Xcode.

## Ghi chú

- Nút "Đăng nhập bằng email" trên bản iOS lưu hồ sơ (tên, email) trên máy. Đăng nhập Google thật và đồng bộ đám mây cần thêm một máy chủ (ví dụ Firebase Authentication + Firestore) với Google OAuth Client ID của bạn.
- Bản chạy trong Claude (artifact) dùng chung giao diện này và đồng bộ dữ liệu qua tài khoản Claude.
