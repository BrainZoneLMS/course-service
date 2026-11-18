package vn.edu.lms.course.dto.internal;

import lombok.Builder;

import java.io.Serializable;

/**
 * DTO phản hồi số liệu tổng hợp các khóa học toàn sàn cho Admin Dashboard và BFF Gateway (API-47).
 */
@Builder
public record PlatformCourseMetricsResponse(
        Long totalCourses,
        Long publishedCourses,
        Long draftCourses,
        Long pendingReviewCourses,
        Long suspendedCourses,
        Long rejectedCourses,
        Long totalChapters,
        Long totalLessons,
        Long totalDurationSeconds,
        Long totalEnrolledCount
) implements Serializable {
    private static final long serialVersionUID = 1L;
}
