# Hướng dẫn kiểm thử thủ công SmartEnvelope

Tài liệu này hướng dẫn kiểm tra các luồng chính từ lúc chuẩn bị dữ liệu đến khi thử báo cáo, bảo mật và các tính năng tùy chọn. Đây là checklist thao tác bằng trình duyệt, không thay thế kiểm thử tự động.

## 1. Phạm vi và quy ước

- Chỉ kiểm thử trên máy cá nhân và database thử nghiệm; không dùng database có dữ liệu thật.
- Các đường dẫn dưới đây giả định ứng dụng chạy tại `http://localhost:8080`.
- Sau mỗi thao tác lưu, kiểm tra cả thông báo lẫn số liệu liên quan.
- Các form POST được bảo vệ CSRF; hãy thao tác qua giao diện trình duyệt.
- SMTP, đọc ảnh bằng AI và một số màn hình Admin cần cấu hình riêng, được đánh dấu **Tùy chọn**.

## 2. Chuẩn bị môi trường

1. Cài JDK 17, MySQL 8+ và Maven hoặc cấu hình Maven trong IDE.
2. Tạo database rỗng:

   ```sql
   CREATE DATABASE IF NOT EXISTS smart_envelope
       CHARACTER SET utf8mb4
       COLLATE utf8mb4_unicode_ci;
   ```

3. Sao chép `.env.example` thành `.env`, khai báo kết nối database. Để thử xác minh email, cấu hình SMTP. Để thử AI, khai báo API key, URL và model hợp lệ.
4. Chạy `SmartEnvelopeApplication` trong IDE hoặc dùng `run.bat` từ thư mục dự án. Chờ log báo ứng dụng khởi động và Flyway hoàn tất.
5. Mở `http://localhost:8080`. Đăng ký tối thiểu hai tài khoản thử nghiệm với email khác nhau. Tài khoản thứ hai dùng để thử workspace và lời mời.

### Tạo lại database thử nghiệm

Chỉ chạy khi chấp nhận xóa sạch toàn bộ dữ liệu kiểm thử:

```sql
DROP DATABASE IF EXISTS smart_envelope;
CREATE DATABASE smart_envelope
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

Khởi động lại ứng dụng để Flyway tạo schema. Lệnh này xóa người dùng, giao dịch, ngân sách và lịch sử.

### Dữ liệu gợi ý cho luồng chính

- Tài khoản A: tiền mặt, số dư ban đầu `4.000.000` VND.
- Tài khoản B: ngân hàng, số dư ban đầu `0` VND.
- Kỳ ngân sách thử: tổng khả dụng `4.000.000` VND.
- Chọn các danh mục chi tiêu có sẵn, ví dụ nhu cầu thiết yếu, ăn uống và giải trí.
- Phân bổ tổng các phong bì đúng `4.000.000` VND để xác nhận kỳ.

## 3. Kiểm tra chạy ứng dụng và tài khoản

### T-01 — Đăng ký và đăng nhập

1. Đăng xuất nếu đang có phiên đăng nhập.
2. Mở trang đăng ký, nhập thông tin người dùng và mật khẩu hợp lệ.
3. Yêu cầu mã email, lấy mã từ hộp thư, nhập mã rồi hoàn thành đăng ký.
4. Đăng nhập bằng thông tin vừa tạo; đăng xuất và thử đăng nhập sai mật khẩu.

**Kỳ vọng:** đăng ký hợp lệ tạo tài khoản; mã sai/hết hạn không cho đăng ký; đăng nhập đúng vào dashboard; đăng nhập sai không vào được trang riêng tư.

### T-02 — Đặt lại mật khẩu

**Tùy chọn: cần SMTP.** Tại trang đăng nhập, mở luồng quên mật khẩu, yêu cầu mã cho tài khoản thử nghiệm rồi đặt mật khẩu mới.

**Kỳ vọng:** mã đúng và còn hạn cho phép đổi mật khẩu; mã sai, hết hạn, sai email hoặc vượt số lần nhập không đổi mật khẩu; mật khẩu mới đăng nhập được, mật khẩu cũ không đăng nhập được. Thử gửi mã liên tiếp để kiểm tra giới hạn gửi lại.

### T-03 — Giới hạn đăng nhập

Thử đăng nhập sai nhiều lần trong thời gian ngắn từ cùng trình duyệt/mạng.

**Kỳ vọng:** sau khi vượt ngưỡng, ứng dụng tạm từ chối đăng nhập; đăng nhập thành công xóa bộ đếm thất bại của địa chỉ đó. Bộ đếm hiện lưu trong tiến trình ứng dụng nên khởi động lại có thể xóa bộ đếm.

## 4. Hồ sơ, email và cài đặt tài chính

### T-04 — Hồ sơ và đổi email tài khoản

1. Mở **Hồ sơ**, sửa thông tin được phép sửa và lưu.
2. Yêu cầu mã cho email mới, kiểm tra hộp thư rồi nhập mã.
3. Đăng xuất và kiểm tra đăng nhập bằng email mới nếu email là thông tin đăng nhập.

**Kỳ vọng:** hồ sơ hiển thị dữ liệu mới sau khi tải lại; email chỉ đổi sau khi xác minh thành công; mã sai không làm đổi email.

### T-05 — Email nhận thông báo

**Tùy chọn: cần SMTP.** Mở **Cảnh báo chi tiêu**, nhập địa chỉ nhận thông báo, gửi mã và xác minh. Tạo cảnh báo tại T-17 để kiểm tra email.

**Kỳ vọng:** chỉ đánh dấu địa chỉ nhận là đã xác minh sau khi mã đúng; thông báo trong ứng dụng vẫn dùng được nếu SMTP chưa cấu hình.

### T-06 — Cài đặt tài chính

Mở **Cài đặt tài chính** và:

1. Lưu ngày nhận lương, thu nhập dự kiến, thu nhập theo giờ, ngưỡng cảnh báo và hai giờ nhắc.
2. Chọn lần lượt quy tắc gợi ý `50/30/20` và `HISTORY`, lưu rồi tải lại.
3. Thử ngày lương ngoài 1–31, ngưỡng ngoài 1–100, giá trị âm và giờ không hợp lệ.

**Kỳ vọng:** dữ liệu hợp lệ được giữ sau khi tải lại; đầu vào sai báo lỗi và không lưu. Quy tắc `HISTORY` cần có kỳ ngân sách đã xác nhận.

## 5. Tài khoản, danh mục và quỹ

### T-07 — Tạo và sửa tài khoản

1. Tạo tài khoản A số dư `4.000.000` VND và tài khoản B số dư `0` VND.
2. Sửa tên A; thử đổi loại sau khi tài khoản đã có giao dịch.
3. Thử tạo tài khoản tín dụng, nhập số dư âm hoặc số tiền có phần lẻ.

**Kỳ vọng:** tài khoản hợp lệ được tạo; đổi loại tài khoản có lịch sử giao dịch bị từ chối; tín dụng và số dư không hợp lệ bị từ chối.

### T-08 — Chuyển tiền giữa tài khoản

Chuyển `500.000` từ A sang B. Sau đó thử chuyển giữa cùng một tài khoản, chuyển nhiều hơn số dư hoặc chuyển `0`.

**Kỳ vọng:** A còn `3.500.000`, B có `500.000`; lịch sử chuyển khoản được ghi riêng, không tạo khoản thu/chi trong báo cáo; dữ liệu không đổi khi chuyển không hợp lệ.

### T-09 — Đối chiếu số dư và lưu trữ

1. Đối chiếu B với số dư thực tế khác số dư trong ứng dụng, thêm ghi chú.
2. Kiểm tra lịch sử đối chiếu.
3. Thử lưu trữ B khi còn số dư; đưa số dư về `0`, lưu trữ rồi khôi phục.

**Kỳ vọng:** số dư điều chỉnh và lịch sử thể hiện số cũ/số mới/người thực hiện; tài khoản còn tiền không được lưu trữ; tài khoản đã lưu trữ không nhận giao dịch mới.

### T-10 — Danh mục cá nhân

Tạo danh mục chi tiêu cá nhân và chọn nhóm NEEDS/WANTS/SAVINGS. Thử tạo trùng tên cùng loại rồi ẩn danh mục.

**Kỳ vọng:** danh mục hợp lệ xuất hiện khi chọn cho giao dịch/phong bì; tên trùng bị từ chối; danh mục ẩn không dùng cho giao dịch mới nhưng giao dịch cũ vẫn còn.

### T-11 — Quỹ chung, lời mời và phân quyền

1. Tài khoản 1 tạo quỹ chung; cập nhật tên/mô tả.
2. Mời email tài khoản 2. Đăng nhập tài khoản 2, mở lời mời và chấp nhận.
3. Chuyển qua lại giữa quỹ cá nhân và quỹ chung.
4. Với chủ sở hữu, thử đổi vai trò, xóa thành viên và chuyển quyền sở hữu. Với thành viên, thử tự rời quỹ.
5. Đăng nhập tài khoản không phải thành viên và thử mở URL quỹ.

**Kỳ vọng:** lời mời chỉ được chấp nhận bởi tài khoản có email trùng; quỹ và dữ liệu workspace khác không bị lộ; các thao tác quản trị bị giới hạn theo vai trò; không thể xóa quỹ cá nhân hoặc để quỹ mất chủ sở hữu cuối cùng.

## 6. Ngân sách, phong bì và giao dịch

### T-12 — Tạo kỳ ngân sách

1. Từ tài khoản có tiền, tạo kỳ tháng hiện tại với tổng khả dụng `4.000.000` VND.
2. Chọn chính sách tiền dư: chuyển sang kỳ sau (`CARRY_FORWARD`) hoặc chuyển vào heo đất (`SWEEP_TO_PIGGY`).
3. Thử tạo trùng tháng/năm, đặt tổng lớn hơn số dư khả dụng và nhập tổng bằng `0`.

**Kỳ vọng:** kỳ hợp lệ ở trạng thái nháp; kỳ trùng và tổng vượt số dư khả dụng bị từ chối.

### T-13 — Gợi ý và phân bổ ngân sách

1. Dùng gợi ý ngân sách với tổng `4.000.000`.
2. Tạo phong bì từ các danh mục chi tiêu, tổng phân bổ đúng `4.000.000`.
3. Thử xác nhận khi mới phân bổ một phần; phân bổ đủ rồi xác nhận.
4. Thử phân bổ vượt tổng khả dụng và sửa phong bì nháp.

**Kỳ vọng:** gợi ý 50/30/20 phân bổ theo nhóm danh mục và dùng lịch sử trong nhóm nếu có; tổng gợi ý chỉ đủ toàn bộ thu nhập khi các nhóm cần phân bổ đều có danh mục khả dụng. HISTORY dựa trên các kỳ đã xác nhận gần nhất; kỳ thiếu hoặc vượt phân bổ không được xác nhận; kỳ hợp lệ chuyển sang CONFIRMED.

### T-14 — Khóa phong bì cố định

Trong kỳ đã xác nhận, khóa một phong bì thiết yếu. Thử dùng phong bì khóa làm nguồn bù hoặc để hệ thống chuyển số dư cuối kỳ.

**Kỳ vọng:** phong bì được đánh dấu khóa; số dư bị khóa không dùng làm nguồn bù và không bị chuyển tự động. Chỉ khóa/mở khóa phong bì thuộc kỳ đã xác nhận.

### T-15 — Ghi thu nhập và chi tiêu

1. Ghi một khoản thu nhập vào tài khoản A bằng danh mục thu nhập.
2. Kiểm tra số dư tài khoản và tổng thu nhập kỳ. Nếu kỳ chuyển về nháp, phân bổ phần thu nhập mới và xác nhận lại trước khi ghi chi.
3. Ghi một khoản chi nhỏ hơn số dư phong bì, chọn tài khoản và danh mục tương ứng.
4. Thử chi vượt số dư tài khoản, thiếu phong bì, chọn danh mục sai, nhập số thập phân và chọn ngày ngoài kỳ.
5. Thử ghi thu nhập vào kỳ đã đóng.

**Kỳ vọng:** thu nhập cộng vào tài khoản; nếu kỳ đang mở thì tổng thu nhập tăng và cần phân bổ/xác nhận lại; chi hợp lệ trừ số dư tài khoản và phong bì; dữ liệu không đổi khi đầu vào sai.

### T-16 — Điều chỉnh và hủy giao dịch

1. Sửa giao dịch vừa tạo; kiểm tra lịch sử có dòng cũ được đánh dấu điều chỉnh và dòng thay thế.
2. Hủy một giao dịch khác; kiểm tra số dư tài khoản/phong bì được hoàn tác.
3. Thử sửa/hủy lại giao dịch đã hủy hoặc giao dịch thuộc kỳ đã đóng.

**Kỳ vọng:** lịch sử không bị xóa vật lý; có nhật ký thao tác; số dư hoàn nguyên đúng một lần; giao dịch không còn ở trạng thái hoàn tất không thể sửa/hủy lần nữa.

### T-17 — Lọc, phân trang, CSV và cảnh báo

1. Tạo đủ giao dịch để có hơn một trang; lọc theo ngày, loại, tài khoản, trạng thái và từ khóa.
2. Xuất CSV với cùng bộ lọc, mở bằng Excel/LibreOffice.
3. Ghi chi đến ngưỡng cảnh báo đã cấu hình rồi vượt hạn mức.
4. Mở **Cảnh báo chi tiêu**, tải lại nhiều lần và đánh dấu thông báo đã đọc.

**Kỳ vọng:** danh sách và CSV cùng phản ánh bộ lọc; tiếng Việt/cột CSV hiển thị đúng; cảnh báo xuất hiện khi đạt ngưỡng hoặc vượt hạn mức, không nhân bản khi tải lại; trạng thái đã đọc cập nhật.

## 7. Tiết kiệm và chốt kỳ

### T-18 — Heo đất và mục tiêu tiết kiệm

1. Tạo mục tiêu với số tiền đích và ngày đích.
2. Nạp một phần và chọn phong bì nguồn; kiểm tra số dư phong bì giảm đúng khoản nạp, sau đó nạp đủ mục tiêu.
3. Rút một phần; thử rút nhiều hơn số đã dành.

**Kỳ vọng:** nạp/rút được ghi thành lịch sử; nạp thủ công bắt buộc chọn phong bì không cố định có đủ số dư và trừ khoản đó khỏi phân bổ kỳ; phong bì cố định không xuất hiện như nguồn và request cố tình gửi ID phong bì cố định vẫn bị từ chối. Đạt mục tiêu đổi trạng thái hoàn tất; rút tiền có thể mở lại mục tiêu; rút quá số dư bị từ chối. Heo đất là khoản dành riêng trong ứng dụng, không chuyển tiền ngân hàng thật.

### T-19 — Chuyển tiền dư tháng trước vào mục tiêu

1. Tạo kỳ tháng trước có chính sách `SWEEP_TO_PIGGY`, xác nhận kỳ và để lại số dư ở phong bì không khóa.
2. Chọn mục tiêu đang hoạt động và dùng thao tác chuyển tiền dư.
3. Thử với mục tiêu đã hoàn tất, ngân sách chưa xác nhận, không còn tiền dư hoặc chính sách khác.

**Kỳ vọng mong muốn:** chỉ số dư đủ điều kiện được chuyển; phong bì và tổng phân bổ kỳ cũ giảm; heo đất và mục tiêu tăng; tiền của phong bì khóa không bị gom. Ngày nhận lương có thể ảnh hưởng thời điểm đủ điều kiện.

**Điểm cần ghi nhận khi thử code hiện tại:** scheduler đóng kỳ đã hết hạn lúc 00:15 và thao tác thủ công không chấp nhận kỳ đã CLOSED. Vì vậy, với kỳ tháng trước, có thể thao tác thủ công không còn đủ điều kiện trước ngày nhận lương. Nếu luồng này bị từ chối, ghi nhận là lỗi/điểm cần quyết định về nghiệp vụ; không sửa trạng thái trực tiếp trong database để làm cho bước thử qua.

### T-20 — Đóng kỳ tự động và chuyển tiếp

Scheduler chạy đóng kỳ mỗi ngày lúc **00:15 theo múi giờ Asia/Ho_Chi_Minh**. Dùng kỳ đã kết thúc, đã xác nhận và còn số dư:

- `SWEEP_TO_PIGGY`: tiền dư phong bì không khóa được ghi vào heo đất; số dư phong bì cố định được giữ và chuyển sang phong bì cùng danh mục ở kỳ sau.
- `CARRY_FORWARD`: tiền dư được chuyển sang phong bì cùng danh mục của kỳ sau; nếu kỳ sau chưa có, hệ thống tạo kỳ.
- Kỳ cũ chuyển sang CLOSED và có MonthClose; chạy lại không tạo khoản chuyển trùng.
- Nếu kỳ cũ đã CLOSED trước khi cập nhật phiên bản này, tạo kỳ kế tiếp phải khôi phục số dư phong bì cố định chưa có bản ghi chuyển tiếp; tổng số dư đó không được vượt tiền khả dụng của kỳ mới.

**Cách thử:** chờ scheduler chạy qua 00:15 hoặc gọi `SavingsGoalService.closeExpiredPeriods()` trong kiểm thử tích hợp nội bộ. Không sửa database có dữ liệu thật để giả lập ngày. Nếu kỳ tiếp theo đã đóng, kiểm tra hệ thống không chuyển dở dang.

## 8. Nhắc nhở, báo cáo và AI

### T-21 — Nhắc ngân sách và nhắc cuối ngày

1. Cài giờ nhắc ngân sách và giờ dừng chi tiêu gần thời điểm hiện tại.
2. Để kỳ hiện tại chưa xác nhận, chờ scheduler đến mốc nhắc; sau đó xác nhận kỳ.
3. Chờ đến giờ dừng chi tiêu; kiểm tra thông báo và email nếu SMTP đã xác minh.

**Kỳ vọng:** job kiểm tra mỗi phút; nhắc ngân sách lặp theo giờ từ giờ bắt đầu đến trước giờ dừng; nhắc cuối ngày tạo tối đa một lần/ngày; ngân sách đã xác nhận thì không tiếp tục nhắc phân bổ.

### T-22 — Báo cáo

1. Mở báo cáo tháng có giao dịch đã tạo.
2. So sánh tổng thu, tổng chi và phân loại chi với danh sách giao dịch.
3. Lọc một khoảng ngày tùy chọn; thử chỉ nhập một đầu ngày hoặc ngày bắt đầu sau ngày kết thúc.

**Kỳ vọng:** tổng khớp giao dịch trong phạm vi; khoảng ngày lọc đúng; khoảng ngày sai có thông báo lỗi, không làm ứng dụng dừng.

### T-23 — AI phân tích câu giao dịch

1. Nhập câu như “hôm qua ăn phở 50 nghìn”.
2. Kiểm tra bản nháp: số tiền, loại giao dịch, ngày, danh mục và ghi chú.
3. Chỉnh thông tin nếu cần rồi mới lưu.
4. Thử câu không có số tiền rõ ràng.

**Kỳ vọng:** AI chỉ tạo bản nháp, không tự ghi giao dịch; nội dung thiếu/không chắc cần được kiểm tra. Khi chưa cấu hình API, phân tích từ khóa cục bộ vẫn có thể hoạt động nhưng khả năng hiểu hạn chế.

### T-24 — Đọc hóa đơn bằng ảnh

**Tùy chọn: cần AI_API_KEY và model hỗ trợ ảnh.** Tải ảnh JPG/PNG/WEBP, xem bản nháp và xác nhận thủ công. Thử tệp không phải ảnh, ảnh giả đuôi, MIME không hỗ trợ và tệp vượt giới hạn.

**Kỳ vọng:** chỉ nhận định dạng được hỗ trợ và chữ ký tệp khớp; ảnh lỗi/không rõ không tạo giao dịch; kết quả cần người dùng kiểm tra.

## 9. Chức năng quản trị

**Tùy chọn: cần tài khoản có vai trò ADMIN được cấp sẵn trong database thử nghiệm.** Không tự nâng quyền tài khoản thường trên môi trường có dữ liệu thật.

### T-25 — Quản lý danh mục hệ thống

1. Mở trang danh mục Admin, lọc theo loại/trạng thái/từ khóa.
2. Tạo danh mục, sửa tên/nhóm ngân sách, vô hiệu hóa rồi kích hoạt lại.
3. Thử xóa danh mục đã có giao dịch và danh mục chưa có giao dịch.
4. Đăng nhập bằng tài khoản thường, thử mở `/admin/categories`.

**Kỳ vọng:** chỉ Admin truy cập; bộ lọc hoạt động; danh mục đã có giao dịch không bị xóa vĩnh viễn; vô hiệu hóa vẫn giữ lịch sử.

### T-26 — Quản lý người dùng

Admin tìm kiếm/lọc người dùng, xem chi tiết, khóa rồi mở khóa tài khoản thử nghiệm. Thử các thao tác bị hạn chế đối với Admin hiện tại.

**Kỳ vọng:** trạng thái cập nhật đúng; người dùng bị khóa không đăng nhập được; không thể vô tình khóa Admin hoạt động cuối cùng.

## 10. Quyền truy cập và tính toàn vẹn dữ liệu

Thử các trường hợp sau với hai tài khoản/quỹ:

- Tài khoản A không xem/sửa được giao dịch, tài khoản, phong bì hoặc thông báo riêng của B.
- Thành viên VIEWER xem được dữ liệu nhưng thao tác ghi bị từ chối.
- Không dùng ID tài khoản/phong bì/danh mục thuộc workspace khác để gửi form.
- Tải lại trang sau khi ghi giao dịch, chuyển tài khoản hoặc nạp tiết kiệm; dữ liệu không được ghi trùng do refresh.
- Thử số tiền âm, bằng 0, có phần lẻ VND, ngày sai, tên trống và ghi chú vượt giới hạn.

**Kỳ vọng:** lỗi quyền bị từ chối; dữ liệu workspace khác không thay đổi; số dư tài khoản, phong bì, heo đất và lịch sử khớp nhau sau mỗi nghiệp vụ.

## 11. Ghi nhận kết quả

| Mã | Kết quả (Đạt/Lỗi/Bỏ qua) | Dữ liệu dùng | Bước lỗi | Ảnh/log liên quan | Người kiểm tra, ngày |
|---|---|---|---|---|---|
| T-01 |  |  |  |  |  |

Khi báo lỗi, ghi tài khoản/quỹ thử nghiệm, đường dẫn, dữ liệu nhập, kết quả thực tế và mong đợi. Không đưa mật khẩu, App Password SMTP hay API key vào ảnh/log gửi nhóm.

## 12. Tiêu chí hoàn tất một vòng kiểm thử

- Tất cả mục bắt buộc T-01 đến T-23 có kết quả; T-25/T-26 được chạy nếu có tài khoản Admin.
- SMTP/AI có thể đánh dấu Bỏ qua nếu chưa cấu hình; ghi rõ lý do.
- Không có chênh lệch số dư sau các luồng thu, chi, hoàn tác, chuyển tài khoản, nạp/rút tiết kiệm và đóng kỳ.
- Mọi lỗi có đủ bước tái hiện và được kiểm tra lại sau khi sửa.
