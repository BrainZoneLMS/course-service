package vn.edu.lms.course.controller;

import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
public class PingController {

    private final MinioClient minioClient;
    private final DataSource dataSource;

    @Value("${server.port:8082}")
    private int port;

    @Value("${spring.threads.virtual.enabled:false}")
    private boolean virtualThreadsEnabled;

    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "course-service");
        response.put("status", "UP");
        response.put("port", port);
        response.put("virtualThreadsEnabled", virtualThreadsEnabled);
        response.put("isVirtualThread", Thread.currentThread().isVirtual());

        // Kiểm tra kết nối CSDL PostgreSQL
        String dbStatus = "DISCONNECTED";
        try (Connection conn = dataSource.getConnection()) {
            if (conn.isValid(2)) {
                dbStatus = "CONNECTED (" + conn.getMetaData().getDatabaseProductName() + " " + conn.getMetaData().getDatabaseProductVersion() + ")";
            }
        } catch (Exception e) {
            dbStatus = "ERROR: " + e.getMessage();
        }
        response.put("database", dbStatus);

        // Kiểm tra kết nối MinIO Client
        String minioStatus = "INITIALIZED";
        if (minioClient != null) {
            minioStatus = "INITIALIZED (" + minioClient.toString() + ")";
        }
        response.put("minio", minioStatus);

        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }
}
