package vn.edu.lms.course.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoStatus;
import vn.edu.lms.course.dto.internal.CourseInternalResponse;
import vn.edu.lms.course.dto.internal.LessonInternalResponse;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class CourseMapperTest {

    @Autowired
    private CourseMapper courseMapper;

    @Test
    @DisplayName("Ánh xạ chính xác từ Course Entity sang CourseInternalResponse DTO")
    void shouldMapCourseToCourseInternalResponse() {
        UUID courseId = UUID.randomUUID();
        UUID instructorId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();

        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .categoryId(categoryId)
                .title("Lập trình Microservices với Spring Boot 3")
                .slug("lap-trinh-microservices-voi-spring-boot-3")
                .price(BigDecimal.valueOf(499000))
                .isFree(false)
                .level(CourseLevel.INTERMEDIATE)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(5)
                .totalLessons(25)
                .totalDurationSeconds(7200)
                .ratingAvg(BigDecimal.valueOf(4.85))
                .enrolledCount(120)
                .build();

        CourseInternalResponse response = courseMapper.toCourseInternalResponse(course);

        assertThat(response).isNotNull();
        assertThat(response.getCourseId()).isEqualTo(courseId);
        assertThat(response.getInstructorId()).isEqualTo(instructorId);
        assertThat(response.getCategoryId()).isEqualTo(categoryId);
        assertThat(response.getTitle()).isEqualTo("Lập trình Microservices với Spring Boot 3");
        assertThat(response.getSlug()).isEqualTo("lap-trinh-microservices-voi-spring-boot-3");
        assertThat(response.getPrice()).isEqualByComparingTo(BigDecimal.valueOf(499000));
        assertThat(response.getIsFree()).isFalse();
        assertThat(response.getLevel()).isEqualTo(CourseLevel.INTERMEDIATE);
        assertThat(response.getLearningMode()).isEqualTo(LearningMode.SEQUENTIAL);
        assertThat(response.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(response.getTotalChapters()).isEqualTo(5);
        assertThat(response.getTotalLessons()).isEqualTo(25);
        assertThat(response.getTotalDurationSeconds()).isEqualTo(7200);
        assertThat(response.getRatingAvg()).isEqualByComparingTo(BigDecimal.valueOf(4.85));
        assertThat(response.getEnrolledCount()).isEqualTo(120);
    }

    @Test
    @DisplayName("Ánh xạ chính xác từ Lesson Entity sang LessonInternalResponse DTO")
    void shouldMapLessonToLessonInternalResponse() {
        UUID lessonId = UUID.randomUUID();
        UUID chapterId = UUID.randomUUID();

        Lesson lesson = Lesson.builder()
                .lessonId(lessonId)
                .chapterId(chapterId)
                .title("Bài 1: Giới thiệu Kiến trúc Microservices")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .isFreePreview(true)
                .videoDurationSeconds(450)
                .videoStatus(VideoStatus.READY)
                .build();

        LessonInternalResponse response = courseMapper.toLessonInternalResponse(lesson);

        assertThat(response).isNotNull();
        assertThat(response.getLessonId()).isEqualTo(lessonId);
        assertThat(response.getChapterId()).isEqualTo(chapterId);
        assertThat(response.getTitle()).isEqualTo("Bài 1: Giới thiệu Kiến trúc Microservices");
        assertThat(response.getLessonType()).isEqualTo(LessonType.VIDEO);
        assertThat(response.getSortOrder()).isEqualTo(1);
        assertThat(response.getIsFreePreview()).isTrue();
        assertThat(response.getVideoDurationSeconds()).isEqualTo(450);
        assertThat(response.getVideoStatus()).isEqualTo(VideoStatus.READY);
    }
}
