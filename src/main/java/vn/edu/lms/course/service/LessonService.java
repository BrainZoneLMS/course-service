package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.lesson.*;

import java.util.UUID;

public interface LessonService {

    /**
     * API-18: Tạo mới bài học (VIDEO hoặc READING).
     */
    LessonResponse createLesson(UUID chapterId, UUID instructorId, LessonCreateRequest request);

    /**
     * Lấy chi tiết bài học theo ID.
     */
    LessonResponse getLessonById(UUID lessonId, UUID instructorId);

    /**
     * API-19: Cập nhật thông tin bài học.
     */
    LessonResponse updateLesson(UUID lessonId, UUID instructorId, LessonUpdateRequest request);

    /**
     * API-20: Xóa bài học, giải phóng media MinIO và cuộn lại thời lượng.
     */
    void deleteLesson(UUID lessonId, UUID instructorId);

    /**
     * API-23 (Option A): Sắp xếp lại thứ tự bài học trong chương.
     */
    void reorderLessons(UUID chapterId, UUID instructorId, LessonReorderRequest request);

    /**
     * API-21: Yêu cầu cấp Pre-signed URL tải video lên MinIO.
     */
    VideoUploadUrlResponse generateVideoUploadUrl(UUID lessonId, UUID instructorId, VideoUploadUrlRequest request);

    /**
     * API-22: Xác nhận hoàn tất tải video lên MinIO và cuộn thời lượng.
     */
    LessonResponse confirmVideoUpload(UUID lessonId, UUID instructorId, VideoConfirmRequest request);

    /**
     * API-23 (Option B): Gán đường dẫn video YouTube cho bài học.
     */
    LessonResponse updateYoutubeVideo(UUID lessonId, UUID instructorId, VideoYoutubeRequest request);
}
