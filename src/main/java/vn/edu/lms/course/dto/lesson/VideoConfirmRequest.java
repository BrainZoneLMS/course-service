package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record VideoConfirmRequest(
        @NotBlank(message = "storageKey không được để trống")
        String storageKey,

        @NotNull(message = "Thời lượng video là bắt buộc")
        @PositiveOrZero(message = "Thời lượng video không được âm")
        Integer durationSeconds
) {}
