package vn.edu.lms.course.dto.response;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Builder
public record CourseModerationResponse(
        UUID courseId,
        String title,
        String slug,
        UUID instructorId,
        UUID categoryId,
        String categoryName,
        CourseLevel level,
        BigDecimal price,
        Boolean isFree,
        CourseStatus status,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        String thumbnailUrl,
        String reason,
        OffsetDateTime publishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String message
) {}
