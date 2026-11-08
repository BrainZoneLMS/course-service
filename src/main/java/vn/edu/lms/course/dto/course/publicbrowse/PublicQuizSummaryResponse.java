package vn.edu.lms.course.dto.course.publicbrowse;

import java.util.UUID;

public record PublicQuizSummaryResponse(
        UUID id,
        String title,
        Integer totalQuestions,
        Integer durationMinutes
) {}
