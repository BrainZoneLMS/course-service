package vn.edu.lms.course.dto.course.publicbrowse;

import java.math.BigDecimal;
import java.util.List;

public record PublicPlatformStatsResponse(
        long publishedCourses,
        long totalLessons,
        long totalChapters,
        long totalEnrollments,
        BigDecimal averageRating,
        long totalReviews,
        List<CoursePublicSummaryResponse> featuredCourses
) {}
