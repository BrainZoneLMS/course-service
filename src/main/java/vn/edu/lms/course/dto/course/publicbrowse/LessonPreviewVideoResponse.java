package vn.edu.lms.course.dto.course.publicbrowse;

import com.fasterxml.jackson.annotation.JsonIgnore;
import vn.edu.lms.course.domain.enums.VideoSourceType;

import java.util.UUID;

public record LessonPreviewVideoResponse(
        UUID lessonId,
        String videoUrl,
        VideoSourceType videoSourceType,
        Long expiresInSeconds,
        Integer durationSeconds
) {
    public LessonPreviewVideoResponse(UUID lessonId, String videoUrl, String videoSourceType, Long expiresInSeconds, Integer durationSeconds) {
        this(lessonId, videoUrl, videoSourceType != null ? VideoSourceType.valueOf(videoSourceType) : null, expiresInSeconds, durationSeconds);
    }

    @JsonIgnore
    public UUID id() {
        return lessonId;
    }
}
