package vn.edu.lms.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.domain.enums.VideoStatus;
import vn.edu.lms.course.dto.lesson.*;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InstructorLessonControllerTest {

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

    private final UUID instructorId = UUID.fromString("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d");
    private final UUID otherInstructorId = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private Course testCourse;
    private Chapter testChapter;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("Cloud Native")
                .slug("cloud-native-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());

        testCourse = courseRepository.save(Course.builder()
                .instructorId(instructorId)
                .categoryId(category.getCategoryId())
                .title("Spring Cloud & Kubernetes")
                .slug("spring-cloud-k8s-" + UUID.randomUUID())
                .status(CourseStatus.DRAFT)
                .price(BigDecimal.ZERO)
                .isFree(true)
                .totalChapters(1)
                .totalLessons(0)
                .totalDurationSeconds(0)
                .version(0)
                .build());

        testChapter = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương 1: Tổng quan")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());
    }

    // ==========================================================
    // API-18: POST /api/v1/instructor/chapters/{chapterId}/lessons
    // ==========================================================

    @Test
    @DisplayName("API-18: Tạo bài học VIDEO thành công với sortOrder tự tăng (201 Created)")
    void createLesson_Video_Success() throws Exception {
        LessonCreateRequest request = new LessonCreateRequest(
                "Bài 1: Giới thiệu vi dịch vụ",
                LessonType.VIDEO,
                true,
                null
        );

        mockMvc.perform(post("/api/v1/instructor/chapters/{chapterId}/lessons", testChapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/instructor/lessons/")))
                .andExpect(jsonPath("$.lessonId").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Bài 1: Giới thiệu vi dịch vụ"))
                .andExpect(jsonPath("$.lessonType").value("VIDEO"))
                .andExpect(jsonPath("$.videoStatus").value("PENDING_UPLOAD"))
                .andExpect(jsonPath("$.isFreePreview").value(true))
                .andExpect(jsonPath("$.sortOrder").value(1));

        Course updatedCourse = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTotalLessons()).isEqualTo(1);
    }

    @Test
    @DisplayName("API-18: Tạo bài học READING thành công (201 Created)")
    void createLesson_Reading_Success() throws Exception {
        LessonCreateRequest request = new LessonCreateRequest(
                "Bài 2: Tài liệu đọc hiểu",
                LessonType.READING,
                false,
                null
        );

        mockMvc.perform(post("/api/v1/instructor/chapters/{chapterId}/lessons", testChapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lessonType").value("READING"))
                .andExpect(jsonPath("$.videoStatus").doesNotExist());
    }

    @Test
    @DisplayName("API-18: Lỗi 409 Conflict khi cố tạo bài học trên khóa học PENDING_REVIEW")
    void createLesson_WhenCourseLocked_Returns409() throws Exception {
        testCourse.setStatus(CourseStatus.PENDING_REVIEW);
        courseRepository.save(testCourse);

        LessonCreateRequest request = new LessonCreateRequest("Bài học mới", LessonType.VIDEO, false, null);

        mockMvc.perform(post("/api/v1/instructor/chapters/{chapterId}/lessons", testChapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW));
    }

    // ==========================================================
    // API-19: PUT /api/v1/instructor/lessons/{id}
    // ==========================================================

    @Test
    @DisplayName("API-19: Cập nhật nội dung bài học thành công (200 OK)")
    void updateLesson_Success() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Tên cũ")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .isFreePreview(false)
                .build());

        LessonUpdateRequest updateReq = new LessonUpdateRequest(
                "Tên mới",
                LessonType.READING,
                true,
                "Nội dung đọc mới",
                15
        );

        mockMvc.perform(put("/api/v1/instructor/lessons/{id}", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Tên mới"))
                .andExpect(jsonPath("$.isFreePreview").value(true))
                .andExpect(jsonPath("$.readingEstimatedMinutes").value(15));
    }

    @Test
    @DisplayName("API-19: Chuyển loại bài học từ VIDEO sang READING đặt lại thời lượng về 0 và cuộn lại (200 OK)")
    void updateLesson_SwitchTypeToReading_ResetsDuration() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video ban đầu")
                .lessonType(LessonType.VIDEO)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("courses/test/video.mp4")
                .videoDurationSeconds(600)
                .videoStatus(VideoStatus.READY)
                .sortOrder(1)
                .isFreePreview(false)
                .build());

        testChapter.setTotalDurationSeconds(600);
        chapterRepository.save(testChapter);
        testCourse.setTotalDurationSeconds(600);
        courseRepository.save(testCourse);

        LessonUpdateRequest updateReq = new LessonUpdateRequest(
                "Bài chuyển sang đọc",
                LessonType.READING,
                false,
                "Đọc tài liệu",
                10
        );

        mockMvc.perform(put("/api/v1/instructor/lessons/{id}", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonType").value("READING"))
                .andExpect(jsonPath("$.videoDurationSeconds").value(0));

        Chapter updatedChapter = chapterRepository.findById(testChapter.getChapterId()).orElseThrow();
        assertThat(updatedChapter.getTotalDurationSeconds()).isEqualTo(0);

        Course updatedCourse = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTotalDurationSeconds()).isEqualTo(0);
    }

    // ==========================================================
    // API-20: DELETE /api/v1/instructor/lessons/{id}
    // ==========================================================

    @Test
    @DisplayName("API-20: Xóa bài học thành công, dọn MinIO và cuộn lại thời lượng (204 No Content)")
    void deleteLesson_Success() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài học sắp xóa")
                .lessonType(LessonType.VIDEO)
                .videoSourceType(VideoSourceType.MINIO)
                .videoUrl("courses/test/del.mp4")
                .videoDurationSeconds(400)
                .videoStatus(VideoStatus.READY)
                .sortOrder(1)
                .isFreePreview(false)
                .build());

        testChapter.setTotalDurationSeconds(400);
        chapterRepository.save(testChapter);
        testCourse.setTotalLessons(1);
        testCourse.setTotalDurationSeconds(400);
        courseRepository.save(testCourse);

        mockMvc.perform(delete("/api/v1/instructor/lessons/{id}", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isNoContent());

        assertThat(lessonRepository.findById(lesson.getLessonId())).isEmpty();

        Course updatedCourse = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTotalLessons()).isEqualTo(0);
        assertThat(updatedCourse.getTotalDurationSeconds()).isEqualTo(0);
    }

    // ==========================================================
    // API-23 (Option A): PUT /api/v1/instructor/chapters/{chapterId}/lessons/reorder
    // ==========================================================

    @Test
    @DisplayName("API-23: Sắp xếp lại thứ tự bài học trong chương thành công (200 OK)")
    void reorderLessons_Success() throws Exception {
        Lesson l1 = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài A")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .build());

        Lesson l2 = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài B")
                .lessonType(LessonType.READING)
                .sortOrder(2)
                .build());

        LessonReorderRequest request = new LessonReorderRequest(List.of(l2.getLessonId(), l1.getLessonId()));

        mockMvc.perform(put("/api/v1/instructor/chapters/{chapterId}/lessons/reorder", testChapter.getChapterId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        Lesson updatedL1 = lessonRepository.findById(l1.getLessonId()).orElseThrow();
        Lesson updatedL2 = lessonRepository.findById(l2.getLessonId()).orElseThrow();
        assertThat(updatedL2.getSortOrder()).isEqualTo(1);
        assertThat(updatedL1.getSortOrder()).isEqualTo(2);
    }

    // ==========================================================
    // API-21: POST /api/v1/instructor/lessons/{id}/video/upload-url
    // ==========================================================

    @Test
    @DisplayName("API-21: Xin Pre-signed upload URL video thành công (200 OK)")
    void generateVideoUploadUrl_Success() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video 1")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .build());

        String fakeStorageKey = "courses/" + testCourse.getCourseId() + "/lessons/" + lesson.getLessonId() + "/abc.mp4";
        String fakeUploadUrl = "http://localhost:9000/lms-course-media/" + fakeStorageKey + "?token=123";

        given(minioStorageService.buildLessonVideoObjectKey(any(), any(), any())).willReturn(fakeStorageKey);
        given(minioStorageService.generatePresignedUploadUrl(eq(fakeStorageKey), eq(15))).willReturn(fakeUploadUrl);

        VideoUploadUrlRequest request = new VideoUploadUrlRequest("intro.mp4", 50000000L);

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/video/upload-url", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadUrl").value(fakeUploadUrl))
                .andExpect(jsonPath("$.storageKey").value(fakeStorageKey))
                .andExpect(jsonPath("$.expiresInSeconds").value(900));
    }

    @Test
    @DisplayName("API-21: Lỗi 400 Bad Request khi dung lượng video vượt quá 2GB")
    void generateVideoUploadUrl_Exceeds2GB_Returns400() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video 1")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .build());

        VideoUploadUrlRequest request = new VideoUploadUrlRequest("huge.mp4", 3L * 1024 * 1024 * 1024);

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/video/upload-url", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.FILE_SIZE_EXCEEDED));
    }

    // ==========================================================
    // API-22: POST /api/v1/instructor/lessons/{id}/video/confirm
    // ==========================================================

    @Test
    @DisplayName("API-22: Xác nhận video đã upload, chuyển READY và cuộn thời lượng (200 OK)")
    void confirmVideoUpload_Success() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video 1")
                .lessonType(LessonType.VIDEO)
                .videoStatus(VideoStatus.PENDING_UPLOAD)
                .sortOrder(1)
                .build());

        String storageKey = "courses/" + testCourse.getCourseId() + "/lessons/" + lesson.getLessonId() + "/vid.mp4";
        given(minioStorageService.doesObjectExist(storageKey)).willReturn(true);

        VideoConfirmRequest request = new VideoConfirmRequest(storageKey, 720);

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/video/confirm", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.videoStatus").value("READY"))
                .andExpect(jsonPath("$.videoDurationSeconds").value(720));

        Chapter updatedChapter = chapterRepository.findById(testChapter.getChapterId()).orElseThrow();
        assertThat(updatedChapter.getTotalDurationSeconds()).isEqualTo(720);

        Course updatedCourse = courseRepository.findById(testCourse.getCourseId()).orElseThrow();
        assertThat(updatedCourse.getTotalDurationSeconds()).isEqualTo(720);
    }

    @Test
    @DisplayName("API-22: Lỗi 404 Not Found khi tệp video chưa tồn tại trên MinIO")
    void confirmVideoUpload_MissingMinioObject_Returns404() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video 1")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .build());

        given(minioStorageService.doesObjectExist(anyString())).willReturn(false);

        VideoConfirmRequest request = new VideoConfirmRequest("courses/missing/vid.mp4", 600);

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/video/confirm", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.RESOURCE_NOT_FOUND));
    }

    // ==========================================================
    // API-23 (Option B): PUT /api/v1/instructor/lessons/{id}/video/youtube
    // ==========================================================

    @Test
    @DisplayName("API-23 (YouTube): Gán đường dẫn YouTube thành công và cuộn thời lượng (200 OK)")
    void updateYoutubeVideo_Success() throws Exception {
        Lesson lesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài Video YouTube")
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .build());

        VideoYoutubeRequest request = new VideoYoutubeRequest("https://www.youtube.com/watch?v=dQw4w9WgXcQ", 212);

        mockMvc.perform(put("/api/v1/instructor/lessons/{id}/video/youtube", lesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.videoSourceType").value("YOUTUBE"))
                .andExpect(jsonPath("$.videoStatus").value("READY"))
                .andExpect(jsonPath("$.videoDurationSeconds").value(212))
                .andExpect(jsonPath("$.videoUrl").value("https://www.youtube.com/watch?v=dQw4w9WgXcQ"));

        Chapter updatedChapter = chapterRepository.findById(testChapter.getChapterId()).orElseThrow();
        assertThat(updatedChapter.getTotalDurationSeconds()).isEqualTo(212);
    }
}
