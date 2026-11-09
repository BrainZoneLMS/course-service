package vn.edu.lms.course.dto.internal;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO phản hồi chỉ số phân tích chi tiết của khóa học cho Instructor Analytics BFF (API-48).
 */
@Builder
public record CourseAnalyticsMetricsResponse(
        UUID courseId,
        String title,
        CourseStatus status,
        Integer chapterCount,
        Integer lessonCount,
        Integer videoLessonCount,
        Integer readingLessonCount,
        Integer videoDurationSeconds,
        Integer totalDurationSeconds,
        Integer enrolledCount,
        BigDecimal averageRating,
        Integer ratingCount
) {}
