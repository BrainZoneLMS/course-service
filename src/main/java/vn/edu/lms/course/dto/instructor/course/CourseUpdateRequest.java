package vn.edu.lms.course.dto.instructor.course;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.LearningMode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CourseUpdateRequest(
        @Size(max = 255, message = "Tiêu đề khóa học không được vượt quá 255 ký tự")
        String title,

        UUID categoryId,

        CourseLevel level,

        LearningMode learningMode,

        @Size(max = 500, message = "Mô tả ngắn không được vượt quá 500 ký tự")
        String shortDescription,

        String description,

        @Size(max = 255, message = "Đường dẫn thumbnail không được vượt quá 255 ký tự")
        String thumbnailUrl,

        @Size(max = 500, message = "Đường dẫn trailer video không được vượt quá 500 ký tự")
        String trailerVideoUrl,

        @Min(value = 0, message = "Giá khóa học không được âm")
        BigDecimal price,

        Boolean isFree,

        Integer estimatedDurationHours,

        String language,

        List<String> whatYouWillLearn,
        List<String> skillsGained,
        List<String> toolsUsed,
        List<String> prerequisites
) {}
