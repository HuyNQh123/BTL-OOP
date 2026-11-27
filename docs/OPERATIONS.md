# Vận hành SmartEnvelope

## Cấu hình triển khai

- Không dùng `DB_PASSWORD` mặc định. Cung cấp thông tin database bằng secret/environment của nơi triển khai.
- Bật TLS cho MySQL từ xa bằng `DB_USE_SSL=true`; chỉ dùng `DB_ALLOW_PUBLIC_KEY_RETRIEVAL=true` khi cấu hình máy chủ yêu cầu.
- Khi chạy sau HTTPS, đặt `SESSION_COOKIE_SECURE=true`.
- `application-dev.properties` chỉ dành cho máy phát triển. Không kích hoạt profile `dev` trên môi trường công khai vì profile này trả chi tiết lỗi.
- Đặt `APP_BASE_URL` theo địa chỉ HTTPS thật để link trong email hoạt động đúng.
- SMTP và AI key phải được lưu trong secret store của môi trường triển khai, không commit vào Git.

## Sao lưu và khôi phục MySQL

Tạo bản sao lưu nhất quán khi ứng dụng vẫn đang chạy:

```bash
mysqldump --single-transaction --routines --triggers --default-character-set=utf8mb4 \
  -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USERNAME" -p "$DB_NAME" > smart_envelope.sql
```

Giữ file sao lưu ở nơi mã hóa, giới hạn quyền truy cập và theo lịch phù hợp với lượng dữ liệu. Thử khôi phục định kỳ vào một database thử nghiệm trước khi cần dùng thật.

Khôi phục vào một database đã được tạo riêng:

```bash
mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USERNAME" -p "$DB_NAME" < smart_envelope.sql
```

Không chạy lệnh khôi phục trên database đang hoạt động nếu chưa xác nhận mục tiêu, vì dữ liệu hiện tại có thể bị ghi đè.

## Sau khi cập nhật phiên bản

Flyway tự chạy các migration mới lúc khởi động. Trước khi cập nhật môi trường thật, sao lưu database, kiểm tra log migration và xác nhận ứng dụng khởi động thành công. Không chỉnh sửa các migration đã được áp dụng; hãy thêm migration mới.

## Giới hạn vận hành hiện tại

- Bộ giới hạn đăng nhập nằm trong bộ nhớ của một tiến trình; khi chạy nhiều instance, hãy đặt giới hạn bổ sung tại reverse proxy hoặc gateway.
- Tác vụ đóng kỳ chạy trong mỗi instance ứng dụng. Khi chạy nhiều instance, cần dùng khóa phân tán hoặc scheduler tập trung để tránh hai instance xử lý đồng thời.
- Theo dõi log gửi SMTP/AI và lỗi tác vụ định kỳ; cấu hình cảnh báo vận hành ở nền tảng triển khai.
