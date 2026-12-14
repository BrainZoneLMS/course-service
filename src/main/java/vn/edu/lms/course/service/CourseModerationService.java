package vn.edu.lms.course.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.lms.course.dto.response.AdminCourseMetricsResponse;
import vn.edu.lms.course.dto.response.CourseDraftDiffResponse;
import vn.edu.lms.course.dto.response.CourseModerationResponse;
import vn.edu.lms.course.dto.response.ShadowDraftModerationResponse;

import java.util.UUID;

/**
 * Service quản trị kiểm duyệt khóa học và bản nháp song song dành cho Quản trị viên (ROLE_ADMIN).
 * Bao gồm các nghiệp vụ API-33 đến API-41 và Atomic Swap (BR-COURSE-04).
 */
public interface CourseModerationService {

    /**
     * API-33: Lấy danh sách hàng đợi các khóa học đang chờ duyệt (PENDING_REVIEW).
     */
    Page<CourseModerationResponse> getPendingReviewCourses(Pageable pageable);

    /**
     * API-34: Phê duyệt khóa học mới từ PENDING_REVIEW sang PUBLISHED và phát sinh Outbox event.
     */
    CourseModerationResponse approveCourse(UUID courseId, UUID adminId);

    /**
     * API-35: Từ chối khóa học mới từ PENDING_REVIEW về DRAFT kèm lý do từ chối.
     */
    CourseModerationResponse rejectCourse(UUID courseId, UUID adminId, String reason);

    /**
     * API-36: Lấy danh sách bản nháp song song đang chờ duyệt cập nhật (PENDING_UPDATE).
     */
    Page<ShadowDraftModerationResponse> getPendingShadowDrafts(Pageable pageable);

    /**
     * API-37: Xem cấu trúc sai khác (Diff) giữa bản live và bản nháp song song (BR-COURSE-04).
     */
    CourseDraftDiffResponse getShadowDraftDiff(UUID courseId);

    /**
     * API-38: Phê duyệt bản nháp song song và thực thi Atomic Swap cập nhật vào bản live (BR-COURSE-04).
     */
    ShadowDraftModerationResponse approveShadowDraft(UUID courseId, UUID adminId);

    /**
     * API-39: Từ chối bản nháp song song (chuyển sang REJECTED, giữ 30 ngày) kèm lý do.
     */
    ShadowDraftModerationResponse rejectShadowDraft(UUID courseId, UUID adminId, String reason);

    /**
     * API-40: Tạm đình chỉ khóa học đang PUBLISHED sang SUSPENDED kèm lý do.
     */
    CourseModerationResponse suspendCourse(UUID courseId, UUID adminId, String reason);

    /**
     * API-41: Phục hồi khóa học đang SUSPENDED trở lại trạng thái PUBLISHED.
     */
    CourseModerationResponse unsuspendCourse(UUID courseId, UUID adminId);

    /**
     * Lấy số liệu tổng hợp khóa học và danh sách khóa học hiệu suất cao cho Admin Dashboard.
     */
    AdminCourseMetricsResponse getAdminCourseMetrics();
}
