package vn.edu.lms.course.dto.attachment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AttachmentUploadUrlRequest(
        @NotBlank(message = "Tên tệp đính kèm không được để trống")
        String fileName,

        @NotNull(message = "Dung lượng tệp là bắt buộc")
        @Positive(message = "Dung lượng tệp phải lớn hơn 0")
        Long fileSizeBytes,

        @NotBlank(message = "Loại MIME tệp không được để trống")
        String fileType
) {}
