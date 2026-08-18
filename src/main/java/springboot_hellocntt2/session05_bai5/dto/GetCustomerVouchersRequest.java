package springboot_hellocntt2.session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Record Request đầu vào cho Tool 1: getCustomerVouchers.
 */
public record GetCustomerVouchersRequest(
        @JsonProperty(required = true)
        @JsonPropertyDescription("Mã khách hàng cần tra cứu danh sách voucher trong hệ thống CRM (Ví dụ: KH888 hoặc KH999)")
        String customerId
) {}
