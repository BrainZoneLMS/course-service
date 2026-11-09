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
import vn.edu.lms.course.domain.entity.*;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.dto.instructor.payload.CourseDraftSnapshotPayload;
import vn.edu.lms.course.dto.request.CourseRejectRequest;
import vn.edu.lms.course.dto.request.CourseSuspendRequest;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminModerationControllerTest {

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

    private Category testCategory;
    private UUID instructorId;
    private UUID adminId;

    @BeforeEach
    void setUp() {
        instructorId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        testCategory = categoryRepository.save(Category.builder()
                .name("Kiến trúc phần mềm " + UUID.randomUUID())
                .slug("kien-truc-phan-mem-" + UUID.randomUUID())
                .sortOrder(1)
                .build());
    }

    private Course createCourse(String title, CourseStatus status) {
        Course course = Course.builder()
                .instructorId(instructorId)
                .categoryId(testCategory.getCategoryId())
                .title(title)
                .slug("slug-" + UUID.randomUUID())
                .shortDescription("Mô tả ngắn")
                .description("Mô tả chi tiết")
                .price(BigDecimal.valueOf(199000))
                .isFree(false)
                .level(CourseLevel.INTERMEDIATE)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(status)
                .totalChapters(1)
                .totalLessons(1)
                .totalDurationSeconds(600)
                .enrolledCount(0)
                .ratingAvg(BigDecimal.ZERO)
                .ratingCount(0)
                .version(0)
                .build();
        return courseRepository.save(course);
    }

    private Chapter createChapter(UUID courseId, String title, int sortOrder) {
        return chapterRepository.save(Chapter.builder()
                .courseId(courseId)
                .title(title)
                .description("Mô tả chương")
                .sortOrder(sortOrder)
                .totalDurationSeconds(600)
                .build());
    }

    private Lesson createLesson(UUID chapterId, String title, int sortOrder) {
        return lessonRepository.save(Lesson.builder()
                .chapterId(chapterId)
                .title(title)
                .lessonType(LessonType.VIDEO)
                .sortOrder(sortOrder)
                .isFreePreview(false)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("https://storage.lms.edu.vn/videos/test.mp4")
                .videoDurationSeconds(600)
                .videoStatus(VideoStatus.READY)
                .build());
    }

    // ==========================================
    // API-33: Get Pending Review Courses
    // ==========================================

    @Test
    @DisplayName("API-33: GET /pending-review thành công khi có ROLE_ADMIN")
    void getPendingReviewCourses_Success() throws Exception {
        createCourse("Khóa học chờ duyệt 1", CourseStatus.PENDING_REVIEW);
        createCourse("Khóa học DRAFT", CourseStatus.DRAFT);
        createCourse("Khóa học PUBLISHED", CourseStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/admin/courses/pending-review")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("PENDING_REVIEW"))));
    }

    @Test
    @DisplayName("API-33: GET /pending alias thành công")
    void getPendingCourses_AliasRoute_Success() throws Exception {
        createCourse("Khóa học chờ duyệt 2", CourseStatus.PENDING_REVIEW);

        mockMvc.perform(get("/api/v1/admin/courses/pending")
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())));
    }

    @Test
    @DisplayName("API-33: Bị từ chối 403 Forbidden nếu thiếu ROLE_ADMIN")
    void getPendingReviewCourses_MissingAdminRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/courses/pending-review")
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.ACCESS_DENIED));
    }

    @Test
    @DisplayName("API-33: Trả về 400 Bad Request nếu sort thuộc tính không hợp lệ")
    void getPendingReviewCourses_InvalidSortProperty_Returns400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/courses/pending-review?sort=hackerProperty,desc")
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
    }

    @Test
    @DisplayName("API-33: Trả về 400 Bad Request nếu page âm hoặc size <= 0")
    void getPendingReviewCourses_InvalidPagination_Returns400() throws Exception {
        mockMvc.perform(get("/api/v1/admin/courses/pending-review?page=-1&size=0")
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
    }

    // ==========================================
    // API-34: Approve Course
    // ==========================================

    @Test
    @DisplayName("API-34: Phê duyệt khóa học PENDING_REVIEW -> PUBLISHED thành công và phát sinh Outbox event")
    void approveCourse_Success() throws Exception {
        Course course = createCourse("Khóa học sẵn sàng duyệt", CourseStatus.PENDING_REVIEW);
        Chapter chapter = createChapter(course.getCourseId(), "Chương 1", 1);
        createLesson(chapter.getChapterId(), "Bài 1", 1);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/approve", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());

        Course updated = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(updated.getPublishedAt()).isNotNull();

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_APPROVED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-34: Phê duyệt khóa học không ở trạng thái PENDING_REVIEW trả về 409 Conflict")
    void approveCourse_NotPendingReview_Returns409() throws Exception {
        Course course = createCourse("Khóa học bản nháp", CourseStatus.DRAFT);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/approve", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_PENDING_REVIEW));
    }

    @Test
    @DisplayName("API-34: Phê duyệt khóa học không tồn tại trả về 404 Not Found")
    void approveCourse_NotFound_Returns404() throws Exception {
        mockMvc.perform(post("/api/v1/admin/courses/{id}/approve", UUID.randomUUID())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
    }

    @Test
    @DisplayName("API-34: Thiếu ROLE_ADMIN trả về 403 Forbidden")
    void approveCourse_MissingAdminRole_Returns403() throws Exception {
        Course course = createCourse("Khóa học", CourseStatus.PENDING_REVIEW);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/approve", course.getCourseId())
                        .header("X-User-Roles", "ROLE_STUDENT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.ACCESS_DENIED));
    }

    // ==========================================
    // API-35: Reject Course
    // ==========================================

    @Test
    @DisplayName("API-35: Từ chối khóa học PENDING_REVIEW -> DRAFT thành công và phát sinh Outbox event")
    void rejectCourse_Success() throws Exception {
        Course course = createCourse("Khóa học nộp duyệt", CourseStatus.PENDING_REVIEW);
        CourseRejectRequest request = new CourseRejectRequest("Nội dung video bài 1 chất lượng âm thanh bị rè.");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/reject", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.reason").value("Nội dung video bài 1 chất lượng âm thanh bị rè."));

        Course updated = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CourseStatus.DRAFT);

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_REJECTED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-35: Từ chối với lý do trống trả về 400 Bad Request")
    void rejectCourse_BlankReason_Returns400() throws Exception {
        Course course = createCourse("Khóa học nộp duyệt", CourseStatus.PENDING_REVIEW);
        CourseRejectRequest request = new CourseRejectRequest("   ");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/reject", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
    }

    @Test
    @DisplayName("API-35: Từ chối khóa học không ở trạng thái PENDING_REVIEW trả về 409 Conflict")
    void rejectCourse_NotPendingReview_Returns409() throws Exception {
        Course course = createCourse("Khóa học đã xuất bản", CourseStatus.PUBLISHED);
        CourseRejectRequest request = new CourseRejectRequest("Lý do");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/reject", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_PENDING_REVIEW));
    }

    // ==========================================
    // API-36: List Pending Shadow Drafts
    // ==========================================

    @Test
    @DisplayName("API-36: GET /pending-updates trả về danh sách bản nháp PENDING_UPDATE")
    void getPendingShadowDrafts_Success() throws Exception {
        Course course = createCourse("Khóa học có bản nháp", CourseStatus.PUBLISHED);

        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .changeSummary("Cập nhật bài học mới")
                .contentPayload("{}")
                .submittedAt(OffsetDateTime.now())
                .build());

        mockMvc.perform(get("/api/v1/admin/courses/pending-updates")
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", not(empty())))
                .andExpect(jsonPath("$.content[0].status").value("PENDING_UPDATE"))
                .andExpect(jsonPath("$.content[0].courseTitle").value("Khóa học có bản nháp"));
    }

    @Test
    @DisplayName("API-36: GET /pending-updates thiếu ROLE_ADMIN trả về 403 Forbidden")
    void getPendingShadowDrafts_MissingAdminRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/courses/pending-updates")
                        .header("X-User-Roles", "ROLE_STUDENT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.ACCESS_DENIED));
    }

    // ==========================================
    // API-37: Shadow Draft Diff
    // ==========================================

    @Test
    @DisplayName("API-37: GET /shadow-draft/diff so sánh bản live và bản nháp thành công")
    void getShadowDraftDiff_Success() throws Exception {
        Course course = createCourse("Khóa học Live", CourseStatus.PUBLISHED);
        Chapter ch1 = createChapter(course.getCourseId(), "Chương 1", 1);
        Lesson l1 = createLesson(ch1.getChapterId(), "Bài 1 Live", 1);

        CourseDraftSnapshotPayload draftPayload = CourseDraftSnapshotPayload.builder()
                .title("Khóa học Live - Nâng Cấp")
                .price(BigDecimal.valueOf(299000))
                .chapters(List.of(
                        CourseDraftSnapshotPayload.ChapterSnapshot.builder()
                                .chapterId(ch1.getChapterId())
                                .title("Chương 1 Đổi Tên")
                                .lessons(List.of(
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(l1.getLessonId())
                                                .title("Bài 1 Đã Sửa")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(900)
                                                .build(),
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(null)
                                                .title("Bài 2 Mới Thêm")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(600)
                                                .build()
                                ))
                                .build()
                ))
                .build();

        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .changeSummary("Sửa bài 1, thêm bài 2")
                .contentPayload(objectMapper.writeValueAsString(draftPayload))
                .submittedAt(OffsetDateTime.now())
                .build());

        mockMvc.perform(get("/api/v1/admin/courses/{id}/shadow-draft/diff", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.diffSummary.metadataChanged").value(true))
                .andExpect(jsonPath("$.diffSummary.titleChanged").value(true))
                .andExpect(jsonPath("$.diffSummary.addedLessonsCount").value(1))
                .andExpect(jsonPath("$.diffSummary.updatedLessonsCount").value(1))
                .andExpect(jsonPath("$.diffSummary.removedLessonsCount").value(0))
                .andExpect(jsonPath("$.addedLessons[0].title").value("Bài 2 Mới Thêm"))
                .andExpect(jsonPath("$.updatedLessons[0].title").value("Bài 1 Đã Sửa"));
    }

    @Test
    @DisplayName("API-37: Xem diff khóa học không có bản nháp trả về 404 Not Found")
    void getShadowDraftDiff_DraftNotFound_Returns404() throws Exception {
        Course course = createCourse("Khóa học không có nháp", CourseStatus.PUBLISHED);

        mockMvc.perform(get("/api/v1/admin/courses/{id}/shadow-draft/diff", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.DRAFT_NOT_FOUND));
    }

    // ==========================================
    // API-38: Approve Shadow Draft (Atomic Swap)
    // ==========================================

    @Test
    @DisplayName("API-38: Atomic Swap thành công, giữ nguyên lessonId bài cũ, thêm bài mới, xóa bài cũ")
    void approveShadowDraft_AtomicSwap_Success() throws Exception {
        Course course = createCourse("Khóa học Gốc", CourseStatus.PUBLISHED);
        Chapter ch1 = createChapter(course.getCourseId(), "Chương 1 Gốc", 1);
        Lesson l1 = createLesson(ch1.getChapterId(), "Bài 1 Gốc", 1);
        Lesson l2 = createLesson(ch1.getChapterId(), "Bài 2 Sẽ Bị Xóa", 2);

        CourseDraftSnapshotPayload draftPayload = CourseDraftSnapshotPayload.builder()
                .title("Khóa học Sau Hoán Đổi")
                .description("Mô tả mới sau hoán đổi")
                .chapters(List.of(
                        CourseDraftSnapshotPayload.ChapterSnapshot.builder()
                                .chapterId(ch1.getChapterId())
                                .title("Chương 1 Mới")
                                .lessons(List.of(
                                        // Bài 1 in-place update (giữ nguyên ID l1)
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(l1.getLessonId())
                                                .title("Bài 1 Sau Cập Nhật")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(750)
                                                .build(),
                                        // Bài 3 mới hoàn toàn (lessonId = null)
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(null)
                                                .title("Bài 3 Mới Được Thêm")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(450)
                                                .build()
                                ))
                                .build()
                ))
                .build();

        CourseDraft draft = courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .changeSummary("Cập nhật bài 1, xóa bài 2, thêm bài 3")
                .contentPayload(objectMapper.writeValueAsString(draftPayload))
                .submittedAt(OffsetDateTime.now())
                .build());

        mockMvc.perform(post("/api/v1/admin/courses/{id}/shadow-draft/approve", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.addedLessonIds", hasSize(1)))
                .andExpect(jsonPath("$.removedLessonIds", hasSize(1)))
                .andExpect(jsonPath("$.removedLessonIds[0]").value(l2.getLessonId().toString()))
                .andExpect(jsonPath("$.newTotalLessons").value(2));

        // Kiểm tra tính toàn vẹn CSDL
        Course updatedCourse = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTitle()).isEqualTo("Khóa học Sau Hoán Đổi");
        assertThat(updatedCourse.getTotalLessons()).isEqualTo(2);

        // Bài 1 vẫn giữ ID cũ nhưng title đã cập nhật
        Lesson preservedLesson = lessonRepository.findById(l1.getLessonId()).orElseThrow();
        assertThat(preservedLesson.getTitle()).isEqualTo("Bài 1 Sau Cập Nhật");
        assertThat(preservedLesson.getVideoDurationSeconds()).isEqualTo(750);

        // Bài 2 đã bị xóa
        assertThat(lessonRepository.findById(l2.getLessonId())).isEmpty();

        // Bản nháp chuyển sang APPROVED
        CourseDraft updatedDraft = courseDraftRepository.findById(draft.getDraftId()).orElseThrow();
        assertThat(updatedDraft.getStatus()).isEqualTo(DraftStatus.APPROVED);
        assertThat(updatedDraft.getReviewedBy()).isEqualTo(adminId);

        // Outbox event COURSE_UPDATED được sinh
        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_UPDATED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-38: Atomic swap trả về 409 nếu khóa học chưa PUBLISHED")
    void approveShadowDraft_CourseNotPublished_Returns409() throws Exception {
        Course course = createCourse("Khóa học nháp", CourseStatus.DRAFT);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/shadow-draft/approve", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_PUBLISHED));
    }

    // ==========================================
    // API-39: Reject Shadow Draft
    // ==========================================

    @Test
    @DisplayName("API-39: Từ chối bản nháp chuyển REJECTED và đặt hạn 30 ngày, live course giữ nguyên")
    void rejectShadowDraft_Success() throws Exception {
        Course course = createCourse("Khóa học Live Không Đổi", CourseStatus.PUBLISHED);

        CourseDraft draft = courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .changeSummary("Cập nhật video bài 2")
                .contentPayload("{}")
                .submittedAt(OffsetDateTime.now())
                .build());

        CourseRejectRequest request = new CourseRejectRequest("Chất lượng âm thanh bài 2 chưa đạt tiêu chuẩn");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/shadow-draft/reject", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Chất lượng âm thanh bài 2 chưa đạt tiêu chuẩn"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());

        CourseDraft updatedDraft = courseDraftRepository.findById(draft.getDraftId()).orElseThrow();
        assertThat(updatedDraft.getStatus()).isEqualTo(DraftStatus.REJECTED);
        assertThat(updatedDraft.getExpiresAt()).isNotNull();

        // Khóa học live vẫn là PUBLISHED
        Course liveCourse = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(liveCourse.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
    }

    // ==========================================
    // API-40: Suspend Course
    // ==========================================

    @Test
    @DisplayName("API-40: Tạm đình chỉ khóa học PUBLISHED -> SUSPENDED thành công")
    void suspendCourse_Success() throws Exception {
        Course course = createCourse("Khóa học đang bán", CourseStatus.PUBLISHED);
        CourseSuspendRequest request = new CourseSuspendRequest("Khóa học vi phạm bản quyền tài liệu đính kèm.");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/suspend", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.reason").value("Khóa học vi phạm bản quyền tài liệu đính kèm."));

        Course updated = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CourseStatus.SUSPENDED);

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_SUSPENDED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-40: Tạm đình chỉ khóa học chưa PUBLISHED trả về 409 Conflict")
    void suspendCourse_NotPublished_Returns409() throws Exception {
        Course course = createCourse("Khóa học chưa publish", CourseStatus.DRAFT);
        CourseSuspendRequest request = new CourseSuspendRequest("Lý do tạm dừng");

        mockMvc.perform(post("/api/v1/admin/courses/{id}/suspend", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_PUBLISHED));
    }

    // ==========================================
    // API-41: Unsuspend Course
    // ==========================================

    @Test
    @DisplayName("API-41: Phục hồi khóa học SUSPENDED -> PUBLISHED thành công")
    void unsuspendCourse_Success() throws Exception {
        Course course = createCourse("Khóa học bị tạm đình chỉ", CourseStatus.SUSPENDED);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/unsuspend", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .header("X-User-Id", adminId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        Course updated = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CourseStatus.PUBLISHED);

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_APPROVED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-41: Phục hồi khóa học không ở trạng thái SUSPENDED trả về 409 Conflict")
    void unsuspendCourse_NotSuspended_Returns409() throws Exception {
        Course course = createCourse("Khóa học đang live", CourseStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/admin/courses/{id}/unsuspend", course.getCourseId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_SUSPENDED));
    }
}
