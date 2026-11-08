package vn.edu.lms.course.service;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.edu.lms.course.config.MinioConfig;
import vn.edu.lms.course.exception.InvalidFileException;
import vn.edu.lms.course.exception.StorageException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MinioStorageServiceTest {

    @Mock
    private MinioClient minioClient;

    @Mock
    private MinioConfig minioConfig;

    private MinioStorageService storageService;

    private final String testBucket = "lms-course-media";

    @BeforeEach
    void setUp() {
        storageService = new MinioStorageService(minioClient, minioConfig);
    }

    @Test
    @DisplayName("Sinh Pre-signed PUT URL thành công")
    void generatePresignedUploadUrl_Success() throws Exception {
        given(minioConfig.getBucketName()).willReturn(testBucket);
        String expectedUrl = "http://localhost:9000/lms-course-media/upload-test?token=abc";
        given(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class))).willReturn(expectedUrl);

        String result = storageService.generatePresignedUploadUrl("courses/test/video.mp4", 15);

        assertThat(result).isEqualTo(expectedUrl);
        verify(minioClient).getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class));
    }

    @Test
    @DisplayName("Sinh Pre-signed GET URL xem video với TTL 20 phút thành công (BR-STREAM-01)")
    void generateVideoStreamingUrl_Success() throws Exception {
        given(minioConfig.getBucketName()).willReturn(testBucket);
        String expectedUrl = "http://localhost:9000/lms-course-media/stream-test?token=xyz";
        given(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class))).willReturn(expectedUrl);

        String result = storageService.generateVideoStreamingUrl("courses/123/video.mp4");

        assertThat(result).isEqualTo(expectedUrl);
    }

    @Test
    @DisplayName("Ném StorageException khi MinioClient gặp sự cố")
    void generatePresignedUploadUrl_WhenMinioFails_ThrowsStorageException() throws Exception {
        given(minioConfig.getBucketName()).willReturn(testBucket);
        given(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .willThrow(new RuntimeException("Connection refused"));

        assertThatThrownBy(() -> storageService.generatePresignedUploadUrl("test.mp4", 10))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("Không thể tạo Pre-signed upload URL");
    }

    @Test
    @DisplayName("Xóa đối tượng thành công")
    void deleteObject_Success() throws Exception {
        given(minioConfig.getBucketName()).willReturn(testBucket);

        storageService.deleteObject("courses/123/old-video.mp4");

        ArgumentCaptor<RemoveObjectArgs> captor = ArgumentCaptor.forClass(RemoveObjectArgs.class);
        verify(minioClient).removeObject(captor.capture());
        assertThat(captor.getValue().object()).isEqualTo("courses/123/old-video.mp4");
        assertThat(captor.getValue().bucket()).isEqualTo(testBucket);
    }

    @Test
    @DisplayName("Kiểm tra MIME type video hợp lệ")
    void validateVideoMimeType_Valid() {
        storageService.validateVideoMimeType("video/mp4");
        storageService.validateVideoMimeType("video/webm");
        storageService.validateVideoMimeType("video/quicktime");
    }

    @Test
    @DisplayName("Ném InvalidFileException khi MIME type video không hợp lệ")
    void validateVideoMimeType_Invalid_ThrowsException() {
        assertThatThrownBy(() -> storageService.validateVideoMimeType("application/pdf"))
                .isInstanceOf(InvalidFileException.class)
                .hasMessageContaining("Định dạng video không được hỗ trợ");
    }

    @Test
    @DisplayName("Kiểm tra MIME type tài liệu đính kèm hợp lệ")
    void validateAttachmentMimeType_Valid() {
        storageService.validateAttachmentMimeType("application/pdf");
        storageService.validateAttachmentMimeType("application/zip");
        storageService.validateAttachmentMimeType("image/png");
    }

    @Test
    @DisplayName("Ném InvalidFileException khi MIME type tài liệu không hợp lệ")
    void validateAttachmentMimeType_Invalid_ThrowsException() {
        assertThatThrownBy(() -> storageService.validateAttachmentMimeType("application/x-msdownload"))
                .isInstanceOf(InvalidFileException.class)
                .hasMessageContaining("Định dạng tài liệu không được hỗ trợ");
    }

    @Test
    @DisplayName("Tạo đường dẫn video object key chuẩn định dạng")
    void buildLessonVideoObjectKey_FormatsCorrectly() {
        UUID courseId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();

        String key = storageService.buildLessonVideoObjectKey(courseId, lessonId, "intro.mp4");

        assertThat(key).startsWith("courses/" + courseId + "/lessons/" + lessonId + "/");
        assertThat(key).endsWith(".mp4");
    }
}
