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
import vn.edu.lms.course.domain.entity.Attachment;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.dto.attachment.AttachmentCreateRequest;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlRequest;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.InvalidFileException;
import vn.edu.lms.course.repository.AttachmentRepository;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InstructorAttachmentControllerTest {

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
    private AttachmentRepository attachmentRepository;

    @MockBean
    private MinioStorageService minioStorageService;

    private final UUID instructorId = UUID.fromString("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d");
    private final UUID otherInstructorId = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private Course testCourse;
    private Chapter testChapter;
    private Lesson testLesson;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("DevOps")
                .slug("devops-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());

        testCourse = courseRepository.save(Course.builder()
                .instructorId(instructorId)
                .categoryId(category.getCategoryId())
                .title("CI/CD Pipeline Mastery")
                .slug("cicd-mastery-" + UUID.randomUUID())
                .status(CourseStatus.DRAFT)
                .price(BigDecimal.ZERO)
                .isFree(true)
                .totalChapters(1)
                .totalLessons(1)
                .totalDurationSeconds(0)
                .version(0)
                .build());

        testChapter = chapterRepository.save(Chapter.builder()
                .courseId(testCourse.getCourseId())
                .title("Chương 1: GitOps")
                .sortOrder(1)
                .totalDurationSeconds(0)
                .build());

        testLesson = lessonRepository.save(Lesson.builder()
                .chapterId(testChapter.getChapterId())
                .title("Bài 1: Giới thiệu ArgoCD")
                .lessonType(LessonType.READING)
                .sortOrder(1)
                .isFreePreview(false)
                .build());
    }

    // ==========================================================
    // API-24: POST /api/v1/instructor/lessons/{id}/attachments/upload-url
    // ==========================================================

    @Test
    @DisplayName("API-24: Xin Pre-signed upload URL tài liệu đính kèm thành công (200 OK)")
    void generateAttachmentUploadUrl_Success() throws Exception {
        String fakeKey = "courses/" + testCourse.getCourseId() + "/attachments/" + testLesson.getLessonId() + "/doc.pdf";
        String fakeUrl = "http://localhost:9000/lms-course-media/" + fakeKey + "?token=xyz";

        given(minioStorageService.buildAttachmentObjectKey(any(), any(), any())).willReturn(fakeKey);
        given(minioStorageService.generatePresignedUploadUrl(eq(fakeKey), eq(15))).willReturn(fakeUrl);

        AttachmentUploadUrlRequest request = new AttachmentUploadUrlRequest("argocd_guide.pdf", 5242880L, "application/pdf");

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/attachments/upload-url", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadUrl").value(fakeUrl))
                .andExpect(jsonPath("$.storageKey").value(fakeKey))
                .andExpect(jsonPath("$.expiresInSeconds").value(900));
    }

    @Test
    @DisplayName("API-24: Lỗi 400 Bad Request khi dung lượng tài liệu vượt quá 50MB")
    void generateAttachmentUploadUrl_Exceeds50MB_Returns400() throws Exception {
        AttachmentUploadUrlRequest request = new AttachmentUploadUrlRequest(
                "huge_file.zip",
                60L * 1024 * 1024,
                "application/zip"
        );

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/attachments/upload-url", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.FILE_SIZE_EXCEEDED));
    }

    @Test
    @DisplayName("API-24: Lỗi 400 Bad Request khi MIME type không được hỗ trợ")
    void generateAttachmentUploadUrl_InvalidMime_Returns400() throws Exception {
        doThrow(new InvalidFileException("Định dạng tài liệu không được hỗ trợ: application/x-msdownload"))
                .when(minioStorageService).validateAttachmentMimeType(eq("application/x-msdownload"));

        AttachmentUploadUrlRequest request = new AttachmentUploadUrlRequest("virus.exe", 1024L, "application/x-msdownload");

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/attachments/upload-url", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ==========================================================
    // API-25: POST /api/v1/instructor/lessons/{id}/attachments
    // ==========================================================

    @Test
    @DisplayName("API-25: Lưu bản ghi tài liệu đính kèm thành công sau khi xác nhận trên MinIO (201 Created)")
    void createAttachment_Success() throws Exception {
        String storagePath = "courses/" + testCourse.getCourseId() + "/attachments/" + testLesson.getLessonId() + "/notes.pdf";
        given(minioStorageService.doesObjectExist(storagePath)).willReturn(true);
        given(minioStorageService.generateAttachmentDownloadUrl(storagePath)).willReturn("http://localhost:9000/download/notes.pdf");

        AttachmentCreateRequest request = new AttachmentCreateRequest(
                "notes.pdf",
                "application/pdf",
                1024000L,
                storagePath
        );

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/attachments", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/instructor/attachments/")))
                .andExpect(jsonPath("$.attachmentId").isNotEmpty())
                .andExpect(jsonPath("$.fileName").value("notes.pdf"))
                .andExpect(jsonPath("$.fileType").value("application/pdf"))
                .andExpect(jsonPath("$.sortOrder").value(1))
                .andExpect(jsonPath("$.downloadUrl").isNotEmpty());
    }

    @Test
    @DisplayName("API-25: Lỗi 404 Not Found khi tệp tài liệu chưa được upload lên MinIO")
    void createAttachment_MissingMinioObject_Returns404() throws Exception {
        given(minioStorageService.doesObjectExist(anyString())).willReturn(false);

        AttachmentCreateRequest request = new AttachmentCreateRequest(
                "ghost.pdf",
                "application/pdf",
                1024000L,
                "courses/ghost.pdf"
        );

        mockMvc.perform(post("/api/v1/instructor/lessons/{id}/attachments", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.RESOURCE_NOT_FOUND));
    }

    // ==========================================================
    // API-26: DELETE /api/v1/instructor/attachments/{id}
    // ==========================================================

    @Test
    @DisplayName("API-26: Xóa tài liệu đính kèm thành công khỏi CSDL và MinIO (204 No Content)")
    void deleteAttachment_Success() throws Exception {
        Attachment attachment = attachmentRepository.save(Attachment.builder()
                .lessonId(testLesson.getLessonId())
                .fileName("to_delete.pdf")
                .fileType("application/pdf")
                .fileSizeBytes(2048L)
                .storagePath("courses/del.pdf")
                .sortOrder(1)
                .build());

        mockMvc.perform(delete("/api/v1/instructor/attachments/{id}", attachment.getAttachmentId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isNoContent());

        assertThat(attachmentRepository.findById(attachment.getAttachmentId())).isEmpty();
    }

    // ==========================================================
    // GET /api/v1/instructor/lessons/{id}/attachments
    // ==========================================================

    @Test
    @DisplayName("Lấy danh sách tài liệu đính kèm của bài học thành công (200 OK)")
    void getAttachmentsByLessonId_Success() throws Exception {
        attachmentRepository.save(Attachment.builder()
                .lessonId(testLesson.getLessonId())
                .fileName("doc1.pdf")
                .fileType("application/pdf")
                .fileSizeBytes(1000L)
                .storagePath("courses/doc1.pdf")
                .sortOrder(1)
                .build());

        attachmentRepository.save(Attachment.builder()
                .lessonId(testLesson.getLessonId())
                .fileName("doc2.pdf")
                .fileType("application/pdf")
                .fileSizeBytes(2000L)
                .storagePath("courses/doc2.pdf")
                .sortOrder(2)
                .build());

        given(minioStorageService.generateAttachmentDownloadUrl(anyString())).willReturn("http://localhost:9000/download/file");

        mockMvc.perform(get("/api/v1/instructor/lessons/{id}/attachments", testLesson.getLessonId())
                        .header("X-User-Id", instructorId.toString())
                        .header("X-User-Roles", "ROLE_INSTRUCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].fileName").value("doc1.pdf"))
                .andExpect(jsonPath("$[1].fileName").value("doc2.pdf"));
    }
}
