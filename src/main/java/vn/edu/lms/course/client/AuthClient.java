package vn.edu.lms.course.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.edu.lms.course.dto.internal.AuthUserApiResponse;

import java.util.UUID;

/**
 * OpenFeign client kết nối tới auth-service để tra cứu thông tin email và tên giảng viên.
 */
@FeignClient(
        name = "auth-service",
        url = "${app.services.auth-url:http://localhost:8081}",
        fallback = AuthClientFallback.class
)
public interface AuthClient {

    @GetMapping("/internal/users/{userId}")
    AuthUserApiResponse getUserById(@PathVariable("userId") UUID userId);
}
