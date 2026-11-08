package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.lms.course.domain.enums.LessonType;

public record LessonCreateRequest(
        @NotBlank(message = "Tiêu đề bài học không được để trống")
        @Size(max = 255, message = "Tiêu đề bài học không vượt quá 255 ký tự")
        String title,

        @NotNull(message = "Phân loại bài học (VIDEO hoặc READING) là bắt buộc")
        LessonType lessonType,

        Boolean isFreePreview,

        Integer sortOrder
) {
    public LessonCreateRequest {
        if (isFreePreview == null) isFreePreview = false;
    }
}
