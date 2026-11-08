package vn.edu.lms.course.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.dto.attachment.AttachmentCreateRequest;
import vn.edu.lms.course.dto.attachment.AttachmentResponse;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlRequest;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlResponse;
import vn.edu.lms.course.security.aop.CheckCourseOwnership;
import vn.edu.lms.course.security.aop.CheckCourseOwnership.ResourceType;
import vn.edu.lms.course.service.AttachmentService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/instructor")
@RequiredArgsConstructor
@Validated
public class InstructorAttachmentController {

    private final AttachmentService attachmentService;

    // POST /api/v1/instructor/lessons/{id}/attachments/upload-url (API-24)
    @PostMapping("/lessons/{id}/attachments/upload-url")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<AttachmentUploadUrlResponse> generateAttachmentUploadUrl(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody AttachmentUploadUrlRequest request
    ) {
        log.info("Instructor {} requesting attachment upload URL for lesson {}: file='{}'", instructorId, id, request.fileName());
        AttachmentUploadUrlResponse response = attachmentService.generateAttachmentUploadUrl(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // POST /api/v1/instructor/lessons/{id}/attachments (API-25)
    @PostMapping("/lessons/{id}/attachments")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<AttachmentResponse> createAttachment(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody AttachmentCreateRequest request
    ) {
        log.info("Instructor {} creating attachment for lesson {}: file='{}'", instructorId, id, request.fileName());
        AttachmentResponse response = attachmentService.createAttachment(id, instructorId, request);
        URI location = URI.create("/api/v1/instructor/attachments/" + response.attachmentId());
        return ResponseEntity.created(location).body(response);
    }

    // DELETE /api/v1/instructor/attachments/{id} (API-26)
    @DeleteMapping("/attachments/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.ATTACHMENT, idParamName = "id")
    public ResponseEntity<Void> deleteAttachment(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} deleting attachment {}", instructorId, id);
        attachmentService.deleteAttachment(id, instructorId);
        return ResponseEntity.noContent().build();
    }

    // GET /api/v1/instructor/lessons/{id}/attachments
    @GetMapping("/lessons/{id}/attachments")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<List<AttachmentResponse>> getAttachmentsByLessonId(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} listing attachments for lesson {}", instructorId, id);
        List<AttachmentResponse> response = attachmentService.getAttachmentsByLessonId(id, instructorId);
        return ResponseEntity.ok(response);
    }
}
