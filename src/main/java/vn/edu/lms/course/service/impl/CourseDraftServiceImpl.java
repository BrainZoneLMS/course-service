package vn.edu.lms.course.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.CourseDraft;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.DraftStatus;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.dto.instructor.CourseDraftResponse;
import vn.edu.lms.course.dto.instructor.CourseDraftSubmitReviewRequest;
import vn.edu.lms.course.dto.instructor.CourseDraftUpdateRequest;
import vn.edu.lms.course.dto.instructor.payload.CourseDraftSnapshotPayload;
import vn.edu.lms.course.exception.*;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseDraftRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.repository.OutboxEventRepository;
import vn.edu.lms.course.service.CourseDraftService;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseDraftServiceImpl implements CourseDraftService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final CourseDraftRepository courseDraftRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    private static final List<DraftStatus> ACTIVE_STATUSES = List.of(
            DraftStatus.DRAFT_IN_PROGRESS,
            DraftStatus.PENDING_UPDATE,
            DraftStatus.REJECTED
    );

    @Override
    @Transactional
    public CourseDraftResponse createShadowDraft(UUID courseId, UUID instructorId) {
        log.info("Creating shadow draft for course {}, instructor {}", courseId, instructorId);

        Course course = findCourseAndVerifyOwnership(courseId, instructorId);

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("BR-COURSE-04",
                    "Chỉ có thể tạo bản nháp song song cho khóa học đã xuất bản (PUBLISHED)");
        }

        if (courseDraftRepository.existsByCourseIdAndStatusIn(courseId, ACTIVE_STATUSES)) {
            throw new ShadowDraftAlreadyExistsException(courseId);
        }

        // Tạo Snapshot live course structure
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        List<UUID> chapterIds = chapters.stream().map(Chapter::getChapterId).toList();
        List<Lesson> lessons = chapterIds.isEmpty() ? List.of() :
                lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds);

        Map<UUID, List<Lesson>> lessonMap = lessons.stream()
                .collect(Collectors.groupingBy(Lesson::getChapterId));

        CourseDraftSnapshotPayload snapshot = buildSnapshotPayload(course, chapters, lessonMap);
        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Lỗi tuần tự hóa snapshot đề cương", e);
        }

        CourseDraft draft = CourseDraft.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .status(DraftStatus.DRAFT_IN_PROGRESS)
                .contentPayload(payloadJson)
                .build();

        CourseDraft saved = courseDraftRepository.saveAndFlush(draft);
        log.info("Successfully created shadow draft id={} for course {}", saved.getDraftId(), courseId);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDraftResponse getShadowDraft(UUID courseId, UUID instructorId) {
        findCourseAndVerifyOwnership(courseId, instructorId);

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatusIn(courseId, ACTIVE_STATUSES)
                .orElseThrow(() -> ResourceNotFoundException.draft(courseId));

        return mapToResponse(draft);
    }

    @Override
    @Transactional
    public CourseDraftResponse updateShadowDraft(UUID courseId, UUID instructorId, CourseDraftUpdateRequest request) {
        findCourseAndVerifyOwnership(courseId, instructorId);

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatusIn(courseId, ACTIVE_STATUSES)
                .orElseThrow(() -> ResourceNotFoundException.draft(courseId));

        if (draft.getStatus() == DraftStatus.PENDING_UPDATE) {
            throw new ConflictException(CourseErrorCode.SHADOW_DRAFT_LOCKED,
                    "Bản nháp đang trong trạng thái chờ Admin duyệt (PENDING_UPDATE), không thể chỉnh sửa");
        }

        if (request.getChangeSummary() != null) {
            draft.setChangeSummary(request.getChangeSummary());
        }

        if (request.getContentPayload() != null) {
            try {
                draft.setContentPayload(objectMapper.writeValueAsString(request.getContentPayload()));
            } catch (JsonProcessingException e) {
                throw new RuntimeException("Lỗi chuyển đổi JSON payload bản nháp", e);
            }
        }

        CourseDraft saved = courseDraftRepository.saveAndFlush(draft);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public void discardShadowDraft(UUID courseId, UUID instructorId) {
        findCourseAndVerifyOwnership(courseId, instructorId);

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatusIn(courseId, ACTIVE_STATUSES)
                .orElseThrow(() -> ResourceNotFoundException.draft(courseId));

        if (draft.getStatus() == DraftStatus.PENDING_UPDATE) {
            throw new ConflictException(CourseErrorCode.SHADOW_DRAFT_LOCKED,
                    "Không thể hủy bản nháp khi đang chờ Admin duyệt");
        }

        courseDraftRepository.delete(draft);
        log.info("Discarded shadow draft id={} for course {}", draft.getDraftId(), courseId);
    }

    @Override
    @Transactional
    public CourseDraftResponse submitShadowDraftForReview(UUID courseId, UUID instructorId, CourseDraftSubmitReviewRequest request) {
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatusIn(courseId, ACTIVE_STATUSES)
                .orElseThrow(() -> ResourceNotFoundException.draft(courseId));

        if (draft.getStatus() == DraftStatus.PENDING_UPDATE) {
            throw new ConflictException(CourseErrorCode.SHADOW_DRAFT_LOCKED,
                    "Bản nháp đã được nộp và đang chờ Admin duyệt");
        }

        // BR-COURSE-01: Validate minimum curriculum in draft payload
        validateDraftCurriculum(draft.getContentPayload());

        draft.setStatus(DraftStatus.PENDING_UPDATE);
        draft.setSubmittedAt(OffsetDateTime.now());
        draft.setChangeSummary(request.getChangeSummary());
        draft.setRejectionReason(null);
        draft.setExpiresAt(null);
        CourseDraft saved = courseDraftRepository.saveAndFlush(draft);

        // Transactional Outbox Event: COURSE_SUBMITTED
        Map<String, Object> innerPayload = new LinkedHashMap<>();
        innerPayload.put("courseId", courseId);
        innerPayload.put("title", course.getTitle());
        innerPayload.put("instructorId", instructorId);
        innerPayload.put("submissionType", "UPDATE_DRAFT");
        innerPayload.put("draftId", saved.getDraftId());
        innerPayload.put("changeSummary", saved.getChangeSummary());

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", "COURSE_SUBMITTED");
        envelope.put("timestamp", OffsetDateTime.now().toString());
        envelope.put("correlationId", UUID.randomUUID().toString());
        envelope.put("producer", "course-service");
        envelope.put("version", "1.0");
        envelope.put("payload", innerPayload);

        String envelopeJson;
        try {
            envelopeJson = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Lỗi tuần tự hóa OutboxEvent", e);
        }

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .aggregateType("COURSE")
                .aggregateId(courseId)
                .eventType("COURSE_SUBMITTED")
                .payload(envelopeJson)
                .status(OutboxStatus.PENDING)
                .build();

        outboxEventRepository.save(outboxEvent);

        log.info("Submitted shadow draft id={} for review on course {}", saved.getDraftId(), courseId);
        return mapToResponse(saved);
    }

    private Course findCourseAndVerifyOwnership(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (!course.getInstructorId().equals(instructorId)) {
            throw new NotCourseOwnerException(instructorId, courseId);
        }
        return course;
    }

    private CourseDraftSnapshotPayload buildSnapshotPayload(
            Course course,
            List<Chapter> chapters,
            Map<UUID, List<Lesson>> lessonMap
    ) {
        List<CourseDraftSnapshotPayload.ChapterSnapshot> chapterSnapshots = chapters.stream()
                .map(ch -> {
                    List<Lesson> lessons = lessonMap.getOrDefault(ch.getChapterId(), List.of());
                    List<CourseDraftSnapshotPayload.LessonSnapshot> lessonSnapshots = lessons.stream()
                            .map(l -> CourseDraftSnapshotPayload.LessonSnapshot.builder()
                                    .lessonId(l.getLessonId())
                                    .title(l.getTitle())
                                    .lessonType(l.getLessonType())
                                    .sortOrder(l.getSortOrder())
                                    .isFreePreview(l.getIsFreePreview())
                                    .videoSourceType(l.getVideoSourceType())
                                    .videoUrl(l.getVideoUrl())
                                    .videoDurationSeconds(l.getVideoDurationSeconds())
                                    .videoStatus(l.getVideoStatus())
                                    .readingContent(l.getReadingContent())
                                    .readingEstimatedMinutes(l.getReadingEstimatedMinutes())
                                    .build())
                            .toList();

                    return CourseDraftSnapshotPayload.ChapterSnapshot.builder()
                            .chapterId(ch.getChapterId())
                            .title(ch.getTitle())
                            .description(ch.getDescription())
                            .sortOrder(ch.getSortOrder())
                            .lessons(lessonSnapshots)
                            .build();
                })
                .toList();

        return CourseDraftSnapshotPayload.builder()
                .title(course.getTitle())
                .shortDescription(course.getShortDescription())
                .description(course.getDescription())
                .categoryId(course.getCategoryId())
                .level(course.getLevel())
                .learningMode(course.getLearningMode())
                .price(course.getPrice())
                .isFree(course.getIsFree())
                .language(course.getLanguage())
                .thumbnailUrl(course.getThumbnailUrl())
                .trailerVideoUrl(course.getTrailerVideoUrl())
                .whatYouWillLearn(readJsonList(course.getWhatYouWillLearn()))
                .skillsGained(readJsonList(course.getSkillsGained()))
                .toolsUsed(readJsonList(course.getToolsUsed()))
                .prerequisites(readJsonList(course.getPrerequisites()))
                .chapters(chapterSnapshots)
                .build();
    }

    private void validateDraftCurriculum(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new BusinessRuleViolationException(
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    "Bản nháp phải có ít nhất 1 chương và 1 bài học hợp lệ"
            );
        }

        try {
            JsonNode root = objectMapper.readTree(payloadJson);
            JsonNode chaptersNode = root.get("chapters");
            if (chaptersNode == null || !chaptersNode.isArray() || chaptersNode.isEmpty()) {
                throw new BusinessRuleViolationException(
                        CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        "Bản nháp phải có ít nhất 1 chương và 1 bài học hợp lệ"
                );
            }

            int totalLessons = 0;
            for (JsonNode chapter : chaptersNode) {
                JsonNode lessonsNode = chapter.get("lessons");
                if (lessonsNode != null && lessonsNode.isArray()) {
                    totalLessons += lessonsNode.size();
                }
            }

            if (totalLessons < 1) {
                throw new BusinessRuleViolationException(
                        CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        "Bản nháp phải có ít nhất 1 chương và 1 bài học hợp lệ"
                );
            }
        } catch (JsonProcessingException e) {
            throw new BusinessRuleViolationException(
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    "Cấu trúc JSON bản nháp không hợp lệ"
            );
        }
    }

    private CourseDraftResponse mapToResponse(CourseDraft draft) {
        JsonNode contentNode = null;
        if (draft.getContentPayload() != null && !draft.getContentPayload().isBlank()) {
            try {
                contentNode = objectMapper.readTree(draft.getContentPayload());
            } catch (JsonProcessingException e) {
                log.warn("Failed to parse contentPayload to JsonNode: {}", draft.getContentPayload(), e);
            }
        }

        return CourseDraftResponse.builder()
                .draftId(draft.getDraftId())
                .courseId(draft.getCourseId())
                .instructorId(draft.getInstructorId())
                .status(draft.getStatus())
                .changeSummary(draft.getChangeSummary())
                .contentPayload(contentNode)
                .rejectionReason(draft.getRejectionReason())
                .reviewedBy(draft.getReviewedBy())
                .reviewedAt(draft.getReviewedAt())
                .submittedAt(draft.getSubmittedAt())
                .expiresAt(draft.getExpiresAt())
                .createdAt(draft.getCreatedAt())
                .updatedAt(draft.getUpdatedAt())
                .build();
    }

    private List<String> readJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
