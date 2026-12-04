package com.orbit.service;

import com.orbit.entity.User;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class AIPiiSanitizerTest {
    private final AIPiiSanitizer sanitizer = new AIPiiSanitizer();
    @Test void removesCommonContactIdentifiersAndAddressesWhileKeepingTaskContext() {
        String input = "Gửi báo cáo tới student@example.com, gọi 0901234567 hoặc +1 (202) 555-0123.\n"
            + "CCCD: 123456789012\nThẻ: 4111 1111 1111 1111\n"
            + "địa chỉ: 123 đường Nguyễn Trãi, Quận 1\n"
            + "Ship to 123 Main Street, Example City\n"
            + "123 Nguyễn Trãi, Quận 1\nHọ tên: Nguyễn Văn Bình\n"
            + "Vị trí: 10.123456, 106.654321\nIBAN: GB82 WEST 1234 5698 7654 32";
        String sanitized = sanitizer.sanitize(input, null);
        assertThat(sanitized).contains("Gửi báo cáo", "[EMAIL]", "[ADDRESS]", "[LOCATION]", "[PERSON]")
            .doesNotContain("student@example.com", "0901234567", "555-0123", "123456789012", "4111 1111", "Nguyễn Trãi",
                "Main Street", "Nguyễn Văn Bình", "106.654321", "GB82 WEST");
    }
    @Test void recognizesVietnameseLabelsWithoutNumberedStreetsAndIpv4() {
        assertThat(sanitizer.sanitize("địa chỉ: Căn hộ A201, Khu mẫu\nIP: 192.168.1.24", null))
            .contains("địa chỉ: [ADDRESS]", "IP: [IP_ADDRESS]")
            .doesNotContain("A201", "Khu mẫu", "192.168.1.24");
    }
    @Test void removesKnownProfileValuesCaseInsensitivelyWithoutMutatingThem() {
        var owner = User.builder().id(UUID.randomUUID()).displayName("Nguyễn Văn An").email("owner@example.com").build();
        String title = "Gửi hồ sơ của NGUYỄN VĂN AN từ owner@example.com mã " + owner.getId();
        assertThat(sanitizer.sanitize(title, owner)).contains("[PERSON]", "[EMAIL]", "[IDENTIFIER]")
            .doesNotContain("NGUYỄN VĂN AN", "owner@example.com", owner.getId().toString());
        assertThat(owner.getDisplayName()).isEqualTo("Nguyễn Văn An");
        assertThat(owner.getEmail()).isEqualTo("owner@example.com");
    }
    @Test void keepsOrdinaryTaskNumbersDatesAndVietnameseDiacritics() {
        String task = "Học TOPIK bài 3, ôn 20 từ lúc 10:30 ngày 04/12/2026";
        assertThat(sanitizer.sanitize(task, null)).isEqualTo(task);
        assertThat(sanitizer.sanitize(null, null)).isEmpty();
    }
}
