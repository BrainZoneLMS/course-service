package vn.edu.lms.course.dto.instructor;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseDraftSubmitReviewRequest {
    @NotBlank(message = "Tóm tắt thay đổi nộp duyệt không được để trống")
    private String changeSummary;
}
