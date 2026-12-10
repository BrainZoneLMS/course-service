package vn.edu.lms.course.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse;

import java.util.Collections;
import java.util.UUID;

/**
 * Fallback fail-open cho AssessmentClient khi assessment-service bị lỗi hoặc timeout.
 */
@Slf4j
@Component
public class AssessmentClientFallback implements AssessmentClient {

    @Override
    public AssessmentChapterQuizzesResponse getQuizzesByChapter(UUID chapterId) {
        log.warn("AssessmentClient fallback triggered for chapterId: {}. Returning empty list.", chapterId);
        return new AssessmentChapterQuizzesResponse(chapterId, Collections.emptyList());
    }
}
