# TV5 — Giải thích toàn bộ luồng tích hợp AI

Tài liệu này chỉ nói về **phần AI và gợi ý phân bổ** trong mục TV5 của [PHAN_CONG.md](PHAN_CONG.md#L72). Mở tài liệu trong VS Code rồi **Ctrl + Click** vào tên file/dòng để nhảy thẳng tới mã nguồn. Đọc theo thứ tự: giao diện → API nội bộ → service → kết quả trả về → kiểm tra khi lưu.

## 1. Nhìn toàn bộ trước khi đọc từng dòng

```text
Người dùng nhập câu / chọn ảnh tại form giao dịch
  → JavaScript fetch('/api/ai/parse' hoặc '/api/ai/receipt')
  → AIController lấy danh mục phong bì trong workspace hiện tại
  → AIService gọi nhà cung cấp AI hoặc phân tích câu bằng từ khóa
  → AIParseResponse (bản nháp JSON)
  → JavaScript điền các ô trên form
  → Người dùng kiểm tra và bấm Lưu Giao Dịch
  → TransactionController → TransactionService → cơ sở dữ liệu

Form ngân sách / form phong bì
  → GET /api/ai/budget-suggestions?income=...
  → AIController → BudgetService.suggestAllocations()
  → JSON gợi ý hiển thị hoặc điền hạn mức
```

**API là gì trong dự án này?** API nội bộ là các địa chỉ HTTP mà trang web gọi để nhận JSON: ba đường dẫn dưới `/api/ai`. API bên ngoài là địa chỉ của nhà cung cấp mô hình trong `AI_API_URL`. Trình duyệt gọi **máy chủ của ứng dụng**; chỉ `AIService` trên máy chủ mới gửi `AI_API_KEY` cho nhà cung cấp. Nút “Phân tích”/“Đọc hóa đơn” chỉ tạo bản nháp; không lưu giao dịch.

## 2. Các file và thư viện cần Ctrl + Click

| File | Vai trò |
| --- | --- |
| [transaction/form.html](../src/main/resources/templates/transaction/form.html#L14) | Các ô nhập, nút AI, JavaScript gọi API và điền bản nháp. |
| [AIController.java](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L25) | Khai báo ba API nội bộ và nhận request. |
| [AIParseRequest.java](../src/main/java/com/smartenvelope/dto/ai/AIParseRequest.java#L6) | Kiểu dữ liệu JSON gửi lên khi phân tích câu. |
| [AIService.java](../src/main/java/com/smartenvelope/service/AIService.java#L26) | Phân tích câu, kiểm tra ảnh, gọi mô hình và đọc phản hồi. |
| [AIParseResponse.java](../src/main/java/com/smartenvelope/dto/ai/AIParseResponse.java#L7) | Kiểu dữ liệu JSON bản nháp trả về. |
| [BudgetService.java](../src/main/java/com/smartenvelope/service/BudgetService.java#L47) | Tính gợi ý phân bổ bằng quy tắc và lịch sử. |
| [budget/form.html](../src/main/resources/templates/budget/form.html#L53), [envelope/form.html](../src/main/resources/templates/envelope/form.html#L48) | Hai nơi gọi API gợi ý ngân sách. |
| [TransactionController.java](../src/main/java/com/smartenvelope/controller/transaction/TransactionController.java#L145), [TransactionService.java](../src/main/java/com/smartenvelope/service/TransactionService.java#L85) | Chỉ chạy khi người dùng thực sự lưu; kiểm tra và ghi giao dịch. |
| [SecurityConfig.java](../src/main/java/com/smartenvelope/config/SecurityConfig.java#L62), [application.properties](../src/main/resources/application.properties#L65), [.env.example](../.env.example#L26) | Quyền truy cập, CSRF và cấu hình nhà cung cấp AI. |

[pom.xml](../pom.xml#L21) đặt Java 17; Spring Web MVC xử lý `@RestController`, request/response HTTP; Spring Validation kiểm tra DTO; Jackson `ObjectMapper` đọc/ghi JSON; Thymeleaf dựng form; Spring Security yêu cầu đăng nhập và CSRF. `HttpClient`, `HttpRequest`, `HttpResponse` là **thư viện chuẩn Java**, không có OpenAI/Gemini Java SDK riêng. Lombok `@RequiredArgsConstructor` tạo constructor cho ba field `final` của controller để Spring tiêm service.

## 3. Từ form đến API phân tích câu

Ở [form dòng 14–23](../src/main/resources/templates/transaction/form.h  (`editing != true`). `aiPrompt` là ô nhập câu; `aiParseButton` là nút `type="button"`, nên bấm nó **không submit form**. `maxlength="1000"` ở trình duyệt và `@Size(max=1000)` ở server cùng giới hạn độ dài. `aiParseMessage` hiển thị trạng thái, lỗi và độ tin cậy. Form còn có CSRF hidden field ở dòng 15.

Ở [JavaScript dòng 220–228](../src/main/resources/templates/transaction/form.html#L220), khi bấm Phân tích: kiểm tra câu không rỗng, khóa nút, dùng `fetch` gửi `POST /api/ai/parse`, header `Content-Type: application/json` và `X-CSRF-TOKEN` lấy từ hidden field ở [dòng 84](../src/main/resources/templates/transaction/form.html#L84). Body là `JSON.stringify({ rawPrompt: aiPrompt.value.trim() })`. `await response.json()` đọc phản hồi; HTTP lỗi thì ném `Error`, hiện chữ đỏ; thành công thì gọi `applyAIDraft(draft)`; `finally` mở lại nút. Trình duyệt dùng phiên đăng nhập hiện tại.

Ví dụ request nội bộ:

```http
POST /api/ai/parse
Content-Type: application/json
X-CSRF-TOKEN: <token của phiên đăng nhập>

{"rawPrompt":"Sáng nay ăn phở 65k"}
```

[AIParseRequest.java](../src/main/java/com/smartenvelope/dto/ai/AIParseRequest.java#L6) là Java `record` chỉ chứa `rawPrompt`; `@NotBlank` chặn rỗng và `@Size` chặn quá 1.000 ký tự. [AIController dòng 34–37](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L34) nhận `@RequestBody`, kích hoạt validation bằng `@Valid`, rồi lấy danh sách tên danh mục từ `transactionService.getCurrentWorkspaceEnvelopes()`, bỏ trùng bằng `distinct()`, truyền cùng câu sang `aiService.parse(...)`. Hàm [getCurrentWorkspaceEnvelopes()](../src/main/java/com/smartenvelope/service/TransactionService.java#L65) chỉ lấy phong bì thuộc các kỳ **CONFIRMED** của workspace hiện tại. Đây là lý do AI chỉ được gợi ý tên danh mục đang có phong bì đã xác nhận; danh sách đó có thể trống.

### Hai nhánh trong `AIService.parse`

[Constructor dòng 36–42](../src/main/java/com/smartenvelope/service/AIService.java#L36) nhận `apiKey`, `apiUrl`, `model` từ Spring. [Hàm `parse` dòng 44–52](../src/main/java/com/smartenvelope/service/AIService.java#L44) chuẩn hóa câu bằng `trim()`. Nếu có key, nó thử `remoteParse`; **bất kỳ exception nào** khi gọi/đọc phản hồi AI đều bị bắt và chuyển sang `localParse`. Nếu không có key, đi thẳng vào `localParse`. Nhánh này vẫn trả bản nháp; UI cần cho biết mức tin cậy và người dùng kiểm tra lại.

**Nhánh gọi mô hình:** [`remoteParse` dòng 86–92](../src/main/java/com/smartenvelope/service/AIService.java#L86) tạo lời nhắc bằng tiếng Việt: yêu cầu JSON với `amount` tính bằng VND, `category` thuộc danh sách đã có, `type` là `EXPENSE`/`INCOME`, `note`, `transactionDate`, `confidence`; ngày mặc định lấy theo `Asia/Ho_Chi_Minh`. Sau đó gọi chung `invoke(...)` với một phần nội dung dạng text.

[`invoke` dòng 94–113](../src/main/java/com/smartenvelope/service/AIService.java#L94) tạo payload dạng Chat Completions: `model`, `response_format: {type: "json_object"}`, `messages` chứa `role: "user"` và mảng `content`. `ObjectMapper.writeValueAsString` đổi Map Java thành JSON. `HttpRequest` gửi POST tới `apiUrl`, thêm `Authorization: Bearer <apiKey>` và `Content-Type: application/json`; timeout kết nối là 10 giây ([dòng 34](../src/main/java/com/smartenvelope/service/AIService.java#L34)), timeout request là 45 giây. Nếu HTTP không phải 2xx thì ném `IOException`. Kết quả nhà cung cấp phải có `choices[0].message.content` là **chuỗi JSON**; `ObjectMapper.readTree` đọc JSON ngoài rồi đọc chuỗi JSON bên trong. Đây là **API bên ngoài**, khác `/api/ai/parse` của ứng dụng.

Sau đó `invoke` ánh xạ `amount` → `suggestedAmount`, `category` → `suggestedCategory`, `note` → `note`, `type` → `suggestedType`, `transactionDate` → ngày và `confidence` → độ tin cậy trong [`AIParseResponse`](../src/main/java/com/smartenvelope/dto/ai/AIParseResponse.java#L7). Nếu `type` không phải `INCOME`, nó mặc định là `EXPENSE`; ngày sai định dạng thì dùng ngày hiện tại; thiếu confidence thì mặc định `0.75`. `textOrNull` đổi chuỗi rỗng/chữ `null` thành Java `null`. **Code không xác thực lại** tên danh mục, số tiền hay khoảng confidence của JSON mô hình trước khi tạo bản nháp; phía form và bước lưu còn kiểm tra các điều kiện quan trọng.

**Nhánh từ khóa:** [`localParse` dòng 115–142](../src/main/java/com/smartenvelope/service/AIService.java#L115) chạy trên **server Java**, không chạy trên thiết bị/trình duyệt, dù thông báo trả về dùng chữ “trên thiết bị”. Biểu thức chính quy [`AMOUNT`](../src/main/java/com/smartenvelope/service/AIService.java#L27) tìm số và hậu tố `triệu`, `tr`, `k`, `nghìn`, `ngàn`; code đổi dấu phân cách, nhân 1.000/1.000.000 và làm tròn tới đồng. Vòng `while (matcher.find())` khiến **số khớp cuối cùng** trở thành số tiền, nên câu chứa nhiều số cần kiểm tra kỹ. Từ khóa “lương”, “nhận tiền”, “thu nhập”… cho ra `INCOME`; còn lại là `EXPENSE`. “Hôm qua”/“hôm kia” trừ 1/2 ngày; trường hợp khác dùng ngày hiện tại tại Việt Nam. [`inferCategory` dòng 144–165](../src/main/java/com/smartenvelope/service/AIService.java#L144) thử các nhóm ăn uống, đi lại, nhà/tiện ích, học, y tế, hiếu hỉ, mua sắm/giải trí rồi **tìm tên tương ứng trong danh sách danh mục được truyền vào**; nếu không thấy thì `null`. Confidence là `0` khi không thấy số tiền, `0.45` khi thấy tiền nhưng không thấy danh mục, `0.65` khi thấy cả hai. Đây là điểm số quy ước trong code, không phải phép đo xác suất đã được hiệu chỉnh.

## 4. Luồng đọc ảnh hóa đơn

Ở [form dòng 20–21](../src/main/resources/templates/transaction/form.html#L20), `receiptImage` nhận JPG/PNG/WEBP; `receiptParseButton` cũng là `type="button"`. [JavaScript dòng 229–238](../src/main/resources/templates/transaction/form.html#L229) tạo `FormData`, append file với key **`image`** và token `_csrf`, rồi gửi `POST /api/ai/receipt`. Không tự đặt `Content-Type` vì trình duyệt phải tạo multipart boundary. Nó dùng chung `applyAIDraft` để điền form hoặc hiện lỗi.

[AIController dòng 40–45](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L40) khai báo `consumes = multipart/form-data`, nhận `MultipartFile`, lấy tên, MIME, byte ảnh và tên danh mục phong bì đã xác nhận. Tên file được chuyển vào `parseReceipt` nhưng **hiện không được dùng** trong thân hàm.

[`parseReceipt` dòng 54–74](../src/main/java/com/smartenvelope/service/AIService.java#L54) lần lượt kiểm tra ảnh có dữ liệu, không quá `8 * 1024 * 1024` byte, MIME thuộc JPEG/PNG/WEBP, và chữ ký byte phải khớp MIME qua [`matchesImageSignature`](../src/main/java/com/smartenvelope/service/AIService.java#L76). Sau đó yêu cầu `apiKey` không rỗng. Khác phân tích văn bản, **không có OCR hay fallback cục bộ** cho ảnh. Ảnh được mã hóa Base64 thành `data:<MIME>;base64,...`, đưa vào phần `image_url` với `detail: high`; phần text yêu cầu mô hình trích số tiền, danh mục, ghi chú, ngày, `type=EXPENSE`, confidence. Hai phần đi qua cùng `invoke`. Lỗi từ nhà cung cấp được đổi thành thông báo chung “Không đọc được hóa đơn…”; lỗi kiểm tra đầu vào thì trả thông báo cụ thể.

Ảnh ở đây được **gửi ra nhà cung cấp AI đã cấu hình**. File ảnh không được lưu thành giao dịch trong luồng này; phản hồi chỉ là dữ liệu nháp. `AIController.badAIRequest` ở [dòng 52–55](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L52) đổi `IllegalArgumentException` từ các hàm thành HTTP 400 với JSON `{"message":"..."}` để JavaScript hiện cho người dùng. Lỗi `@Valid` và lỗi đọc multipart thuộc cơ chế xử lý khác của Spring, không đi qua handler `IllegalArgumentException` này.

## 5. JSON bản nháp được điền vào form thế nào?

[`AIParseResponse`](../src/main/java/com/smartenvelope/dto/ai/AIParseResponse.java#L7) có bảy trường: `suggestedAmount` (`BigDecimal`), `suggestedCategory` (`String`), `suggestedType` (`TransactionType`), `note`, `confidence`, `transactionDate` (`LocalDate`), `message`. Ví dụ hình dạng phản hồi (giá trị có thể khác tùy mô hình hoặc từ khóa):

```json
{
  "suggestedAmount": 65000,
  "suggestedCategory": "Ăn uống",
  "suggestedType": "EXPENSE",
  "note": "Sáng nay ăn phở 65k",
  "confidence": 0.65,
  "transactionDate": "2026-11-30",
  "message": "..."
}
```

[`applyAIDraft` dòng 197–219](../src/main/resources/templates/transaction/form.html#L197) điền loại, số tiền, ngày, ghi chú khi trường tương ứng có giá trị. Với danh mục, nó tìm `<option>` có **tên hiển thị khớp chính xác** với `suggestedCategory`; API trả tên, form lưu `categoryId`, nên bước đổi tên → ID nằm ở đây. Sau khi gán, nó gọi [`filter`](../src/main/resources/templates/transaction/form.html#L143): lọc danh mục theo loại, lọc phong bì theo ngày/kỳ xác nhận, chọn phong bì phù hợp, kiểm tra có cần phong bì nguồn bù không. Nếu là khoản chi mà không có danh mục hợp lệ sau lọc, `applyAIDraft` chọn danh mục hệ thống **Mục khác** (nếu có) và yêu cầu người dùng chọn phong bì bù. Cuối cùng hiển thị thông báo và confidence dạng phần trăm.

Điểm cần nhớ: AI không trả `accountId`, `envelopeId` hay `sourceEnvelopeId`; người dùng phải chọn/kiểm tra tài khoản, và JavaScript chỉ tự chọn phong bì khi có phong bì phù hợp. [`filter` dòng 143–195](../src/main/resources/templates/transaction/form.html#L143) có thể đổi lại loại giao dịch về `INCOME` nếu ngày đó chưa có ngân sách đã xác nhận. Nó cũng kiểm tra hạn mức và hiện cảnh báo giờ làm ở [dòng 121](../src/main/resources/templates/transaction/form.html#L121). Vì vậy “AI đoán EXPENSE” chưa đồng nghĩa form có thể ghi khoản chi.

Khi bấm **Lưu Giao Dịch**, form gửi `POST /transactions` ở [dòng 14 và 46](../src/main/resources/templates/transaction/form.html#L14), tới [`TransactionController.create`](../src/main/java/com/smartenvelope/controller/transaction/TransactionController.java#L145). `@Valid @ModelAttribute TransactionRequest` kiểm tra trường nhập rồi gọi [`TransactionService.createTransaction`](../src/main/java/com/smartenvelope/service/TransactionService.java#L85). Service kiểm tra quyền ghi, tiền nguyên VND, tài khoản thuộc workspace/đang hoạt động, loại danh mục hợp lệ; khoản chi còn cần kỳ ngân sách đã xác nhận, tài khoản đủ số dư, phong bì cùng kỳ/đúng danh mục hoặc phong bì bù đủ tiền. Chỉ sau các bước đó nó mới thay đổi số dư, lưu giao dịch và audit trong transaction DB. **Không có lệnh lưu DB trong `AIService` hay `AIController`.**

## 6. API “gợi ý ngân sách” dùng ở đâu?

[`GET /api/ai/budget-suggestions`](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L47) nhận `income` dạng `BigDecimal` và trả `Map<String, BigDecimal>`: key là **tên danh mục**, value là số đồng đề xuất. Ví dụ `GET /api/ai/budget-suggestions?income=10000000`. Endpoint này gọi [`BudgetService.suggestAllocations`](../src/main/java/com/smartenvelope/service/BudgetService.java#L47); **không gọi mô hình, không dùng `AI_API_KEY`**. Đường dẫn nằm dưới `/api/ai` nhưng thuật toán ở `BudgetService` (phần nghiệp vụ ngân sách), nên hiểu “AI” ở tên endpoint là nhóm chức năng gợi ý, không phải mọi gợi ý đều do mô hình sinh ra.

[`suggestAllocations` dòng 47–85](../src/main/java/com/smartenvelope/service/BudgetService.java#L47) trả `{}` nếu thu nhập không dương; báo lỗi nếu có phần lẻ đồng. Nó đọc `defaultRule` của người dùng (mặc định `50/30/20`) và lấy tối đa **ba kỳ CONFIRMED mới nhất** của workspace. Nếu quy tắc khác `50/30/20`, nó cộng tiền đã phân bổ ở phong bì từng danh mục trong lịch sử, lấy tỷ lệ `tiền danh mục / tổng phân bổ`, nhân với `income` mới, làm tròn xuống rồi chia số đồng còn dư theo phần lẻ lớn nhất. Không có lịch sử thì trả `{}`.

[`suggestBy503020` dòng 88–126](../src/main/java/com/smartenvelope/service/BudgetService.java#L88) lấy danh mục chi còn hoạt động, nhóm theo `BudgetGroup` NEEDS/WANTS/SAVINGS, tính mục tiêu 50%/30%/phần còn lại 20%. Trong từng nhóm, nếu có lịch sử thì dùng tỷ trọng phân bổ cũ; nếu không có thì chia đều cho các danh mục. Code làm tròn xuống rồi phân phối các đồng dư. Nếu một nhóm không có danh mục, nhóm đó không tạo mục gợi ý tương ứng. Đây là **lịch sử phân bổ phong bì**, không phải số đã chi thực tế.

Ở [`budget/form.html` dòng 53–84](../src/main/resources/templates/budget/form.html#L53), nút “Tính gợi ý” và thay đổi thu nhập (đợi 450 ms) gọi API rồi **chỉ hiển thị** danh sách; không tự lưu vào kỳ ngân sách. Ở [`envelope/form.html` dòng 56–75](../src/main/resources/templates/envelope/form.html#L56), nút gợi ý lấy thu nhập của kỳ đã chọn, tìm số tiền theo **tên danh mục** và điền `allocatedAmount`; khi tạo mới, đổi danh mục cũng có thể tự gọi nếu hạn mức đang rỗng/0. Vẫn phải submit form phong bì để lưu.

## 7. Cấu hình, quyền truy cập và các điểm dễ nhầm

- [`application.properties` dòng 65–68](../src/main/resources/application.properties#L65): `AI_API_KEY` rỗng theo mặc định; `AI_API_URL` mặc định là endpoint Chat Completions của OpenAI; `AI_MODEL` mặc định `gpt-4o-mini`. [`.env.example` dòng 26–30](../.env.example#L26) đưa ví dụ cấu hình **Gemini qua endpoint tương thích OpenAI**. Ba giá trị phải khớp nhà cung cấp đang dùng. `.env.example` là ví dụ; không đưa khóa thật vào tài liệu hoặc commit.
- [`SecurityConfig` dòng 62–86](../src/main/java/com/smartenvelope/config/SecurityConfig.java#L62): `/api/ai/**` không thuộc danh sách public, nên cần đăng nhập. CSRF mặc định được giữ ở [dòng 108–112](../src/main/java/com/smartenvelope/config/SecurityConfig.java#L108): POST JSON gửi token ở header; POST multipart gửi `_csrf` trong `FormData`.
- Danh mục truyền vào mô hình lấy từ **phong bì của kỳ đã xác nhận**, nhưng `<select>` trên form lấy từ danh mục hiện có của user. Mô hình có thể vẫn trả tên không khớp; JavaScript sẽ không chọn được danh mục đó, khoản chi có thể chuyển sang “Mục khác”.
- `parse` nuốt lỗi nhà cung cấp để giữ chức năng nhập nhanh. Nếu thấy confidence `0.45`/`0.65` cùng thông báo từ khóa, đó là nhánh cục bộ trên server. Đọc ảnh không có nhánh này.
- API phân tích có thể điền sai số tiền/ngày/danh mục, nhất là câu có nhiều số hoặc ảnh mờ. Bước lưu của `TransactionService` bảo vệ quy tắc tài chính, nhưng người dùng vẫn phải tự xác nhận **ý nghĩa** của dữ liệu đã điền.

## 8. Cách tự lần theo mã trong VS Code

1. Mở [nút “Phân tích”](../src/main/resources/templates/transaction/form.html#L19), rồi [listener gọi fetch](../src/main/resources/templates/transaction/form.html#L220).
2. Từ đường dẫn `/api/ai/parse`, mở [method `parse` của controller](../src/main/java/com/smartenvelope/controller/ai/AIController.java#L34), Ctrl + Click vào `AIParseRequest`, `getCurrentWorkspaceEnvelopes`, `aiService.parse`.
3. Trong [`AIService.parse`](../src/main/java/com/smartenvelope/service/AIService.java#L44), đi cả hai nhánh `remoteParse → invoke` và `localParse → inferCategory`.
4. Trở lại [form `applyAIDraft`](../src/main/resources/templates/transaction/form.html#L197), theo `filter` để thấy tên danh mục biến thành ID phong bì.
5. Cuối cùng đi từ [POST `/transactions`](../src/main/java/com/smartenvelope/controller/transaction/TransactionController.java#L145) tới [`createTransaction`](../src/main/java/com/smartenvelope/service/TransactionService.java#L85) để hiểu thời điểm dữ liệu mới thực sự được lưu.
