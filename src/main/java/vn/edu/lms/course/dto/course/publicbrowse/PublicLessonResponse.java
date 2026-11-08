package vn.edu.lms.course.dto.course.publicbrowse;

import com.fasterxml.jackson.annotation.JsonIgnore;
import vn.edu.lms.course.domain.enums.LessonType;

import java.util.UUID;

public record PublicLessonResponse(
        UUID id,
        String title,
        LessonType lessonType,
        Integer sortOrder,
        Boolean isFreePreview,
        Integer durationSeconds
) {
    @JsonIgnore
    public UUID lessonId() {
        return id;
    }

    @JsonIgnore
    public UUID getLessonId() {
        return id;
    }
}
