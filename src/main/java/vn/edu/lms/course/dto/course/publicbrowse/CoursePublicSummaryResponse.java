package vn.edu.lms.course.dto.course.publicbrowse;

import vn.edu.lms.course.domain.enums.CourseLevel;

import java.math.BigDecimal;
import java.util.UUID;

public record CoursePublicSummaryResponse(
        UUID id,
        String title,
        String slug,
        String headline,
        String thumbnailUrl,
        BigDecimal price,
        BigDecimal originalPrice,
        Boolean isFree,
        CourseLevel level,
        BigDecimal rating,
        Integer totalReviews,
        InstructorSummaryResponse instructor,
        CategorySummaryResponse category
) {}
