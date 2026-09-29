package vn.edu.lms.course.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseInternalResponse {
    private UUID courseId;
    private UUID instructorId;
    private UUID categoryId;
    private String title;
    private String slug;
    private BigDecimal price;
    private Boolean isFree;
    private CourseLevel level;
    private LearningMode learningMode;
    private CourseStatus status;
    private Integer totalChapters;
    private Integer totalLessons;
    private Integer totalDurationSeconds;
    private BigDecimal ratingAvg;
    private Integer enrolledCount;
}
