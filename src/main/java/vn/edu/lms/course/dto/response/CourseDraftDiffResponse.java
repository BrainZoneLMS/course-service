package vn.edu.lms.course.dto.response;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.DraftStatus;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.dto.instructor.payload.CourseDraftSnapshotPayload;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Builder
public record CourseDraftDiffResponse(
        UUID courseId,
        UUID draftId,
        DraftStatus draftStatus,
        String changeSummary,
        OffsetDateTime submittedAt,
        DiffSummary diffSummary,
        List<MetadataChange> metadataChanges,
        List<LessonDiffItem> addedLessons,
        List<LessonDiffItem> removedLessons,
        List<LessonDiffItem> updatedLessons,
        CourseDraftSnapshotPayload liveSnapshot,
        CourseDraftSnapshotPayload draftSnapshot
) {
    @Builder
    public record DiffSummary(
            Boolean metadataChanged,
            Boolean titleChanged,
            Boolean priceChanged,
            Integer addedLessonsCount,
            Integer removedLessonsCount,
            Integer updatedLessonsCount,
            Integer totalLessonsDelta,
            Integer totalDurationSecondsDelta
    ) {}

    @Builder
    public record MetadataChange(
            String field,
            String oldValue,
            String newValue
    ) {}

    @Builder
    public record LessonDiffItem(
            UUID lessonId,
            String title,
            LessonType lessonType,
            String chapterTitle,
            Integer oldDurationSeconds,
            Integer newDurationSeconds,
            Integer durationSeconds,
            String changeType
    ) {}
}
