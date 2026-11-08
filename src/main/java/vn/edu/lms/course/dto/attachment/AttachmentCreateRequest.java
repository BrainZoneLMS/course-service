package vn.edu.lms.course.dto.attachment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AttachmentCreateRequest(
        @NotBlank(message = "Tên tệp không được để trống")
        String fileName,

        @NotBlank(message = "Loại MIME tệp không được để trống")
        String fileType,

        @NotNull(message = "Dung lượng tệp là bắt buộc")
        @Positive(message = "Dung lượng tệp phải lớn hơn 0")
        Long fileSizeBytes,

        @NotBlank(message = "Đường dẫn lưu trữ storagePath không được để trống")
        String storagePath
) {}
