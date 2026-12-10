package vn.edu.lms.course.dto.internal;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * DTO hứng payload thực tế từ assessment-service (/internal/quizzes/by-chapter/{chapterId}).
 */
public record AssessmentChapterQuizzesResponse(
        UUID chapterId,
        List<AssessmentQuizSummaryItem> quizzes
) {
    public record AssessmentQuizSummaryItem(
            UUID quizId,
            String title,
            String status,
            Integer durationMinutes,
            BigDecimal passingScorePercent,
            Integer totalQuestions,
            BigDecimal maxScore
    ) {}
}
