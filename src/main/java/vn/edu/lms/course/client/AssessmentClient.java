package vn.edu.lms.course.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;

import java.util.List;
import java.util.UUID;

/**
 * OpenFeign client kết nối tới assessment-service để lấy danh sách bài quiz theo chương mục.
 */
@FeignClient(
        name = "assessment-service",
        url = "${app.services.assessment-url:http://localhost:8085}",
        fallback = AssessmentClientFallback.class
)
public interface AssessmentClient {

    @GetMapping("/internal/quizzes/by-chapter/{chapterId}")
    List<PublicQuizSummaryResponse> getQuizzesByChapter(@PathVariable("chapterId") UUID chapterId);
}
