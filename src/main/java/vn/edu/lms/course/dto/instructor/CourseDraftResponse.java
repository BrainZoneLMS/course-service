package vn.edu.lms.course.dto.instructor;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Value;
import vn.edu.lms.course.domain.enums.DraftStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

@Value
@Builder
public class CourseDraftResponse {
    UUID draftId;
    UUID courseId;
    UUID instructorId;
    DraftStatus status;
    String changeSummary;
    JsonNode contentPayload;
    String rejectionReason;
    UUID reviewedBy;
    OffsetDateTime reviewedAt;
    OffsetDateTime submittedAt;
    OffsetDateTime expiresAt;
    OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
}
