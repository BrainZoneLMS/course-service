package vn.edu.lms.course.dto.course.publicbrowse;

import java.util.UUID;

public record PublicQuizSummaryResponse(
        UUID id,
        String title,
        String status,
        Integer totalQuestions,
        Integer durationMinutes
) {
    public PublicQuizSummaryResponse(UUID id, String title, Integer totalQuestions, Integer durationMinutes) {
        this(id, title, null, totalQuestions, durationMinutes);
    }
}
