package springboot_hellocntt2.session05_bai5.model;

/**
 * Trạng thái của hóa đơn đặt phòng trong hệ thống R-Hotels.
 */
public enum InvoiceStatus {
    UNPAID("Chưa thanh toán"),
    PAID("Đã thanh toán"),
    CANCELLED("Đã hủy");

    private final String description;

    InvoiceStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
