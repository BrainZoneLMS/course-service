package vn.edu.lms.course.dto.lesson;

import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.domain.enums.VideoStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record LessonResponse(
        UUID lessonId,
        UUID chapterId,
        String title,
        LessonType lessonType,
        Integer sortOrder,
        Boolean isFreePreview,
        VideoSourceType videoSourceType,
        String videoUrl,
        Integer videoDurationSeconds,
        VideoStatus videoStatus,
        String readingContent,
        Integer readingEstimatedMinutes,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
