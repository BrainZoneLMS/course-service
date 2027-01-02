package vn.edu.lms.course.dto.course.publicbrowse;

import vn.edu.lms.course.domain.enums.LessonType;

import java.util.List;
import java.util.UUID;

public record PublicLessonContentResponse(
        UUID lessonId,
        UUID courseId,
        String title,
        LessonType lessonType,
        Boolean isFreePreview,
        Integer durationSeconds,
        Integer readingEstimatedMinutes,
        String readingContent,
        List<PublicAttachmentItem> attachments
) {
    public record PublicAttachmentItem(
            UUID id,
            String fileName,
            String fileType,
            Long fileSizeBytes,
            String downloadUrl
    ) {}
}
