package springboot_hellocntt2.session05_bai5.repository;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Repository;
import springboot_hellocntt2.session05_bai5.model.Customer;
import springboot_hellocntt2.session05_bai5.model.Invoice;
import springboot_hellocntt2.session05_bai5.model.InvoiceStatus;
import springboot_hellocntt2.session05_bai5.model.Voucher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-Memory Mock Database giả lập hệ thống CRM và PMS Quản lý Hóa đơn của R-Hotels.
 * Hỗ trợ các thao tác an toàn đa luồng (Thread-safe).
 */
@Repository
public class CrmMockDataRepository {

    private final Map<String, Customer> customers = new ConcurrentHashMap<>();
    private final Map<String, List<Voucher>> customerVouchers = new ConcurrentHashMap<>();
    private final Map<String, Invoice> invoices = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        resetData();
    }

    /**
     * Khởi tạo và làm mới dữ liệu mock mẫu phục vụ kiểm thử và demo.
     */
    public synchronized void resetData() {
        customers.clear();
        customerVouchers.clear();
        invoices.clear();

        // 1. Dữ liệu Khách hàng
        Customer c1 = Customer.builder()
                .id("KH888")
                .name("Nguyễn Văn An")
                .phone("0901234567")
                .email("an.nguyen@rhotels.vn")
                .membershipTier("VIP")
                .build();

        Customer c2 = Customer.builder()
                .id("KH999")
                .name("Trần Thị Bích")
                .phone("0987654321")
                .email("bich.tran@rhotels.vn")
                .membershipTier("GOLD")
                .build();

        customers.put(c1.getId(), c1);
        customers.put(c2.getId(), c2);

        // 2. Dữ liệu Vouchers
        // Khách hàng KH888 sở hữu 3 voucher (VIP20, WELCOME10, EXPIRED50)
        List<Voucher> vList1 = Collections.synchronizedList(new ArrayList<>(List.of(
                Voucher.builder()
                        .code("VIP20")
                        .customerId("KH888")
                        .description("Ưu đãi VIP R-Hotels giảm 20% tổng giá trị đơn phòng (Tối đa 500.000 VNĐ)")
                        .discountPercent(20)
                        .maxDiscountAmount(new BigDecimal("500000"))
                        .expiryDate(LocalDate.now().plusDays(30))
                        .isUsed(false)
                        .build(),
                Voucher.builder()
                        .code("WELCOME10")
                        .customerId("KH888")
                        .description("Mã giảm giá chào mừng thành viên giảm 10% (Tối đa 200.000 VNĐ)")
                        .discountPercent(10)
                        .maxDiscountAmount(new BigDecimal("200000"))
                        .expiryDate(LocalDate.now().plusDays(60))
                        .isUsed(false)
                        .build(),
                Voucher.builder()
                        .code("EXPIRED50")
                        .customerId("KH888")
                        .description("Mã siêu ưu đãi 50% (ĐÃ HẾT HẠN)")
                        .discountPercent(50)
                        .maxDiscountAmount(new BigDecimal("1000000"))
                        .expiryDate(LocalDate.now().minusDays(10))
                        .isUsed(false)
                        .build()
        )));

        // Khách hàng KH999 sở hữu 1 voucher
        List<Voucher> vList2 = Collections.synchronizedList(new ArrayList<>(List.of(
                Voucher.builder()
                        .code("SUMMER15")
                        .customerId("KH999")
                        .description("Ưu đãi mùa hè rực rỡ giảm 15% (Tối đa 300.000 VNĐ)")
                        .discountPercent(15)
                        .maxDiscountAmount(new BigDecimal("300000"))
                        .expiryDate(LocalDate.now().plusDays(15))
                        .isUsed(false)
                        .build()
        )));

        customerVouchers.put("KH888", vList1);
        customerVouchers.put("KH999", vList2);

        // 3. Dữ liệu Hóa đơn / Đơn đặt phòng
        // Hóa đơn HD999: Của KH888, Chưa thanh toán (UNPAID) -> Có thể áp voucher
        Invoice inv1 = Invoice.builder()
                .invoiceId("HD999")
                .customerId("KH888")
                .roomType("Deluxe Ocean View (2 Đêm)")
                .originalAmount(new BigDecimal("2000000"))
                .discountAmount(BigDecimal.ZERO)
                .finalAmount(new BigDecimal("2000000"))
                .status(InvoiceStatus.UNPAID)
                .appliedVoucherCode(null)
                .createdAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();

        // Hóa đơn HD888: Của KH888, ĐÃ THANH TOÁN (PAID) -> Không thể áp voucher
        Invoice inv2 = Invoice.builder()
                .invoiceId("HD888")
                .customerId("KH888")
                .roomType("Executive Suite Presidential (3 Đêm)")
                .originalAmount(new BigDecimal("5000000"))
                .discountAmount(BigDecimal.ZERO)
                .finalAmount(new BigDecimal("5000000"))
                .status(InvoiceStatus.PAID)
                .appliedVoucherCode(null)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        // Hóa đơn HD777: ĐÃ HỦY (CANCELLED)
        Invoice inv3 = Invoice.builder()
                .invoiceId("HD777")
                .customerId("KH999")
                .roomType("Superior Garden View")
                .originalAmount(new BigDecimal("1500000"))
                .discountAmount(BigDecimal.ZERO)
                .finalAmount(new BigDecimal("1500000"))
                .status(InvoiceStatus.CANCELLED)
                .appliedVoucherCode(null)
                .createdAt(LocalDateTime.now().minusDays(3))
                .updatedAt(LocalDateTime.now().minusDays(3))
                .build();

        invoices.put(inv1.getInvoiceId(), inv1);
        invoices.put(inv2.getInvoiceId(), inv2);
        invoices.put(inv3.getInvoiceId(), inv3);
    }

    public Optional<Customer> findCustomerById(String customerId) {
        if (customerId == null) return Optional.empty();
        return Optional.ofNullable(customers.get(customerId.trim().toUpperCase()));
    }

    public Optional<Customer> findCustomerByPhone(String phone) {
        if (phone == null) return Optional.empty();
        String cleanPhone = phone.replaceAll("[^0-9]", "");
        return customers.values().stream()
                .filter(c -> c.getPhone() != null && c.getPhone().replaceAll("[^0-9]", "").equals(cleanPhone))
                .findFirst();
    }

    public Optional<Customer> findCustomerByIdOrPhone(String identifier) {
        if (identifier == null || identifier.isBlank()) return Optional.empty();
        String trimmed = identifier.trim();
        Optional<Customer> byId = findCustomerById(trimmed);
        if (byId.isPresent()) return byId;
        return findCustomerByPhone(trimmed);
    }

    public List<Voucher> getVouchersByCustomerId(String customerId) {
        if (customerId == null) return Collections.emptyList();
        return customerVouchers.getOrDefault(customerId.trim().toUpperCase(), Collections.emptyList());
    }

    public Optional<Invoice> findInvoiceById(String invoiceId) {
        if (invoiceId == null) return Optional.empty();
        return Optional.ofNullable(invoices.get(invoiceId.trim().toUpperCase()));
    }

    public void saveInvoice(Invoice invoice) {
        if (invoice != null && invoice.getInvoiceId() != null) {
            invoice.setUpdatedAt(LocalDateTime.now());
            invoices.put(invoice.getInvoiceId().toUpperCase(), invoice);
        }
    }

    public boolean markVoucherAsUsed(String customerId, String voucherCode) {
        List<Voucher> list = getVouchersByCustomerId(customerId);
        for (Voucher v : list) {
            if (v.getCode().equalsIgnoreCase(voucherCode)) {
                v.setUsed(true);
                return true;
            }
        }
        return false;
    }

    public Map<String, Customer> getAllCustomers() {
        return Collections.unmodifiableMap(customers);
    }

    public Map<String, Invoice> getAllInvoices() {
        return Collections.unmodifiableMap(invoices);
    }

    public Map<String, List<Voucher>> getAllCustomerVouchers() {
        return Collections.unmodifiableMap(customerVouchers);
    }
}
