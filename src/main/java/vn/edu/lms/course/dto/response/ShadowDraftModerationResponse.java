package vn.edu.lms.course.dto.response;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.DraftStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Builder
public record ShadowDraftModerationResponse(
        UUID draftId,
        UUID courseId,
        String courseTitle,
        UUID instructorId,
        DraftStatus status,
        String changeSummary,
        String rejectionReason,
        UUID reviewedBy,
        OffsetDateTime reviewedAt,
        OffsetDateTime submittedAt,
        OffsetDateTime expiresAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<UUID> addedLessonIds,
        List<UUID> removedLessonIds,
        Integer newTotalChapters,
        Integer newTotalLessons,
        Integer newTotalDurationSeconds,
        String message
) {}
