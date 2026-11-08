package vn.edu.lms.course.dto.lesson;

public record VideoUploadUrlResponse(
        String uploadUrl,
        String storageKey,
        int expiresInSeconds
) {}
