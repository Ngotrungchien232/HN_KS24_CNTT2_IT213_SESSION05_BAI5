package springboot_hellocntt2.session05_bai5.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thực thể Khách hàng trong hệ thống CRM của R-Hotels.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Customer {
    private String id;
    private String name;
    private String phone;
    private String email;
    private String membershipTier; // Ví dụ: VIP, GOLD, SILVER, STANDARD
}
