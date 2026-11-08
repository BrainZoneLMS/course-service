package vn.edu.lms.course.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Tiện ích chuyển đổi chuỗi tiếng Việt có dấu sang định dạng URL Slug chuẩn SEO
 * và giải quyết bài toán chống trùng lặp slug trong CSDL.
 */
public final class SlugUtils {

    private static final Pattern DIACRITICAL_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern MULTIPLE_HYPHENS = Pattern.compile("-+");
    private static final int DEFAULT_MAX_LENGTH = 250;

    private SlugUtils() {
        // Utility class - không khởi tạo
    }

    /**
     * Chuyển đổi chuỗi văn bản (đặc biệt là tiếng Việt có dấu) thành slug SEO không
     * dấu.
     * Ví dụ: "Lập trình Spring Boot 3 & Java 21!" ->
     * "lap-trinh-spring-boot-3-java-21"
     *
     * @param input Chuỗi văn bản gốc
     * @return Chuỗi slug chuẩn SEO chữ thường, phân cách bởi dấu gạch ngang
     */
    public static String toSlug(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        // 1. Thay thế chữ đ/Đ đặc thù tiếng Việt mà Normalizer không phân tách được
        String text = input.trim()
                .replace("đ", "d")
                .replace("Đ", "d");

        // 2. Tách dấu tiếng Việt bằng Unicode Form NFD và loại bỏ ký tự dấu
        text = Normalizer.normalize(text, Normalizer.Form.NFD);
        text = DIACRITICAL_MARKS.matcher(text).replaceAll("");

        // 3. Chuyển sang chữ thường
        text = text.toLowerCase(Locale.ROOT);

        // 4. Thay thế mọi ký tự không phải chữ số và chữ cái a-z thành dấu gạch ngang
        text = NON_ALPHANUMERIC.matcher(text).replaceAll("-");

        // 5. Gộp nhiều dấu gạch ngang liên tiếp thành một dấu gạch ngang duy nhất
        text = MULTIPLE_HYPHENS.matcher(text).replaceAll("-");

        // 6. Cắt tỉa dấu gạch ngang ở đầu và cuối chuỗi
        if (text.startsWith("-")) {
            text = text.substring(1);
        }
        if (text.endsWith("-")) {
            text = text.substring(0, text.length() - 1);
        }
        // 7. Giới hạn độ dài tối đa để an toàn với kích thước cột trong database
        if (text.length() > DEFAULT_MAX_LENGTH) {
            text = text.substring(0, DEFAULT_MAX_LENGTH);
            if (text.endsWith("-")) {
                text = text.substring(0, text.length() - 1);
            }
        }
        return text;
    }

    /**
     * Tạo slug tối ưu chống trùng lặp bằng cách truy vấn danh sách slug tương tự đúng 1 lần (Batch).
     * Thuật toán kiểm tra và tăng số thứ tự hoàn toàn chạy trên RAM, loại bỏ vấn đề query trong vòng lặp.
     *
     * @param input              Chuỗi văn bản gốc (tiêu đề khóa học, tên danh mục,...)
     * @param existingSlugFinder Lambda lấy tập hợp các slug đã tồn tại (ví dụ: base -> courseRepo.findExistingSlugs(base))
     * @return Slug duy nhất không bị trùng
     */
    public static String generateUniqueSlug(
            String input,
            Function<String, Set<String>> existingSlugFinder) {
        String baseSlug = toSlug(input);
        if (baseSlug.isEmpty()) {
            baseSlug = "course";
        }

        Set<String> existingSlugs = existingSlugFinder.apply(baseSlug);
        if (existingSlugs == null || !existingSlugs.contains(baseSlug)) {
            return baseSlug;
        }

        int counter = 1;
        while (existingSlugs.contains(baseSlug + "-" + counter)) {
            counter++;
        }

        return baseSlug + "-" + counter;
    }

    /**
     * Tạo slug kèm hậu tố mã băm ngẫu nhiên ngắn (8 ký tự) để đảm bảo tính duy nhất
     * tức thì.
     * Thích hợp cho các trường hợp tải đồng thời cao hoặc bản nháp nhanh.
     *
     * @param input Chuỗi văn bản gốc
     * @return Slug duy nhất kèm hậu tố ngắn
     */
    public static String generateSlugWithShortUuid(String input) {
        String baseSlug = toSlug(input);
        if (baseSlug.isEmpty()) {
            baseSlug = "course";
        }
        String shortId = UUID.randomUUID().toString().substring(0, 8);
        return baseSlug + "-" + shortId;
    }
}
