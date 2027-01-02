package vn.edu.lms.course.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicDetailResponse;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicSummaryResponse;
import vn.edu.lms.course.dto.course.publicbrowse.LessonPreviewVideoResponse;
import vn.edu.lms.course.dto.course.publicbrowse.PublicLessonContentResponse;
import vn.edu.lms.course.dto.course.publicbrowse.PublicPlatformStatsResponse;
import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;
import vn.edu.lms.course.service.CourseService;

import java.util.List;
import java.util.UUID;

/**
 * Controller công khai quản lý Khám phá, Tìm kiếm & Xem trước học liệu (API-07 .. API-09).
 * Không yêu cầu xác thực. Thực thi nghiêm ngặt BR-COURSE-03 và BR-STREAM-01.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
public class CoursePublicController {

    private final CourseService courseService;

    /**
     * API-07: Khám phá & Tìm kiếm khóa học công khai.
     * Hỗ trợ tìm kiếm từ khóa (q/keyword), lọc danh mục phân cấp, cấp độ, miễn phí/trả phí, phân trang và sắp xếp.
     */
    @GetMapping
    public ResponseEntity<Page<CoursePublicSummaryResponse>> exploreCourses(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "categoryId", required = false) UUID categoryId,
            @RequestParam(name = "level", required = false) CourseLevel level,
            @RequestParam(name = "isFree", required = false) Boolean isFree,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            jakarta.servlet.http.HttpServletRequest request
    ) {
        String searchKeyword = (q != null && !q.isBlank())
                ? q
                : ((keyword != null && !keyword.isBlank()) ? keyword : search);
        log.info("Public explore courses: keyword='{}', categoryId={}, level={}, isFree={}, page={}, size={}",
                searchKeyword, categoryId, level, isFree, pageable.getPageNumber(), pageable.getPageSize());

        if (request != null) {
            String pageParam = request.getParameter("page");
            if (pageParam != null) {
                try {
                    if (Integer.parseInt(pageParam.trim()) < 0) {
                        throw new IllegalArgumentException("Chỉ số trang không được nhỏ hơn 0.");
                    }
                } catch (NumberFormatException ignored) {}
            }

            String sizeParam = request.getParameter("size");
            if (sizeParam != null) {
                try {
                    if (Integer.parseInt(sizeParam.trim()) < 1) {
                        throw new IllegalArgumentException("Kích thước trang phải lớn hơn 0.");
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
            throw new IllegalArgumentException("Chỉ số trang và kích thước trang không hợp lệ.");
        }

        Page<CoursePublicSummaryResponse> response = courseService.searchPublicCourses(
                searchKeyword, categoryId, level, isFree, pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * Lấy danh sách từ khóa gợi ý tìm kiếm phổ biến từ các khóa học PUBLISHED.
     */
    @GetMapping("/suggested-keywords")
    public ResponseEntity<List<String>> getSuggestedKeywords(
            @RequestParam(name = "limit", defaultValue = "5") int limit
    ) {
        log.info("Public fetch suggested search keywords, limit={}", limit);
        return ResponseEntity.ok(courseService.getSuggestedKeywords(limit));
    }

    /**
     * Thống kê công khai thực tế cho Trang chủ (HomePage).
     */
    @GetMapping("/public-stats")
    public ResponseEntity<PublicPlatformStatsResponse> getPublicPlatformStats() {
        log.info("Public fetch platform stats for HomePage");
        return ResponseEntity.ok(courseService.getPublicPlatformStats());
    }

    /**
     * API-08: Lấy chi tiết khóa học công khai theo UUID hoặc SEO slug.
     * Cung cấp đề cương 2 cấp (Chương -> Bài học) và chống rò rỉ học liệu riêng tư.
     */
    @GetMapping("/{id}")
    public ResponseEntity<CoursePublicDetailResponse> getPublicCourseDetail(@PathVariable("id") String id) {
        log.info("Public fetch course detail for identifier: {}", id);
        CoursePublicDetailResponse response = courseService.getPublicCourseDetail(id);
        return ResponseEntity.ok(response);
    }

    /**
     * API-09: Lấy URL phát video học thử miễn phí (Free Preview) có thời hạn per BR-STREAM-01.
     */
    @GetMapping("/{id}/preview-lessons/{lessonId}")
    public ResponseEntity<LessonPreviewVideoResponse> getPreviewLessonVideo(
            @PathVariable("id") String id,
            @PathVariable("lessonId") UUID lessonId
    ) {
        log.info("Public fetch free preview stream for course: {}, lesson: {}", id, lessonId);
        LessonPreviewVideoResponse response = courseService.getPreviewLessonVideoUrl(id, lessonId);
        return ResponseEntity.ok(response);
    }

    /**
     * Lấy nội dung bài đọc (readingContent) và tài liệu đính kèm (attachments) của bài học.
     */
    @GetMapping("/{id}/lessons/{lessonId}/content")
    public ResponseEntity<PublicLessonContentResponse> getLessonContent(
            @PathVariable("id") String id,
            @PathVariable("lessonId") UUID lessonId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Roles", required = false) String userRolesHeader
    ) {
        UUID requesterId = null;
        if (userIdHeader != null && !userIdHeader.isBlank()) {
            try {
                requesterId = UUID.fromString(userIdHeader.trim());
            } catch (IllegalArgumentException ignored) {}
        }
        PublicLessonContentResponse response = courseService.getPublicLessonContent(
                id, lessonId, requesterId, userRolesHeader);
        return ResponseEntity.ok(response);
    }

    /**
     * Lấy danh sách bài kiểm tra Quiz thuộc một Chương mục (tổng hợp qua Assessment Service).
     */
    @GetMapping("/chapters/{chapterId}/quizzes")
    public ResponseEntity<List<PublicQuizSummaryResponse>> getChapterQuizzes(
            @PathVariable("chapterId") UUID chapterId
    ) {
        log.info("Fetching quizzes for chapterId: {}", chapterId);
        return ResponseEntity.ok(courseService.getChapterQuizzes(chapterId));
    }
}
