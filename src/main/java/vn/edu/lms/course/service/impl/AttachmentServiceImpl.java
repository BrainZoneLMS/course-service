package vn.edu.lms.course.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Attachment;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.dto.attachment.AttachmentCreateRequest;
import vn.edu.lms.course.dto.attachment.AttachmentResponse;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlRequest;
import vn.edu.lms.course.dto.attachment.AttachmentUploadUrlResponse;
import vn.edu.lms.course.exception.*;
import vn.edu.lms.course.repository.AttachmentRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.AttachmentService;
import vn.edu.lms.course.service.MinioStorageService;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentServiceImpl implements AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final LessonRepository lessonRepository;
    private final ChapterRepository chapterRepository;
    private final CourseRepository courseRepository;
    private final MinioStorageService minioStorageService;

    private static final long MAX_ATTACHMENT_SIZE_BYTES = 50L * 1024 * 1024; // 50 MB

    @Override
    @Transactional
    public AttachmentUploadUrlResponse generateAttachmentUploadUrl(UUID lessonId, UUID instructorId, AttachmentUploadUrlRequest request) {
        log.info("Generating attachment upload URL for lesson {}: file='{}'", lessonId, request.fileName());

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        if (request.fileSizeBytes() > MAX_ATTACHMENT_SIZE_BYTES) {
            throw new InvalidFileException(CourseErrorCode.FILE_SIZE_EXCEEDED, "Kích thước tài liệu vượt quá giới hạn tối đa 50MB");
        }

        minioStorageService.validateAttachmentMimeType(request.fileType());

        String storageKey = minioStorageService.buildAttachmentObjectKey(course.getCourseId(), lessonId, request.fileName());
        String uploadUrl = minioStorageService.generatePresignedUploadUrl(storageKey, 15);

        return new AttachmentUploadUrlResponse(uploadUrl, storageKey, 900);
    }

    @Override
    @Transactional
    public AttachmentResponse createAttachment(UUID lessonId, UUID instructorId, AttachmentCreateRequest request) {
        log.info("Creating attachment record for lesson {}: file='{}'", lessonId, request.fileName());

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        boolean exists = minioStorageService.doesObjectExist(request.storagePath());
        if (!exists) {
            throw new ResourceNotFoundException(CourseErrorCode.RESOURCE_NOT_FOUND,
                    "Tệp tài liệu chưa được tải lên hoặc không tồn tại trên hệ thống lưu trữ: " + request.storagePath());
        }

        long count = attachmentRepository.countByLessonId(lessonId);
        int sortOrder = (int) count + 1;

        Attachment attachment = Attachment.builder()
                .lessonId(lessonId)
                .fileName(request.fileName())
                .fileType(request.fileType())
                .fileSizeBytes(request.fileSizeBytes())
                .storagePath(request.storagePath())
                .sortOrder(sortOrder)
                .build();

        Attachment saved = attachmentRepository.saveAndFlush(attachment);
        String downloadUrl = minioStorageService.generateAttachmentDownloadUrl(saved.getStoragePath());

        return new AttachmentResponse(
                saved.getAttachmentId(),
                saved.getLessonId(),
                saved.getFileName(),
                saved.getFileType(),
                saved.getFileSizeBytes(),
                saved.getStoragePath(),
                downloadUrl,
                saved.getSortOrder(),
                saved.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public void deleteAttachment(UUID attachmentId, UUID instructorId) {
        log.info("Deleting attachment {}", attachmentId);

        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> ResourceNotFoundException.attachment(attachmentId));

        Lesson lesson = lessonRepository.findById(attachment.getLessonId())
                .orElseThrow(() -> ResourceNotFoundException.lesson(attachment.getLessonId()));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        try {
            minioStorageService.deleteObject(attachment.getStoragePath());
        } catch (Exception e) {
            log.warn("Failed to delete attachment from MinIO: {}", attachment.getStoragePath(), e);
        }

        attachmentRepository.delete(attachment);
        log.info("Successfully deleted attachment {}", attachmentId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> getAttachmentsByLessonId(UUID lessonId, UUID instructorId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);

        return attachmentRepository.findByLessonIdOrderBySortOrderAsc(lessonId).stream()
                .map(att -> new AttachmentResponse(
                        att.getAttachmentId(),
                        att.getLessonId(),
                        att.getFileName(),
                        att.getFileType(),
                        att.getFileSizeBytes(),
                        att.getStoragePath(),
                        minioStorageService.generateAttachmentDownloadUrl(att.getStoragePath()),
                        att.getSortOrder(),
                        att.getCreatedAt()
                ))
                .toList();
    }

    private Course findCourseAndVerifyOwnership(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (!course.getInstructorId().equals(instructorId)) {
            throw new NotCourseOwnerException(instructorId, courseId);
        }
        return course;
    }

    private void verifyCourseNotLocked(Course course) {
        if (course.getStatus() == CourseStatus.PENDING_REVIEW) {
            throw new ConflictException(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW,
                    "Khóa học đang trong quá trình xét duyệt kiểm duyệt (PENDING_REVIEW), không thể chỉnh sửa đề cương.");
        }
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            throw new ConflictException(CourseErrorCode.COURSE_ALREADY_PUBLISHED_USE_DRAFT,
                    "Khóa học đã xuất bản (PUBLISHED). Để chỉnh sửa, vui lòng khởi tạo bản nháp song song (Shadow Draft) qua API POST /api/v1/instructor/courses/{id}/shadow-draft.");
        }
    }
}
