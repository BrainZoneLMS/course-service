package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.internal.*;

import java.util.UUID;

/**
 * Service xử lý các truy vấn và cung cấp dữ liệu cho OpenFeign Subsystem (API-42 đến API-48).
 */
public interface CourseInternalService {

    /**
     * API-42: Lấy cấu trúc phân cấp đề cương khóa học cho enrollment-service.
     */
    CourseStructureResponse getCourseStructure(UUID courseId);

    /**
     * API-43: Kiểm tra trạng thái xuất bản và ghi danh cho community-service.
     */
    CourseStatusResponse getCourseStatus(UUID courseId);

    /**
     * API-44: Sinh URL phát video bài học VOD cho enrollment-service (BR-STREAM-01).
     */
    LessonVideoUrlResponse getLessonVideoUrl(UUID lessonId);

    /**
     * API-45: Lấy siêu dữ liệu khóa học cơ bản phục vụ toàn hệ thống.
     */
    CourseInternalResponse getCourseMetadata(UUID courseId);

    /**
     * API-46: Lấy siêu dữ liệu bài học cơ bản phục vụ toàn hệ thống.
     */
    LessonInternalResponse getLessonMetadata(UUID lessonId);

    /**
     * API-47: Lấy số liệu thống kê toàn sàn cho Admin Dashboard / BFF.
     */
    PlatformCourseMetricsResponse getPlatformMetrics();

    /**
     * API-48: Lấy số liệu phân tích chuyên sâu cho Instructor Analytics BFF.
     */
    CourseAnalyticsMetricsResponse getCourseAnalyticsMetrics(UUID courseId);
}
