package vn.edu.lms.course.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.dto.instructor.course.*;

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
}
