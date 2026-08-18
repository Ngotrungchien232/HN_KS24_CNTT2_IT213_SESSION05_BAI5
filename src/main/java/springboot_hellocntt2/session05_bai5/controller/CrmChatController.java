package springboot_hellocntt2.session05_bai5.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import springboot_hellocntt2.session05_bai5.dto.ChatRequest;
import springboot_hellocntt2.session05_bai5.dto.ChatResponse;
import springboot_hellocntt2.session05_bai5.model.Customer;
import springboot_hellocntt2.session05_bai5.model.Invoice;
import springboot_hellocntt2.session05_bai5.model.Voucher;
import springboot_hellocntt2.session05_bai5.repository.CrmMockDataRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST Controller cung cấp Endpoint Chat tương tác với CRM Support Agent và các API quản trị dữ liệu CRM & Hóa đơn.
 */
@Slf4j
@RestController
@RequestMapping("/api/crm")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class CrmChatController {

    private final ChatClient crmChatClient;
    private final CrmMockDataRepository repository;

    /**
     * Endpoint Chat chính với AI CRM Support Agent.
     * Tự động duy trì hội thoại theo từng conversationId qua ChatMemory.
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        String convId = (request != null && request.conversationId() != null && !request.conversationId().isBlank())
                ? request.conversationId().trim()
                : UUID.randomUUID().toString();

        String userMessage = (request != null && request.message() != null) ? request.message().trim() : "";

        if (userMessage.isBlank()) {
            return ResponseEntity.badRequest().body(ChatResponse.of(convId, "Nội dung tin nhắn không được để trống."));
        }

        log.info("[CRM CHAT] Nhận tin nhắn từ session [{}]: {}", convId, userMessage);

        try {
            String aiResponse = crmChatClient.prompt()
                    .user(userMessage)
                    .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, convId))
                    .call()
                    .content();

            log.info("[CRM CHAT] AI phản hồi cho session [{}]: {}", convId, aiResponse);
            return ResponseEntity.ok(ChatResponse.of(convId, aiResponse));

        } catch (Exception ex) {
            log.error("[CRM CHAT] Lỗi khi xử lý cuộc trò chuyện session [{}]: {}", convId, ex.getMessage(), ex);
            return ResponseEntity.internalServerError().body(
                    ChatResponse.of(convId, "Xin lỗi Quý khách, hệ thống hỗ trợ CRM R-Hotels tạm thời gặp gián đoạn kết nối. Quý khách vui lòng thử lại sau giây lát ạ.")
            );
        }
    }

    /**
     * Lấy toàn bộ dữ liệu mock Database CRM & Hóa đơn phục vụ đối soát và hiển thị trực quan trên giao diện.
     */
    @GetMapping("/data")
    public ResponseEntity<Map<String, Object>> getDatabaseState() {
        return ResponseEntity.ok(Map.of(
                "customers", repository.getAllCustomers(),
                "invoices", repository.getAllInvoices(),
                "customerVouchers", repository.getAllCustomerVouchers()
        ));
    }

    /**
     * Lấy danh sách khách hàng.
     */
    @GetMapping("/customers")
    public ResponseEntity<Map<String, Customer>> getCustomers() {
        return ResponseEntity.ok(repository.getAllCustomers());
    }

    /**
     * Lấy danh sách hóa đơn.
     */
    @GetMapping("/invoices")
    public ResponseEntity<Map<String, Invoice>> getInvoices() {
        return ResponseEntity.ok(repository.getAllInvoices());
    }

    /**
     * Lấy danh sách voucher theo mã khách hàng.
     */
    @GetMapping("/vouchers/{customerId}")
    public ResponseEntity<List<Voucher>> getVouchers(@PathVariable String customerId) {
        return ResponseEntity.ok(repository.getVouchersByCustomerId(customerId));
    }

    /**
     * Reset dữ liệu CRM & Hóa đơn về trạng thái ban đầu để kiểm thử.
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetDatabase() {
        repository.resetData();
        log.info("[CRM REPOSITORY] Đã reset toàn bộ dữ liệu CRM & Hóa đơn về mặc định.");
        return ResponseEntity.ok(Map.of("message", "Đã reset dữ liệu CRM và Hóa đơn về trạng thái ban đầu thành công!"));
    }
}
