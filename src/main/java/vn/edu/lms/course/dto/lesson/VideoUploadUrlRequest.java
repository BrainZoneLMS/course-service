package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record VideoUploadUrlRequest(
        @NotBlank(message = "Tên tệp video không được để trống")
        String fileName,

        @NotNull(message = "Dung lượng tệp là bắt buộc")
        @Positive(message = "Dung lượng tệp phải lớn hơn 0")
        Long fileSizeBytes
) {}
