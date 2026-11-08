package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.instructor.chapter.ChapterCreateRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterReorderRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;
import vn.edu.lms.course.dto.instructor.chapter.ChapterUpdateRequest;

import java.util.UUID;

public interface ChapterService {

    /**
     * API-14: Tạo chương mục mới trong khóa học.
     */
    ChapterResponse createChapter(UUID courseId, UUID instructorId, ChapterCreateRequest request);

    /**
     * API-15: Cập nhật tiêu đề và mô tả chương mục.
     */
    ChapterResponse updateChapter(UUID chapterId, UUID instructorId, ChapterUpdateRequest request);

    /**
     * API-16: Xóa chương mục và cascade các bài học, cuộn lại tổng số bài và thời lượng.
     */
    void deleteChapter(UUID chapterId, UUID instructorId, boolean confirmCascade);

    /**
     * API-17: Sắp xếp lại thứ tự các chương mục trong khóa học.
     */
    void reorderChapters(UUID courseId, UUID instructorId, ChapterReorderRequest request);
}
