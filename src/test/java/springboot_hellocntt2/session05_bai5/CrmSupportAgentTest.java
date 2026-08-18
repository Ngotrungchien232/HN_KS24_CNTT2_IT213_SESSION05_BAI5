package springboot_hellocntt2.session05_bai5;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import springboot_hellocntt2.session05_bai5.dto.ApplyVoucherRequest;
import springboot_hellocntt2.session05_bai5.dto.ApplyVoucherResponse;
import springboot_hellocntt2.session05_bai5.dto.GetCustomerVouchersRequest;
import springboot_hellocntt2.session05_bai5.dto.GetCustomerVouchersResponse;
import springboot_hellocntt2.session05_bai5.model.Customer;
import springboot_hellocntt2.session05_bai5.model.Invoice;
import springboot_hellocntt2.session05_bai5.model.InvoiceStatus;
import springboot_hellocntt2.session05_bai5.repository.CrmMockDataRepository;
import springboot_hellocntt2.session05_bai5.service.CrmSupportTools;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bộ kiểm thử toàn diện cho các công cụ (@Tool) và giải pháp chịu lỗi của CRM Support Agent.
 */
class CrmSupportAgentTest {

    private CrmMockDataRepository repository;
    private CrmSupportTools tools;

    @BeforeEach
    void setUp() {
        repository = new CrmMockDataRepository();
        repository.init();
        tools = new CrmSupportTools(repository);
    }

    @Test
    @DisplayName("Kiểm tra khởi tạo dữ liệu mẫu CRM & Hóa đơn")
    void testRepositoryInitialData() {
        Optional<Customer> c1 = repository.findCustomerById("KH888");
        assertTrue(c1.isPresent(), "Phải tìm thấy khách hàng KH888");
        assertEquals("Nguyễn Văn An", c1.get().getName());

        Optional<Customer> cByPhone = repository.findCustomerByPhone("0901234567");
        assertTrue(cByPhone.isPresent(), "Phải tìm thấy khách hàng theo số điện thoại");
        assertEquals("KH888", cByPhone.get().getId());

        Optional<Invoice> inv = repository.findInvoiceById("HD999");
        assertTrue(inv.isPresent(), "Phải tìm thấy hóa đơn HD999");
        assertEquals(InvoiceStatus.UNPAID, inv.get().getStatus());
    }

    @Test
    @DisplayName("Tool 1 - Tra cứu Voucher hợp lệ cho KH888 (Tự động lọc voucher hết hạn)")
    void testGetCustomerVouchers_Success() {
        GetCustomerVouchersRequest request = new GetCustomerVouchersRequest("KH888");
        GetCustomerVouchersResponse response = tools.getCustomerVouchers(request);

        assertNotNull(response);
        assertTrue(response.isSuccess(), "Tra cứu phải thành công");
        assertEquals("KH888", response.customerId());
        assertEquals("Nguyễn Văn An", response.customerName());
        // KH888 có 3 voucher nhưng 1 voucher EXPIRED50 đã hết hạn -> Còn 2 voucher hợp lệ: VIP20 và WELCOME10
        assertEquals(2, response.vouchers().size(), "Chỉ được trả về 2 voucher còn hạn");

        boolean hasVip20 = response.vouchers().stream().anyMatch(v -> "VIP20".equals(v.code()) && v.discountPercent() == 20);
        boolean hasWelcome10 = response.vouchers().stream().anyMatch(v -> "WELCOME10".equals(v.code()) && v.discountPercent() == 10);
        boolean hasExpired50 = response.vouchers().stream().anyMatch(v -> "EXPIRED50".equals(v.code()));

        assertTrue(hasVip20, "Phải có voucher VIP20");
        assertTrue(hasWelcome10, "Phải có voucher WELCOME10");
        assertFalse(hasExpired50, "Không được chứa voucher đã hết hạn EXPIRED50");
    }

    @Test
    @DisplayName("Tool 1 - Phòng thủ: Tra cứu khách hàng không tồn tại trong CRM (Không crash)")
    void testGetCustomerVouchers_CustomerNotFound() {
        GetCustomerVouchersRequest request = new GetCustomerVouchersRequest("KH99999");
        GetCustomerVouchersResponse response = tools.getCustomerVouchers(request);

        assertNotNull(response);
        assertFalse(response.isSuccess(), "Phải trả về thất bại an toàn");
        assertEquals("CUSTOMER_NOT_FOUND", response.errorCode());
        assertTrue(response.message().contains("Không tìm thấy thông tin khách hàng"));
        assertTrue(response.vouchers().isEmpty());
    }

    @Test
    @DisplayName("Tool 1 - Phòng thủ: Tham số rỗng / null (Không crash)")
    void testGetCustomerVouchers_InvalidInput() {
        GetCustomerVouchersResponse responseNull = tools.getCustomerVouchers(null);
        assertNotNull(responseNull);
        assertFalse(responseNull.isSuccess());
        assertEquals("INVALID_INPUT", responseNull.errorCode());

        GetCustomerVouchersResponse responseBlank = tools.getCustomerVouchers(new GetCustomerVouchersRequest("   "));
        assertNotNull(responseBlank);
        assertFalse(responseBlank.isSuccess());
        assertEquals("INVALID_INPUT", responseBlank.errorCode());
    }

    @Test
    @DisplayName("Tool 2 - Áp dụng Voucher VIP20 thành công vào đơn HD999 (Happy Path)")
    void testApplyVoucherToInvoice_Success() {
        ApplyVoucherRequest request = new ApplyVoucherRequest("HD999", "VIP20");
        ApplyVoucherResponse response = tools.applyVoucherToInvoice(request);

        assertNotNull(response);
        assertTrue(response.isSuccess(), "Áp dụng voucher phải thành công");
        assertEquals("HD999", response.invoiceId());
        assertEquals("VIP20", response.voucherCodeApplied());
        assertEquals(20, response.discountPercent());
        assertEquals(new BigDecimal("2000000"), response.originalAmount());
        assertEquals(new BigDecimal("400000"), response.discountAmount()); // 2,000,000 * 20% = 400,000
        assertEquals(new BigDecimal("1600000"), response.finalAmount()); // 2,000,000 - 400,000 = 1,600,000

        // Kiểm tra dữ liệu trong Database đã được cập nhật
        Invoice updatedInvoice = repository.findInvoiceById("HD999").orElseThrow();
        assertEquals(new BigDecimal("400000"), updatedInvoice.getDiscountAmount());
        assertEquals(new BigDecimal("1600000"), updatedInvoice.getFinalAmount());
        assertEquals("VIP20", updatedInvoice.getAppliedVoucherCode());
    }

    @Test
    @DisplayName("Tool 2 - Phòng thủ: Hóa đơn ĐÃ THANH TOÁN (PAID) không được phép sửa giảm giá")
    void testApplyVoucherToInvoice_AlreadyPaid() {
        ApplyVoucherRequest request = new ApplyVoucherRequest("HD888", "VIP20");
        ApplyVoucherResponse response = tools.applyVoucherToInvoice(request);

        assertNotNull(response);
        assertFalse(response.isSuccess(), "Phải từ chối áp dụng voucher");
        assertEquals("INVOICE_ALREADY_PAID", response.errorCode());
        assertTrue(response.message().contains("ĐÃ THANH TOÁN"));
    }

    @Test
    @DisplayName("Tool 2 - Phòng thủ: Hóa đơn ĐÃ BỊ HỦY (CANCELLED)")
    void testApplyVoucherToInvoice_Cancelled() {
        ApplyVoucherRequest request = new ApplyVoucherRequest("HD777", "SUMMER15");
        ApplyVoucherResponse response = tools.applyVoucherToInvoice(request);

        assertNotNull(response);
        assertFalse(response.isSuccess());
        assertEquals("INVOICE_CANCELLED", response.errorCode());
    }

    @Test
    @DisplayName("Tool 2 - Phòng thủ: Mã hóa đơn không tồn tại")
    void testApplyVoucherToInvoice_InvoiceNotFound() {
        ApplyVoucherRequest request = new ApplyVoucherRequest("HD_NON_EXISTENT", "VIP20");
        ApplyVoucherResponse response = tools.applyVoucherToInvoice(request);

        assertNotNull(response);
        assertFalse(response.isSuccess());
        assertEquals("INVOICE_NOT_FOUND", response.errorCode());
    }

    @Test
    @DisplayName("Tool 2 - Phòng thủ: Voucher đã hết hạn sử dụng")
    void testApplyVoucherToInvoice_ExpiredVoucher() {
        ApplyVoucherRequest request = new ApplyVoucherRequest("HD999", "EXPIRED50");
        ApplyVoucherResponse response = tools.applyVoucherToInvoice(request);

        assertNotNull(response);
        assertFalse(response.isSuccess());
        assertEquals("VOUCHER_EXPIRED", response.errorCode());
    }

    @Test
    @DisplayName("Tool 2 - Phòng thủ: Voucher đã được sử dụng trước đó")
    void testApplyVoucherToInvoice_AlreadyUsedVoucher() {
        // Áp dụng lần 1 thành công
        ApplyVoucherRequest req1 = new ApplyVoucherRequest("HD999", "VIP20");
        ApplyVoucherResponse resp1 = tools.applyVoucherToInvoice(req1);
        assertTrue(resp1.isSuccess());

        // Reset đơn HD999 về unpaid để thử áp lại chính voucher VIP20 đó
        Invoice inv = repository.findInvoiceById("HD999").orElseThrow();
        inv.setAppliedVoucherCode(null);
        inv.setDiscountAmount(BigDecimal.ZERO);
        inv.setFinalAmount(inv.getOriginalAmount());
        repository.saveInvoice(inv);

        // Áp dụng lần 2 với cùng voucher VIP20 vừa bị đánh dấu đã sử dụng
        ApplyVoucherRequest req2 = new ApplyVoucherRequest("HD999", "VIP20");
        ApplyVoucherResponse resp2 = tools.applyVoucherToInvoice(req2);

        assertFalse(resp2.isSuccess());
        assertEquals("VOUCHER_ALREADY_USED", resp2.errorCode());
    }
}
