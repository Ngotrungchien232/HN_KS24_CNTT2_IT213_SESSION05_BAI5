# BÀI BÁO CÁO 2: SƠ ĐỒ LUỒNG XỬ LÝ DỮ LIỆU (DATA FLOW & SEQUENCE DIAGRAM)
## DỰ ÁN: CRM SUPPORT AGENT CHO HỆ THỐNG R-HOTELS & LỮ HÀNH

---

## 1. Sơ đồ luồng xử lý tổng thể (Overall ASCII Flow Diagram)

Dưới đây là sơ đồ luồng dữ liệu tổng thể biểu diễn toàn bộ hành trình xử lý từ khi Người dùng gửi yêu cầu, qua các lớp kiểm tra ChatMemory, thực thi chuỗi Tool Chaining (Tool 1 & Tool 2) và phản hồi kết quả:

```
========================================================================================================================
                                     SƠ ĐỒ LUỒNG XỬ LÝ DỮ LIỆU TOÀN TRÌNH (ASCII FLOW DIAGRAM)
========================================================================================================================

    [ KHÁCH HÀNG (USER) ]
              │
              │  1. Gửi tin nhắn: "Áp dụng giúp tôi mã giảm giá tốt nhất của tôi vào đơn phòng HD999 nhé."
              ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                           SPRING BOOT REST CONTROLLER                                           │
   │                                   (Endpoint: POST /api/crm/chat?conversationId=...)                             │
   └───────────────────────────────────────────────────────┬─────────────────────────────────────────────────────────┘
                                                           │ 2. Chuyển tiếp Request vào ChatClient
                                                           ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                              SPRING AI CHAT CLIENT                                              │
   │                                                                                                                 │
   │   ┌───────────────────────────────────────────┐         ┌───────────────────────────────────────────────────┐   │
   │   │        MessageChatMemoryAdvisor           │         │              System Prompt Instruction            │   │
   │   │  - Truy xuất lịch sử chat theo ConvID     │ ──────> │  - Đóng vai CRM Support Agent 5 sao của R-Hotels  │   │
   │   │  - Ghép lịch sử vào Prompt ngữ cảnh       │         │  - Quy tắc xác minh danh tính & áp dụng voucher   │   │
   │   └───────────────────────────────────────────┘         └───────────────────────────────────────────────────┘   │
   └───────────────────────────────────────────────────────┬─────────────────────────────────────────────────────────┘
                                                           │ 3. Gửi Prompt + Tool Definitions tới LLM
                                                           ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                            LLM REASONING ENGINE (AI AGENT)                                      │
   │                                                                                                                 │
   │   [ BƯỚC 1: KIỂM TRA ĐỊNH DANH KHÁCH HÀNG TRONG LỊCH SỬ CHAT ]                                                  │
   │   - Tìm kiếm: Mã khách hàng (KH...) hoặc Số điện thoại trong ChatMemory.                                        │
   └───────────────────────────────────────┬───────────────────────────────────────────┬─────────────────────────────┘
                                           │                                           │
                        [Chưa có Customer ID trong Context]             [Đã có Customer ID: "KH888"]
                                           │                                           │
                                           ▼                                           ▼
                 ┌───────────────────────────────────┐       ┌───────────────────────────────────────────────────┐
                 │ AI TẠM DỪNG & YÊU CẦU ĐỊNH DANH   │       │ [ BƯỚC 2: GỌI TOOL 1 - getCustomerVouchers ]       │
                 │ "Dạ, để tra cứu ưu đãi của Quý    │       │ AI sinh Tool Call:                                │
                 │  khách, xin vui lòng cung cấp Mã  │       │ Function: getCustomerVouchers                     │
                 │  khách hàng hoặc Số điện thoại ạ!"│       │ Arguments: { "customerId": "KH888" }              │
                 └─────────────────┬─────────────────┘       └─────────────────────────┬─────────────────────────┘
                                   │                                                   │
                                   │ (Khách phản hồi: "KH888")                         │ 4. Spring AI Intercept & Gọi Java
                                   └──────────────────────────────────────────────────>│
                                                                                       ▼
                                                             ┌───────────────────────────────────────────────────┐
                                                             │           JAVA SERVICE: CrmSupportTools           │
                                                             │           Phương thức: getCustomerVouchers        │
                                                             │                                                   │
                                                             │  - Kiểm tra tồn tại khách hàng KH888 trong CRM   │
                                                             │  - Lọc Voucher: Hết hạn? Đã dùng?                 │
                                                             │  - Đóng gói GetCustomerVouchersResponse:          │
                                                             │    * VIP20: Giảm 20%, tối đa 500,000 VND          │
                                                             │    * WELCOME10: Giảm 10%, tối đa 200,000 VND      │
                                                             └─────────────────────────┬─────────────────────────┘
                                                                                       │
                                                                                       │ 5. Trả về Safe JSON cho LLM
                                                                                       ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                            LLM REASONING ENGINE (AI AGENT)                                      │
   │                                                                                                                 │
   │   [ BƯỚC 3: PHÂN TÍCH VÀ CHỌN VOUCHER TỐT NHẤT (TOOL CHAINING STEP) ]                                           │
   │   - So sánh: VIP20 (20%) > WELCOME10 (10%).                                                                     │
   │   - Quyết định: Chọn mã "VIP20".                                                                                │
   │   - Trích xuất mã hóa đơn từ câu hỏi ban đầu: "HD999".                                                          │
   │   - Sinh Tool Call thứ 2:                                                                                       │
   │     Function: applyVoucherToInvoice                                                                             │
   │     Arguments: { "invoiceId": "HD999", "voucherCode": "VIP20" }                                                 │
   └───────────────────────────────────────────────────────┬─────────────────────────────────────────────────────────┘
                                                           │
                                                           │ 6. Spring AI Intercept & Gọi Java Tool 2
                                                           ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                          JAVA SERVICE: CrmSupportTools                                          │
   │                                          Phương thức: applyVoucherToInvoice                                     │
   │                                                                                                                 │
   │   [ KIỂM TRA PHÒNG THỦ NGHIỆP VỤ (DEFENSIVE CHECKS) ]                                                           │
   │   - Hóa đơn HD999 có tồn tại không?           ───> [OK]                                                         │
   │   - Hóa đơn đã thanh toán (PAID) chưa?        ───> [UNPAID: OK]                                                 │
   │   - Voucher VIP20 có hợp lệ & chưa dùng?      ───> [OK]                                                         │
   │                                                                                                                 │
   │   [ TÍNH TOÁN & CẬP NHẬT CƠ SỞ DỮ LIỆU ]                                                                        │
   │   - Giá gốc: 2,000,000 VND                                                                                      │
   │   - Giảm 20%: 400,000 VND                                                                                       │
   │   - Thành tiền mới: 1,600,000 VND                                                                               │
   │   - Đánh dấu voucher VIP20 = Đã sử dụng                                                                         │
   │   - Ghi nhận trạng thái hóa đơn = APPLIED_VOUCHER                                                               │
   │   - Trả về ApplyVoucherResponse (isSuccess = true)                                                              │
   └───────────────────────────────────────────────────────┬─────────────────────────────────────────────────────────┘
                                                           │
                                                           │ 7. Trả về Safe JSON cho LLM
                                                           ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
   │                                            LLM REASONING ENGINE (AI AGENT)                                      │
   │                                                                                                                 │
   │   [ BƯỚC 4: TỔNG HỢP CÂU TRẢ LỜI TỰ NHIÊN CHO KHÁCH HÀNG ]                                                      │
   │   - Tổng hợp kết quả: Áp dụng thành công mã VIP20 (giảm 20%).                                                    │
   │   - Báo cáo rõ ràng: Giá gốc (2,000,000đ), Tiền giảm (400,000đ), Cần thanh toán (1,600,000đ).                   │
   │   - Giọng điệu: Thân thiện, tôn trọng, đẳng cấp dịch vụ 5 sao R-Hotels.                                         │
   └───────────────────────────────────────────────────────┬─────────────────────────────────────────────────────────┘
                                                           │
                                                           │ 8. Gửi Text Content về Controller
                                                           ▼
   [ KHÁCH HÀNG (USER) ] <─────────────────────────────────┘
   "Dạ anh An ơi, em đã áp dụng thành công mã giảm giá tốt nhất VIP20 (giảm 20%) vào đơn đặt phòng HD999 của anh rồi ạ!
    - Giá gốc đơn phòng: 2.000.000 VNĐ
    - Số tiền được giảm: 400.000 VNĐ
    - Tổng tiền sau giảm: 1.600.000 VNĐ
    R-Hotels chúc anh có một kỳ nghỉ thật tuyệt vời ạ!"
========================================================================================================================
```

---

## 2. Sơ đồ xử lý các nhánh ngoại lệ & lỗi nghiệp vụ (Edge Cases Flow Diagram)

```
                                  [ YÊU CẦU ÁP DỤNG VOUCHER CHO ĐƠN PHÒNG ]
                                                      │
                                                      ▼
                                       ┌─────────────────────────────┐
                                       │ Tra cứu CRM: Customer ID    │
                                       └──────────────┬──────────────┘
                                                      │
                                   ┌──────────────────┴──────────────────┐
                                   ▼                                     ▼
                            [ TÌM THẤY ]                          [ KHÔNG TÌM THẤY ]
                                   │                                     │
                                   ▼                                     ▼
                     ┌───────────────────────────┐         ┌───────────────────────────┐
                     │ Kiểm tra danh sách voucher│         │ AI Agent: "Không tìm thấy │
                     └─────────────┬─────────────┘         │ thông tin khách hàng..."  │
                                   │                       └───────────────────────────┘
                      ┌────────────┴────────────┐
                      ▼                         ▼
            [ Có Voucher còn hạn ]       [ Không có Voucher / Hết hạn ]
                      │                         │
                      ▼                         ▼
            ┌───────────────────┐        ┌───────────────────────────┐
            │ Chọn Voucher Max% │        │ AI Agent: "Hiện tại tài   │
            │ (Ví dụ: VIP20)    │        │ khoản không có mã hợp lệ" │
            └─────────┬─────────┘        └───────────────────────────┘
                      │
                      ▼
            ┌───────────────────┐
            │ Gọi Tool 2:       │
            │ applyVoucherToInv │
            └─────────┬─────────┘
                      │
        ┌─────────────┼─────────────────────────┐
        ▼             ▼                         ▼
   [ Đơn Hợp Lệ ]   [ Đơn ĐÃ THANH TOÁN ]     [ Đơn ĐÃ HỦY / KHÔNG TỒN TẠI ]
        │             │                         │
        ▼             ▼                         ▼
 ┌─────────────┐ ┌─────────────────────────┐ ┌─────────────────────────┐
 │ Cập nhật DB │ │ Tool 2 trả về:          │ │ Tool 2 trả về:          │
 │ Thành công  │ │ isSuccess: false        │ │ isSuccess: false        │
 └──────┬──────┘ │ code: INVOICE_PAID      │ │ code: INVOICE_NOT_FOUND │
        │        └────────────┬────────────┘ └────────────┬────────────┘
        │                     │                           │
        ▼                     ▼                           ▼
 ┌─────────────┐ ┌─────────────────────────┐ ┌─────────────────────────┐
 │ AI báo kết  │ │ AI giải thích: "Hóa đơn │ │ AI giải thích: "Đơn     │
 │ quả chi tiết│ │ đã thanh toán trước nên │ │ phòng không tồn tại     │
 │ tiền giảm   │ │ không thể áp mã..."     │ │ hoặc đã bị hủy ạ..."    │
 └─────────────┘ └─────────────────────────┘ └─────────────────────────┘
```

---

## 3. Bảng ma trận chuyển trạng thái (State Machine & Transition Matrix)

| Trạng thái hiện tại | Sự kiện kích hoạt (Event) | Điều kiện kiểm tra | Hành động tiếp theo | Trạng thái mới |
| :--- | :--- | :--- | :--- | :--- |
| **`START`** | Khách gửi tin nhắn yêu cầu | Lịch sử chat chưa có SĐT / Mã KH | AI yêu cầu khách định danh | **`WAITING_CUSTOMER_IDENTITY`** |
| **`WAITING_CUSTOMER_IDENTITY`** | Khách gửi mã `KH888` | Mã KH hợp lệ và có trong CRM | Tự động gọi `getCustomerVouchers("KH888")` | **`FETCHING_VOUCHERS`** |
| **`FETCHING_VOUCHERS`** | Tool 1 trả về danh sách | Danh sách vouchers rỗng hoặc hết hạn | AI thông báo khách hàng không có voucher | **`NO_VOUCHER_AVAILABLE`** (Dừng) |
| **`FETCHING_VOUCHERS`** | Tool 1 trả về danh sách | Có $\ge 1$ voucher còn hạn | AI chọn voucher có % giảm cao nhất | **`BEST_VOUCHER_SELECTED`** |
| **`BEST_VOUCHER_SELECTED`** | AI kích hoạt Tool 2 | Hóa đơn `HD999` trạng thái `UNPAID` | Gọi `applyVoucherToInvoice("HD999", "VIP20")` | **`APPLYING_VOUCHER`** |
| **`APPLYING_VOUCHER`** | Tool 2 kiểm tra hóa đơn | Hóa đơn có trạng thái `PAID` | Trả về `INVOICE_ALREADY_PAID`, từ chối sửa DB | **`INVOICE_PROTECTED`** |
| **`APPLYING_VOUCHER`** | Tool 2 kiểm tra hóa đơn | Hóa đơn `UNPAID` & Voucher hợp lệ | Tính tiền giảm, cập nhật DB, đánh dấu voucher | **`VOUCHER_APPLIED_SUCCESS`** |
| **`VOUCHER_APPLIED_SUCCESS`** | AI tổng hợp kết quả | Nhận JSON thành công từ Tool 2 | Trả lời câu thoại tự nhiên báo giá trị giảm | **`COMPLETED`** |

---

## 4. Sequence Flow chi tiết tương tác từng Turn thoại

```
User               Spring Boot Controller       Spring AI Advisor        LLM Engine           CrmSupportTools           Database
 │                           │                          │                     │                      │                     │
 │ 1. "Áp voucher cho HD999" │                          │                     │                      │                     │
 ├──────────────────────────>│                          │                     │                      │                     │
 │                           │ 2. Load History(ConvID)  │                     │                      │                     │
 │                           ├─────────────────────────>│                     │                      │                     │
 │                           │                          │ 3. Prompt + History │                      │                     │
 │                           │                          ├────────────────────>│                      │                     │
 │                           │                          │                     │ 4. Kiểm tra Context  │                     │
 │                           │                          │                     │ (Tìm thấy KH888)     │                     │
 │                           │                          │                     │ 5. Call Tool 1       │                     │
 │                           │                          │                     ├─────────────────────>│                     │
 │                           │                          │                     │                      │ 6. Query Vouchers   │
 │                           │                          │                     │                      ├────────────────────>│
 │                           │                          │                     │                      │<────────────────────┤
 │                           │                          │                     │ 7. Return Vouchers   │                     │
 │                           │                          │                     │<─────────────────────┤                     │
 │                           │                          │                     │                      │                     │
 │                           │                          │                     │ 8. Compare & Select  │                     │
 │                           │                          │                     │ (VIP20: 20% > 10%)   │                     │
 │                           │                          │                     │ 9. Call Tool 2       │                     │
 │                           │                          │                     ├─────────────────────>│                     │
 │                           │                          │                     │                      │ 10. Update Invoice  │
 │                           │                          │                     │                      ├────────────────────>│
 │                           │                          │                     │                      │<────────────────────┤
 │                           │                          │                     │ 11. ApplyVoucherResp │                     │
 │                           │                          │                     │<─────────────────────┤                     │
 │                           │                          │                     │                      │                     │
 │                           │                          │                     │ 12. Synthesize Text  │                     │
 │                           │ 13. Save Turn to Memory  │<────────────────────┤                      │                     │
 │                           │<─────────────────────────┤                     │                      │                     │
 │ 14. "Đã áp dụng VIP20..." │                          │                     │                      │                     │
 │<──────────────────────────┤                          │                     │                      │                     │
```
