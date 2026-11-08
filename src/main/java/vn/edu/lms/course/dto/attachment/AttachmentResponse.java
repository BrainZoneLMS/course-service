package vn.edu.lms.course.dto.attachment;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AttachmentResponse(
        UUID attachmentId,
        UUID lessonId,
        String fileName,
        String fileType,
        Long fileSizeBytes,
        String storagePath,
        String downloadUrl,
        Integer sortOrder,
        OffsetDateTime createdAt
) {}
