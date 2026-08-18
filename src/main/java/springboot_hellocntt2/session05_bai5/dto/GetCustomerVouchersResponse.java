package springboot_hellocntt2.session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Collections;
import java.util.List;

/**
 * Record Response phòng thủ cho Tool 1: getCustomerVouchers.
 * Luôn trả về cấu trúc an toàn, không ném exception làm crash LLM loop.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GetCustomerVouchersResponse(
        boolean isSuccess,
        String message,
        String customerId,
        String customerName,
        String membershipTier,
        List<VoucherDto> vouchers,
        String errorCode
) {
    public static GetCustomerVouchersResponse success(String customerId, String customerName, String membershipTier, List<VoucherDto> vouchers) {
        return new GetCustomerVouchersResponse(
                true,
                "Tra cứu danh sách voucher khả dụng thành công cho khách hàng " + customerName + " (" + customerId + ")",
                customerId,
                customerName,
                membershipTier,
                vouchers,
                null
        );
    }

    public static GetCustomerVouchersResponse failure(String customerId, String message, String errorCode) {
        return new GetCustomerVouchersResponse(
                false,
                message,
                customerId,
                null,
                null,
                Collections.emptyList(),
                errorCode
        );
    }
}
