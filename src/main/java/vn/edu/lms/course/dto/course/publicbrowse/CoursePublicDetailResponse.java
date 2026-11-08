package vn.edu.lms.course.dto.course.publicbrowse;

import com.fasterxml.jackson.annotation.JsonIgnore;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.LearningMode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CoursePublicDetailResponse(
        UUID id,
        String title,
        String slug,
        String shortDescription,
        String description,
        String thumbnailUrl,
        String trailerVideoUrl,
        BigDecimal price,
        Boolean isFree,
        CourseLevel level,
        LearningMode learningMode,
        Integer estimatedDurationHours,
        String language,
        List<String> whatYouWillLearn,
        List<String> skillsGained,
        List<String> toolsUsed,
        List<String> prerequisites,
        Integer totalChapters,
        Integer totalLessons,
        Integer totalDurationSeconds,
        Integer enrolledCount,
        BigDecimal ratingAvg,
        Integer ratingCount,
        OffsetDateTime publishedAt,
        UUID instructorId,
        CategorySummaryResponse category,
        List<PublicChapterResponse> chapters
) {
    @JsonIgnore
    public UUID courseId() {
        return id;
    }

    @JsonIgnore
    public UUID getCourseId() {
        return id;
    }
}
