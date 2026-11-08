package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.instructor.CourseDraftResponse;
import vn.edu.lms.course.dto.instructor.CourseDraftSubmitReviewRequest;
import vn.edu.lms.course.dto.instructor.CourseDraftUpdateRequest;

import java.util.UUID;

public interface CourseDraftService {

    /**
     * API-28: Khởi tạo bản nháp song song từ khóa học PUBLISHED (BR-COURSE-04).
     */
    CourseDraftResponse createShadowDraft(UUID courseId, UUID instructorId);

    /**
     * API-29: Lấy nội dung bản nháp song song đang hoạt động.
     */
    CourseDraftResponse getShadowDraft(UUID courseId, UUID instructorId);

    /**
     * API-30: Cập nhật JSONB payload của bản nháp song song.
     */
    CourseDraftResponse updateShadowDraft(UUID courseId, UUID instructorId, CourseDraftUpdateRequest request);

    /**
     * API-31: Hủy bỏ bản nháp song song.
     */
    void discardShadowDraft(UUID courseId, UUID instructorId);

    /**
     * API-32: Nộp bản nháp song song để Admin kiểm duyệt.
     */
    CourseDraftResponse submitShadowDraftForReview(UUID courseId, UUID instructorId, CourseDraftSubmitReviewRequest request);
}
