package vn.edu.lms.course.dto.instructor.chapter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChapterCreateRequest(
        @NotBlank(message = "Tiêu đề chương mục không được để trống")
        @Size(max = 255, message = "Tiêu đề chương mục không được vượt quá 255 ký tự")
        String title,

        String description,

        Integer sortOrder
) {}
