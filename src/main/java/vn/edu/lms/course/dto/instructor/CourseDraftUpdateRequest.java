package vn.edu.lms.course.dto.instructor;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseDraftUpdateRequest {
    private String changeSummary;

    @NotNull(message = "Nội dung đề cương cập nhật không được để trống")
    private JsonNode contentPayload;
}
