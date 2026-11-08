package vn.edu.lms.course.dto.instructor.course;

import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CourseSummaryResponse(
        UUID courseId,
        UUID instructorId,
        UUID categoryId,
        String title,
        String slug,
        String shortDescription,
        String thumbnailUrl,
        BigDecimal price,
        Boolean isFree,
        CourseLevel level,
        LearningMode learningMode,
        CourseStatus status,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        Integer enrolledCount,
        BigDecimal ratingAvg,
        Integer ratingCount,
        OffsetDateTime publishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
