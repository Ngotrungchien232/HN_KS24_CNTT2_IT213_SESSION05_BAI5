# BÀI BÁO CÁO 1: MÔ TẢ BỐI CẢNH & PHÂN TÍCH GIẢI PHÁP CHỊU LỖI NGHIỆP VỤ (FAULT-TOLERANCE)
## DỰ ÁN: CRM SUPPORT AGENT CHO HỆ THỐNG R-HOTELS & LỮ HÀNH

---

## 1. Bối cảnh nghiệp vụ thực tế (Business Context)

Hệ thống quản lý chuỗi khách sạn và khu nghỉ dưỡng cao cấp **R-Hotels** hàng ngày tiếp nhận hàng nghìn yêu cầu từ khách hàng qua các kênh trực tuyến (Website, Ứng dụng di động, Zalo Mini App, Messenger). Một trong những nhu cầu phổ biến nhất là:
> *"Áp dụng giúp tôi mã giảm giá tốt nhất của tôi vào đơn đặt phòng mã HD999 nhé."*

Trước đây, quy trình này đòi hỏi nhân viên lễ tân hoặc chăm sóc khách hàng (CSKH) phải:
1. Hỏi thông tin cá nhân khách hàng (Mã KH, Số điện thoại) để xác thực.
2. Mở phần mềm CRM tra cứu danh sách voucher khả dụng của khách hàng.
3. Nhẩm tính hoặc so sánh voucher nào có giá trị giảm giá cao nhất (theo % hoặc số tiền tối đa).
4. Mở hệ thống Quản lý Đặt phòng (PMS/Invoice System) kiểm tra hóa đơn `HD999`.
5. Kiểm tra trạng thái hóa đơn (đã thanh toán hay chưa, có hợp lệ không) rồi nhập mã voucher vào để cập nhật lại số tiền.
6. Soạn tin nhắn phản hồi lại cho khách hàng.

### Mục tiêu triển khai AI CRM Support Agent
Ban giám đốc R-Hotels quyết định tự động hóa toàn bộ quy trình này bằng một **AI CRM Support Agent** dựa trên **Spring AI**. Trợ lý AI có khả năng:
- Duy trì hội thoại ngữ cảnh dài hạn qua `ChatMemory` (nhận diện danh tính tự động).
- Tự động thực hiện chuỗi hành động nối tiếp (**Autonomous Tool Chaining**):
  - Tra cứu CRM lấy danh sách voucher (`getCustomerVouchers`).
  - Tự suy luận phân tích mã ưu đãi tốt nhất.
  - Cập nhật trực tiếp vào hóa đơn (`applyVoucherToInvoice`).
- Tổng hợp và phản hồi tự nhiên, chuẩn mực dịch vụ 5 sao.

---

## 2. Phân tích các rủi ro & lỗi nghiệp vụ tiềm ẩn (Failure Modes Analysis)

Trong môi trường thực tế của ngành khách sạn, thao tác áp dụng voucher vào hóa đơn chứa rất nhiều rủi ro dữ liệu sai lệch và xung đột nghiệp vụ:

| STT | Tình huống rủi ro / Lỗi nghiệp vụ | Nguyên nhân thực tế | Hậu quả nếu không xử lý tốt |
| :--- | :--- | :--- | :--- |
| **1** | **Khách hàng chưa cung cấp danh tính** | Người dùng gửi ngay yêu cầu áp voucher khi mới mở chat mà chưa chào hỏi hay định danh. | AI không biết lấy voucher của ai, nếu đoán mò sẽ áp dụng sai dữ liệu khách hàng khác. |
| **2** | **Mã khách hàng không tồn tại** | Nhập sai số điện thoại, gõ nhầm mã khách hàng (ví dụ: `KH9999` không có trong CRM). | Hệ thống CRM trả về null/empty, gây lỗi truy vấn. |
| **3** | **Khách hàng không có voucher khả dụng** | Tất cả voucher đã dùng hết, chưa được cấp voucher, hoặc voucher đã hết hạn. | AI không có voucher để áp dụng, cần thông báo lịch sự thay vì báo lỗi hệ thống. |
| **4** | **Mã hóa đơn (Invoice ID) không tồn tại** | Khách hàng nhớ nhầm mã đơn phòng (ví dụ `HD8888` thay vì `HD999`). | Không tìm thấy đơn phòng để giảm trừ. |
| **5** | **Hóa đơn ĐÃ ĐƯỢC THANH TOÁN (`PAID`)** | Khách hàng đã quẹt thẻ/chuyển khoản xong trước đó rồi mới đòi áp mã giảm giá. | **Rất nghiêm trọng**: Không được phép sửa hóa đơn đã thanh toán để tránh gian lận tài chính & sai lệch kế toán. |
| **6** | **Hóa đơn ĐÃ BỊ HỦY (`CANCELLED`)** | Khách hàng đã hủy đơn phòng nhưng vẫn yêu cầu áp mã. | Thao tác trên thực thể không còn hiệu lực. |
| **7** | **Mã Voucher không hợp lệ / Hết hạn** | Mã voucher hết hạn sử dụng (`expiredDate < now`) hoặc không thuộc sở hữu của khách hàng. | Vi phạm chính sách kinh doanh và chống thất thoát doanh thu của khách sạn. |
| **8** | **Xung đột tương tranh (Race Condition)** | Khách hàng thao tác trên 2 thiết bị cùng lúc hoặc voucher vừa bị sử dụng ở quầy lễ tân. | Dữ liệu bị ghi đè không nhất quán (Double spending voucher). |

---

## 3. Thiết kế giải pháp chịu lỗi (Fault-Tolerance & Defensive Design)

### 3.1. Nguyên lý sống còn: "Không ném Exception làm sập luồng Tool Calling của LLM"

Trong kiến trúc Spring AI Tool Calling, khi một Model (ví dụ OpenAI GPT-4o) gọi một `@Tool` Java method:
- **Nếu Java method ném Unhandled Exception (`NullPointerException`, `IllegalStateException`, `RuntimeException`)**:
  - Khung gọi hàm của Spring AI bị đứt đoạn (broken execution loop).
  - Framework trả về mã lỗi HTTP 500 hoặc throw `ToolExecutionException`.
  - Toàn bộ phiên hội thoại (conversation turn) bị crash, khách hàng nhận thông báo lỗi kỹ thuật hoặc mất kết nối.
- **Giải pháp Phòng thủ Chặt chẽ (Defensive Programming Approach)**:
  - **100% các công cụ `@Tool` KHÔNG BAO GIỜ ném Exception ra ngoài**.
  - Mọi logic kiểm tra (validation) và bắt lỗi (`try-catch`) đều được bọc kín bên trong Java Service.
  - Kết quả trả về luôn là một **Cấu trúc DTO an toàn (Safe Response Object)** chứa:
    - `boolean isSuccess`: Trạng thái thực thi (`true` / `false`).
    - `String message`: Mô tả chi tiết lý do bằng ngôn ngữ tự nhiên.
    - `String errorCode`: Mã lỗi nghiệp vụ chuẩn hóa (`INVOICE_ALREADY_PAID`, `VOUCHER_EXPIRED`, `CUSTOMER_NOT_FOUND`,...).
    - `T data`: Dữ liệu kèm theo (nếu thành công).

```
   ┌─────────────────────────────────────────────────────────────┐
   │                    TRIẾT LÝ PHÒNG THỦ                       │
   │                                                             │
   │   Java Tool Catch Exception ──> Đóng gói Safe Response DTO  │
   │                                           │                 │
   │                                           ▼                 │
   │   LLM nhận JSON Nghiệp Vụ   <─────────────┘                 │
   │              │                                              │
   │              ▼                                              │
   │   LLM hiểu lý do & giải thích khéo léo, tự nhiên cho User   │
   └─────────────────────────────────────────────────────────────┘
```

---

### 3.2. Cấu trúc Record DTOs phòng thủ dữ liệu

#### A. Tool 1 DTOs: Tra cứu danh sách Voucher
```java
// Request
public record GetCustomerVouchersRequest(
    @NotBlank(message = "Mã khách hàng không được để trống")
    String customerId
) {}

// Response
public record GetCustomerVouchersResponse(
    boolean isSuccess,
    String message,
    String customerId,
    String customerName,
    List<VoucherDto> vouchers,
    String errorCode
) {
    public static GetCustomerVouchersResponse success(String customerId, String customerName, List<VoucherDto> vouchers) {
        return new GetCustomerVouchersResponse(true, "Tra cứu danh sách voucher thành công", customerId, customerName, vouchers, null);
    }
    public static GetCustomerVouchersResponse failure(String customerId, String message, String errorCode) {
        return new GetCustomerVouchersResponse(false, message, customerId, null, Collections.emptyList(), errorCode);
    }
}
```

#### B. Tool 2 DTOs: Áp dụng Voucher vào Hóa đơn
```java
// Request
public record ApplyVoucherRequest(
    @NotBlank(message = "Mã hóa đơn không được để trống")
    String invoiceId,
    @NotBlank(message = "Mã voucher không được để trống")
    String voucherCode
) {}

// Response
public record ApplyVoucherResponse(
    boolean isSuccess,
    String message,
    String errorCode,
    String invoiceId,
    String customerId,
    String voucherCodeApplied,
    BigDecimal originalAmount,
    BigDecimal discountAmount,
    BigDecimal finalAmount
) {
    public static ApplyVoucherResponse success(String invoiceId, String customerId, String voucherCode,
                                               BigDecimal original, BigDecimal discount, BigDecimal finalAmt) {
        return new ApplyVoucherResponse(true, "Áp dụng mã giảm giá " + voucherCode + " thành công cho đơn " + invoiceId,
                null, invoiceId, customerId, voucherCode, original, discount, finalAmt);
    }
    public static ApplyVoucherResponse failure(String invoiceId, String voucherCode, String message, String errorCode) {
        return new ApplyVoucherResponse(false, message, errorCode, invoiceId, null, voucherCode,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
```

---

### 3.3. Các lớp bảo vệ dữ liệu trong `CrmSupportTools`

1. **Lớp 1: Input Sanitization & Null-Safety**:
   - Kiểm tra chuỗi rỗng, khoảng trắng, định dạng mã (`HD...`, `KH...`).
   - Xóa bỏ ký tự thừa trước khi truy vấn.
2. **Lớp 2: Kiểm tra Thực thể & Quyền sở hữu (Entity Existence & Ownership Validation)**:
   - Kiểm tra Customer có tồn tại trong CRM không.
   - Kiểm tra Voucher có thực sự thuộc quyền sở hữu của Customer không.
3. **Lớp 3: Kiểm tra Trạng thái Nghiệp vụ (Business State Guard)**:
   - Nếu `InvoiceStatus == PAID` $\rightarrow$ Trả về `failure(..., "Hóa đơn đã được thanh toán đầy đủ, không thể chỉnh sửa mức giảm giá.", "INVOICE_ALREADY_PAID")`.
   - Nếu `InvoiceStatus == CANCELLED` $\rightarrow$ Trả về `failure(..., "Hóa đơn đã bị hủy, không thể áp dụng voucher.", "INVOICE_CANCELLED")`.
   - Nếu Voucher đã hết hạn (`expiryDate.isBefore(LocalDate.now())`) $\rightarrow$ Trả về `failure(..., "Mã giảm giá đã hết hạn sử dụng.", "VOUCHER_EXPIRED")`.
4. **Lớp 4: Concurrency & Atomicity (An toàn luồng & Nhất quán)**:
   - Sử dụng cơ chế cập nhật nguyên tử (`ConcurrentHashMap.computeIfPresent` hoặc Database Transaction) để đảm bảo không bị áp đè cùng 1 voucher trên 2 đơn khác nhau.
5. **Lớp 5: Fallback & Self-Healing của AI Agent**:
   - Khi nhận được Response có `isSuccess: false`, LLM không bị dừng mà sẽ đọc nội dung `message` và `errorCode` trong JSON để đưa ra lời phản hồi hướng dẫn khách hàng cách xử lý (ví dụ: "Em rất tiếc, hóa đơn HD999 đã được thanh toán từ trước nên hệ thống không thể áp dụng mã VIP20 được nữa ạ...").

---

## 4. Kết luận
Giải pháp chịu lỗi phòng thủ toàn diện (Defensive Fault-Tolerance) biến AI Agent từ một công cụ thử nghiệm thành một **sản phẩm cấp độ doanh nghiệp (Production-grade Enterprise Agent)**: không bao giờ crash, luôn an toàn dữ liệu tài chính, và duy trì trải nghiệm chăm sóc khách hàng xuất sắc.
