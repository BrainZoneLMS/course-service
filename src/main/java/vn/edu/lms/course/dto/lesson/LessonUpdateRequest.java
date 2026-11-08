package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.Size;
import vn.edu.lms.course.domain.enums.LessonType;

public record LessonUpdateRequest(
        @Size(max = 255, message = "Tiêu đề bài học không vượt quá 255 ký tự")
        String title,

        LessonType lessonType,

        Boolean isFreePreview,

        String readingContent,

        Integer readingEstimatedMinutes
) {}
