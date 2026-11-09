package vn.edu.lms.course.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Fallback fail-open cho AssessmentClient khi assessment-service bị lỗi hoặc timeout.
 */
@Slf4j
@Component
public class AssessmentClientFallback implements AssessmentClient {

    @Override
    public List<PublicQuizSummaryResponse> getQuizzesByChapter(UUID chapterId) {
        log.warn("AssessmentClient fallback triggered for chapterId: {}. Returning empty list.", chapterId);
        return Collections.emptyList();
    }
}
