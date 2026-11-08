package vn.edu.lms.course.dto.instructor.chapter;

import vn.edu.lms.course.dto.lesson.LessonResponse;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ChapterResponse(
        UUID chapterId,
        UUID courseId,
        String title,
        String description,
        Integer sortOrder,
        Integer totalDurationSeconds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<LessonResponse> lessons
) {}
