package vn.edu.lms.course.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicDetailResponse;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicSummaryResponse;
import vn.edu.lms.course.dto.course.publicbrowse.LessonPreviewVideoResponse;
import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;
import vn.edu.lms.course.dto.instructor.course.*;

import java.util.List;
import java.util.UUID;

public interface CourseService {

    /**
     * API-10: Tạo mới khóa học ở trạng thái DRAFT.
     */
    CourseSummaryResponse createCourseDraft(UUID instructorId, CourseCreateRequest request);

    /**
     * API-11: Lấy danh sách khóa học của giảng viên có phân trang và lọc theo trạng thái.
     */
    Page<CourseSummaryResponse> getInstructorCourses(UUID instructorId, CourseStatus status, Pageable pageable);

    /**
     * API-12: Lấy chi tiết khóa học cho giảng viên biên tập.
     */
    CourseDetailResponse getInstructorCourseDetail(UUID courseId, UUID instructorId);

    /**
     * API-13: Cập nhật siêu dữ liệu khóa học (thực thi BR-COURSE-02 & BR-COURSE-04).
     */
    CourseSummaryResponse updateCourse(UUID courseId, UUID instructorId, CourseUpdateRequest request);

    /**
     * API-27: Nộp duyệt khóa học (thực thi BR-COURSE-01 & BR-COURSE-02, ghi Outbox Event).
     */
    CourseSubmitReviewResponse submitForReview(UUID courseId, UUID instructorId);

    /**
     * API-07: Khám phá & tìm kiếm khóa học công khai có phân trang, bộ lọc và sắp xếp.
     * Thực thi nghiêm ngặt BR-COURSE-03 (chỉ hiển thị khóa học PUBLISHED và chưa xóa mềm).
     */
    Page<CoursePublicSummaryResponse> searchPublicCourses(
            String keyword,
            UUID categoryId,
            CourseLevel level,
            Boolean isFree,
            Pageable pageable
    );

    default Page<CoursePublicSummaryResponse> searchCourses(
            String keyword,
            UUID categoryId,
            CourseLevel level,
            Boolean isFree,
            Pageable pageable
    ) {
        return searchPublicCourses(keyword, categoryId, level, isFree, pageable);
    }

    default Page<CoursePublicSummaryResponse> exploreCourses(
            String keyword,
            UUID categoryId,
            CourseLevel level,
            Boolean isFree,
            Pageable pageable
    ) {
        return searchPublicCourses(keyword, categoryId, level, isFree, pageable);
    }

    /**
     * API-08: Lấy chi tiết khóa học công khai theo UUID hoặc SEO slug.
     * Thực thi BR-COURSE-03 và chống rò rỉ URL video/nội dung trả phí.
     */
    CoursePublicDetailResponse getPublicCourseDetail(String idOrSlug);

    /**
     * API-09: Lấy link xem video học thử miễn phí (Free Preview) có thời hạn per BR-STREAM-01.
     */
    LessonPreviewVideoResponse getPreviewLessonVideoUrl(String courseIdOrSlug, UUID lessonId);

    default LessonPreviewVideoResponse getPreviewLessonVideo(String courseIdOrSlug, UUID lessonId) {
        return getPreviewLessonVideoUrl(courseIdOrSlug, lessonId);
    }

    default LessonPreviewVideoResponse getFreePreviewLessonVideoUrl(UUID courseId, UUID lessonId) {
        return getPreviewLessonVideoUrl(courseId.toString(), lessonId);
    }

    /**
     * Lấy danh sách tóm tắt Quiz theo Chapter ID (tổng hợp qua AssessmentClient).
     */
    List<PublicQuizSummaryResponse> getChapterQuizzes(UUID chapterId);

    /**
     * Lấy danh sách từ khóa gợi ý tìm kiếm phổ biến từ các khóa học đã xuất bản (PUBLISHED).
     */
    List<String> getSuggestedKeywords(int limit);

    /**
     * Lấy nội dung bài đọc (readingContent) và danh sách tài liệu đính kèm (attachments) có kiểm soát quyền.
     */
    vn.edu.lms.course.dto.course.publicbrowse.PublicLessonContentResponse getPublicLessonContent(
            String courseIdOrSlug,
            UUID lessonId,
            UUID requesterUserId,
            String requesterRoles
    );

    /**
     * Thống kê công khai thực tế từ CSDL cho Trang chủ (HomePage).
     */
    vn.edu.lms.course.dto.course.publicbrowse.PublicPlatformStatsResponse getPublicPlatformStats();
}
