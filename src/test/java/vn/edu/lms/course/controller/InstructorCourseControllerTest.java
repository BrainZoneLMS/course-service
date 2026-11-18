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
import vn.edu.lms.course.domain.entity.CourseDraft;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.DraftStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.dto.instructor.CourseDraftSubmitReviewRequest;
import vn.edu.lms.course.dto.instructor.CourseDraftUpdateRequest;
import vn.edu.lms.course.dto.instructor.course.CourseCreateRequest;
import vn.edu.lms.course.dto.instructor.course.CourseUpdateRequest;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseDraftRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.repository.OutboxEventRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InstructorCourseControllerTest {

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

    @Autowired
    private CourseDraftRepository courseDraftRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private final UUID instructorId = UUID.fromString("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d");
    private final UUID otherInstructorId = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private Category testCategory;

    @BeforeEach
    void setUp() {
        testCategory = categoryRepository.save(Category.builder()
                .name("Backend Engineering")
                .slug("backend-engineering-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());
    }

    private Course createTestCourse(CourseStatus status) {
        return courseRepository.save(Course.builder()
                .instructorId(instructorId)
                .categoryId(testCategory.getCategoryId())
                .title("Lập trình Java 21 Cloud Native")
                .slug("lap-trinh-java-21-cloud-native-" + UUID.randomUUID())
                .shortDescription("Khóa học Java nâng cao")
                .description("Chi tiết kiến trúc vi dịch vụ")
                .price(BigDecimal.valueOf(199000))
                .isFree(false)
                .level(CourseLevel.INTERMEDIATE)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(status)
                .totalChapters(0)
                .totalLessons(0)
                .totalDurationSeconds(0)
                .enrolledCount(0)
                .version(0)
                .build());
    }

    // ==========================================================
    // API-10: POST /api/v1/instructor/courses
    // ==========================================================

    @Test
    @DisplayName("API-10: Giảng viên tạo khóa học nháp thành công (201 Created)")
    void createCourse_Success_Returns201Created() throws Exception {
        CourseCreateRequest request = new CourseCreateRequest(
                "Spring Boot 3 Microservices",
                testCategory.getCategoryId(),
                CourseLevel.INTERMEDIATE,
                LearningMode.SEQUENTIAL,
                "Mô tả ngắn",
                "Mô tả chi tiết",
                "https://cdn.example.com/thumb.png",
                null,
                BigDecimal.valueOf(250000),
                false,
                20,
                "vi",
                List.of("Microservices", "Docker"),
                List.of("Java 21"),
                List.of("IntelliJ"),
                List.of("Basic Java")
        );

        mockMvc.perform(post("/api/v1/instructor/courses")
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/instructor/courses/")))
                .andExpect(jsonPath("$.courseId").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Spring Boot 3 Microservices"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.isFree").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    @DisplayName("API-10: Lỗi 400 Bad Request khi tiêu đề khóa học rỗng")
    void createCourse_BlankTitle_Returns400() throws Exception {
        CourseCreateRequest request = new CourseCreateRequest(
                "",
                testCategory.getCategoryId(),
                CourseLevel.BEGINNER,
                LearningMode.FREE,
                null, null, null, null, BigDecimal.ZERO, true, null, null,
                null, null, null, null
        );

        mockMvc.perform(post("/api/v1/instructor/courses")
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
    }

    @Test
    @DisplayName("API-10: Lỗi 404 Not Found khi categoryId không tồn tại")
    void createCourse_CategoryNotFound_Returns404() throws Exception {
        UUID nonExistentCat = UUID.randomUUID();
        CourseCreateRequest request = new CourseCreateRequest(
                "Java Course",
                nonExistentCat,
                CourseLevel.BEGINNER,
                LearningMode.FREE,
                null, null, null, null, BigDecimal.ZERO, true, null, null,
                null, null, null, null
        );

        mockMvc.perform(post("/api/v1/instructor/courses")
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.CATEGORY_NOT_FOUND));
    }

    // ==========================================================
    // API-11: GET /api/v1/instructor/courses
    // ==========================================================

    @Test
    @DisplayName("API-11: Lấy danh sách khóa học của giảng viên có lọc theo status (200 OK)")
    void getCourses_FilteredByStatus_ReturnsMatchingList() throws Exception {
        createTestCourse(CourseStatus.DRAFT);
        createTestCourse(CourseStatus.DRAFT);
        createTestCourse(CourseStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/instructor/courses")
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"));
    }

    // ==========================================================
    // API-12: GET /api/v1/instructor/courses/{id}
    // ==========================================================

    @Test
    @DisplayName("API-12: Xem chi tiết khóa học thành công khi là chủ sở hữu (200 OK)")
    void getCourseDetail_AsOwner_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);

        mockMvc.perform(get("/api/v1/instructor/courses/{id}", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.title").value(course.getTitle()));
    }

    @Test
    @DisplayName("API-12: Từ chối 403 Forbidden khi giảng viên khác xem chi tiết")
    void getCourseDetail_NotOwner_Returns403() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);

        mockMvc.perform(get("/api/v1/instructor/courses/{id}", course.getCourseId())
                        .header("X-User-Id", otherInstructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.NOT_COURSE_OWNER));
    }

    // ==========================================================
    // API-13: PUT /api/v1/instructor/courses/{id}
    // ==========================================================

    @Test
    @DisplayName("API-13: Cập nhật siêu dữ liệu khóa học thành công (200 OK)")
    void updateCourse_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);

        CourseUpdateRequest updateReq = new CourseUpdateRequest(
                "Java 21 Enterprise Architecture",
                null,
                CourseLevel.ADVANCED,
                LearningMode.SEQUENTIAL,
                "Updated short description",
                "Updated detailed description",
                "https://cdn.example.com/new_thumb.png",
                null,
                BigDecimal.valueOf(399000),
                false,
                40,
                "vi",
                List.of("Microservices", "CQRS"),
                List.of("Java 21"),
                List.of("Docker"),
                List.of("Spring Basics")
        );

        mockMvc.perform(put("/api/v1/instructor/courses/{id}", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java 21 Enterprise Architecture"))
                .andExpect(jsonPath("$.level").value("ADVANCED"));
    }

    @Test
    @DisplayName("API-13: BR-COURSE-02 - Đóng băng sửa đổi khi PENDING_REVIEW (409 Conflict)")
    void updateCourse_WhenPendingReview_Returns409() throws Exception {
        Course course = createTestCourse(CourseStatus.PENDING_REVIEW);

        CourseUpdateRequest updateReq = new CourseUpdateRequest(
                "Trying to edit", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null
        );

        mockMvc.perform(put("/api/v1/instructor/courses/{id}", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW));
    }

    @Test
    @DisplayName("API-13: BR-COURSE-04 - Chặn sửa trực tiếp khóa học PUBLISHED, yêu cầu dùng Shadow Draft (409 Conflict)")
    void updateCourse_WhenPublished_Returns409() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);

        CourseUpdateRequest updateReq = new CourseUpdateRequest(
                "Direct edit attempt", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null
        );

        mockMvc.perform(put("/api/v1/instructor/courses/{id}", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_ALREADY_PUBLISHED_USE_DRAFT));
    }

    // ==========================================================
    // API-27: POST /api/v1/instructor/courses/{id}/submit-review
    // ==========================================================

    @Test
    @DisplayName("API-27: BR-COURSE-01 - Nộp duyệt thất bại khi thiếu chương mục (422 Unprocessable Entity)")
    void submitReview_ZeroChapters_Returns422() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/submit-review", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_MISSING_REQUIREMENTS));
    }

    @Test
    @DisplayName("API-27: BR-COURSE-01 - Nộp duyệt thất bại khi có chương mục nhưng 0 bài học (422 Unprocessable Entity)")
    void submitReview_ZeroLessons_Returns422() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);
        chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 1")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/submit-review", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_MISSING_REQUIREMENTS));
    }

    @Test
    @DisplayName("API-27: Nộp duyệt thành công khi thỏa mãn BR-COURSE-01 (>= 1 chapter, >= 1 lesson) và sinh OutboxEvent")
    void submitReview_ValidCourse_SuccessAndWritesOutbox() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);
        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 1")
                .sortOrder(1)
                .totalDurationSeconds(300)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài 1")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .isFreePreview(false)
                .videoDurationSeconds(0)
                .readingContent("Nội dung bài học")
                .build());

        course.setTotalChapters(1);
        course.setTotalLessons(1);
        courseRepository.save(course);

        long outboxCountBefore = outboxEventRepository.count();

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/submit-review", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()));

        // Kiểm tra OutboxEvent được ghi vào CSDL
        long outboxCountAfter = outboxEventRepository.count();
        assertThat(outboxCountAfter).isEqualTo(outboxCountBefore + 1);
    }

    // ==========================================================
    // API-28 to API-32: Shadow Draft Lifecycle (BR-COURSE-04)
    // ==========================================================

    @Test
    @DisplayName("API-28: Khởi tạo Shadow Draft thất bại khi khóa học chưa PUBLISHED (422 Unprocessable Entity)")
    void createShadowDraft_WhenNotPublished_Returns422() throws Exception {
        Course course = createTestCourse(CourseStatus.DRAFT);

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.BUSINESS_RULE_VIOLATION));
    }

    @Test
    @DisplayName("API-28: Khởi tạo Shadow Draft thành công từ khóa học PUBLISHED (201 Created)")
    void createShadowDraft_Success_Returns201Created() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 1 Live")
                .sortOrder(1)
                .totalDurationSeconds(600)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài 1 Live")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .isFreePreview(true)
                .videoDurationSeconds(600)
                .build());

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.draftId").isNotEmpty())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.status").value("DRAFT_IN_PROGRESS"))
                .andExpect(jsonPath("$.contentPayload.chapters", hasSize(1)));
    }

    @Test
    @DisplayName("API-28: Lỗi 409 Conflict khi đã có active shadow draft đang tồn tại")
    void createShadowDraft_AlreadyExists_Returns409() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload("{}")
                .build());

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.SHADOW_DRAFT_ALREADY_EXISTS));
    }

    @Test
    @DisplayName("API-29: Lấy nội dung Shadow Draft thành công (200 OK)")
    void getShadowDraft_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        CourseDraft draft = courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload("{\"title\":\"Draft Title\"}")
                .build());

        mockMvc.perform(get("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draftId").value(draft.getDraftId().toString()))
                .andExpect(jsonPath("$.status").value("DRAFT_IN_PROGRESS"))
                .andExpect(jsonPath("$.contentPayload.title").value("Draft Title"));
    }

    @Test
    @DisplayName("API-30: Cập nhật nội dung Shadow Draft thành công (200 OK)")
    void updateShadowDraft_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload("{\"title\":\"Old Draft\"}")
                .build());

        CourseDraftUpdateRequest updateReq = new CourseDraftUpdateRequest();
        updateReq.setChangeSummary("Bổ sung kiến thức Spring Security 6");
        updateReq.setContentPayload(objectMapper.readTree("{\"title\":\"Updated Draft Title\"}"));

        mockMvc.perform(put("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changeSummary").value("Bổ sung kiến thức Spring Security 6"))
                .andExpect(jsonPath("$.contentPayload.title").value("Updated Draft Title"));
    }

    @Test
    @DisplayName("API-30: Lỗi 409 Conflict khi cố sửa Shadow Draft đang ở trạng thái PENDING_UPDATE")
    void updateShadowDraft_WhenPendingUpdate_Returns409() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .contentPayload("{}")
                .build());

        CourseDraftUpdateRequest updateReq = new CourseDraftUpdateRequest();
        updateReq.setContentPayload(objectMapper.readTree("{\"title\":\"New\"}"));

        mockMvc.perform(put("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.SHADOW_DRAFT_LOCKED));
    }

    @Test
    @DisplayName("API-31: Hủy bỏ Shadow Draft thành công (204 No Content)")
    void discardShadowDraft_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload("{}")
                .build());

        mockMvc.perform(delete("/api/v1/instructor/courses/{id}/shadow-draft", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isNoContent());

        assertThat(courseDraftRepository.findByCourseIdAndStatusIn(course.getCourseId(), List.of(DraftStatus.DRAFT_IN_PROGRESS))).isEmpty();
    }

    @Test
    @DisplayName("API-32: Nộp Shadow Draft duyệt thành công khi thỏa mãn BR-COURSE-01 (200 OK)")
    void submitShadowDraftForReview_Success() throws Exception {
        Course course = createTestCourse(CourseStatus.PUBLISHED);
        String validDraftJson = """
                {
                  "title": "Live Java 21",
                  "chapters": [
                    {
                      "title": "Chapter 1",
                      "lessons": [
                        { "title": "Lesson 1" }
                      ]
                    }
                  ]
                }
                """;

        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload(validDraftJson)
                .build());

        CourseDraftSubmitReviewRequest submitReq = new CourseDraftSubmitReviewRequest();
        submitReq.setChangeSummary("Cập nhật đề cương hoàn thiện");

        mockMvc.perform(post("/api/v1/instructor/courses/{id}/shadow-draft/submit-review", course.getCourseId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_UPDATE"))
                .andExpect(jsonPath("$.changeSummary").value("Cập nhật đề cương hoàn thiện"));
    }
}
