package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record VideoYoutubeRequest(
        @NotBlank(message = "Đường dẫn YouTube không được để trống")
        String youtubeUrl,

        @NotNull(message = "Thời lượng video là bắt buộc")
        @PositiveOrZero(message = "Thời lượng video không được âm")
        Integer durationSeconds
) {}
