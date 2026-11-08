package vn.edu.lms.course.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    @Test
    @DisplayName("Chuyển đổi tiêu đề tiếng Việt có dấu sang slug chuẩn SEO")
    void toSlug_VietnameseWithDiacritics_ConvertsCorrectly() {
        String input = "Khóa Học Lập Trình Microservice với Java 21 & Spring Boot 3.3!";
        String slug = SlugUtils.toSlug(input);

        assertThat(slug).isEqualTo("khoa-hoc-lap-trinh-microservice-voi-java-21-spring-boot-3-3");
    }

    @Test
    @DisplayName("Xử lý đúng chữ Đ và đ trong tiếng Việt")
    void toSlug_VietnameseLetterD_ConvertsCorrectly() {
        String input = "Đường Lối Phát Triển Phần Mềm Hiện Đại";
        String slug = SlugUtils.toSlug(input);

        assertThat(slug).isEqualTo("duong-loi-phat-trien-phan-mem-hien-dai");
    }

    @Test
    @DisplayName("Gộp nhiều khoảng trắng và ký tự đặc biệt liên tiếp thành 1 dấu gạch ngang")
    void toSlug_MultipleSpecialCharacters_CollapsesHyphens() {
        String input = "  Thiết Kế  --- CSDL @@@@ PostgreSQL 16 ###  ";
        String slug = SlugUtils.toSlug(input);

        assertThat(slug).isEqualTo("thiet-ke-csdl-postgresql-16");
    }

    @Test
    @DisplayName("Xử lý chuỗi null hoặc rỗng trả về chuỗi rỗng an toàn")
    void toSlug_NullOrBlank_ReturnsEmpty() {
        assertThat(SlugUtils.toSlug(null)).isEmpty();
        assertThat(SlugUtils.toSlug("   ")).isEmpty();
    }

    @Test
    @DisplayName("Tự động tăng hậu tố -1, -2 khi phát hiện slug bị trùng lặp")
    void generateUniqueSlug_WhenDuplicateExists_AppendsIncrementedCounter() {
        Set<String> existingSlugs = new HashSet<>();
        existingSlugs.add("lap-trinh-java-21");
        existingSlugs.add("lap-trinh-java-21-1");

        String uniqueSlug = SlugUtils.generateUniqueSlug("Lập trình Java 21", baseSlug -> existingSlugs);

        assertThat(uniqueSlug).isEqualTo("lap-trinh-java-21-2");
    }

    @Test
    @DisplayName("Giữ nguyên slug nếu chưa tồn tại trong danh sách")
    void generateUniqueSlug_WhenNotDuplicate_ReturnsBaseSlug() {
        Set<String> existingSlugs = new HashSet<>();
        existingSlugs.add("lap-trinh-python");

        String uniqueSlug = SlugUtils.generateUniqueSlug("Lập trình Java 21", baseSlug -> existingSlugs);

        assertThat(uniqueSlug).isEqualTo("lap-trinh-java-21");
    }

    @Test
    @DisplayName("Gán slug mặc định 'course' khi chuỗi input rỗng hoặc toàn ký tự đặc biệt")
    void generateUniqueSlug_WhenBlankInput_UsesDefaultCourseSlug() {
        Set<String> existingSlugs = new HashSet<>();
        existingSlugs.add("course");

        String uniqueSlug = SlugUtils.generateUniqueSlug("  @#$%^&*  ", baseSlug -> existingSlugs);

        assertThat(uniqueSlug).isEqualTo("course-1");
    }

    @Test
    @DisplayName("Tạo slug kèm UUID ngắn 8 ký tự")
    void generateSlugWithShortUuid_AppendsUuidSuffix() {
        String slug = SlugUtils.generateSlugWithShortUuid("Khóa học DevOps");

        assertThat(slug).startsWith("khoa-hoc-devops-");
        assertThat(slug.length()).isEqualTo("khoa-hoc-devops-".length() + 8);
    }
}
