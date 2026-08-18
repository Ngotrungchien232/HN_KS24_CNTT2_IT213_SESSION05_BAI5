package springboot_hellocntt2.session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * Record Response phòng thủ cho Tool 2: applyVoucherToInvoice.
 * Chứa đầy đủ thông tin tài chính trước và sau giảm giá hoặc thông điệp lỗi an toàn.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApplyVoucherResponse(
        boolean isSuccess,
        String message,
        String errorCode,
        String invoiceId,
        String customerId,
        String roomType,
        String voucherCodeApplied,
        int discountPercent,
        BigDecimal originalAmount,
        BigDecimal discountAmount,
        BigDecimal finalAmount
) {
    public static ApplyVoucherResponse success(String invoiceId, String customerId, String roomType,
                                               String voucherCode, int discountPercent,
                                               BigDecimal originalAmount, BigDecimal discountAmount, BigDecimal finalAmount) {
        return new ApplyVoucherResponse(
                true,
                "Áp dụng thành công mã giảm giá " + voucherCode + " (giảm " + discountPercent + "%) vào hóa đơn " + invoiceId + "!",
                null,
                invoiceId,
                customerId,
                roomType,
                voucherCode,
                discountPercent,
                originalAmount,
                discountAmount,
                finalAmount
        );
    }

    public static ApplyVoucherResponse failure(String invoiceId, String voucherCode, String message, String errorCode) {
        return new ApplyVoucherResponse(
                false,
                message,
                errorCode,
                invoiceId,
                null,
                null,
                voucherCode,
                0,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO
        );
    }
}
