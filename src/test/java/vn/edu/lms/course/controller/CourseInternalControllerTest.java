package vn.edu.lms.course.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.domain.enums.VideoStatus;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseInternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Test
    @DisplayName("GET /internal/courses/{id} - Khi ID chưa có trong DB thì fallback trả về Mock DTO hợp lệ, HTTP 200 OK (không bị 404)")
    void getCourseById_WhenNotExists_ReturnsMockDtoWithHttp200() throws Exception {
        UUID randomCourseId = UUID.randomUUID();

        mockMvc.perform(get("/internal/courses/{id}", randomCourseId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(randomCourseId.toString()))
                .andExpect(jsonPath("$.title").value(startsWith("Mock Course ")))
                .andExpect(jsonPath("$.slug").value(startsWith("mock-course-")))
                .andExpect(jsonPath("$.status").value(CourseStatus.PUBLISHED.name()))
                .andExpect(jsonPath("$.learningMode").value(LearningMode.FREE.name()))
                .andExpect(jsonPath("$.isFree").value(true))
                .andExpect(jsonPath("$.totalChapters").value(1))
                .andExpect(jsonPath("$.totalLessons").value(1))
                .andExpect(jsonPath("$.totalDurationSeconds").value(600));
    }

    @Test
    @DisplayName("GET /internal/courses/{id} - Khi Course có trong DB thì trả về đúng thông tin Course từ CSDL, HTTP 200 OK")
    void getCourseById_WhenExistsInDb_ReturnsDatabaseDtoWithHttp200() throws Exception {
        UUID instructorId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();

        Course course = Course.builder()
                .instructorId(instructorId)
                .categoryId(categoryId)
                .title("Lập trình Microservices Spring Boot 4")
                .slug("lap-trinh-microservices-spring-boot-4-" + System.currentTimeMillis())
                .price(BigDecimal.valueOf(199000))
                .isFree(false)
                .level(CourseLevel.INTERMEDIATE)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(4)
                .totalLessons(24)
                .totalDurationSeconds(7200)
                .ratingAvg(BigDecimal.valueOf(4.85))
                .enrolledCount(120)
                .build();

        Course savedCourse = courseRepository.save(course);

        mockMvc.perform(get("/internal/courses/{id}", savedCourse.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(savedCourse.getCourseId().toString()))
                .andExpect(jsonPath("$.title").value("Lập trình Microservices Spring Boot 4"))
                .andExpect(jsonPath("$.instructorId").value(instructorId.toString()))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andExpect(jsonPath("$.price").value(199000.0))
                .andExpect(jsonPath("$.isFree").value(false))
                .andExpect(jsonPath("$.level").value(CourseLevel.INTERMEDIATE.name()))
                .andExpect(jsonPath("$.learningMode").value(LearningMode.SEQUENTIAL.name()))
                .andExpect(jsonPath("$.status").value(CourseStatus.PUBLISHED.name()))
                .andExpect(jsonPath("$.totalChapters").value(4))
                .andExpect(jsonPath("$.totalLessons").value(24))
                .andExpect(jsonPath("$.totalDurationSeconds").value(7200))
                .andExpect(jsonPath("$.ratingAvg").value(4.85))
                .andExpect(jsonPath("$.enrolledCount").value(120));
    }

    @Test
    @DisplayName("GET /internal/lessons/{id} - Khi ID chưa có trong DB thì fallback trả về Mock DTO hợp lệ, HTTP 200 OK (không bị 404)")
    void getLessonById_WhenNotExists_ReturnsMockDtoWithHttp200() throws Exception {
        UUID randomLessonId = UUID.randomUUID();

        mockMvc.perform(get("/internal/lessons/{id}", randomLessonId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(randomLessonId.toString()))
                .andExpect(jsonPath("$.title").value(startsWith("Mock Lesson ")))
                .andExpect(jsonPath("$.lessonType").value(LessonType.VIDEO.name()))
                .andExpect(jsonPath("$.videoStatus").value(VideoStatus.READY.name()))
                .andExpect(jsonPath("$.sortOrder").value(1))
                .andExpect(jsonPath("$.isFreePreview").value(false))
                .andExpect(jsonPath("$.videoDurationSeconds").value(300));
    }

    @Test
    @DisplayName("GET /internal/lessons/{id} - Khi Lesson có trong DB thì trả về đúng thông tin Lesson từ CSDL, HTTP 200 OK")
    void getLessonById_WhenExistsInDb_ReturnsDatabaseDtoWithHttp200() throws Exception {
        UUID chapterId = UUID.randomUUID();

        Lesson lesson = Lesson.builder()
                .chapterId(chapterId)
                .title("Bài 01: Kiến trúc Microservices và Phân chia Domain")
                .lessonType(LessonType.VIDEO)
                .sortOrder(2)
                .isFreePreview(true)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("courses/test/video01.mp4")
                .videoDurationSeconds(450)
                .videoStatus(VideoStatus.READY)
                .build();

        Lesson savedLesson = lessonRepository.save(lesson);

        mockMvc.perform(get("/internal/lessons/{id}", savedLesson.getLessonId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(savedLesson.getLessonId().toString()))
                .andExpect(jsonPath("$.chapterId").value(chapterId.toString()))
                .andExpect(jsonPath("$.title").value("Bài 01: Kiến trúc Microservices và Phân chia Domain"))
                .andExpect(jsonPath("$.lessonType").value(LessonType.VIDEO.name()))
                .andExpect(jsonPath("$.sortOrder").value(2))
                .andExpect(jsonPath("$.isFreePreview").value(true))
                .andExpect(jsonPath("$.videoDurationSeconds").value(450))
                .andExpect(jsonPath("$.videoStatus").value(VideoStatus.READY.name()));
    }
}
