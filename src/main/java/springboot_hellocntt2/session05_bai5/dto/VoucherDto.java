package springboot_hellocntt2.session05_bai5.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO đại diện cho một mã giảm giá khả dụng gửi về cho LLM phân tích.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VoucherDto(
        String code,
        String description,
        int discountPercent,
        BigDecimal maxDiscountAmount,
        LocalDate expiryDate,
        boolean isValid
) {}
