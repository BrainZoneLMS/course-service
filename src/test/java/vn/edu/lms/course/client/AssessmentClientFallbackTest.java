package vn.edu.lms.course.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AssessmentClientFallbackTest {

    private final AssessmentClientFallback fallback = new AssessmentClientFallback();

    @Test
    @DisplayName("AssessmentClientFallback returns empty list when fallback is triggered (Fail-Open)")
    void getQuizzesByChapter_ReturnsEmptyList() {
        UUID chapterId = UUID.randomUUID();

        AssessmentChapterQuizzesResponse result = fallback.getQuizzesByChapter(chapterId);

        assertThat(result).isNotNull();
        assertThat(result.chapterId()).isEqualTo(chapterId);
        assertThat(result.quizzes()).isEmpty();
    }
}
