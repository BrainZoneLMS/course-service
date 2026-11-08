package vn.edu.lms.course.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GlobalExceptionHandlerTest.TestExceptionController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @RestController
    static class TestExceptionController {

        @GetMapping("/test/not-found")
        public void triggerNotFound() {
            throw ResourceNotFoundException.course(UUID.fromString("11111111-1111-1111-1111-111111111111"));
        }

        @GetMapping("/test/forbidden")
        public void triggerForbidden() {
            throw new NotCourseOwnerException(UUID.randomUUID(), UUID.randomUUID());
        }

        @GetMapping("/test/conflict-draft")
        public void triggerConflictDraft() {
            throw new ShadowDraftAlreadyExistsException(UUID.randomUUID());
        }

        @GetMapping("/test/business-rule")
        public void triggerBusinessRule() {
            throw new BusinessRuleViolationException("BR-COURSE-01", "Khóa học phải có ít nhất 1 chương và 1 bài học.");
        }

        @GetMapping("/test/optimistic-lock")
        public void triggerOptimisticLock() {
            throw new OptimisticLockingFailureException("Version mismatch");
        }

        @GetMapping("/test/invalid-file")
        public void triggerInvalidFile() {
            throw new InvalidFileException("Định dạng file không hợp lệ");
        }

        @GetMapping("/test/storage-error")
        public void triggerStorageError() {
            throw new StorageException("Lỗi kết nối MinIO");
        }

        @GetMapping("/test/property-reference")
        public void triggerPropertyReference() {
            throw new org.springframework.data.mapping.PropertyReferenceException(
                    "fakeProp",
                    org.springframework.data.util.TypeInformation.of(String.class),
                    java.util.List.of()
            );
        }
    }

    @Test
    @DisplayName("Bắt ResourceNotFoundException trả về HTTP 404 và ProblemDetail chuẩn")
    void handleNotFound_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/not-found")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.COURSE_NOT_FOUND))
                .andExpect(jsonPath("$.type").value("https://lms.edu.vn/errors/not-found"));
    }

    @Test
    @DisplayName("Bắt NotCourseOwnerException trả về HTTP 403 Forbidden")
    void handleForbidden_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/forbidden")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.NOT_COURSE_OWNER))
                .andExpect(jsonPath("$.type").value("https://lms.edu.vn/errors/forbidden"));
    }

    @Test
    @DisplayName("Bắt ShadowDraftAlreadyExistsException trả về HTTP 409 Conflict")
    void handleShadowDraftConflict_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/conflict-draft")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.SHADOW_DRAFT_ALREADY_EXISTS));
    }

    @Test
    @DisplayName("Bắt BusinessRuleViolationException trả về HTTP 422 Unprocessable Entity kèm ruleCode")
    void handleBusinessRuleViolation_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/business-rule")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Business Rule Violation"))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.BUSINESS_RULE_VIOLATION))
                .andExpect(jsonPath("$.ruleCode").value("BR-COURSE-01"));
    }

    @Test
    @DisplayName("Bắt OptimisticLockingFailureException trả về HTTP 409 Conflict")
    void handleOptimisticLock_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/optimistic-lock")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Optimistic Lock Conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.OPTIMISTIC_LOCK_CONFLICT));
    }

    @Test
    @DisplayName("Bắt InvalidFileException trả về HTTP 400 Bad Request")
    void handleInvalidFile_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/invalid-file")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid File Type"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.INVALID_FILE_TYPE));
    }

    @Test
    @DisplayName("Bắt StorageException trả về HTTP 500 Internal Server Error")
    void handleStorageError_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/storage-error")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Storage Error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.STORAGE_ERROR));
    }

    @Test
    @DisplayName("Bắt PropertyReferenceException trả về HTTP 400 Bad Request và ProblemDetail chuẩn")
    void handlePropertyReferenceException_ReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/test/property-reference")
                        .accept(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED))
                .andExpect(jsonPath("$.invalidProperty").value("fakeProp"));
    }
}
