# BÀI BÁO CÁO 3: PHÂN TÍCH KỸ THUẬT CHUYÊN SÂU VỀ LUỒNG GỌI CÔNG CỤ LIÊN TIẾP (TOOL CHAINING)
## DỰ ÁN: CRM SUPPORT AGENT CHO HỆ THỐNG R-HOTELS & LỮ HÀNH

---

## 1. Giới thiệu & Khái niệm Tool Chaining trong Hệ thống AI Agent

Trong kiến trúc ứng dụng AI hiện đại với **Spring AI**, **Tool Chaining (Chuỗi gọi công cụ liên hoàn)** là khả năng một AI Agent tự động lên kế hoạch và thực thi một chuỗi các công cụ nghiệp vụ nối tiếp nhau để hoàn thành một mục tiêu phức tạp của người dùng mà không cần lập trình viên phải viết mã điều hướng cứng (hardcoded logic) ở tầng ứng dụng.

Đối với bài toán của **R-Hotels**:
- **Đầu vào của người dùng**: *"Áp dụng giúp tôi mã giảm giá tốt nhất của tôi vào đơn đặt phòng mã HD999 nhé."*
- **Thách thức**: Người dùng **không hề chỉ định mã voucher cụ thể** và hệ thống cũng chưa biết khách hàng có những voucher nào.
- **Giải pháp**: AI Agent phải tự chủ thực hiện:
  $$\text{User Intent} \xrightarrow{\text{Reasoning}} \text{Tool 1 (CRM Query)} \xrightarrow{\text{Extract \& Evaluate}} \text{Best Voucher} \xrightarrow{\text{Piping}} \text{Tool 2 (Apply to DB)} \xrightarrow{\text{Synthesize}} \text{Final Answer}$$

---

## 2. Cơ chế sinh JSON Schema tự động từ Java Annotations (`@Tool`)

Khi Spring Boot khởi động, **Spring AI Framework** quét các bean có phương thức được đánh dấu bằng `@Tool`:

```java
@Service
public class CrmSupportTools {

    @Tool(description = "Tra cứu danh sách tất cả các mã giảm giá (voucher) còn hạn của khách hàng trong hệ thống CRM R-Hotels.")
    public GetCustomerVouchersResponse getCustomerVouchers(
            @ToolParam(description = "Mã khách hàng cần tra cứu (Ví dụ: KH888)") GetCustomerVouchersRequest request) { ... }

    @Tool(description = "Áp dụng mã giảm giá đã chọn vào một đơn đặt phòng / hóa đơn cụ thể và cập nhật cơ sở dữ liệu.")
    public ApplyVoucherResponse applyVoucherToInvoice(
            @ToolParam(description = "Thông tin hóa đơn và mã voucher cần áp dụng") ApplyVoucherRequest request) { ... }
}
```

### Quá trình sinh Metadata & JSON Schema:
Spring AI sử dụng thư viện `victools/jsonschema-generator` và Reflection để tự động dịch các Java Records sang đặc tả JSON Schema tuân thủ chuẩn OpenAI Tool Calling API:

```json
[
  {
    "type": "function",
    "function": {
      "name": "getCustomerVouchers",
      "description": "Tra cứu danh sách tất cả các mã giảm giá (voucher) còn hạn của khách hàng trong hệ thống CRM R-Hotels.",
      "parameters": {
        "type": "object",
        "properties": {
          "customerId": {
            "type": "string",
            "description": "Mã khách hàng cần tra cứu (Ví dụ: KH888)"
          }
        },
        "required": ["customerId"]
      }
    }
  },
  {
    "type": "function",
    "function": {
      "name": "applyVoucherToInvoice",
      "description": "Áp dụng mã giảm giá đã chọn vào một đơn đặt phòng / hóa đơn cụ thể và cập nhật cơ sở dữ liệu.",
      "parameters": {
        "type": "object",
        "properties": {
          "invoiceId": {
            "type": "string",
            "description": "Mã hóa đơn đặt phòng (Ví dụ: HD999)"
          },
          "voucherCode": {
            "type": "string",
            "description": "Mã giảm giá được áp dụng (Ví dụ: VIP20)"
          }
        },
        "required": ["invoiceId", "voucherCode"]
      }
    }
  }
]
```

---

## 3. Quá trình Spring AI tự động trích xuất & truyền tham số giữa các Tool (Tool Chaining Deep Dive)

Quá trình Tool Chaining diễn ra theo mô hình **ReAct (Reasoning + Acting Loop)** khép kín giữa Spring AI Client và Large Language Model (LLM):

```
                                 VÒNG LẶP TOOL CHAINING ĐA VÒNG (AGENTIC REACT LOOP)
┌──────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                                                                                                  │
│  [ TURN 1: KHỞI TẠO & SUY LUẬN BAN ĐẦU ]                                                                         │
│  1. Spring AI gửi: System Prompt + Lịch sử ChatMemory (có chứa "KH888") + Yêu cầu User + 2 Tool Schemas.        │
│  2. LLM suy luận: "Người dùng muốn áp voucher tốt nhất cho HD999. Khách hàng là KH888. Ta chưa có danh sách      │
│     voucher của KH888, nên cần gọi getCustomerVouchers trước."                                                    │
│  3. LLM phản hồi:                                                                                                │
│     finish_reason = "tool_calls"                                                                                 │
│     tool_calls = [ { "id": "call_1", "name": "getCustomerVouchers", "args": {"customerId": "KH888"} } ]        │
│                                                                                                                  │
│  [ INTERCEPT & THỰC THI TOOL 1 TẠI JAVA SERVER ]                                                                 │
│  4. Spring AI nhận tool_call "call_1", dùng Jackson deserialize JSON sang `GetCustomerVouchersRequest("KH888")`.│
│  5. Gọi Java method: `crmSupportTools.getCustomerVouchers(request)`.                                             │
│  6. Database CRM trả về: VIP20 (giảm 20%), WELCOME10 (giảm 10%).                                                 │
│  7. Java method trả về `GetCustomerVouchersResponse`.                                                            │
│  8. Spring AI serialize kết quả thành chuỗi JSON và đóng gói vào Message với role: "tool", tool_call_id: "call_1".│
│                                                                                                                  │
│  [ TURN 2: SUY LUẬN TRUNG GIAN & TRÍCH XUẤT THAM SỐ CHO TOOL 2 ]                                                 │
│  9. Spring AI gửi lại toàn bộ hội thoại (kèm kết quả Tool 1) cho LLM.                                            │
│  10. LLM đọc kết quả Tool 1:                                                                                     │
│      - Voucher 1: VIP20 (Discount: 20%, Max: 500,000 VND)                                                        │
│      - Voucher 2: WELCOME10 (Discount: 10%, Max: 200,000 VND)                                                    │
│  11. LLM tiến hành so sánh logic: 20% > 10% -> Voucher tốt nhất là "VIP20".                                      │
│  12. LLM tự động trích xuất:                                                                                     │
│      - `voucherCode` = "VIP20" (Trích xuất từ kết quả trả về của Tool 1)                                         │
│      - `invoiceId` = "HD999" (Trích xuất từ câu hỏi ban đầu của User trong ngữ cảnh)                             │
│  13. LLM sinh tiếp Tool Call thứ 2:                                                                              │
│      finish_reason = "tool_calls"                                                                                │
│      tool_calls = [ { "id": "call_2", "name": "applyVoucherToInvoice",                                          │
│                       "args": {"invoiceId": "HD999", "voucherCode": "VIP20"} } ]                                 │
│                                                                                                                  │
│  [ INTERCEPT & THỰC THI TOOL 2 TẠI JAVA SERVER ]                                                                 │
│  14. Spring AI gọi Java method `crmSupportTools.applyVoucherToInvoice(request)`.                                 │
│  15. Java Service kiểm tra phòng thủ, cập nhật hóa đơn HD999 giảm 20% (còn 1.600.000 VNĐ), lưu DB.              │
│  16. Trả về `ApplyVoucherResponse(isSuccess=true, original=2000000, discount=400000, finalAmt=1600000)`.          │
│  17. Spring AI đóng gói thành Tool Message gửi ngược lại cho LLM.                                                │
│                                                                                                                  │
│  [ TURN 3: TỔNG HỢP KẾT QUẢ CUỐI CÙNG ]                                                                          │
│  18. LLM nhận thấy mọi công cụ đã thực thi thành công.                                                           │
│  19. LLM sinh câu trả lời văn bản tự nhiên (Natural Language Response), finish_reason = "stop".                  │
│  20. Spring AI lưu turn hội thoại vào `ChatMemory` và trả kết quả về cho Controller -> Gửi tới Khách hàng.     │
│                                                                                                                  │
└──────────────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 4. So sánh: Hardcoded Chaining vs Agentic Autonomous Chaining

| Tiêu chí | Tiếp cận Lập trình truyền thống (Hardcoded Workflow) | Tiếp cận Agentic AI (Spring AI Autonomous Tool Chaining) |
| :--- | :--- | :--- |
| **Cách điều khiển luồng** | Lập trình viên viết code `if-else`, gọi `serviceA()` rồi lấy giá trị gán vào `serviceB()`. | **LLM tự chủ suy luận** dựa trên mục tiêu người dùng và tài liệu mô tả công cụ (`@Tool description`). |
| **Độ linh hoạt** | Rất cứng nhắc. Nếu khách hàng hỏi: *"Kiểm tra xem tôi có mã nào trên 15% không rồi hãy áp dụng"*, code cũ sẽ lỗi hoặc phải viết thêm endpoint mới. | **Cực kỳ linh hoạt**. LLM hiểu ngữ nghĩa tự nhiên, có thể lọc theo điều kiện bổ sung mà không cần sửa 1 dòng code Java. |
| **Xử lý tình huống khuyết thiếu** | Phải viết nhiều tầng kiểm tra điều kiện phức tạp (kiểm tra session, state machine, cờ nhớ). | LLM tự nhận diện dữ liệu còn thiếu (chưa có Customer ID) và tự đặt câu hỏi làm rõ trước khi bắt đầu chuỗi gọi tool. |
| **Khả năng mở rộng (Scalability)** | Thêm 1 bước nghiệp vụ phải sửa code luồng chính, viết lại unit test phức tạp. | Chỉ cần định nghĩa thêm 1 `@Tool` mới kèm DTO, AI Agent sẽ tự tích hợp công cụ đó vào chuỗi suy luận. |

---

## 5. Tầm quan trọng của Tool Description & Parameter Description

Trong cơ chế Tool Chaining, **Prompt kỹ thuật quan trọng nhất chính là Description của Tool và DTO Record**:
1. **Tool Description**: Chỉ dẫn cho LLM biết *công cụ này dùng để làm gì*, *khi nào nên gọi*, và *kết quả đầu ra mang ý nghĩa gì*.
   - Ví dụ: `"Tra cứu danh sách tất cả các mã giảm giá (voucher) còn hạn của khách hàng trong hệ thống CRM R-Hotels."` $\rightarrow$ LLM hiểu rằng khi cần tìm voucher thì phải gọi tool này trước.
2. **Parameter Description**: Chỉ dẫn cho LLM biết định dạng dữ liệu đầu vào.
   - Ví dụ: `"Mã khách hàng cần tra cứu (Ví dụ: KH888)"` $\rightarrow$ Giúp LLM trích xuất chính xác chuỗi định danh từ lịch sử chat.
3. **Record Property Description**: Khi Java DTO có các trường như `discountPercent`, `maxDiscountAmount`, LLM hiểu ngay ngữ nghĩa toán học để so sánh tìm ra mã giảm giá có lợi nhất cho khách hàng.

---

## 6. Kết luận
Cơ chế **Autonomous Tool Chaining** của Spring AI mang lại bước đột phá trong việc xây dựng các trợ lý ảo doanh nghiệp thông minh:
- **Tự động hóa hoàn toàn luồng nghiệp vụ phức tạp**.
- **Kết nối mượt mà dữ liệu giữa nhiều hệ thống độc lập** (Hệ thống CRM + Hệ thống Hóa đơn Khách sạn).
- **Đảm bảo tính chính xác và toàn vẹn dữ liệu** thông qua các tầng kiểm tra phòng thủ trong mã nguồn Java.
