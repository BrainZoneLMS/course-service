package vn.edu.lms.course.service;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vn.edu.lms.course.config.MinioConfig;
import vn.edu.lms.course.exception.InvalidFileException;
import vn.edu.lms.course.exception.StorageException;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Service quản lý lưu trữ đối tượng MinIO S3 Object Storage.
 * Chịu trách nhiệm sinh Pre-signed PUT/GET URL, kiểm tra MIME type và bảo mật học liệu video.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    /**
     * Thời gian sống mặc định của Pre-signed URL xem video học liệu: 20 phút (nằm trong ngưỡng 15 - 30 phút per BR-STREAM-01).
     */
    public static final int DEFAULT_VIDEO_TTL_MINUTES = 20;

    /**
     * Thời gian sống mặc định của Pre-signed URL tải tài liệu đính kèm: 15 phút.
     */
    public static final int DEFAULT_ATTACHMENT_TTL_MINUTES = 15;

    /**
     * Thời gian sống mặc định của Pre-signed URL tải lên trực tiếp (PUT): 15 phút.
     */
    public static final int DEFAULT_UPLOAD_TTL_MINUTES = 15;

    private static final Set<String> ALLOWED_VIDEO_MIME_TYPES = Set.of(
            "video/mp4",
            "video/webm",
            "video/quicktime",
            "video/x-matroska"
    );

    private static final Set<String> ALLOWED_ATTACHMENT_MIME_TYPES = Set.of(
            "application/pdf",
            "application/zip",
            "application/x-zip-compressed",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "image/png",
            "image/jpeg"
    );

    /**
     * Sinh Pre-signed URL phương thức PUT để client upload trực tiếp lên MinIO.
     *
     * @param objectKey     Đường dẫn định danh object trong bucket (storage_path)
     * @param expiryMinutes Thời hạn hợp lệ tính bằng phút
     * @return Pre-signed PUT URL
     */
    public String generatePresignedUploadUrl(String objectKey, int expiryMinutes) {
        log.info("Generating pre-signed upload URL for object: {}, expiry: {} mins", objectKey, expiryMinutes);
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.PUT)
                            .bucket(minioConfig.getBucketName())
                            .object(objectKey)
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to generate pre-signed upload URL for object: {}", objectKey, e);
            throw new StorageException("Không thể tạo Pre-signed upload URL cho đối tượng: " + objectKey, e);
        }
    }

    /**
     * Sinh Pre-signed URL phương thức GET để xem hoặc tải xuống tệp tin.
     *
     * @param objectKey     Đường dẫn định danh object trong bucket
     * @param expiryMinutes Thời hạn hợp lệ tính bằng phút
     * @return Pre-signed GET URL
     */
    public String generatePresignedDownloadUrl(String objectKey, int expiryMinutes) {
        log.debug("Generating pre-signed download URL for object: {}, expiry: {} mins", objectKey, expiryMinutes);
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(minioConfig.getBucketName())
                            .object(objectKey)
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to generate pre-signed download URL for object: {}", objectKey, e);
            throw new StorageException("Không thể tạo Pre-signed download URL cho đối tượng: " + objectKey, e);
        }
    }

    /**
     * Sinh Pre-signed URL bảo mật để stream video học liệu (BR-STREAM-01) với TTL 20 phút.
     *
     * @param objectKey Đường dẫn video object trong bucket
     * @return Pre-signed GET URL ngắn hạn
     */
    public String generateVideoStreamingUrl(String objectKey) {
        return generatePresignedDownloadUrl(objectKey, DEFAULT_VIDEO_TTL_MINUTES);
    }

    /**
     * Sinh Pre-signed URL tải tài liệu học tập đính kèm với TTL 15 phút.
     *
     * @param objectKey Đường dẫn tài liệu object trong bucket
     * @return Pre-signed GET URL ngắn hạn
     */
    public String generateAttachmentDownloadUrl(String objectKey) {
        return generatePresignedDownloadUrl(objectKey, DEFAULT_ATTACHMENT_TTL_MINUTES);
    }

    /**
     * Xóa một đối tượng trong bucket MinIO.
     *
     * @param objectKey Đường dẫn object cần xóa
     */
    public void deleteObject(String objectKey) {
        log.info("Deleting object from MinIO bucket {}: {}", minioConfig.getBucketName(), objectKey);
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(minioConfig.getBucketName())
                            .object(objectKey)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to delete object from MinIO: {}", objectKey, e);
            throw new StorageException("Không thể xóa đối tượng khỏi hệ thống lưu trữ: " + objectKey, e);
        }
    }

    /**
     * Kiểm tra xem đối tượng có tồn tại trong bucket MinIO hay không.
     *
     * @param objectKey Đường dẫn object
     * @return true nếu đối tượng tồn tại, false nếu không tồn tại
     */
    public boolean doesObjectExist(String objectKey) {
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(minioConfig.getBucketName())
                            .object(objectKey)
                            .build()
            );
            return true;
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) {
                return false;
            }
            log.error("MinIO error while checking object existence: {}", objectKey, e);
            throw new StorageException("Lỗi kiểm tra sự tồn tại của đối tượng: " + objectKey, e);
        } catch (Exception e) {
            log.error("Unexpected error checking object existence: {}", objectKey, e);
            throw new StorageException("Lỗi không xác định khi kiểm tra đối tượng: " + objectKey, e);
        }
    }

    /**
     * Kiểm tra định dạng MIME type của video tải lên có thuộc danh sách cho phép hay không.
     *
     * @param contentType MIME type (ví dụ: video/mp4)
     */
    public void validateVideoMimeType(String contentType) {
        if (!isAllowedVideoMimeType(contentType)) {
            log.warn("Invalid video MIME type rejected: {}", contentType);
            throw new InvalidFileException("Định dạng video không được hỗ trợ: " + contentType +
                    ". Các định dạng cho phép: mp4, webm, quicktime, mkv.");
        }
    }

    /**
     * Kiểm tra định dạng MIME type của tài liệu đính kèm có thuộc danh sách cho phép hay không.
     *
     * @param contentType MIME type (ví dụ: application/pdf)
     */
    public void validateAttachmentMimeType(String contentType) {
        if (!isAllowedAttachmentMimeType(contentType)) {
            log.warn("Invalid attachment MIME type rejected: {}", contentType);
            throw new InvalidFileException("Định dạng tài liệu không được hỗ trợ: " + contentType +
                    ". Các định dạng cho phép: pdf, zip, docx, doc, png, jpg.");
        }
    }

    public boolean isAllowedVideoMimeType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        return ALLOWED_VIDEO_MIME_TYPES.contains(contentType.trim().toLowerCase(Locale.ROOT));
    }

    public boolean isAllowedAttachmentMimeType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        return ALLOWED_ATTACHMENT_MIME_TYPES.contains(contentType.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Xây dựng đường dẫn lưu trữ chuẩn hóa cho video bài học:
     * courses/{courseId}/lessons/{lessonId}/{randomUUID}.{ext}
     */
    public String buildLessonVideoObjectKey(UUID courseId, UUID lessonId, String originalFilename) {
        String extension = extractExtension(originalFilename);
        return String.format("courses/%s/lessons/%s/%s%s", courseId, lessonId, UUID.randomUUID(), extension);
    }

    /**
     * Xây dựng đường dẫn lưu trữ chuẩn hóa cho tài liệu bài học:
     * courses/{courseId}/attachments/{lessonId}/{randomUUID}_{filename}
     */
    public String buildAttachmentObjectKey(UUID courseId, UUID lessonId, String originalFilename) {
        String sanitizedName = originalFilename != null ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_") : "file";
        return String.format("courses/%s/attachments/%s/%s_%s", courseId, lessonId, UUID.randomUUID().toString().substring(0, 8), sanitizedName);
    }

    /**
     * Xây dựng đường dẫn lưu trữ chuẩn hóa cho thumbnail khóa học:
     * courses/{courseId}/thumbnails/{randomUUID}.{ext}
     */
    public String buildThumbnailObjectKey(UUID courseId, String originalFilename) {
        String extension = extractExtension(originalFilename);
        return String.format("courses/%s/thumbnails/%s%s", courseId, UUID.randomUUID(), extension);
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf("."));
    }
}
