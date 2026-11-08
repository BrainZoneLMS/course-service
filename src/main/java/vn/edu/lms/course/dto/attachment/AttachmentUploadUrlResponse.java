package vn.edu.lms.course.dto.attachment;

public record AttachmentUploadUrlResponse(
        String uploadUrl,
        String storageKey,
        int expiresInSeconds
) {}
