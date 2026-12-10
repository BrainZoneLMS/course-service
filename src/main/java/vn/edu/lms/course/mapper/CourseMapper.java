package vn.edu.lms.course.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import vn.edu.lms.course.domain.entity.Attachment;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.dto.attachment.AttachmentResponse;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;
import vn.edu.lms.course.dto.instructor.course.CourseSummaryResponse;
import vn.edu.lms.course.dto.internal.CourseInternalResponse;
import vn.edu.lms.course.dto.internal.LessonInternalResponse;
import vn.edu.lms.course.dto.lesson.LessonResponse;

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

    /**
     * Ánh xạ từ Course sang CourseSummaryResponse DTO cho Instructor Studio.
     */
    CourseSummaryResponse toCourseSummaryResponse(Course course);

    /**
     * Ánh xạ từ Lesson sang LessonResponse DTO cho Instructor Studio.
     */
    LessonResponse toLessonResponse(Lesson lesson);

    /**
     * Ánh xạ từ Chapter sang ChapterResponse DTO cho Instructor Studio.
     */
    @Mapping(target = "lessons", ignore = true)
    @Mapping(target = "quizzes", ignore = true)
    ChapterResponse toChapterResponse(Chapter chapter);

    /**
     * Ánh xạ từ Attachment sang AttachmentResponse DTO cho Instructor Studio.
     */
    @Mapping(target = "downloadUrl", ignore = true)
    AttachmentResponse toAttachmentResponse(Attachment attachment);
}
