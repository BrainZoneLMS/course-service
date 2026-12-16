package vn.edu.lms.course.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.dto.request.CourseRejectRequest;
import vn.edu.lms.course.dto.request.CourseSuspendRequest;
import vn.edu.lms.course.dto.response.AdminCourseMetricsResponse;
import vn.edu.lms.course.dto.response.CourseDraftDiffResponse;
import vn.edu.lms.course.dto.response.CourseModerationResponse;
import vn.edu.lms.course.dto.response.ShadowDraftModerationResponse;
import vn.edu.lms.course.exception.AccessDeniedException;
import vn.edu.lms.course.service.CourseModerationService;

import java.util.UUID;

/**
 * Controller quản trị kiểm duyệt và xuất bản khóa học dành cho Quản trị viên (ROLE_ADMIN).
 * Cung cấp toàn bộ 9 API endpoints kiểm duyệt (API-33 đến API-41) và Shadow Draft Atomic Swap (BR-COURSE-04).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/courses")
@RequiredArgsConstructor
public class AdminModerationController {

    private final CourseModerationService moderationService;

    private static final UUID DEFAULT_ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /**
     * Lấy số liệu thống kê khóa học toàn sàn và top khóa học nổi bật cho Admin Dashboard.
     */
    @GetMapping("/metrics")
    public ResponseEntity<AdminCourseMetricsResponse> getAdminCourseMetrics(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole
    ) {
        validateAdminRole(roles, singleRole);
        return ResponseEntity.ok(moderationService.getAdminCourseMetrics());
    }

    /**
     * API-33: Lấy hàng đợi các khóa học đang chờ duyệt (PENDING_REVIEW).
     * Hỗ trợ cả 2 route /pending-review và alias /pending.
     */
    @GetMapping({"/pending-review", "/pending"})
    public ResponseEntity<Page<CourseModerationResponse>> getPendingReviewCourses(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            HttpServletRequest request
    ) {
        log.info("Admin get pending review courses: roles='{}', pageable={}", roles, pageable);
        validateAdminRole(roles, singleRole);
        validatePaginationParams(request, pageable);

        Page<CourseModerationResponse> response = moderationService.getPendingReviewCourses(pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * API-34: Phê duyệt khóa học mới (PENDING_REVIEW -> PUBLISHED).
     */
    @PostMapping("/{id}/approve")
    public ResponseEntity<CourseModerationResponse> approveCourse(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId
    ) {
        log.info("Admin approve course: id={}, adminId={}, roles='{}'", id, adminId, roles);
        validateAdminRole(roles, singleRole);

        CourseModerationResponse response = moderationService.approveCourse(id, resolveAdminId(adminId));
        return ResponseEntity.ok(response);
    }

    /**
     * API-35: Từ chối khóa học mới (PENDING_REVIEW -> DRAFT) kèm lý do bắt buộc.
     */
    @PostMapping("/{id}/reject")
    public ResponseEntity<CourseModerationResponse> rejectCourse(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId,
            @Valid @RequestBody CourseRejectRequest request
    ) {
        log.info("Admin reject course: id={}, adminId={}, reason='{}'", id, adminId, request.reason());
        validateAdminRole(roles, singleRole);

        CourseModerationResponse response = moderationService.rejectCourse(id, resolveAdminId(adminId), request.reason());
        return ResponseEntity.ok(response);
    }

    /**
     * API-36: Lấy danh sách bản nháp song song đang chờ duyệt cập nhật (PENDING_UPDATE).
     */
    @GetMapping("/pending-updates")
    public ResponseEntity<Page<ShadowDraftModerationResponse>> getPendingShadowDrafts(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @PageableDefault(size = 10, sort = "submittedAt", direction = Sort.Direction.DESC) Pageable pageable,
            HttpServletRequest request
    ) {
        log.info("Admin get pending shadow drafts: roles='{}', pageable={}", roles, pageable);
        validateAdminRole(roles, singleRole);
        validatePaginationParams(request, pageable);

        Page<ShadowDraftModerationResponse> response = moderationService.getPendingShadowDrafts(pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * API-37: Xem cấu trúc sai khác (Diff) giữa bản live và bản nháp song song (BR-COURSE-04).
     */
    @GetMapping("/{id}/shadow-draft/diff")
    public ResponseEntity<CourseDraftDiffResponse> getShadowDraftDiff(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole
    ) {
        log.info("Admin view shadow draft diff: courseId={}, roles='{}'", id, roles);
        validateAdminRole(roles, singleRole);

        CourseDraftDiffResponse response = moderationService.getShadowDraftDiff(id);
        return ResponseEntity.ok(response);
    }

    /**
     * API-38: Phê duyệt bản nháp song song và thực thi Atomic Swap cập nhật vào bản live (BR-COURSE-04).
     */
    @PostMapping("/{id}/shadow-draft/approve")
    public ResponseEntity<ShadowDraftModerationResponse> approveShadowDraft(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId
    ) {
        log.info("Admin approve shadow draft: courseId={}, adminId={}, roles='{}'", id, adminId, roles);
        validateAdminRole(roles, singleRole);

        ShadowDraftModerationResponse response = moderationService.approveShadowDraft(id, resolveAdminId(adminId));
        return ResponseEntity.ok(response);
    }

    /**
     * API-39: Từ chối bản nháp song song (chuyển sang REJECTED, giữ 30 ngày) kèm lý do.
     */
    @PostMapping("/{id}/shadow-draft/reject")
    public ResponseEntity<ShadowDraftModerationResponse> rejectShadowDraft(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId,
            @Valid @RequestBody CourseRejectRequest request
    ) {
        log.info("Admin reject shadow draft: courseId={}, adminId={}, reason='{}'", id, adminId, request.reason());
        validateAdminRole(roles, singleRole);

        ShadowDraftModerationResponse response = moderationService.rejectShadowDraft(id, resolveAdminId(adminId), request.reason());
        return ResponseEntity.ok(response);
    }

    /**
     * API-40: Tạm đình chỉ khóa học đang PUBLISHED sang SUSPENDED kèm lý do.
     */
    @PostMapping("/{id}/suspend")
    public ResponseEntity<CourseModerationResponse> suspendCourse(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId,
            @Valid @RequestBody CourseSuspendRequest request
    ) {
        log.info("Admin suspend course: id={}, adminId={}, reason='{}'", id, adminId, request.reason());
        validateAdminRole(roles, singleRole);

        CourseModerationResponse response = moderationService.suspendCourse(id, resolveAdminId(adminId), request.reason());
        return ResponseEntity.ok(response);
    }

    /**
     * API-41: Phục hồi khóa học đang SUSPENDED trở lại trạng thái PUBLISHED.
     */
    @PostMapping("/{id}/unsuspend")
    public ResponseEntity<CourseModerationResponse> unsuspendCourse(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestHeader(value = "X-User-Role", required = false) String singleRole,
            @RequestHeader(value = "X-User-Id", required = false) UUID adminId
    ) {
        log.info("Admin unsuspend course: id={}, adminId={}, roles='{}'", id, adminId, roles);
        validateAdminRole(roles, singleRole);

        CourseModerationResponse response = moderationService.unsuspendCourse(id, resolveAdminId(adminId));
        return ResponseEntity.ok(response);
    }

    private void validateAdminRole(String roles, String singleRole) {
        boolean hasAdminInRoles = roles != null && (roles.contains("ROLE_ADMIN") || roles.contains("ADMIN"));
        boolean hasAdminInSingle = singleRole != null && (singleRole.equalsIgnoreCase("ROLE_ADMIN") || singleRole.equalsIgnoreCase("ADMIN"));
        if (!hasAdminInRoles && !hasAdminInSingle) {
            log.warn("Access denied: Caller does not possess ROLE_ADMIN. roles='{}', singleRole='{}'", roles, singleRole);
            throw new AccessDeniedException("Yêu cầu quyền ROLE_ADMIN để thực hiện thao tác quản trị kiểm duyệt.");
        }
    }

    private void validatePaginationParams(HttpServletRequest request, Pageable pageable) {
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
        if (pageable != null && (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1)) {
            throw new IllegalArgumentException("Chỉ số trang và kích thước trang không hợp lệ.");
        }
    }

    private UUID resolveAdminId(UUID adminId) {
        return adminId != null ? adminId : DEFAULT_ADMIN_ID;
    }
}
