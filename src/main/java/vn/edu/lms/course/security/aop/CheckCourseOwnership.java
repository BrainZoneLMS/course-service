package vn.edu.lms.course.security.aop;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation đánh dấu các phương thức Controller cần xác thực quyền sở hữu của Giảng viên.
 * Trích xuất X-User-Id từ HTTP Request Header và so khớp với instructor_id của Khóa học.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CheckCourseOwnership {

    /**
     * Loại tài nguyên cần kiểm tra sở hữu:
     * - COURSE: Tham số là ID của khóa học.
     * - CHAPTER: Tham số là ID của chương mục (truy vết chapter -> course).
     * - LESSON: Tham số là ID của bài học (truy vết lesson -> chapter -> course).
     * - ATTACHMENT: Tham số là ID của tài liệu đính kèm (truy vết attachment -> lesson -> chapter -> course).
     */
    ResourceType resourceType() default ResourceType.COURSE;

    /**
     * Tên của tham số chứa UUID trong chữ ký hàm Controller (mặc định là "id").
     */
    String idParamName() default "id";

    enum ResourceType {
        COURSE,
        CHAPTER,
        LESSON,
        ATTACHMENT
    }
}
