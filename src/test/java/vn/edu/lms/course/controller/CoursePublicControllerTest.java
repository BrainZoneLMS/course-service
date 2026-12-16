package vn.edu.lms.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CoursePublicControllerTest {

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

    @MockBean
    private MinioStorageService minioStorageService;

    private Category testCategory;
    private Course publishedCourse;
    private Course draftCourse;
    private Chapter testChapter;
    private Lesson freeVideoLesson;
    private Lesson lockedVideoLesson;
    private Lesson readingLesson;

    @BeforeEach
    void setUp() {
        testCategory = categoryRepository.save(Category.builder()
                .name("Công Nghệ Thông Tin")
                .slug("cong-nghe-thong-tin-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());

        publishedCourse = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(testCategory.getCategoryId())
                .title("Lập trình Microservices toàn diện với Spring Boot 4 & Java 21")
                .slug("lap-trinh-microservices-toan-dien-" + UUID.randomUUID())
                .shortDescription("Khóa học microservices chuyên sâu từ monolith đến event-driven.")
                .description("Nội dung đào tạo thực chiến về kiến trúc microservices.")
                .price(BigDecimal.valueOf(299000))
                .isFree(false)
                .level(CourseLevel.INTERMEDIATE)
                .learningMode(LearningMode.SEQUENTIAL)
                .status(CourseStatus.PUBLISHED)
                .publishedAt(OffsetDateTime.now())
                .ratingAvg(BigDecimal.valueOf(4.85))
                .ratingCount(120)
                .enrolledCount(350)
                .totalChapters(1)
                .totalLessons(3)
                .totalDurationSeconds(3600)
                .build());

        draftCourse = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(testCategory.getCategoryId())
                .title("Khóa học Java Cơ Bản Chưa Xuất Bản")
                .slug("khoa-hoc-java-co-ban-draft-" + UUID.randomUUID())
                .shortDescription("Bản nháp không được lộ ra ngoài")
                .status(CourseStatus.DRAFT)
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .build());

        testChapter = chapterRepository.save(Chapter.builder()
                .courseId(publishedCourse.getCourseId())
                .title("Chương 1: Tổng quan Kiến trúc Microservices")
                .description("Khái niệm nền tảng")
                .sortOrder(1)
                .totalDurationSeconds(3600)
                .build());

        freeVideoLesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài 1: Giới thiệu hệ sinh thái Microservices")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .isFreePreview(true)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("courses/test/lessons/video1.mp4")
                .videoDurationSeconds(1200)
                .videoStatus(VideoStatus.READY)
                .build());

        lockedVideoLesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài 2: Thiết lập Service Discovery & Gateway")
                .lessonType(LessonType.VIDEO)
                .sortOrder(2)
                .isFreePreview(false)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("courses/test/lessons/video2.mp4")
                .videoDurationSeconds(1500)
                .videoStatus(VideoStatus.READY)
                .build());

        readingLesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài 3: Tài liệu đọc lý thuyết Event-driven")
                .lessonType(LessonType.READING)
                .sortOrder(3)
                .isFreePreview(false)
                .readingContent("Nội dung tài liệu học tập trả phí...")
                .readingEstimatedMinutes(15)
                .build());
    }

    // =========================================================================
    // API-07: EXPLORE & SEARCH COURSES (GET /api/v1/courses)
    // =========================================================================
    @Nested
    @DisplayName("API-07: Explore & Search Courses")
    class ExploreCoursesTests {

        @Test
        @DisplayName("TC-PUB-01: Lấy danh sách khóa học mặc định trả về 200 và Page khóa học PUBLISHED")
        void searchCourses_Default_Returns200AndPageOfPublishedCourses() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.content", notNullValue()))
                    .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                    .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)))
                    .andExpect(jsonPath("$.content[0].id").value(publishedCourse.getCourseId().toString()))
                    .andExpect(jsonPath("$.content[0].title").value(publishedCourse.getTitle()))
                    .andExpect(jsonPath("$.content[0].slug").value(publishedCourse.getSlug()));
        }

        @Test
        @DisplayName("TC-PUB-02: Bất biến BR-COURSE-03 - Tuyệt đối không xuất hiện khóa học DRAFT hoặc PENDING_REVIEW")
        void searchCourses_IgnoresDraftPendingSuspendedCourses() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", not(hasItem(draftCourse.getCourseId().toString()))))
                    .andExpect(jsonPath("$.content[*].slug", not(hasItem(draftCourse.getSlug()))));
        }

        @Test
        @DisplayName("TC-PUB-03: Lọc khóa học theo categoryId trả về đúng khóa học thuộc danh mục")
        void searchCourses_FilterByCategory_ReturnsMatchingCourses() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("categoryId", testCategory.getCategoryId().toString())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                    .andExpect(jsonPath("$.content[0].category.id").value(testCategory.getCategoryId().toString()));
        }

        @Test
        @DisplayName("TC-PUB-04: Lọc theo level INTERMEDIATE và isFree false trả về kết quả chính xác")
        void searchCourses_FilterByLevelAndFree_ReturnsMatchingCourses() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("level", "INTERMEDIATE")
                            .param("isFree", "false")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].level").value("INTERMEDIATE"))
                    .andExpect(jsonPath("$.content[0].isFree").value(false));
        }

        @Test
        @DisplayName("TC-PUB-05: Tìm kiếm theo từ khóa 'Microservices' khớp tiêu đề và mô tả")
        void searchCourses_SearchByKeyword_ReturnsMatchingCourses() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("q", "Microservices")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].title", containsString("Microservices")));
        }

        @Test
        @DisplayName("TC-PUB-06: Phân trang không hợp lệ (page < 0) trả về HTTP 400 ProblemDetail")
        void searchCourses_InvalidPageParam_Returns400ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("page", "-1")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").value("Validation Failed"))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("TC-PUB-07: Sắp xếp theo bí danh alias 'rating,desc' được chuẩn hóa sang 'ratingAvg'")
        void searchCourses_SortingByAlias_Returns200Sorted() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("sort", "rating,desc")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("TC-PUB-SORT-01: Thuộc tính sắp xếp không hợp lệ (?sort=nonExistentField,desc) trả về HTTP 400 ProblemDetail, không bao giờ trả về 500")
        void searchCourses_InvalidSortProperty_Returns400ProblemDetail_Never500() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("sort", "nonExistentField,desc")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(result -> org.junit.jupiter.api.Assertions.assertNotEquals(500, result.getResponse().getStatus()))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").value("Validation Failed"))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED))
                    .andExpect(jsonPath("$.detail", notNullValue()));
        }

        @Test
        @DisplayName("TC-PUB-SORT-02: Thuộc tính nội bộ không nằm trong whitelist (?sort=deletedAt,asc) bị từ chối với HTTP 400")
        void searchCourses_RestrictedPropertySort_Returns400ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("sort", "deletedAt,asc")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("TC-PUB-SORT-03: Hướng sắp xếp không hợp lệ (?sort=createdAt,invalidDir) trả về HTTP 400")
        void searchCourses_InvalidSortDirection_Returns400ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("sort", "createdAt,invalidDir")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("TC-PUB-SORT-04: Sắp xếp theo các bí danh hợp lệ ('popular,desc', 'rating,desc', 'id,asc', 'price,asc') và không phân biệt hoa thường trả về 200 OK")
        void searchCourses_SortAliases_Returns200Ok() throws Exception {
            mockMvc.perform(get("/api/v1/courses").param("sort", "popular,desc"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/courses").param("sort", "id,asc"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/courses").param("sort", "price,asc"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/courses").param("sort", "RATING,DESC"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/courses").param("sort", "PoPuLaR,Asc"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("TC-PUB-SORT-05: Sắp xếp theo thứ tự hành vi nhiều khóa học (rating và popular)")
        void searchCourses_BehavioralOrderingMultiItem() throws Exception {
            Course highPopularity = courseRepository.save(Course.builder()
                    .instructorId(UUID.randomUUID())
                    .categoryId(testCategory.getCategoryId())
                    .title("Khóa học phổ biến nhất")
                    .slug("khoa-hoc-pho-bien-nhat-" + UUID.randomUUID())
                    .shortDescription("Rất nhiều học viên tham gia")
                    .price(BigDecimal.valueOf(199000))
                    .isFree(false)
                    .level(CourseLevel.BEGINNER)
                    .status(CourseStatus.PUBLISHED)
                    .publishedAt(OffsetDateTime.now())
                    .ratingAvg(BigDecimal.valueOf(4.10))
                    .ratingCount(500)
                    .enrolledCount(5000)
                    .build());

            // publishedCourse has ratingAvg=4.85, enrolledCount=350
            // highPopularity has ratingAvg=4.10, enrolledCount=5000

            // Sort by rating desc -> publishedCourse first
            mockMvc.perform(get("/api/v1/courses").param("sort", "rating,desc"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].id").value(publishedCourse.getCourseId().toString()));

            // Sort by popular desc -> highPopularity first
            mockMvc.perform(get("/api/v1/courses").param("sort", "popular,desc"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].id").value(highPopularity.getCourseId().toString()));
        }

        @Test
        @DisplayName("TC-PUB-PAGE-01: Kích thước trang vượt quá 100 (?size=9999) được tự động giới hạn về 100")
        void searchCourses_OversizedPageSize_ClampedTo100() throws Exception {
            mockMvc.perform(get("/api/v1/courses")
                            .param("page", "0")
                            .param("size", "9999")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100));
        }

        @Test
        @DisplayName("TC-PUB-PAGE-02: Giá trị biên hợp lệ kích thước trang (size=1 và size=100)")
        void searchCourses_PageSizeBoundaries_Returns200Ok() throws Exception {
            mockMvc.perform(get("/api/v1/courses").param("size", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(1));

            mockMvc.perform(get("/api/v1/courses").param("size", "100"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100));
        }
    }

    // =========================================================================
    // API-08: GET PUBLIC COURSE DETAIL (GET /api/v1/courses/{id})
    // =========================================================================
    @Nested
    @DisplayName("API-08: Get Public Course Detail")
    class GetCourseDetailTests {

        @Test
        @DisplayName("TC-PUB-08: Lấy chi tiết khóa học bằng UUID trả về 200, đề cương và không để lộ S3 URL riêng tư")
        void getCourseDetail_ByUuid_Returns200AndCurriculum() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{id}", publishedCourse.getCourseId())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(publishedCourse.getCourseId().toString()))
                    .andExpect(jsonPath("$.title").value(publishedCourse.getTitle()))
                    .andExpect(jsonPath("$.chapters", hasSize(1)))
                    .andExpect(jsonPath("$.chapters[0].title").value(testChapter.getTitle()))
                    .andExpect(jsonPath("$.chapters[0].lessons", hasSize(3)))
                    // Bài học miễn phí có cờ isFreePreview = true
                    .andExpect(jsonPath("$.chapters[0].lessons[0].id").value(freeVideoLesson.getLessonId().toString()))
                    .andExpect(jsonPath("$.chapters[0].lessons[0].isFreePreview").value(true))
                    // Bài học trả phí: Không để lộ videoUrl hoặc readingContent
                    .andExpect(jsonPath("$.chapters[0].lessons[1].id").value(lockedVideoLesson.getLessonId().toString()))
                    .andExpect(jsonPath("$.chapters[0].lessons[1].isFreePreview").value(false))
                    .andExpect(jsonPath("$.chapters[0].lessons[1].videoUrl").doesNotExist())
                    .andExpect(jsonPath("$.chapters[0].lessons[2].readingContent").doesNotExist());
        }

        @Test
        @DisplayName("TC-PUB-09: Lấy chi tiết khóa học bằng SEO slug trả về 200 và nội dung khóa học")
        void getCourseDetail_BySlug_Returns200AndCurriculum() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{id}", publishedCourse.getSlug())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(publishedCourse.getCourseId().toString()))
                    .andExpect(jsonPath("$.slug").value(publishedCourse.getSlug()));
        }

        @Test
        @DisplayName("TC-PUB-10: Khóa học không tồn tại trả về HTTP 404 ProblemDetail COURSE_NOT_FOUND")
        void getCourseDetail_NonExistentCourse_Returns404ProblemDetail() throws Exception {
            UUID nonExistentId = UUID.randomUUID();
            mockMvc.perform(get("/api/v1/courses/{id}", nonExistentId)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.title").value("Resource Not Found"))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
        }

        @Test
        @DisplayName("TC-PUB-11: Khóa học ở trạng thái DRAFT bị chặn truy cập công khai trả về HTTP 404")
        void getCourseDetail_UnpublishedCourse_Returns404ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{id}", draftCourse.getCourseId())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND));
        }
    }

    // =========================================================================
    // API-09: GET FREE PREVIEW LESSON VIDEO (GET /api/v1/courses/{courseId}/preview-lessons/{lessonId})
    // =========================================================================
    @Nested
    @DisplayName("API-09: Get Free Preview Lesson Video")
    class GetPreviewLessonVideoTests {

        @Test
        @DisplayName("TC-PUB-12: Lấy URL video bài học miễn phí trả về 200 và Pre-signed URL (BR-STREAM-01)")
        void getPreviewLessonVideo_FreePreviewLesson_Returns200AndPresignedUrl() throws Exception {
            String fakePresignedUrl = "http://localhost:9000/lms-course-media/courses/test/lessons/video1.mp4?X-Amz-Signature=fake";
            when(minioStorageService.generateVideoStreamingUrl(eq(freeVideoLesson.getVideoUrl())))
                    .thenReturn(fakePresignedUrl);

            mockMvc.perform(get("/api/v1/courses/{courseId}/preview-lessons/{lessonId}",
                            publishedCourse.getCourseId(), freeVideoLesson.getLessonId())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.lessonId").value(freeVideoLesson.getLessonId().toString()))
                    .andExpect(jsonPath("$.videoUrl").value(fakePresignedUrl))
                    .andExpect(jsonPath("$.expiresInSeconds").value(1200)) // 20 minutes per BR-STREAM-01
                    .andExpect(jsonPath("$.videoSourceType").value("MINIO"));
        }

        @Test
        @DisplayName("TC-PUB-13: Bài học không cho học thử (isFreePreview = false) bị từ chối trả về 403 ProblemDetail")
        void getPreviewLessonVideo_LockedLesson_Returns403ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{courseId}/preview-lessons/{lessonId}",
                            publishedCourse.getCourseId(), lockedVideoLesson.getLessonId())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.errorCode").value("LESSON_NOT_FREE_PREVIEW"));
        }

        @Test
        @DisplayName("TC-PUB-14: Bài học dạng READING không có video trả về HTTP 400 Bad Request")
        void getPreviewLessonVideo_ReadingLesson_Returns400ProblemDetail() throws Exception {
            mockMvc.perform(get("/api/v1/courses/{courseId}/preview-lessons/{lessonId}",
                            publishedCourse.getCourseId(), readingLesson.getLessonId())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("TC-PUB-15: Bài học không thuộc khóa học trả về HTTP 404 ProblemDetail")
        void getPreviewLessonVideo_LessonNotInCourse_Returns404ProblemDetail() throws Exception {
            UUID randomLessonId = UUID.randomUUID();
            mockMvc.perform(get("/api/v1/courses/{courseId}/preview-lessons/{lessonId}",
                            publishedCourse.getCourseId(), randomLessonId)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.LESSON_NOT_FOUND));
        }
    }

    // =========================================================================
    // SUGGESTED SEARCH KEYWORDS (GET /api/v1/courses/suggested-keywords)
    // =========================================================================
    @Nested
    @DisplayName("Public Suggested Search Keywords")
    class GetSuggestedKeywordsTests {

        @Test
        @DisplayName("TC-PUB-16: Trả về từ khóa gợi ý từ các khóa học PUBLISHED, bỏ qua DRAFT và tôn trọng limit")
        void getSuggestedKeywords_ReturnsPublishedMatchingSkills() throws Exception {
            publishedCourse.setSkillsGained("[\"Spring Boot\", \"Microservices\", \"UnrelatedSkill\"]");
            publishedCourse.setToolsUsed("[\"Java 21\"]");
            courseRepository.saveAndFlush(publishedCourse);

            draftCourse.setSkillsGained("[\"SecretDraftSkill\"]");
            courseRepository.saveAndFlush(draftCourse);

            mockMvc.perform(get("/api/v1/courses/suggested-keywords")
                            .param("limit", "3")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$", hasItems("Spring Boot", "Microservices", "Java 21")))
                    .andExpect(jsonPath("$", not(hasItem("SecretDraftSkill"))))
                    .andExpect(jsonPath("$", not(hasItem("UnrelatedSkill"))));
        }

        @Test
        @DisplayName("TC-PUB-17: Khi không có khóa học PUBLISHED trả về mảng rỗng")
        void getSuggestedKeywords_NoPublishedCourses_ReturnsEmptyList() throws Exception {
            courseRepository.deleteAll();
            courseRepository.flush();

            mockMvc.perform(get("/api/v1/courses/suggested-keywords")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }
    }
}
