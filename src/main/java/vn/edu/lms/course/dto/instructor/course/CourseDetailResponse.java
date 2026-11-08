package vn.edu.lms.course.dto.instructor.course;

import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CourseDetailResponse(
        UUID courseId,
        UUID instructorId,
        UUID categoryId,
        String title,
        String slug,
        String shortDescription,
        String description,
        String thumbnailUrl,
        String trailerVideoUrl,
        BigDecimal price,
        Boolean isFree,
        CourseLevel level,
        LearningMode learningMode,
        Integer estimatedDurationHours,
        String language,
        List<String> whatYouWillLearn,
        List<String> skillsGained,
        List<String> toolsUsed,
        List<String> prerequisites,
        CourseStatus status,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        Integer enrolledCount,
        BigDecimal ratingAvg,
        Integer ratingCount,
        Integer version,
        OffsetDateTime publishedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<ChapterResponse> chapters
) {}
