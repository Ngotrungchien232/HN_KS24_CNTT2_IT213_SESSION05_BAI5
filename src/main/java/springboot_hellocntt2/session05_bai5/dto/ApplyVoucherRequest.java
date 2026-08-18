package springboot_hellocntt2.session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Record Request đầu vào cho Tool 2: applyVoucherToInvoice.
 */
public record ApplyVoucherRequest(
        @JsonProperty(required = true)
        @JsonPropertyDescription("Mã đơn đặt phòng / hóa đơn cần áp dụng mã giảm giá (Ví dụ: HD999 hoặc HD888)")
        String invoiceId,

        @JsonProperty(required = true)
        @JsonPropertyDescription("Mã giảm giá (voucher code) tốt nhất đã được chọn để áp dụng (Ví dụ: VIP20)")
        String voucherCode
) {}
