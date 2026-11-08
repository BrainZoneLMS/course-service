package vn.edu.lms.course.mapper;

import org.mapstruct.Mapper;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.dto.internal.CourseInternalResponse;
import vn.edu.lms.course.dto.internal.LessonInternalResponse;

/**
 * MapStruct Mapper chuyển đổi giữa Entities và DTOs.
 */
@Mapper(componentModel = "spring")
public interface CourseMapper {

    /**
     * Ánh xạ từ thực thể Course sang CourseInternalResponse DTO.
     */
    CourseInternalResponse toCourseInternalResponse(Course course);

    /**
     * Ánh xạ từ thực thể Lesson sang LessonInternalResponse DTO.
     */
    LessonInternalResponse toLessonInternalResponse(Lesson lesson);
}
