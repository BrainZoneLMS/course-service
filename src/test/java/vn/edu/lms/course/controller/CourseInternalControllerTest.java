package vn.edu.lms.course.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.client.AssessmentClient;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse.AssessmentQuizSummaryItem;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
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
    private ChapterRepository chapterRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @MockBean
    private MinioStorageService minioStorageService;

    @MockBean
    private AssessmentClient assessmentClient;

    // =========================================================================
    // API-45: GET /internal/courses/{id} (Legacy mock fallback & live metadata)
    // =========================================================================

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

    // =========================================================================
    // API-46: GET /internal/lessons/{id} (Legacy mock fallback & live metadata)
    // =========================================================================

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

    // =========================================================================
    // API-42: GET /internal/courses/{id}/structure
    // =========================================================================

    @Test
    @DisplayName("API-42: GET /internal/courses/{id}/structure - Trả về cấu trúc phân cấp hoàn chỉnh sắp xếp theo thứ tự sortOrder")
    void getCourseStructure_WhenExistsWithCurriculum_ReturnsFullHierarchySorted() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Cấu trúc đề cương kiểm thử")
                .slug("cau-truc-de-cuong-kiem-thu-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(2)
                .totalLessons(3)
                .totalDurationSeconds(1500)
                .build());

        Chapter chapter2 = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 2: Nâng cao")
                .sortOrder(2)
                .totalDurationSeconds(600)
                .build());

        Chapter chapter1 = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 1: Mở đầu")
                .sortOrder(1)
                .totalDurationSeconds(900)
                .build());

        Lesson lesson1 = lessonRepository.save(Lesson.builder()
                .chapterId(chapter1.getChapterId())
                .title("Bài 1.1: Giới thiệu")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoDurationSeconds(500)
                .isFreePreview(true)
                .videoStatus(VideoStatus.READY)
                .build());

        Lesson lesson2 = lessonRepository.save(Lesson.builder()
                .chapterId(chapter1.getChapterId())
                .title("Bài 1.2: Đọc tài liệu")
                .lessonType(LessonType.READING)
                .sortOrder(2)
                .readingEstimatedMinutes(5)
                .isFreePreview(false)
                .build());

        Lesson lesson3 = lessonRepository.save(Lesson.builder()
                .chapterId(chapter2.getChapterId())
                .title("Bài 2.1: Video nâng cao")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoDurationSeconds(600)
                .isFreePreview(false)
                .videoStatus(VideoStatus.READY)
                .build());

        mockMvc.perform(get("/internal/courses/{id}/structure", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.title").value("Cấu trúc đề cương kiểm thử"))
                .andExpect(jsonPath("$.learningMode").value(LearningMode.SEQUENTIAL.name()))
                .andExpect(jsonPath("$.totalChapters").value(2))
                .andExpect(jsonPath("$.totalLessons").value(3))
                .andExpect(jsonPath("$.chapters", hasSize(2)))
                .andExpect(jsonPath("$.chapters[0].title").value("Chương 1: Mở đầu"))
                .andExpect(jsonPath("$.chapters[0].sortOrder").value(1))
                .andExpect(jsonPath("$.chapters[0].lessons", hasSize(2)))
                .andExpect(jsonPath("$.chapters[0].lessons[0].title").value("Bài 1.1: Giới thiệu"))
                .andExpect(jsonPath("$.chapters[0].lessons[0].durationSeconds").value(500))
                .andExpect(jsonPath("$.chapters[0].lessons[1].durationSeconds").value(300))
                .andExpect(jsonPath("$.chapters[1].title").value("Chương 2: Nâng cao"))
                .andExpect(jsonPath("$.chapters[1].sortOrder").value(2));
    }

    @Test
    @DisplayName("API-42: GET /internal/courses/{id}/structure - Khóa học PUBLISHED kèm quiz sẽ nhúng các quiz PUBLISHED vào từng chapter")
    void getCourseStructure_WhenChaptersHaveQuizzes_IncludesOnlyPublishedQuizzes() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học có bài kiểm tra")
                .slug("khoa-hoc-co-bai-kiem-tra-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(1)
                .totalLessons(1)
                .totalDurationSeconds(300)
                .build());

        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương 1")
                .sortOrder(1)
                .totalDurationSeconds(300)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài 1")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoDurationSeconds(300)
                .isFreePreview(false)
                .videoStatus(VideoStatus.READY)
                .build());

        UUID publishedQuizId = UUID.randomUUID();
        UUID draftQuizId = UUID.randomUUID();
        when(assessmentClient.getQuizzesByChapter(chapter.getChapterId()))
                .thenReturn(new AssessmentChapterQuizzesResponse(
                        chapter.getChapterId(),
                        java.util.List.of(
                                new AssessmentQuizSummaryItem(publishedQuizId, "Quiz 1", "PUBLISHED", 15, BigDecimal.valueOf(70), 10, BigDecimal.TEN),
                                new AssessmentQuizSummaryItem(draftQuizId, "Quiz Nháp", "DRAFT", 10, BigDecimal.valueOf(70), 5, BigDecimal.TEN)
                        )
                ));

        mockMvc.perform(get("/internal/courses/{id}/structure", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chapters[0].quizzes", hasSize(1)))
                .andExpect(jsonPath("$.chapters[0].quizzes[0].quizId").value(publishedQuizId.toString()))
                .andExpect(jsonPath("$.chapters[0].quizzes[0].title").value("Quiz 1"));
    }

    @Test
    @DisplayName("API-42: GET /internal/courses/{id}/structure - Khóa học không tồn tại trả về 404 COURSE_NOT_FOUND")
    void getCourseStructure_WhenNotFound_Returns404ProblemDetail() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/internal/courses/{id}/structure", nonExistentId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
    }

    @Test
    @DisplayName("API-42: GET /internal/courses/{id}/structure - Khóa học bị xóa mềm trả về 404 COURSE_NOT_FOUND")
    void getCourseStructure_WhenSoftDeleted_Returns404ProblemDetail() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học đã xóa mềm")
                .slug("khoa-hoc-da-xoa-mem-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .deletedAt(OffsetDateTime.now())
                .build());

        mockMvc.perform(get("/internal/courses/{id}/structure", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
    }

    // =========================================================================
    // API-43: GET /internal/courses/{id}/status
    // =========================================================================

    @Test
    @DisplayName("API-43: GET /internal/courses/{id}/status - Khóa học PUBLISHED trả về isEnrollable=true, isPublished=true")
    void getCourseStatus_WhenPublished_Returns200WithIsEnrollableTrue() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học đã xuất bản")
                .slug("khoa-hoc-da-xuat-ban-" + System.currentTimeMillis())
                .price(BigDecimal.valueOf(99000))
                .isFree(false)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .build());

        mockMvc.perform(get("/internal/courses/{id}/status", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.status").value(CourseStatus.PUBLISHED.name()))
                .andExpect(jsonPath("$.isEnrollable").value(true))
                .andExpect(jsonPath("$.isPublished").value(true));
    }

    @Test
    @DisplayName("API-43: GET /internal/courses/{id}/status - Khóa học DRAFT trả về isEnrollable=false, isPublished=false")
    void getCourseStatus_WhenDraft_Returns200WithIsEnrollableFalse() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học bản nháp")
                .slug("khoa-hoc-ban-nhap-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.DRAFT)
                .build());

        mockMvc.perform(get("/internal/courses/{id}/status", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.status").value(CourseStatus.DRAFT.name()))
                .andExpect(jsonPath("$.isEnrollable").value(false))
                .andExpect(jsonPath("$.isPublished").value(false));
    }

    @Test
    @DisplayName("API-43: GET /internal/courses/{id}/status - Khóa học không tồn tại trả về 404 COURSE_NOT_FOUND")
    void getCourseStatus_WhenNotFound_Returns404ProblemDetail() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/internal/courses/{id}/status", nonExistentId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
    }

    // =========================================================================
    // API-44: GET /internal/lessons/{id}/video-url
    // =========================================================================

    @Test
    @DisplayName("API-44: GET /internal/lessons/{id}/video-url - Video MinIO trả về Pre-signed URL và TTL 1200 giây")
    void getLessonVideoUrl_WhenMinioVideo_ReturnsPresignedUrlAnd1200Ttl() throws Exception {
        String videoKey = "courses/videos/lecture01.mp4";
        String presignedUrl = "http://localhost:9000/lms-media/courses/videos/lecture01.mp4?X-Amz-Expires=1200";

        when(minioStorageService.generateVideoStreamingUrl(eq(videoKey))).thenReturn(presignedUrl);

        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(UUID.randomUUID())
                .title("Bài giảng MinIO Video")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl(videoKey)
                .videoDurationSeconds(720)
                .videoStatus(VideoStatus.READY)
                .build());

        mockMvc.perform(get("/internal/lessons/{id}/video-url", lesson.getLessonId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lesson.getLessonId().toString()))
                .andExpect(jsonPath("$.videoUrl").value(presignedUrl))
                .andExpect(jsonPath("$.videoSourceType").value(VideoSourceType.MINIO.name()))
                .andExpect(jsonPath("$.expiresInSeconds").value(1200))
                .andExpect(jsonPath("$.durationSeconds").value(720));
    }

    @Test
    @DisplayName("API-44: GET /internal/lessons/{id}/video-url - Video YouTube trả về URL trực tiếp và expiresInSeconds là null")
    void getLessonVideoUrl_WhenYoutubeVideo_ReturnsDirectUrlAndNullTtl() throws Exception {
        String youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";

        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(UUID.randomUUID())
                .title("Bài giảng YouTube")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoSourceType(VideoSourceType.YOUTUBE)
                .videoUrl(youtubeUrl)
                .videoDurationSeconds(210)
                .videoStatus(VideoStatus.READY)
                .build());

        mockMvc.perform(get("/internal/lessons/{id}/video-url", lesson.getLessonId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(lesson.getLessonId().toString()))
                .andExpect(jsonPath("$.videoUrl").value(youtubeUrl))
                .andExpect(jsonPath("$.videoSourceType").value(VideoSourceType.YOUTUBE.name()))
                .andExpect(jsonPath("$.expiresInSeconds").doesNotExist())
                .andExpect(jsonPath("$.durationSeconds").value(210));
    }

    @Test
    @DisplayName("API-44: GET /internal/lessons/{id}/video-url - Bài học READING trả về 400 Bad Request INVALID_VIDEO_SOURCE")
    void getLessonVideoUrl_WhenReadingLesson_Returns400BadRequest() throws Exception {
        Lesson readingLesson = lessonRepository.save(Lesson.builder()
                .chapterId(UUID.randomUUID())
                .title("Bài học dạng bài đọc")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .readingEstimatedMinutes(10)
                .build());

        mockMvc.perform(get("/internal/lessons/{id}/video-url", readingLesson.getLessonId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.INVALID_VIDEO_SOURCE));
    }

    @Test
    @DisplayName("API-44: GET /internal/lessons/{id}/video-url - Video chưa READY trả về 400 Bad Request INVALID_VIDEO_SOURCE")
    void getLessonVideoUrl_WhenVideoNotReady_Returns400BadRequest() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(UUID.randomUUID())
                .title("Video đang chờ xử lý")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoUrl("courses/pending.mp4")
                .videoStatus(VideoStatus.PENDING_UPLOAD)
                .build());

        mockMvc.perform(get("/internal/lessons/{id}/video-url", lesson.getLessonId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.INVALID_VIDEO_SOURCE));
    }

    @Test
    @DisplayName("API-44: GET /internal/lessons/{id}/video-url - Bài học không tồn tại trả về 404 LESSON_NOT_FOUND")
    void getLessonVideoUrl_WhenNotFound_Returns404ProblemDetail() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/internal/lessons/{id}/video-url", nonExistentId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.LESSON_NOT_FOUND));
    }

    // =========================================================================
    // API-47: GET /internal/courses/metrics (Platform Metrics)
    // =========================================================================

    @Test
    @DisplayName("API-47: GET /internal/courses/metrics - Trả về số liệu tổng hợp toàn sàn đúng định dạng")
    void getPlatformMetrics_ReturnsAggregatedCountsByStatus() throws Exception {
        courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học thống kê 1")
                .slug("khoa-hoc-thong-ke-1-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(2)
                .totalLessons(10)
                .totalDurationSeconds(3600)
                .enrolledCount(50)
                .build());

        courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học thống kê 2")
                .slug("khoa-hoc-thong-ke-2-" + System.currentTimeMillis())
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.DRAFT)
                .totalChapters(1)
                .totalLessons(2)
                .totalDurationSeconds(600)
                .enrolledCount(0)
                .build());

        mockMvc.perform(get("/internal/courses/metrics")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCourses").isNumber())
                .andExpect(jsonPath("$.publishedCourses").isNumber())
                .andExpect(jsonPath("$.draftCourses").isNumber())
                .andExpect(jsonPath("$.totalChapters").isNumber())
                .andExpect(jsonPath("$.totalLessons").isNumber())
                .andExpect(jsonPath("$.totalDurationSeconds").isNumber())
                .andExpect(jsonPath("$.totalEnrolledCount").isNumber());
    }

    // =========================================================================
    // API-48: GET /internal/courses/{id}/metrics (Course Analytics)
    // =========================================================================

    @Test
    @DisplayName("API-48: GET /internal/courses/{id}/metrics - Trả về số liệu phân tích của khóa học đúng tỷ lệ bài học")
    void getCourseMetrics_WhenExists_ReturnsCourseAnalyticsBreakdown() throws Exception {
        Course course = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .title("Khóa học phân tích chi tiết")
                .slug("khoa-hoc-phan-tich-chi-tiet-" + System.currentTimeMillis())
                .price(BigDecimal.valueOf(299000))
                .isFree(false)
                .level(CourseLevel.ADVANCED)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(1)
                .totalLessons(2)
                .totalDurationSeconds(1200)
                .enrolledCount(85)
                .ratingAvg(BigDecimal.valueOf(4.7))
                .ratingCount(20)
                .build());

        Chapter chapter = chapterRepository.save(Chapter.builder()
                .courseId(course.getCourseId())
                .title("Chương phân tích")
                .sortOrder(1)
                .totalDurationSeconds(1200)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài video phân tích")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .videoDurationSeconds(800)
                .videoStatus(VideoStatus.READY)
                .build());

        lessonRepository.save(Lesson.builder()
                .chapterId(chapter.getChapterId())
                .title("Bài đọc phân tích")
                .lessonType(LessonType.READING)
                .sortOrder(2)
                .readingEstimatedMinutes(6)
                .build());

        mockMvc.perform(get("/internal/courses/{id}/metrics", course.getCourseId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(course.getCourseId().toString()))
                .andExpect(jsonPath("$.title").value("Khóa học phân tích chi tiết"))
                .andExpect(jsonPath("$.status").value(CourseStatus.PUBLISHED.name()))
                .andExpect(jsonPath("$.chapterCount").value(1))
                .andExpect(jsonPath("$.lessonCount").value(2))
                .andExpect(jsonPath("$.videoLessonCount").value(1))
                .andExpect(jsonPath("$.readingLessonCount").value(1))
                .andExpect(jsonPath("$.videoDurationSeconds").value(800))
                .andExpect(jsonPath("$.enrolledCount").value(85))
                .andExpect(jsonPath("$.averageRating").value(4.7))
                .andExpect(jsonPath("$.ratingCount").value(20));
    }

    @Test
    @DisplayName("API-48: GET /internal/courses/{id}/metrics - Khóa học không tồn tại trả về 404 COURSE_NOT_FOUND")
    void getCourseMetrics_WhenNotFound_Returns404ProblemDetail() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/internal/courses/{id}/metrics", nonExistentId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
    }
}
