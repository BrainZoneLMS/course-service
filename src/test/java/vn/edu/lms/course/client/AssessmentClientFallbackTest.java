package vn.edu.lms.course.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AssessmentClientFallbackTest {

    private final AssessmentClientFallback fallback = new AssessmentClientFallback();

    @Test
    @DisplayName("AssessmentClientFallback returns empty list when fallback is triggered (Fail-Open)")
    void getQuizzesByChapter_ReturnsEmptyList() {
        UUID chapterId = UUID.randomUUID();

        List<PublicQuizSummaryResponse> result = fallback.getQuizzesByChapter(chapterId);

        assertThat(result)
                .isNotNull()
                .isEmpty();
    }
}
