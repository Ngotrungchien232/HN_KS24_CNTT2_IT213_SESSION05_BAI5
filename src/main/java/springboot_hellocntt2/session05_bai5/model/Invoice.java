package springboot_hellocntt2.session05_bai5.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Thực thể Hóa đơn / Đơn đặt phòng trong hệ thống R-Hotels.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {
    private String invoiceId;
    private String customerId;
    private String roomType; // Ví dụ: "Deluxe Ocean View", "Suite Presidential"
    private BigDecimal originalAmount; // Giá gốc ban đầu
    private BigDecimal discountAmount; // Số tiền được giảm
    private BigDecimal finalAmount; // Số tiền cần thanh toán
    private InvoiceStatus status; // UNPAID, PAID, CANCELLED
    private String appliedVoucherCode; // Mã voucher đã áp dụng (nếu có)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
