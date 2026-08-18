package springboot_hellocntt2.session05_bai5.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Thực thể Mã giảm giá (Voucher) của khách hàng.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Voucher {
    private String code;
    private String customerId;
    private String description;
    private int discountPercent; // Tỷ lệ giảm giá theo phần trăm (Ví dụ: 20 là giảm 20%)
    private BigDecimal maxDiscountAmount; // Số tiền giảm tối đa (VNĐ)
    private LocalDate expiryDate;
    private boolean isUsed;
}
