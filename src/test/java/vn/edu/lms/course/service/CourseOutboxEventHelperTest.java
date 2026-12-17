package vn.edu.lms.course.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import vn.edu.lms.course.client.AuthClient;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.dto.internal.AuthUserApiResponse;
import vn.edu.lms.course.repository.OutboxEventRepository;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseOutboxEventHelperTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectProvider<AuthClient> authClientProvider;

    @Mock
    private AuthClient authClient;

    private ObjectMapper objectMapper;
    private CourseOutboxEventHelper helper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        helper = new CourseOutboxEventHelper(outboxEventRepository, objectMapper, authClientProvider);
    }

    @Test
    @DisplayName("emitCourseEvent: Làm giàu instructorEmail, instructorName và courseTitle khi AuthClient thành công")
    void emitCourseEvent_EnrichesInstructorProfile() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID instructorId = UUID.randomUUID();
        when(authClientProvider.getIfAvailable()).thenReturn(authClient);
        when(authClient.getUserById(instructorId)).thenReturn(new AuthUserApiResponse(
                true,
                new AuthUserApiResponse.AuthUserData(instructorId, "instructor@brainzone.vn", "Nguyễn Văn A", "gv_a", null)
        ));

        helper.emitCourseEvent(courseId, instructorId, "System Design", "COURSE_APPROVED", Map.of("slug", "system-design"));

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());

        OutboxEvent saved = captor.getValue();
        assertThat(saved.getEventType()).isEqualTo("COURSE_APPROVED");
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);

        JsonNode root = objectMapper.readTree(saved.getPayload());
        JsonNode payload = root.get("payload");
        assertThat(payload.get("courseTitle").asText()).isEqualTo("System Design");
        assertThat(payload.get("instructorEmail").asText()).isEqualTo("instructor@brainzone.vn");
        assertThat(payload.get("instructorName").asText()).isEqualTo("Nguyễn Văn A");
        assertThat(payload.get("slug").asText()).isEqualTo("system-design");
    }

    @Test
    @DisplayName("emitCourseEvent: Vẫn lưu OutboxEvent an toàn (fail-open) nếu AuthClient lỗi")
    void emitCourseEvent_AuthClientThrows_StillSavesEvent() throws Exception {
        UUID courseId = UUID.randomUUID();
        UUID instructorId = UUID.randomUUID();
        when(authClientProvider.getIfAvailable()).thenReturn(authClient);
        when(authClient.getUserById(instructorId)).thenThrow(new RuntimeException("Connection refused"));

        helper.emitCourseEvent(courseId, instructorId, "System Design", "COURSE_REJECTED", Map.of("reason", "Thiếu video"));

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());

        JsonNode payload = objectMapper.readTree(captor.getValue().getPayload()).get("payload");
        assertThat(payload.get("courseTitle").asText()).isEqualTo("System Design");
        assertThat(payload.get("reason").asText()).isEqualTo("Thiếu video");
        assertThat(payload.has("instructorEmail")).isFalse();
    }
}
