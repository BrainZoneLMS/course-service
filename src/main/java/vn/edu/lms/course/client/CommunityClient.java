package vn.edu.lms.course.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import vn.edu.lms.course.dto.internal.CommunityRatingBreakdownResponse;

import java.util.UUID;

/**
 * OpenFeign client gọi community-service để lấy tổng hợp điểm đánh giá khóa học.
 * Không khai báo fallback trả về 0.0 nhằm tránh ghi đè sai rating_avg khi community-service tạm bận.
 */
@FeignClient(
        name = "community-service",
        url = "${app.services.community-url:http://localhost:8085}"
)
public interface CommunityClient {

    @GetMapping("/internal/reviews/courses/{courseId}/breakdown")
    CommunityRatingBreakdownResponse getCourseRatingBreakdown(@PathVariable("courseId") UUID courseId);
}
