package vn.edu.lms.course.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.lms.course.dto.internal.*;
import vn.edu.lms.course.service.CourseInternalService;

import java.util.UUID;

/**
 * Controller cung cấp các API nội bộ phục vụ giao tiếp liên vi dịch vụ qua OpenFeign (API-42 đến API-48).
 */
@Slf4j
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class CourseInternalController {

    private final CourseInternalService courseInternalService;

    /**
     * API-47: Lấy số liệu thống kê toàn sàn cho Admin Dashboard / BFF.
     * Đặt TRƯỚC /courses/{id} để tránh xung đột đường dẫn Spring MVC.
     */
    @GetMapping("/courses/metrics")
    public ResponseEntity<PlatformCourseMetricsResponse> getPlatformMetrics() {
        log.info("Internal request: GET /internal/courses/metrics");
        return ResponseEntity.ok(courseInternalService.getPlatformMetrics());
    }

    /**
     * API-42: Lấy cấu trúc đề cương phân cấp khóa học cho enrollment-service.
     */
    @GetMapping("/courses/{id}/structure")
    public ResponseEntity<CourseStructureResponse> getCourseStructure(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/courses/{}/structure", id);
        return ResponseEntity.ok(courseInternalService.getCourseStructure(id));
    }

    /**
     * API-43: Kiểm tra trạng thái xuất bản và ghi danh khóa học cho community-service.
     */
    @GetMapping("/courses/{id}/status")
    public ResponseEntity<CourseStatusResponse> getCourseStatus(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/courses/{}/status", id);
        return ResponseEntity.ok(courseInternalService.getCourseStatus(id));
    }

    /**
     * API-48: Lấy số liệu phân tích chuyên sâu của khóa học cho Instructor Analytics BFF.
     */
    @GetMapping("/courses/{id}/metrics")
    public ResponseEntity<CourseAnalyticsMetricsResponse> getCourseMetrics(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/courses/{}/metrics", id);
        return ResponseEntity.ok(courseInternalService.getCourseAnalyticsMetrics(id));
    }

    /**
     * API-45: Lấy siêu dữ liệu khóa học cơ bản phục vụ toàn hệ thống.
     */
    @GetMapping("/courses/{id}")
    public ResponseEntity<CourseInternalResponse> getCourseById(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/courses/{}", id);
        return ResponseEntity.ok(courseInternalService.getCourseMetadata(id));
    }

    /**
     * API-44: Sinh URL phát video bài học VOD cho enrollment-service (BR-STREAM-01).
     */
    @GetMapping("/lessons/{id}/video-url")
    public ResponseEntity<LessonVideoUrlResponse> getLessonVideoUrl(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/lessons/{}/video-url", id);
        return ResponseEntity.ok(courseInternalService.getLessonVideoUrl(id));
    }

    /**
     * API-46: Lấy siêu dữ liệu bài học cơ bản phục vụ toàn hệ thống.
     */
    @GetMapping("/lessons/{id}")
    public ResponseEntity<LessonInternalResponse> getLessonById(@PathVariable UUID id) {
        log.info("Internal request: GET /internal/lessons/{}", id);
        return ResponseEntity.ok(courseInternalService.getLessonMetadata(id));
    }
}
