package vn.edu.lms.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.dto.instructor.chapter.ChapterCreateRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterReorderRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterUpdateRequest;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InstructorChapterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ChapterRepository chapterRepository;

    @Autowired
    private LessonRepository lessonRepository;

    private final UUID instructorId = UUID.fromString("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d");
    private final UUID otherInstructorId = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private Course testCourse;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("Architecture")
                .slug("arch-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());

        testCourse = courseRepository.save(Course.builder()
                .instructorId(instructorId)
                .categoryId(category.getCategoryId())
                .title("Distributed Systems with Java")
                .slug("dist-sys-" + UUID.randomUUID())
                .status(CourseStatus.DRAFT)
                .price(BigDecimal.ZERO)
                .isFree(true)
                .totalChapters(0)
                .totalLessons(0)
                .totalDurationSeconds(0)
                .version(0)
                .build());
    }

    // ==========================================================
    // API-14: POST /api/v1/instructor/courses/{id}/chapters
    // ==========================================================

    @Test
    @DisplayName("API-14: Tạo chương mục mới thành công với sortOrder tự tăng (201 Created)")
    void createChapter_Success_AutoSortOrder() throws Exception {
        ChapterCreateRequest req1 = new ChapterCreateRequest("Chương 1: Mở đầu", "Mô tả chương 1", null);
        ChapterCreateRequest req2 = new ChapterCreateRequest("Chương 2: Kiến trúc", "Mô tả chương 2", null);

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/chapters", testCourse.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/instructor/chapters/")))
                .andExpect(jsonPath("$.title").value("Chương 1: Mở đầu"))
                .andExpect(jsonPath("$.sortOrder").value(1));

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/chapters", testCourse.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sortOrder").value(2));

        Course updatedCourse = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTotalChapters()).isEqualTo(2);
    }

    @Test
    @DisplayName("API-14: Lỗi 409 Conflict khi cố tạo chương trong khóa học đang PENDING_REVIEW")
    void createChapter_WhenCoursePendingReview_Returns409() throws Exception {
        testCourse.setStatus(CourseStatus.PENDING_REVIEW);
        courseRepository.save(testCourse);

        ChapterCreateRequest request = new ChapterCreateRequest("Chương mới", null, null);

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/chapters", testCourse.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW));
    }

    @Test
    @DisplayName("API-14: Từ chối 403 Forbidden khi tạo chương mục trên khóa học của giảng viên khác")
    void createChapter_NotOwner_Returns403() throws Exception {
        ChapterCreateRequest request = new ChapterCreateRequest("Chương lậu", null, null);

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/chapters", testCourse.getCourseId())
                        .header("X-User-Id", otherInstructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.NOT_COURSE_OWNER));
    }

    // ==========================================================
    // API-15: PUT /api/v1/instructor/chapters/{id}
    // ==========================================================

    @Test
    @DisplayName("API-15: Cập nhật tiêu đề và mô tả chương mục thành công (200 OK)")
    void updateChapter_Success() throws Exception {
        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Tiêu đề cũ")
                .description("Mô tả cũ")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());

        ChapterUpdateRequest request = new ChapterUpdateRequest("Tiêu đề mới", "Mô tả mới");

        mockMvc.perform(put("/api/v1/instructor/chapters/{id}", chapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Tiêu đề mới"))
                .andExpect(jsonPath("$.description").value("Mô tả mới"));
    }

    @Test
    @DisplayName("API-15: Lỗi 403 Forbidden khi người khác cập nhật chương mục")
    void updateChapter_NotOwner_Returns403() throws Exception {
        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương gốc")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());

        ChapterUpdateRequest request = new ChapterUpdateRequest("Sửa trộm", null);

        mockMvc.perform(put("/api/v1/instructor/chapters/{id}", chapter.getChapterId())
                        .header("X-User-Id", otherInstructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.NOT_COURSE_OWNER));
    }

    // ==========================================================
    // API-16: DELETE /api/v1/instructor/chapters/{id}
    // ==========================================================

    @Test
    @DisplayName("API-16: Xóa chương mục cascade các bài học và cuộn lại thời lượng/số bài (204 No Content)")
    void deleteChapter_Cascade_Success() throws Exception {
        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương sẽ xóa")
                .sortOrder(1)
                .totalDurationSeconds(500)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài học trong chương")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .isFreePreview(false)
                .videoDurationSeconds(0)
                .build());

        testCourse.setTotalChapters(1);
        testCourse.setTotalLessons(1);
        testCourse.setTotalDurationSeconds(500);
        courseRepository.save(testCourse);

        mockMvc.perform(delete("/api/v1/instructor/chapters/{id}", chapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isNoContent());

        assertThat(chapterRepository.findById(chapter.getChapterId())).isEmpty();
        assertThat(lessonRepository.findByChapterIdOrderBySortOrderAsc(chapter.getChapterId())).isEmpty();

        Course rolledUp = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(rolledUp.getTotalChapters()).isEqualTo(0);
        assertThat(rolledUp.getTotalLessons()).isEqualTo(0);
        assertThat(rolledUp.getTotalDurationSeconds()).isEqualTo(0);
    }

    // ==========================================================
    // API-17: PUT /api/v1/instructor/courses/{id}/chapters/reorder
    // ==========================================================

    @Test
    @DisplayName("API-17: Sắp xếp lại thứ tự các chương mục trong khóa học thành công (200 OK)")
    void reorderChapters_Success() throws Exception {
        Chapter ch1 = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương A")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());

        Chapter ch2 = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương B")
                .sortOrder(2)
                .totalDurationSeconds(0)
                .build());

        ChapterReorderRequest request = new ChapterReorderRequest(List.of(ch2.getChapterId(), ch1.getChapterId()));

        mockMvc.perform(put("/api/v1/instructor/courses/{id}/chapters/reorder", testCourse.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        Chapter updatedCh1 = chapterRepository.findById(ch1.getChapterId()).orElseThrow();
        Chapter updatedCh2 = chapterRepository.findById(ch2.getChapterId()).orElseThrow();

        assertThat(updatedCh2.getSortOrder()).isEqualTo(1);
        assertThat(updatedCh1.getSortOrder()).isEqualTo(2);
    }
}
