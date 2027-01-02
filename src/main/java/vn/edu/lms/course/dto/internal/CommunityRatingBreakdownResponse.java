package vn.edu.lms.course.dto.internal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Phản hồi nội bộ từ community-service cho tổng hợp điểm đánh giá khóa học.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommunityRatingBreakdownResponse(
        UUID courseId,
        Double ratingAvg,
        Long totalReviews
) {
}
