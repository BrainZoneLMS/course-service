package vn.edu.lms.course.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse;

import java.util.UUID;

/**
 * OpenFeign client kết nối tới assessment-service để lấy danh sách bài quiz theo chương mục.
 */
@FeignClient(
        name = "assessment-service",
        url = "${app.services.assessment-url:http://localhost:8084}",
        fallback = AssessmentClientFallback.class
)
public interface AssessmentClient {

    @GetMapping("/internal/quizzes/by-chapter/{chapterId}")
    AssessmentChapterQuizzesResponse getQuizzesByChapter(@PathVariable("chapterId") UUID chapterId);
}
