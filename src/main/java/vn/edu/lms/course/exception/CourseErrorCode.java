package vn.edu.lms.course.exception;

/**
 * Từ điển định danh mã lỗi chuẩn hóa RFC 7807 cho Course Service.
 */
public final class CourseErrorCode {

    private CourseErrorCode() {}

    // Not Found Errors (HTTP 404)
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    public static final String COURSE_NOT_FOUND = "COURSE_NOT_FOUND";
    public static final String CHAPTER_NOT_FOUND = "CHAPTER_NOT_FOUND";
    public static final String LESSON_NOT_FOUND = "LESSON_NOT_FOUND";
    public static final String CATEGORY_NOT_FOUND = "CATEGORY_NOT_FOUND";
    public static final String DRAFT_NOT_FOUND = "DRAFT_NOT_FOUND";
    public static final String ATTACHMENT_NOT_FOUND = "ATTACHMENT_NOT_FOUND";

    // Permission & Ownership Errors (HTTP 403)
    public static final String NOT_COURSE_OWNER = "NOT_COURSE_OWNER";
    public static final String ACCESS_DENIED = "ACCESS_DENIED";
    public static final String LESSON_NOT_FREE_PREVIEW = "LESSON_NOT_FREE_PREVIEW";
    public static final String LESSON_NOT_PREVIEWABLE = "LESSON_NOT_PREVIEWABLE";

    // Conflict & Concurrency Errors (HTTP 409)
    public static final String SHADOW_DRAFT_ALREADY_EXISTS = "SHADOW_DRAFT_ALREADY_EXISTS";
    public static final String SHADOW_DRAFT_LOCKED = "SHADOW_DRAFT_LOCKED";
    public static final String COURSE_LOCKED_PENDING_REVIEW = "COURSE_LOCKED_PENDING_REVIEW";
    public static final String COURSE_NOT_PENDING_REVIEW = "COURSE_NOT_PENDING_REVIEW";
    public static final String COURSE_NOT_PUBLISHED = "COURSE_NOT_PUBLISHED";
    public static final String COURSE_NOT_SUSPENDED = "COURSE_NOT_SUSPENDED";
    public static final String COURSE_ALREADY_PUBLISHED_USE_DRAFT = "COURSE_ALREADY_PUBLISHED_USE_DRAFT";
    public static final String OPTIMISTIC_LOCK_CONFLICT = "OPTIMISTIC_LOCK_CONFLICT";
    public static final String SLUG_ALREADY_EXISTS = "SLUG_ALREADY_EXISTS";
    public static final String CATEGORY_IN_USE = "CATEGORY_IN_USE";
    public static final String REJECTION_REASON_REQUIRED = "REJECTION_REASON_REQUIRED";
    public static final String SUSPENSION_REASON_REQUIRED = "SUSPENSION_REASON_REQUIRED";

    // Business Invariant Violations (HTTP 422 - BR-COURSE-01 -> BR-COURSE-04)
    public static final String BUSINESS_RULE_VIOLATION = "BUSINESS_RULE_VIOLATION";
    public static final String COURSE_MISSING_REQUIREMENTS = "COURSE_MISSING_REQUIREMENTS";
    public static final String COURSE_EDIT_FROZEN = "COURSE_EDIT_FROZEN";
    public static final String CATEGORY_MAX_DEPTH_EXCEEDED = "CATEGORY_MAX_DEPTH_EXCEEDED";
    public static final String CATEGORY_CIRCULAR_DEPENDENCY = "CATEGORY_CIRCULAR_DEPENDENCY";

    // Client Bad Request & File Format (HTTP 400)
    public static final String INVALID_FILE_TYPE = "INVALID_FILE_TYPE";
    public static final String INVALID_VIDEO_SOURCE = "INVALID_VIDEO_SOURCE";
    public static final String FILE_SIZE_EXCEEDED = "FILE_SIZE_EXCEEDED";
    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String INVALID_SORT_PROPERTY = "INVALID_SORT_PROPERTY";

    // Internal & Storage Errors (HTTP 500)
    public static final String STORAGE_ERROR = "STORAGE_ERROR";
    public static final String INTERNAL_SERVER_ERROR = "INTERNAL_SERVER_ERROR";
}
