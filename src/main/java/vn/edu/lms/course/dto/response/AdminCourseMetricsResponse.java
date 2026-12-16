package vn.edu.lms.course.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * DTO thống kê toàn sàn khóa học và danh sách khóa học nổi bật cho Admin Dashboard.
 */
@Builder
public record AdminCourseMetricsResponse(
        long totalCourses,
        long publishedCourses,
        long draftCourses,
        long pendingReviewCourses,
        long pendingUpdateCourses,
        long suspendedCourses,
        long rejectedCourses,
        long totalEnrolledCount,
        List<TopCourseItem> topCourses
) {
    @Builder
    public record TopCourseItem(
            UUID courseId,
            String title,
            UUID instructorId,
            String categoryName,
            int enrolledCount,
            BigDecimal ratingAvg,
            int ratingCount,
            BigDecimal price,
            boolean isFree,
            BigDecimal estimatedRevenue
    ) {}
}
