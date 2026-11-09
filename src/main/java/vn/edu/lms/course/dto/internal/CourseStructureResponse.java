package vn.edu.lms.course.dto.internal;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;

import java.util.List;
import java.util.UUID;

/**
 * DTO phản hồi toàn bộ cấu trúc phân cấp đề cương khóa học cho enrollment-service (API-42).
 */
@Builder
public record CourseStructureResponse(
        UUID courseId,
        String title,
        LearningMode learningMode,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        List<ChapterStructureResponse> chapters
) {
    /**
     * Cấu trúc chương mục cấp 1 trong đề cương.
     */
    @Builder
    public record ChapterStructureResponse(
            UUID chapterId,
            String title,
            Integer sortOrder,
            List<LessonStructureResponse> lessons
    ) {}

    /**
     * Cấu trúc bài học cấp 2 trong đề cương.
     */
    @Builder
    public record LessonStructureResponse(
            UUID lessonId,
            String title,
            LessonType lessonType,
            Integer sortOrder,
            Integer durationSeconds,
            Boolean isFreePreview
    ) {}
}
