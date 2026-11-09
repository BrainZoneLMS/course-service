package vn.edu.lms.course.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.*;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.dto.instructor.payload.CourseDraftSnapshotPayload;
import vn.edu.lms.course.dto.response.CourseDraftDiffResponse;
import vn.edu.lms.course.dto.response.CourseModerationResponse;
import vn.edu.lms.course.dto.response.ShadowDraftModerationResponse;
import vn.edu.lms.course.exception.BusinessRuleViolationException;
import vn.edu.lms.course.exception.ConflictException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CourseModerationServiceTest {

    @Autowired
    private CourseModerationService moderationService;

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

    @Autowired
    private ObjectMapper objectMapper;

    private Category category;
    private UUID instructorId;
    private UUID adminId;

    @BeforeEach
    void setUp() {
        instructorId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        category = categoryRepository.save(Category.builder()
                .name("Kiến trúc phần mềm " + UUID.randomUUID())
                .slug("kien-truc-" + UUID.randomUUID())
                .sortOrder(1)
                .build());
    }

    private Course createCourse(String title, CourseStatus status) {
        return courseRepository.save(Course.builder()
                .instructorId(instructorId)
                .categoryId(category.getCategoryId())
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
                .build());
    }

    private Chapter createChapter(UUID courseId, String title) {
        return chapterRepository.save(Chapter.builder()
                .courseId(courseId)
                .title(title)
                .description("Mô tả")
                .sortOrder(1)
                .totalDurationSeconds(600)
                .build());
    }

    private Lesson createLesson(UUID chapterId, String title) {
        return lessonRepository.save(Lesson.builder()
                .chapterId(chapterId)
                .title(title)
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .isFreePreview(false)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("https://storage.lms.edu.vn/videos/test.mp4")
                .videoDurationSeconds(600)
                .videoStatus(VideoStatus.READY)
                .build());
    }

    @Test
    @DisplayName("API-33: Lấy danh sách khóa học PENDING_REVIEW phân trang chính xác")
    void getPendingReviewCourses_ReturnsOnlyPendingReviewCourses() {
        createCourse("Khóa học 1", CourseStatus.PENDING_REVIEW);
        createCourse("Khóa học 2", CourseStatus.PENDING_REVIEW);
        createCourse("Khóa học 3", CourseStatus.PUBLISHED);

        Page<CourseModerationResponse> page = moderationService.getPendingReviewCourses(PageRequest.of(0, 10));

        assertThat(page.getContent()).isNotEmpty();
        assertThat(page.getContent()).allMatch(c -> c.status() == CourseStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("API-34: Phê duyệt khóa học thành công chuyển PUBLISHED và lưu Outbox event")
    void approveCourse_Success() {
        Course course = createCourse("Khóa học sẵn sàng", CourseStatus.PENDING_REVIEW);
        Chapter chapter = createChapter(course.getCourseId(), "Chương 1");
        createLesson(chapter.getChapterId(), "Bài 1");

        CourseModerationResponse response = moderationService.approveCourse(course.getCourseId(), adminId);

        assertThat(response.status()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(response.publishedAt()).isNotNull();

        Course inDb = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(inDb.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(inDb.getPublishedAt()).isNotNull();

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_APPROVED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-34: Phê duyệt thất bại nếu khóa học không ở trạng thái PENDING_REVIEW")
    void approveCourse_ThrowsConflict_WhenNotPending() {
        Course course = createCourse("Khóa học DRAFT", CourseStatus.DRAFT);

        assertThatThrownBy(() -> moderationService.approveCourse(course.getCourseId(), adminId))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("API-34: Phê duyệt thất bại nếu vi phạm BR-COURSE-01 (thiếu chapter hoặc lesson)")
    void approveCourse_ThrowsBusinessRuleViolation_WhenMissingCurriculum() {
        Course course = createCourse("Khóa học rỗng", CourseStatus.PENDING_REVIEW);
        course.setTotalChapters(0);
        course.setTotalLessons(0);
        courseRepository.save(course);

        assertThatThrownBy(() -> moderationService.approveCourse(course.getCourseId(), adminId))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    @DisplayName("API-35: Từ chối khóa học chuyển về DRAFT kèm lý do và emit outbox")
    void rejectCourse_Success() {
        Course course = createCourse("Khóa học nộp duyệt", CourseStatus.PENDING_REVIEW);

        CourseModerationResponse response = moderationService.rejectCourse(course.getCourseId(), adminId, "Âm thanh video bị rè");

        assertThat(response.status()).isEqualTo(CourseStatus.DRAFT);
        assertThat(response.reason()).isEqualTo("Âm thanh video bị rè");

        Course inDb = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(inDb.getStatus()).isEqualTo(CourseStatus.DRAFT);

        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_REJECTED") &&
                e.getAggregateId().equals(course.getCourseId()));
    }

    @Test
    @DisplayName("API-35: Từ chối thất bại nếu lý do bị trống")
    void rejectCourse_ThrowsIllegalArgument_WhenReasonBlank() {
        Course course = createCourse("Khóa học", CourseStatus.PENDING_REVIEW);

        assertThatThrownBy(() -> moderationService.rejectCourse(course.getCourseId(), adminId, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("API-37: Xem diff giữa live và draft tính đúng thay đổi metadata và delta bài học")
    void getShadowDraftDiff_CalculatesDiffAccurately() throws Exception {
        Course course = createCourse("Khóa học Live Gốc", CourseStatus.PUBLISHED);
        Chapter ch = createChapter(course.getCourseId(), "Chương 1");
        Lesson l1 = createLesson(ch.getChapterId(), "Bài 1 Gốc");

        CourseDraftSnapshotPayload draftPayload = CourseDraftSnapshotPayload.builder()
                .title("Khóa học Live Mới")
                .price(BigDecimal.valueOf(250000))
                .chapters(List.of(
                        CourseDraftSnapshotPayload.ChapterSnapshot.builder()
                                .chapterId(ch.getChapterId())
                                .title("Chương 1")
                                .lessons(List.of(
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(l1.getLessonId())
                                                .title("Bài 1 Đã Đổi Tên")
                                                .videoDurationSeconds(800)
                                                .lessonType(LessonType.VIDEO)
                                                .build(),
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(null)
                                                .title("Bài 2 Thêm Mới")
                                                .videoDurationSeconds(500)
                                                .lessonType(LessonType.VIDEO)
                                                .build()
                                ))
                                .build()
                ))
                .build();

        courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .contentPayload(objectMapper.writeValueAsString(draftPayload))
                .submittedAt(OffsetDateTime.now())
                .build());

        CourseDraftDiffResponse diff = moderationService.getShadowDraftDiff(course.getCourseId());

        assertThat(diff.diffSummary().metadataChanged()).isTrue();
        assertThat(diff.diffSummary().titleChanged()).isTrue();
        assertThat(diff.diffSummary().addedLessonsCount()).isEqualTo(1);
        assertThat(diff.diffSummary().updatedLessonsCount()).isEqualTo(1);
        assertThat(diff.diffSummary().removedLessonsCount()).isEqualTo(0);
        assertThat(diff.diffSummary().totalLessonsDelta()).isEqualTo(1);
    }

    @Test
    @DisplayName("API-38: Atomic Swap thực thi thành công, bảo toàn lessonId bài cũ, sinh lessonId bài mới, emit COURSE_UPDATED")
    void approveShadowDraft_AtomicSwap_ExecutesCorrectly() throws Exception {
        Course course = createCourse("Khóa học Ban Đầu", CourseStatus.PUBLISHED);
        Chapter ch = createChapter(course.getCourseId(), "Chương Ban Đầu");
        Lesson l1 = createLesson(ch.getChapterId(), "Bài 1");
        Lesson l2 = createLesson(ch.getChapterId(), "Bài 2 Sẽ Bị Xóa");

        CourseDraftSnapshotPayload draftPayload = CourseDraftSnapshotPayload.builder()
                .title("Khóa học Sau Hoán Đổi")
                .description("Mô tả mới")
                .chapters(List.of(
                        CourseDraftSnapshotPayload.ChapterSnapshot.builder()
                                .chapterId(ch.getChapterId())
                                .title("Chương Cập Nhật")
                                .lessons(List.of(
                                        // In-place update preserving l1 ID
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(l1.getLessonId())
                                                .title("Bài 1 Mới")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(700)
                                                .build(),
                                        // New lesson to insert
                                        CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                                .lessonId(null)
                                                .title("Bài 3 Thêm Mới")
                                                .lessonType(LessonType.VIDEO)
                                                .videoDurationSeconds(500)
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

        ShadowDraftModerationResponse response = moderationService.approveShadowDraft(course.getCourseId(), adminId);

        assertThat(response.status()).isEqualTo(DraftStatus.APPROVED);
        assertThat(response.addedLessonIds()).hasSize(1);
        assertThat(response.removedLessonIds()).containsExactly(l2.getLessonId());

        // Kiểm tra Lesson l1 giữ nguyên ID
        Lesson updatedL1 = lessonRepository.findById(l1.getLessonId()).orElseThrow();
        assertThat(updatedL1.getTitle()).isEqualTo("Bài 1 Mới");
        assertThat(updatedL1.getVideoDurationSeconds()).isEqualTo(700);

        // Lesson l2 đã bị xóa
        assertThat(lessonRepository.findById(l2.getLessonId())).isEmpty();

        // Bài 3 mới có ID trong DB
        UUID addedLessonId = response.addedLessonIds().getFirst();
        assertThat(lessonRepository.findById(addedLessonId)).isPresent();

        // Draft chuyển APPROVED
        CourseDraft inDbDraft = courseDraftRepository.findById(draft.getDraftId()).orElseThrow();
        assertThat(inDbDraft.getStatus()).isEqualTo(DraftStatus.APPROVED);

        // Event COURSE_UPDATED chứa danh sách delta
        List<OutboxEvent> events = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        assertThat(events).anyMatch(e -> e.getEventType().equals("COURSE_UPDATED") &&
                e.getAggregateId().equals(course.getCourseId()) &&
                e.getPayload().contains(addedLessonId.toString()) &&
                e.getPayload().contains(l2.getLessonId().toString()));
    }

    @Test
    @DisplayName("API-39: Từ chối bản nháp cập nhật REJECTED, giữ live course PUBLISHED")
    void rejectShadowDraft_Success() {
        Course course = createCourse("Khóa học Live", CourseStatus.PUBLISHED);

        CourseDraft draft = courseDraftRepository.save(CourseDraft.builder()
                .courseId(course.getCourseId())
                .instructorId(instructorId)
                .status(DraftStatus.PENDING_UPDATE)
                .changeSummary("Sửa bài")
                .contentPayload("{}")
                .submittedAt(OffsetDateTime.now())
                .build());

        ShadowDraftModerationResponse response = moderationService.rejectShadowDraft(course.getCourseId(), adminId, "Chưa đạt yêu cầu");

        assertThat(response.status()).isEqualTo(DraftStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Chưa đạt yêu cầu");
        assertThat(response.expiresAt()).isNotNull();

        CourseDraft inDbDraft = courseDraftRepository.findById(draft.getDraftId()).orElseThrow();
        assertThat(inDbDraft.getStatus()).isEqualTo(DraftStatus.REJECTED);
        assertThat(inDbDraft.getExpiresAt()).isNotNull();

        // Live course vẫn PUBLISHED
        Course inDbCourse = courseRepository.findById(course.getCourseId()).orElseThrow();
        assertThat(inDbCourse.getStatus()).isEqualTo(CourseStatus.PUBLISHED);
    }

    @Test
    @DisplayName("API-40 & 41: Suspend và Unsuspend khóa học thành công")
    void suspendAndUnsuspendCourse_Success() {
        Course course = createCourse("Khóa học Đang Hoạt Động", CourseStatus.PUBLISHED);

        // API-40: Suspend
        CourseModerationResponse suspendResp = moderationService.suspendCourse(course.getCourseId(), adminId, "Vi phạm chính sách");
        assertThat(suspendResp.status()).isEqualTo(CourseStatus.SUSPENDED);
        assertThat(courseRepository.findById(course.getCourseId()).orElseThrow().getStatus()).isEqualTo(CourseStatus.SUSPENDED);

        // API-41: Unsuspend
        CourseModerationResponse unsuspendResp = moderationService.unsuspendCourse(course.getCourseId(), adminId);
        assertThat(unsuspendResp.status()).isEqualTo(CourseStatus.PUBLISHED);
        assertThat(courseRepository.findById(course.getCourseId()).orElseThrow().getStatus()).isEqualTo(CourseStatus.PUBLISHED);
    }
}
