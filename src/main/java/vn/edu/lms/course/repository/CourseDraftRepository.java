package vn.edu.lms.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.CourseDraft;
import vn.edu.lms.course.domain.enums.DraftStatus;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý bản nháp song song (Shadow Draft - BR-COURSE-04).
 */
@Repository
public interface CourseDraftRepository extends JpaRepository<CourseDraft, UUID> {

    /**
     * Tìm bản nháp hoạt động (active draft) của một khóa học.
     * Tận dụng Unique Partial Index: uq_course_active_draft (course_id) WHERE
     * status IN ('DRAFT_IN_PROGRESS', 'PENDING_UPDATE', 'REJECTED')
     */
    Optional<CourseDraft> findByCourseIdAndStatusIn(UUID courseId, Collection<DraftStatus> statuses);

    /**
     * Tìm bản nháp theo courseId và trạng thái cụ thể.
     */
    Optional<CourseDraft> findByCourseIdAndStatus(UUID courseId, DraftStatus status);

    /**
     * Kiểm tra khóa học có đang tồn tại bản nháp active hay không để chống tạo
     * trùng.
     */
    boolean existsByCourseIdAndStatusIn(UUID courseId, Collection<DraftStatus> statuses);

    /**
     * Lấy danh sách bản nháp theo trạng thái có phân trang (phục vụ Admin kiểm
     * duyệt).
     */
    Page<CourseDraft> findByStatus(DraftStatus status, Pageable pageable);

    /**
     * Đếm số lượng bản nháp theo trạng thái (phục vụ thống kê Admin Dashboard).
     */
    long countByStatus(DraftStatus status);

    /**
     * Lấy tất cả bản nháp của một giảng viên sắp xếp theo thời gian tạo mới nhất.
     */
    List<CourseDraft> findByInstructorIdOrderByCreatedAtDesc(UUID instructorId);

    /**
     * Tìm bản nháp theo draftId và instructorId (xác thực quyền sở hữu).
     */

    Optional<CourseDraft> findByDraftIdAndInstructorId(UUID draftId, UUID instructorId);

    /**
     * Tìm các bản nháp bị REJECTED đã quá hạn lưu trữ để dọn dẹp định kỳ
     * (BR-COURSE-04).
     * Tận dụng Partial Index: idx_course_drafts_expired (expires_at) WHERE status =
     * 'REJECTED'
     */
    List<CourseDraft> findByStatusAndExpiresAtBefore(DraftStatus status, OffsetDateTime expiresAt);
}
