package vn.edu.lms.course.exception;

import lombok.Getter;

import java.util.UUID;

/**
 * Ngoại lệ khi không tìm thấy tài nguyên trong hệ thống (HTTP 404).
 */
@Getter
public class ResourceNotFoundException extends RuntimeException {

    private final String errorCode;

    public ResourceNotFoundException(String message) {
        super(message);
        this.errorCode = CourseErrorCode.RESOURCE_NOT_FOUND;
    }

    public ResourceNotFoundException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public static ResourceNotFoundException course(UUID courseId) {
        return new ResourceNotFoundException(CourseErrorCode.COURSE_NOT_FOUND, "Không tìm thấy khóa học với ID: " + courseId);
    }

    public static ResourceNotFoundException course(String idOrSlug) {
        return new ResourceNotFoundException(CourseErrorCode.COURSE_NOT_FOUND, "Không tìm thấy khóa học với định danh: " + idOrSlug);
    }

    public static ResourceNotFoundException chapter(UUID chapterId) {
        return new ResourceNotFoundException(CourseErrorCode.CHAPTER_NOT_FOUND, "Không tìm thấy chương mục với ID: " + chapterId);
    }

    public static ResourceNotFoundException lesson(UUID lessonId) {
        return new ResourceNotFoundException(CourseErrorCode.LESSON_NOT_FOUND, "Không tìm thấy bài học với ID: " + lessonId);
    }

    public static ResourceNotFoundException category(UUID categoryId) {
        return new ResourceNotFoundException(CourseErrorCode.CATEGORY_NOT_FOUND, "Không tìm thấy danh mục với ID: " + categoryId);
    }

    public static ResourceNotFoundException draft(UUID draftId) {
        return new ResourceNotFoundException(CourseErrorCode.DRAFT_NOT_FOUND, "Không tìm thấy bản nháp với ID: " + draftId);
    }

    public static ResourceNotFoundException shadowDraft(UUID courseId) {
        return new ResourceNotFoundException(CourseErrorCode.DRAFT_NOT_FOUND, "Không tìm thấy bản nháp song song cho khóa học: " + courseId);
    }

    public static ResourceNotFoundException attachment(UUID attachmentId) {
        return new ResourceNotFoundException(CourseErrorCode.ATTACHMENT_NOT_FOUND, "Không tìm thấy tài liệu đính kèm với ID: " + attachmentId);
    }
}
