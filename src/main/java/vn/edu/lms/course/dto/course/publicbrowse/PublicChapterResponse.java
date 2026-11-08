package vn.edu.lms.course.dto.course.publicbrowse;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;
import java.util.UUID;

public record PublicChapterResponse(
        UUID id,
        String title,
        String description,
        Integer sortOrder,
        Integer totalDurationSeconds,
        List<PublicLessonResponse> lessons,
        List<PublicQuizSummaryResponse> quizzes
) {
    @JsonIgnore
    public UUID chapterId() {
        return id;
    }

    @JsonIgnore
    public UUID getChapterId() {
        return id;
    }
}
