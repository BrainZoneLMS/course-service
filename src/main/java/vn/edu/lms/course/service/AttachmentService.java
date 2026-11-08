package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.attachment.AttachmentCreateRequest;
import vn.edu.lms.course.dto.attachment.AttachmentResponse;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlRequest;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlResponse;

import java.util.List;
import java.util.UUID;

public interface AttachmentService {

    /**
     * API-24: Xin Pre-signed PUT URL upload tài liệu đính kèm.
     */
    AttachmentUploadUrlResponse generateAttachmentUploadUrl(UUID lessonId, UUID instructorId, AttachmentUploadUrlRequest request);

    /**
     * API-25: Tạo bản ghi metadata tài liệu đính kèm sau khi upload.
     */
    AttachmentResponse createAttachment(UUID lessonId, UUID instructorId, AttachmentCreateRequest request);

    /**
     * API-26: Xóa tài liệu đính kèm khỏi CSDL và MinIO.
     */
    void deleteAttachment(UUID attachmentId, UUID instructorId);

    /**
     * Lấy danh sách tài liệu đính kèm của bài học.
     */
    List<AttachmentResponse> getAttachmentsByLessonId(UUID lessonId, UUID instructorId);
}
