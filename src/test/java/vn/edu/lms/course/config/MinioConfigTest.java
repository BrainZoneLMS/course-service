package vn.edu.lms.course.config;

import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class MinioConfigTest {

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioConfig minioConfig;

    @Test
    void testMinioClientBean_IsNotNull() {
        assertNotNull(minioClient, "MinioClient bean phải được Spring container khởi tạo thành công");
        assertEquals("test-bucket", minioConfig.getBucketName());
    }
}
