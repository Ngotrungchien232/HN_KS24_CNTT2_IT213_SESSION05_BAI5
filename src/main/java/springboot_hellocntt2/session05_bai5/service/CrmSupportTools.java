package springboot_hellocntt2.session05_bai5.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;
import springboot_hellocntt2.session05_bai5.dto.*;
import springboot_hellocntt2.session05_bai5.model.Customer;
import springboot_hellocntt2.session05_bai5.model.Invoice;
import springboot_hellocntt2.session05_bai5.model.InvoiceStatus;
import springboot_hellocntt2.session05_bai5.model.Voucher;
import springboot_hellocntt2.session05_bai5.repository.CrmMockDataRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Spring Service chứa 2 công cụ (@Tool) phục vụ CRM Support Agent của R-Hotels.
 * Được thiết kế theo chuẩn Lập trình Phòng thủ (Defensive Programming),
 * đảm bảo 100% không ném Unhandled Exception làm đứt gãy luồng Tool Chaining của AI Agent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmSupportTools {

    private final CrmMockDataRepository repository;

    /**
     * Tool 1: Tra cứu danh sách các mã giảm giá (voucher) còn hạn và khả dụng của khách hàng.
     */
    @Tool(description = "Tra cứu danh sách tất cả các mã giảm giá (voucher) còn hạn và khả dụng của khách hàng từ hệ thống CRM R-Hotels.")
    public GetCustomerVouchersResponse getCustomerVouchers(
            @ToolParam(description = "Mã khách hàng cần tra cứu (Ví dụ: KH888 hoặc KH999 hoặc Số điện thoại)")
            GetCustomerVouchersRequest request) {

        log.info("[TOOL 1: getCustomerVouchers] Nhận yêu cầu tra cứu: {}", request);

        try {
            // 1. Kiểm tra tính hợp lệ của tham số đầu vào (Input Validation)
            if (request == null || request.customerId() == null || request.customerId().trim().isBlank()) {
                log.warn("[TOOL 1] Tham số customerId bị null hoặc rỗng");
                return GetCustomerVouchersResponse.failure("", "Mã khách hàng không được để trống.", "INVALID_INPUT");
            }

            String customerIdentifier = request.customerId().trim();

            // 2. Tìm kiếm thông tin khách hàng trong CRM
            Optional<Customer> customerOpt = repository.findCustomerByIdOrPhone(customerIdentifier);
            if (customerOpt.isEmpty()) {
                log.warn("[TOOL 1] Không tìm thấy khách hàng với mã/sđt: {}", customerIdentifier);
                return GetCustomerVouchersResponse.failure(
                        customerIdentifier,
                        "Không tìm thấy thông tin khách hàng '" + customerIdentifier + "' trong hệ thống CRM R-Hotels.",
                        "CUSTOMER_NOT_FOUND"
                );
            }

            Customer customer = customerOpt.get();

            // 3. Lấy và lọc danh sách voucher khả dụng (chưa dùng & còn hạn)
            List<Voucher> allVouchers = repository.getVouchersByCustomerId(customer.getId());
            LocalDate today = LocalDate.now();

            List<VoucherDto> validVouchers = allVouchers.stream()
                    .filter(v -> !v.isUsed())
                    .filter(v -> v.getExpiryDate() != null && !v.getExpiryDate().isBefore(today))
                    .map(v -> new VoucherDto(
                            v.getCode(),
                            v.getDescription(),
                            v.getDiscountPercent(),
                            v.getMaxDiscountAmount(),
                            v.getExpiryDate(),
                            true
                    ))
                    .toList();

            log.info("[TOOL 1] Khách hàng {} có {} voucher khả dụng trên tổng số {}",
                    customer.getId(), validVouchers.size(), allVouchers.size());

            if (validVouchers.isEmpty()) {
                return new GetCustomerVouchersResponse(
                        true,
                        "Khách hàng " + customer.getName() + " (" + customer.getId() + ") hiện không có mã giảm giá nào còn hạn sử dụng.",
                        customer.getId(),
                        customer.getName(),
                        customer.getMembershipTier(),
                        List.of(),
                        "NO_AVAILABLE_VOUCHERS"
                );
            }

            return GetCustomerVouchersResponse.success(
                    customer.getId(),
                    customer.getName(),
                    customer.getMembershipTier(),
                    validVouchers
            );

        } catch (Exception ex) {
            log.error("[TOOL 1] Lỗi bất ngờ khi tra cứu voucher: {}", ex.getMessage(), ex);
            return GetCustomerVouchersResponse.failure(
                    request != null ? request.customerId() : "UNKNOWN",
                    "Lỗi hệ thống khi tra cứu CRM: " + ex.getMessage(),
                    "INTERNAL_SYSTEM_ERROR"
            );
        }
    }

    /**
     * Tool 2: Áp dụng mã voucher đã chọn vào đơn đặt phòng và cập nhật cơ sở dữ liệu.
     */
    @Tool(description = "Áp dụng một mã giảm giá (voucher) cụ thể vào hóa đơn đặt phòng trong hệ thống R-Hotels và cập nhật cơ sở dữ liệu.")
    public ApplyVoucherResponse applyVoucherToInvoice(
            @ToolParam(description = "Thông tin mã hóa đơn và mã giảm giá cần áp dụng")
            ApplyVoucherRequest request) {

        log.info("[TOOL 2: applyVoucherToInvoice] Nhận yêu cầu áp dụng voucher: {}", request);

        try {
            // 1. Kiểm tra tham số đầu vào
            if (request == null) {
                return ApplyVoucherResponse.failure("UNKNOWN", "UNKNOWN", "Yêu cầu không hợp lệ.", "INVALID_INPUT");
            }

            String invoiceId = request.invoiceId() != null ? request.invoiceId().trim().toUpperCase() : "";
            String voucherCode = request.voucherCode() != null ? request.voucherCode().trim().toUpperCase() : "";

            if (invoiceId.isBlank()) {
                return ApplyVoucherResponse.failure("", voucherCode, "Mã hóa đơn không được để trống.", "MISSING_INVOICE_ID");
            }
            if (voucherCode.isBlank()) {
                return ApplyVoucherResponse.failure(invoiceId, "", "Mã giảm giá không được để trống.", "MISSING_VOUCHER_CODE");
            }

            // 2. Tìm kiếm hóa đơn trong hệ thống
            Optional<Invoice> invoiceOpt = repository.findInvoiceById(invoiceId);
            if (invoiceOpt.isEmpty()) {
                log.warn("[TOOL 2] Không tìm thấy hóa đơn mã: {}", invoiceId);
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Không tìm thấy đơn đặt phòng / hóa đơn có mã '" + invoiceId + "' trong hệ thống R-Hotels.",
                        "INVOICE_NOT_FOUND"
                );
            }

            Invoice invoice = invoiceOpt.get();

            // 3. Kiểm tra trạng thái hóa đơn (CHỊU LỖI NGHIỆP VỤ QUAN TRỌNG)
            if (invoice.getStatus() == InvoiceStatus.PAID) {
                log.warn("[TOOL 2] Từ chối áp dụng voucher: Hóa đơn {} ĐÃ THANH TOÁN", invoiceId);
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Không thể áp dụng mã giảm giá vì hóa đơn '" + invoiceId + "' ĐÃ THANH TOÁN hoàn tất từ trước. Theo chính sách tài chính của R-Hotels, hóa đơn đã thanh toán không thể chỉnh sửa số tiền.",
                        "INVOICE_ALREADY_PAID"
                );
            }

            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                log.warn("[TOOL 2] Từ chối áp dụng voucher: Hóa đơn {} ĐÃ BỊ HỦY", invoiceId);
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Không thể áp dụng mã giảm giá vì hóa đơn '" + invoiceId + "' ĐÃ BỊ HỦY trước đó.",
                        "INVOICE_CANCELLED"
                );
            }

            // 4. Tìm và xác thực Voucher
            List<Voucher> vouchers = repository.getVouchersByCustomerId(invoice.getCustomerId());
            Optional<Voucher> voucherOpt = vouchers.stream()
                    .filter(v -> v.getCode().equalsIgnoreCase(voucherCode))
                    .findFirst();

            if (voucherOpt.isEmpty()) {
                log.warn("[TOOL 2] Voucher {} không thuộc về khách hàng {}", voucherCode, invoice.getCustomerId());
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Mã giảm giá '" + voucherCode + "' không tồn tại trong danh sách ưu đãi của khách hàng sở hữu đơn phòng này.",
                        "VOUCHER_NOT_OWNED"
                );
            }

            Voucher voucher = voucherOpt.get();

            // Kiểm tra voucher đã sử dụng chưa
            if (voucher.isUsed()) {
                log.warn("[TOOL 2] Voucher {} đã được sử dụng trước đó", voucherCode);
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Mã giảm giá '" + voucherCode + "' đã được sử dụng trước đó và không còn hiệu lực.",
                        "VOUCHER_ALREADY_USED"
                );
            }

            // Kiểm tra hạn sử dụng của voucher
            LocalDate today = LocalDate.now();
            if (voucher.getExpiryDate() != null && voucher.getExpiryDate().isBefore(today)) {
                log.warn("[TOOL 2] Voucher {} đã hết hạn vào ngày {}", voucherCode, voucher.getExpiryDate());
                return ApplyVoucherResponse.failure(
                        invoiceId,
                        voucherCode,
                        "Mã giảm giá '" + voucherCode + "' đã hết hạn sử dụng (Hạn dùng: " + voucher.getExpiryDate() + ").",
                        "VOUCHER_EXPIRED"
                );
            }

            // 5. Tính toán tài chính an toàn (Financial Calculation)
            BigDecimal originalAmount = invoice.getOriginalAmount();
            BigDecimal discountRate = BigDecimal.valueOf(voucher.getDiscountPercent()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            BigDecimal calculatedDiscount = originalAmount.multiply(discountRate).setScale(0, RoundingMode.HALF_UP);

            // Áp trần số tiền giảm tối đa (nếu có cấu hình)
            if (voucher.getMaxDiscountAmount() != null && calculatedDiscount.compareTo(voucher.getMaxDiscountAmount()) > 0) {
                calculatedDiscount = voucher.getMaxDiscountAmount();
            }

            BigDecimal finalAmount = originalAmount.subtract(calculatedDiscount);
            if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
                finalAmount = BigDecimal.ZERO;
            }

            // 6. Cập nhật Cơ sở dữ liệu nguyên tử (Atomic Update)
            invoice.setDiscountAmount(calculatedDiscount);
            invoice.setFinalAmount(finalAmount);
            invoice.setAppliedVoucherCode(voucher.getCode());
            repository.saveInvoice(invoice);

            // Đánh dấu voucher đã sử dụng
            repository.markVoucherAsUsed(invoice.getCustomerId(), voucher.getCode());

            log.info("[TOOL 2] Áp dụng thành công voucher {} cho đơn {}: Gốc={}, Giảm={}, Còn={}",
                    voucher.getCode(), invoiceId, originalAmount, calculatedDiscount, finalAmount);

            return ApplyVoucherResponse.success(
                    invoiceId,
                    invoice.getCustomerId(),
                    invoice.getRoomType(),
                    voucher.getCode(),
                    voucher.getDiscountPercent(),
                    originalAmount,
                    calculatedDiscount,
                    finalAmount
            );

        } catch (Exception ex) {
            log.error("[TOOL 2] Lỗi bất ngờ khi áp dụng voucher: {}", ex.getMessage(), ex);
            return ApplyVoucherResponse.failure(
                    request != null ? request.invoiceId() : "UNKNOWN",
                    request != null ? request.voucherCode() : "UNKNOWN",
                    "Lỗi hệ thống khi cập nhật hóa đơn: " + ex.getMessage(),
                    "INTERNAL_SYSTEM_ERROR"
            );
        }
    }
}
