package vn.edu.lms.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CourseSuspendRequest(
        @NotBlank(message = "Lý do tạm đình chỉ không được để trống")
        @Size(max = 2000, message = "Lý do tạm đình chỉ không được vượt quá 2000 ký tự")
        String reason
) {}
