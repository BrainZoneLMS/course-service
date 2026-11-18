package vn.edu.lms.course.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import vn.edu.lms.course.domain.enums.DraftStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "course_drafts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "draft_id", updatable = false, nullable = false)
    private UUID draftId;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "instructor_id", nullable = false)
    private UUID instructorId; // Logical FK -> auth_db.users

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private DraftStatus status = DraftStatus.DRAFT_IN_PROGRESS;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content_payload", nullable = false, columnDefinition = "jsonb")
    private String contentPayload;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "reviewed_by")
    private UUID reviewedBy; // Logical FK -> auth_db.users (Admin)

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
