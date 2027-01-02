package vn.edu.lms.course.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.*;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.DraftStatus;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.dto.instructor.payload.CourseDraftSnapshotPayload;
import vn.edu.lms.course.dto.response.AdminCourseMetricsResponse;
import vn.edu.lms.course.dto.response.CourseDraftDiffResponse;
import vn.edu.lms.course.dto.response.CourseModerationResponse;
import vn.edu.lms.course.dto.response.ShadowDraftModerationResponse;
import vn.edu.lms.course.exception.BusinessRuleViolationException;
import vn.edu.lms.course.exception.ConflictException;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.repository.*;
import vn.edu.lms.course.service.CourseModerationService;
import vn.edu.lms.course.service.CourseOutboxEventHelper;
import vn.edu.lms.course.util.SlugUtils;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseModerationServiceImpl implements CourseModerationService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final CategoryRepository categoryRepository;
    private final CourseDraftRepository courseDraftRepository;
    private final CourseOutboxEventHelper courseOutboxEventHelper;
    private final ObjectMapper objectMapper;

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Map<String, String> COURSE_SORT_PROPERTY_MAP = Map.ofEntries(
            Map.entry("createdat", "createdAt"),
            Map.entry("created_at", "createdAt"),
            Map.entry("updatedat", "updatedAt"),
            Map.entry("updated_at", "updatedAt"),
            Map.entry("publishedat", "publishedAt"),
            Map.entry("published_at", "publishedAt"),
            Map.entry("price", "price"),
            Map.entry("level", "level"),
            Map.entry("title", "title"),
            Map.entry("courseid", "courseId"),
            Map.entry("course_id", "courseId"),
            Map.entry("id", "courseId")
    );

    private static final Map<String, String> DRAFT_SORT_PROPERTY_MAP = Map.ofEntries(
            Map.entry("submittedat", "submittedAt"),
            Map.entry("submitted_at", "submittedAt"),
            Map.entry("createdat", "createdAt"),
            Map.entry("created_at", "createdAt"),
            Map.entry("updatedat", "updatedAt"),
            Map.entry("updated_at", "updatedAt"),
            Map.entry("draftid", "draftId"),
            Map.entry("draft_id", "draftId"),
            Map.entry("courseid", "courseId"),
            Map.entry("course_id", "courseId"),
            Map.entry("id", "draftId")
    );

    @Override
    @Transactional(readOnly = true)
    public Page<CourseModerationResponse> getPendingReviewCourses(Pageable pageable) {
        Pageable sanitized = sanitizeCoursePageable(pageable);
        log.info("Fetching pending review courses: page={}, size={}", sanitized.getPageNumber(), sanitized.getPageSize());

        Page<Course> page = courseRepository.findByStatusAndDeletedAtIsNull(CourseStatus.PENDING_REVIEW, sanitized);
        if (page.isEmpty()) {
            return page.map(c -> null);
        }

        Set<UUID> categoryIds = page.getContent().stream()
                .map(Course::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, String> categoryNameMap = categoryIds.isEmpty() ? Map.of() :
                categoryRepository.findAllById(categoryIds).stream()
                        .collect(Collectors.toMap(Category::getCategoryId, Category::getName));

        return page.map(course -> mapToCourseModerationResponse(course, categoryNameMap.get(course.getCategoryId()), null));
    }

    @Override
    @Transactional
    public CourseModerationResponse approveCourse(UUID courseId, UUID adminId) {
        log.info("Admin {} approving course {}", adminId, courseId);

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (course.getStatus() != CourseStatus.PENDING_REVIEW) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_PENDING_REVIEW,
                    "Khóa học không ở trạng thái chờ duyệt (PENDING_REVIEW). Trạng thái hiện tại: " + course.getStatus());
        }

        // BR-COURSE-01: Must have >= 1 chapter and >= 1 lesson
        if (course.getTotalChapters() < 1 || course.getTotalLessons() < 1) {
            long chapterCount = chapterRepository.countByCourseId(courseId);
            long lessonCount = chapterRepository.countLessonsByCourseId(courseId);
            if (chapterCount < 1 || lessonCount < 1) {
                throw new BusinessRuleViolationException(CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                        "Khóa học phải có ít nhất 1 chương và 1 bài học hợp lệ trước khi được phê duyệt");
            }
        }

        OffsetDateTime now = OffsetDateTime.now();
        course.setStatus(CourseStatus.PUBLISHED);
        course.setPublishedAt(now);
        course.setUpdatedAt(now);
        Course saved = courseRepository.save(course);

        // Transactional Outbox Event: COURSE_APPROVED
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", saved.getTitle());
        payload.put("slug", saved.getSlug());
        payload.put("approvedBy", adminId);
        payload.put("publishedAt", now.toString());
        payload.put("price", saved.getPrice());
        courseOutboxEventHelper.emitCourseEvent(
                courseId, saved.getInstructorId(), saved.getTitle(), "COURSE_APPROVED", payload
        );

        log.info("Successfully approved course {} to PUBLISHED by admin {}", courseId, adminId);
        return mapToCourseModerationResponse(saved, null, "Khóa học đã được phê duyệt và xuất bản thành công.");
    }

    @Override
    @Transactional
    public CourseModerationResponse rejectCourse(UUID courseId, UUID adminId, String reason) {
        log.info("Admin {} rejecting course {}", adminId, courseId);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Lý do từ chối không được để trống");
        }

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (course.getStatus() != CourseStatus.PENDING_REVIEW) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_PENDING_REVIEW,
                    "Khóa học không ở trạng thái chờ duyệt (PENDING_REVIEW). Trạng thái hiện tại: " + course.getStatus());
        }

        OffsetDateTime now = OffsetDateTime.now();
        course.setStatus(CourseStatus.DRAFT);
        course.setUpdatedAt(now);
        Course saved = courseRepository.save(course);

        // Transactional Outbox Event: COURSE_REJECTED
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", saved.getTitle());
        payload.put("reason", reason.trim());
        payload.put("rejectionReason", reason.trim());
        payload.put("rejectedBy", adminId);
        courseOutboxEventHelper.emitCourseEvent(
                courseId, saved.getInstructorId(), saved.getTitle(), "COURSE_REJECTED", payload
        );

        log.info("Course {} rejected back to DRAFT with reason by admin {}", courseId, adminId);
        return CourseModerationResponse.builder()
                .courseId(courseId)
                .title(saved.getTitle())
                .status(CourseStatus.DRAFT)
                .reason(reason.trim())
                .updatedAt(now)
                .message("Khóa học đã bị từ chối kiểm duyệt và chuyển về trạng thái nháp (DRAFT).")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ShadowDraftModerationResponse> getPendingShadowDrafts(Pageable pageable) {
        Pageable sanitized = sanitizeDraftPageable(pageable);
        log.info("Fetching pending shadow drafts: page={}, size={}", sanitized.getPageNumber(), sanitized.getPageSize());

        Page<CourseDraft> page = courseDraftRepository.findByStatus(DraftStatus.PENDING_UPDATE, sanitized);
        if (page.isEmpty()) {
            return page.map(d -> null);
        }

        Set<UUID> courseIds = page.getContent().stream()
                .map(CourseDraft::getCourseId)
                .collect(Collectors.toSet());

        Map<UUID, String> courseTitleMap = courseIds.isEmpty() ? Map.of() :
                courseRepository.findAllById(courseIds).stream()
                        .collect(Collectors.toMap(Course::getCourseId, Course::getTitle));

        return page.map(draft -> ShadowDraftModerationResponse.builder()
                .draftId(draft.getDraftId())
                .courseId(draft.getCourseId())
                .courseTitle(courseTitleMap.get(draft.getCourseId()))
                .instructorId(draft.getInstructorId())
                .status(draft.getStatus())
                .changeSummary(draft.getChangeSummary())
                .rejectionReason(draft.getRejectionReason())
                .reviewedBy(draft.getReviewedBy())
                .reviewedAt(draft.getReviewedAt())
                .submittedAt(draft.getSubmittedAt())
                .expiresAt(draft.getExpiresAt())
                .createdAt(draft.getCreatedAt())
                .updatedAt(draft.getUpdatedAt())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDraftDiffResponse getShadowDraftDiff(UUID courseId) {
        log.info("Computing shadow draft diff for course {}", courseId);

        Course liveCourse = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatus(courseId, DraftStatus.PENDING_UPDATE)
                .orElseThrow(() -> ResourceNotFoundException.shadowDraft(courseId));

        CourseDraftSnapshotPayload liveSnapshot = buildLiveSnapshot(liveCourse);
        CourseDraftSnapshotPayload draftSnapshot = parseSnapshotPayload(draft.getContentPayload());

        return computeDiff(liveCourse.getCourseId(), draft, liveSnapshot, draftSnapshot);
    }

    @Override
    @Transactional
    public ShadowDraftModerationResponse approveShadowDraft(UUID courseId, UUID adminId) {
        log.info("Admin {} approving shadow draft for course {} via Atomic Swap", adminId, courseId);

        // 1. Pessimistic Lock on live Course to eliminate race conditions
        Course course = courseRepository.findByIdForUpdate(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_PUBLISHED,
                    "Khóa học phải ở trạng thái PUBLISHED để thực hiện cập nhật bản nháp song song. Trạng thái hiện tại: " + course.getStatus());
        }

        // 2. Query pending draft
        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatus(courseId, DraftStatus.PENDING_UPDATE)
                .orElseThrow(() -> ResourceNotFoundException.shadowDraft(courseId));

        // 3. Parse and validate draft snapshot
        CourseDraftSnapshotPayload draftPayload = parseSnapshotPayload(draft.getContentPayload());
        if (draftPayload.getChapters() == null || draftPayload.getChapters().isEmpty()) {
            throw new BusinessRuleViolationException("BR-COURSE-01",
                    "Bản nháp phải có ít nhất 1 chương và 1 bài học hợp lệ");
        }

        // 4. Update Course Metadata
        boolean titleChanged = !Objects.equals(course.getTitle(), draftPayload.getTitle());
        if (titleChanged && draftPayload.getTitle() != null && !draftPayload.getTitle().isBlank()) {
            course.setTitle(draftPayload.getTitle());
            course.setSlug(generateUniqueSlug(draftPayload.getTitle()));
        }

        if (draftPayload.getShortDescription() != null) course.setShortDescription(draftPayload.getShortDescription());
        if (draftPayload.getDescription() != null) course.setDescription(draftPayload.getDescription());
        if (draftPayload.getCategoryId() != null) course.setCategoryId(draftPayload.getCategoryId());
        if (draftPayload.getLevel() != null) course.setLevel(draftPayload.getLevel());
        if (draftPayload.getLearningMode() != null) course.setLearningMode(draftPayload.getLearningMode());
        if (draftPayload.getPrice() != null) course.setPrice(draftPayload.getPrice());
        if (draftPayload.getIsFree() != null) course.setIsFree(draftPayload.getIsFree());
        if (draftPayload.getLanguage() != null) course.setLanguage(draftPayload.getLanguage());
        if (draftPayload.getThumbnailUrl() != null) course.setThumbnailUrl(draftPayload.getThumbnailUrl());
        if (draftPayload.getTrailerVideoUrl() != null) course.setTrailerVideoUrl(draftPayload.getTrailerVideoUrl());

        if (draftPayload.getWhatYouWillLearn() != null) {
            course.setWhatYouWillLearn(writeJsonList(draftPayload.getWhatYouWillLearn()));
        }
        if (draftPayload.getSkillsGained() != null) {
            course.setSkillsGained(writeJsonList(draftPayload.getSkillsGained()));
        }
        if (draftPayload.getToolsUsed() != null) {
            course.setToolsUsed(writeJsonList(draftPayload.getToolsUsed()));
        }
        if (draftPayload.getPrerequisites() != null) {
            course.setPrerequisites(writeJsonList(draftPayload.getPrerequisites()));
        }

        // 5. Atomic Curriculum Swap (Chapters & Lessons)
        List<Chapter> existingChapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        Map<UUID, Chapter> existingChapterMap = existingChapters.stream()
                .collect(Collectors.toMap(Chapter::getChapterId, Function.identity()));

        List<UUID> existingChapterIds = existingChapters.stream().map(Chapter::getChapterId).toList();
        List<Lesson> existingLessons = existingChapterIds.isEmpty() ? List.of() :
                lessonRepository.findByChapterIdInOrderBySortOrderAsc(existingChapterIds);
        Map<UUID, Lesson> existingLessonMap = existingLessons.stream()
                .collect(Collectors.toMap(Lesson::getLessonId, Function.identity()));

        List<UUID> addedLessonIds = new ArrayList<>();
        List<UUID> removedLessonIds = new ArrayList<>();
        Set<UUID> retainedLessonIds = new HashSet<>();
        Set<UUID> retainedChapterIds = new HashSet<>();

        for (CourseDraftSnapshotPayload.ChapterSnapshot chSnap : draftPayload.getChapters()) {
            Chapter chapter;
            if (chSnap.getChapterId() != null && existingChapterMap.containsKey(chSnap.getChapterId())) {
                chapter = existingChapterMap.get(chSnap.getChapterId());
                chapter.setTitle(chSnap.getTitle());
                chapter.setDescription(chSnap.getDescription());
                chapter.setSortOrder(chSnap.getSortOrder() != null ? chSnap.getSortOrder() : 0);
                chapter = chapterRepository.save(chapter);
                retainedChapterIds.add(chapter.getChapterId());
            } else {
                chapter = Chapter.builder()
                        .courseId(courseId)
                        .title(chSnap.getTitle())
                        .description(chSnap.getDescription())
                        .sortOrder(chSnap.getSortOrder() != null ? chSnap.getSortOrder() : 0)
                        .totalDurationSeconds(0)
                        .build();
                chapter = chapterRepository.save(chapter);
                retainedChapterIds.add(chapter.getChapterId());
            }

            if (chSnap.getLessons() != null) {
                for (CourseDraftSnapshotPayload.LessonSnapshot lSnap : chSnap.getLessons()) {
                    if (lSnap.getLessonId() != null && existingLessonMap.containsKey(lSnap.getLessonId())) {
                        // In-place update preserving lesson_id (protect student enrollment progress)
                        Lesson lesson = existingLessonMap.get(lSnap.getLessonId());
                        lesson.setChapterId(chapter.getChapterId());
                        lesson.setTitle(lSnap.getTitle());
                        lesson.setLessonType(lSnap.getLessonType());
                        lesson.setSortOrder(lSnap.getSortOrder() != null ? lSnap.getSortOrder() : 0);
                        lesson.setIsFreePreview(lSnap.getIsFreePreview() != null ? lSnap.getIsFreePreview() : false);
                        lesson.setVideoSourceType(lSnap.getVideoSourceType());
                        lesson.setVideoUrl(lSnap.getVideoUrl());
                        lesson.setVideoDurationSeconds(lSnap.getVideoDurationSeconds() != null ? lSnap.getVideoDurationSeconds() : 0);
                        lesson.setVideoStatus(lSnap.getVideoStatus());
                        lesson.setReadingContent(lSnap.getReadingContent());
                        lesson.setReadingEstimatedMinutes(lSnap.getReadingEstimatedMinutes());
                        lessonRepository.save(lesson);
                        retainedLessonIds.add(lesson.getLessonId());
                    } else {
                        // Create and insert new lesson
                        Lesson newLesson = Lesson.builder()
                                .chapterId(chapter.getChapterId())
                                .title(lSnap.getTitle())
                                .lessonType(lSnap.getLessonType())
                                .sortOrder(lSnap.getSortOrder() != null ? lSnap.getSortOrder() : 0)
                                .isFreePreview(lSnap.getIsFreePreview() != null ? lSnap.getIsFreePreview() : false)
                                .videoSourceType(lSnap.getVideoSourceType())
                                .videoUrl(lSnap.getVideoUrl())
                                .videoDurationSeconds(lSnap.getVideoDurationSeconds() != null ? lSnap.getVideoDurationSeconds() : 0)
                                .videoStatus(lSnap.getVideoStatus())
                                .readingContent(lSnap.getReadingContent())
                                .readingEstimatedMinutes(lSnap.getReadingEstimatedMinutes())
                                .build();
                        Lesson savedLesson = lessonRepository.save(newLesson);
                        addedLessonIds.add(savedLesson.getLessonId());
                        retainedLessonIds.add(savedLesson.getLessonId());
                    }
                }
            }
        }

        // Delete removed lessons
        for (UUID existingLessonId : existingLessonMap.keySet()) {
            if (!retainedLessonIds.contains(existingLessonId)) {
                removedLessonIds.add(existingLessonId);
                lessonRepository.delete(existingLessonMap.get(existingLessonId));
            }
        }

        // Delete removed chapters
        for (UUID existingChapterId : existingChapterMap.keySet()) {
            if (!retainedChapterIds.contains(existingChapterId)) {
                chapterRepository.delete(existingChapterMap.get(existingChapterId));
            }
        }

        // 6. Recalculate Rollup Counters
        for (UUID retainedChapterId : retainedChapterIds) {
            Chapter ch = chapterRepository.findById(retainedChapterId).orElse(null);
            if (ch != null) {
                int chapterDuration = lessonRepository.sumDurationByChapterId(retainedChapterId);
                ch.setTotalDurationSeconds(chapterDuration);
                chapterRepository.save(ch);
            }
        }

        int totalDuration = chapterRepository.sumDurationByCourseId(courseId);
        int totalChapters = (int) chapterRepository.countByCourseId(courseId);
        int totalLessons = (int) chapterRepository.countLessonsByCourseId(courseId);

        course.setTotalDurationSeconds(totalDuration);
        course.setTotalChapters(totalChapters);
        course.setTotalLessons(totalLessons);
        course.setUpdatedAt(OffsetDateTime.now());
        courseRepository.save(course);

        // 7. Update Draft Status
        OffsetDateTime now = OffsetDateTime.now();
        draft.setStatus(DraftStatus.APPROVED);
        draft.setReviewedBy(adminId);
        draft.setReviewedAt(now);
        CourseDraft savedDraft = courseDraftRepository.save(draft);

        // 8. Emit COURSE_UPDATED Outbox Event
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("changeSummary", savedDraft.getChangeSummary());
        payload.put("newTotalLessons", totalLessons);
        payload.put("newTotalDurationSeconds", totalDuration);
        payload.put("addedLessonIds", addedLessonIds);
        payload.put("removedLessonIds", removedLessonIds);
        courseOutboxEventHelper.emitCourseEvent(
                courseId, course.getInstructorId(), course.getTitle(), "COURSE_UPDATED", payload
        );

        log.info("Atomic Swap successfully executed for course {}, addedLessons={}, removedLessons={}",
                courseId, addedLessonIds.size(), removedLessonIds.size());

        return ShadowDraftModerationResponse.builder()
                .draftId(savedDraft.getDraftId())
                .courseId(courseId)
                .courseTitle(course.getTitle())
                .status(DraftStatus.APPROVED)
                .changeSummary(savedDraft.getChangeSummary())
                .reviewedBy(adminId)
                .reviewedAt(now)
                .addedLessonIds(addedLessonIds)
                .removedLessonIds(removedLessonIds)
                .newTotalChapters(totalChapters)
                .newTotalLessons(totalLessons)
                .newTotalDurationSeconds(totalDuration)
                .message("Bản nháp song song đã được phê duyệt và hoán đổi thành công (Atomic Swap).")
                .build();
    }

    @Override
    @Transactional
    public ShadowDraftModerationResponse rejectShadowDraft(UUID courseId, UUID adminId, String reason) {
        log.info("Admin {} rejecting shadow draft for course {}", adminId, courseId);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Lý do từ chối không được để trống");
        }

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        CourseDraft draft = courseDraftRepository.findByCourseIdAndStatus(courseId, DraftStatus.PENDING_UPDATE)
                .orElseThrow(() -> ResourceNotFoundException.shadowDraft(courseId));

        OffsetDateTime now = OffsetDateTime.now();
        draft.setStatus(DraftStatus.REJECTED);
        draft.setRejectionReason(reason.trim());
        draft.setReviewedBy(adminId);
        draft.setReviewedAt(now);
        draft.setExpiresAt(now.plusDays(30)); // 30-day retention per BR-COURSE-04
        CourseDraft savedDraft = courseDraftRepository.save(draft);

        // Transactional Outbox Event: COURSE_REJECTED
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", course.getTitle());
        payload.put("reason", reason.trim());
        payload.put("rejectionReason", reason.trim());
        payload.put("rejectedBy", adminId);
        courseOutboxEventHelper.emitCourseEvent(
                courseId, course.getInstructorId(), course.getTitle(), "COURSE_REJECTED", payload
        );

        log.info("Shadow draft for course {} rejected by admin {} with 30-day retention", courseId, adminId);

        return ShadowDraftModerationResponse.builder()
                .draftId(savedDraft.getDraftId())
                .courseId(courseId)
                .courseTitle(course.getTitle())
                .status(DraftStatus.REJECTED)
                .rejectionReason(reason.trim())
                .reviewedBy(adminId)
                .reviewedAt(now)
                .expiresAt(savedDraft.getExpiresAt())
                .message("Bản nháp song song đã bị từ chối kiểm duyệt.")
                .build();
    }

    @Override
    @Transactional
    public CourseModerationResponse suspendCourse(UUID courseId, UUID adminId, String reason) {
        log.info("Admin {} suspending course {}", adminId, courseId);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Lý do tạm đình chỉ không được để trống");
        }

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (course.getStatus() == CourseStatus.SUSPENDED) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_PUBLISHED,
                    "Khóa học đã ở trạng thái tạm đình chỉ (SUSPENDED)");
        }

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_PUBLISHED,
                    "Chỉ có thể tạm đình chỉ khóa học đã xuất bản (PUBLISHED). Trạng thái hiện tại: " + course.getStatus());
        }

        OffsetDateTime now = OffsetDateTime.now();
        course.setStatus(CourseStatus.SUSPENDED);
        course.setUpdatedAt(now);
        Course saved = courseRepository.save(course);

        // Transactional Outbox Event: COURSE_SUSPENDED
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reason", reason.trim());
        payload.put("suspendedBy", adminId);
        courseOutboxEventHelper.emitCourseEvent(
                courseId, saved.getInstructorId(), saved.getTitle(), "COURSE_SUSPENDED", payload
        );

        log.info("Course {} suspended by admin {}", courseId, adminId);

        return CourseModerationResponse.builder()
                .courseId(courseId)
                .title(saved.getTitle())
                .status(CourseStatus.SUSPENDED)
                .reason(reason.trim())
                .updatedAt(now)
                .message("Khóa học đã bị tạm ẩn thành công.")
                .build();
    }

    @Override
    @Transactional
    public CourseModerationResponse unsuspendCourse(UUID courseId, UUID adminId) {
        log.info("Admin {} unsuspending course {}", adminId, courseId);

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (course.getStatus() != CourseStatus.SUSPENDED) {
            throw new ConflictException(CourseErrorCode.COURSE_NOT_SUSPENDED,
                    "Chỉ có thể phục hồi khóa học đang bị tạm đình chỉ (SUSPENDED). Trạng thái hiện tại: " + course.getStatus());
        }

        OffsetDateTime now = OffsetDateTime.now();
        course.setStatus(CourseStatus.PUBLISHED);
        course.setUpdatedAt(now);
        Course saved = courseRepository.save(course);

        // Transactional Outbox Event: COURSE_APPROVED / COURSE_UNSUSPENDED
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", saved.getTitle());
        payload.put("approvedBy", adminId);
        payload.put("publishedAt", saved.getPublishedAt() != null ? saved.getPublishedAt().toString() : now.toString());
        courseOutboxEventHelper.emitCourseEvent(
                courseId, saved.getInstructorId(), saved.getTitle(), "COURSE_APPROVED", payload
        );

        log.info("Course {} unsuspended back to PUBLISHED by admin {}", courseId, adminId);

        return CourseModerationResponse.builder()
                .courseId(courseId)
                .title(saved.getTitle())
                .status(CourseStatus.PUBLISHED)
                .publishedAt(saved.getPublishedAt())
                .updatedAt(now)
                .message("Khóa học đã được phục hồi xuất bản thành công.")
                .build();
    }

    private CourseDraftSnapshotPayload buildLiveSnapshot(Course course) {
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(course.getCourseId());
        List<UUID> chapterIds = chapters.stream().map(Chapter::getChapterId).toList();
        List<Lesson> lessons = chapterIds.isEmpty() ? List.of() :
                lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds);

        Map<UUID, List<Lesson>> lessonMap = lessons.stream()
                .collect(Collectors.groupingBy(Lesson::getChapterId));

        List<CourseDraftSnapshotPayload.ChapterSnapshot> chapterSnapshots = chapters.stream()
                .map(ch -> {
                    List<Lesson> chLessons = lessonMap.getOrDefault(ch.getChapterId(), List.of());
                    List<CourseDraftSnapshotPayload.LessonSnapshot> lessonSnapshots = chLessons.stream()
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

    private CourseDraftSnapshotPayload parseSnapshotPayload(String json) {
        if (json == null || json.isBlank()) {
            return CourseDraftSnapshotPayload.builder().chapters(List.of()).build();
        }
        try {
            return objectMapper.readValue(json, CourseDraftSnapshotPayload.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to parse draft snapshot payload", e);
            throw new RuntimeException("Lỗi phân tích cú pháp bản nháp snapshot JSON", e);
        }
    }

    private CourseDraftDiffResponse computeDiff(
            UUID courseId,
            CourseDraft draft,
            CourseDraftSnapshotPayload live,
            CourseDraftSnapshotPayload draftPayload
    ) {
        List<CourseDraftDiffResponse.MetadataChange> metadataChanges = new ArrayList<>();
        checkMetadataField(metadataChanges, "title", live.getTitle(), draftPayload.getTitle());
        checkMetadataField(metadataChanges, "shortDescription", live.getShortDescription(), draftPayload.getShortDescription());
        checkMetadataField(metadataChanges, "description", live.getDescription(), draftPayload.getDescription());
        checkMetadataField(metadataChanges, "price",
                live.getPrice() != null ? live.getPrice().toString() : null,
                draftPayload.getPrice() != null ? draftPayload.getPrice().toString() : null);
        checkMetadataField(metadataChanges, "isFree",
                live.getIsFree() != null ? live.getIsFree().toString() : null,
                draftPayload.getIsFree() != null ? draftPayload.getIsFree().toString() : null);
        checkMetadataField(metadataChanges, "level",
                live.getLevel() != null ? live.getLevel().name() : null,
                draftPayload.getLevel() != null ? draftPayload.getLevel().name() : null);
        checkMetadataField(metadataChanges, "learningMode",
                live.getLearningMode() != null ? live.getLearningMode().name() : null,
                draftPayload.getLearningMode() != null ? draftPayload.getLearningMode().name() : null);

        boolean titleChanged = !Objects.equals(live.getTitle(), draftPayload.getTitle());
        boolean priceChanged = !Objects.equals(live.getPrice(), draftPayload.getPrice());

        // Extract lessons
        Map<UUID, CourseDraftSnapshotPayload.LessonSnapshot> liveLessons = new HashMap<>();
        int liveDuration = 0;
        if (live.getChapters() != null) {
            for (CourseDraftSnapshotPayload.ChapterSnapshot ch : live.getChapters()) {
                if (ch.getLessons() != null) {
                    for (CourseDraftSnapshotPayload.LessonSnapshot l : ch.getLessons()) {
                        if (l.getLessonId() != null) {
                            liveLessons.put(l.getLessonId(), l);
                        }
                        if (l.getVideoDurationSeconds() != null) {
                            liveDuration += l.getVideoDurationSeconds();
                        }
                    }
                }
            }
        }

        List<CourseDraftDiffResponse.LessonDiffItem> addedLessons = new ArrayList<>();
        List<CourseDraftDiffResponse.LessonDiffItem> updatedLessons = new ArrayList<>();
        Set<UUID> draftLessonIds = new HashSet<>();
        int draftDuration = 0;

        if (draftPayload.getChapters() != null) {
            for (CourseDraftSnapshotPayload.ChapterSnapshot ch : draftPayload.getChapters()) {
                if (ch.getLessons() != null) {
                    for (CourseDraftSnapshotPayload.LessonSnapshot l : ch.getLessons()) {
                        if (l.getVideoDurationSeconds() != null) {
                            draftDuration += l.getVideoDurationSeconds();
                        }
                        if (l.getLessonId() != null && liveLessons.containsKey(l.getLessonId())) {
                            draftLessonIds.add(l.getLessonId());
                            CourseDraftSnapshotPayload.LessonSnapshot oldL = liveLessons.get(l.getLessonId());
                            boolean isUpdated = !Objects.equals(oldL.getTitle(), l.getTitle()) ||
                                    !Objects.equals(oldL.getVideoDurationSeconds(), l.getVideoDurationSeconds()) ||
                                    !Objects.equals(oldL.getSortOrder(), l.getSortOrder()) ||
                                    !Objects.equals(oldL.getLessonType(), l.getLessonType());

                            if (isUpdated) {
                                updatedLessons.add(CourseDraftDiffResponse.LessonDiffItem.builder()
                                        .lessonId(l.getLessonId())
                                        .title(l.getTitle())
                                        .lessonType(l.getLessonType())
                                        .chapterTitle(ch.getTitle())
                                        .oldDurationSeconds(oldL.getVideoDurationSeconds())
                                        .newDurationSeconds(l.getVideoDurationSeconds())
                                        .durationSeconds(l.getVideoDurationSeconds())
                                        .changeType("UPDATED")
                                        .build());
                            }
                        } else {
                            addedLessons.add(CourseDraftDiffResponse.LessonDiffItem.builder()
                                    .lessonId(l.getLessonId())
                                    .title(l.getTitle())
                                    .lessonType(l.getLessonType())
                                    .chapterTitle(ch.getTitle())
                                    .durationSeconds(l.getVideoDurationSeconds())
                                    .newDurationSeconds(l.getVideoDurationSeconds())
                                    .changeType("ADDED")
                                    .build());
                        }
                    }
                }
            }
        }

        List<CourseDraftDiffResponse.LessonDiffItem> removedLessons = new ArrayList<>();
        for (Map.Entry<UUID, CourseDraftSnapshotPayload.LessonSnapshot> entry : liveLessons.entrySet()) {
            if (!draftLessonIds.contains(entry.getKey())) {
                removedLessons.add(CourseDraftDiffResponse.LessonDiffItem.builder()
                        .lessonId(entry.getKey())
                        .title(entry.getValue().getTitle())
                        .lessonType(entry.getValue().getLessonType())
                        .durationSeconds(entry.getValue().getVideoDurationSeconds())
                        .oldDurationSeconds(entry.getValue().getVideoDurationSeconds())
                        .changeType("REMOVED")
                        .build());
            }
        }

        int liveLessonsCount = liveLessons.size();
        int draftLessonsCount = draftLessonIds.size() + addedLessons.size();

        CourseDraftDiffResponse.DiffSummary summary = CourseDraftDiffResponse.DiffSummary.builder()
                .metadataChanged(!metadataChanges.isEmpty())
                .titleChanged(titleChanged)
                .priceChanged(priceChanged)
                .addedLessonsCount(addedLessons.size())
                .removedLessonsCount(removedLessons.size())
                .updatedLessonsCount(updatedLessons.size())
                .totalLessonsDelta(draftLessonsCount - liveLessonsCount)
                .totalDurationSecondsDelta(draftDuration - liveDuration)
                .build();

        return CourseDraftDiffResponse.builder()
                .courseId(courseId)
                .draftId(draft.getDraftId())
                .draftStatus(draft.getStatus())
                .changeSummary(draft.getChangeSummary())
                .submittedAt(draft.getSubmittedAt())
                .diffSummary(summary)
                .metadataChanges(metadataChanges)
                .addedLessons(addedLessons)
                .removedLessons(removedLessons)
                .updatedLessons(updatedLessons)
                .liveSnapshot(live)
                .draftSnapshot(draftPayload)
                .build();
    }

    private void checkMetadataField(List<CourseDraftDiffResponse.MetadataChange> changes, String field, String oldVal, String newVal) {
        if (!Objects.equals(oldVal, newVal)) {
            changes.add(CourseDraftDiffResponse.MetadataChange.builder()
                    .field(field)
                    .oldValue(oldVal)
                    .newValue(newVal)
                    .build());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AdminCourseMetricsResponse getAdminCourseMetrics() {
        long totalCourses = courseRepository.countByDeletedAtIsNull();
        long publishedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.PUBLISHED);
        long draftCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.DRAFT);
        long pendingReviewCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.PENDING_REVIEW);
        long pendingUpdateCourses = courseDraftRepository.countByStatus(DraftStatus.PENDING_UPDATE);
        long suspendedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.SUSPENDED);
        long rejectedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.REJECTED);
        long totalEnrolledCount = courseRepository.sumTotalEnrolledCount();

        List<Course> publishedList = courseRepository.findByStatusAndDeletedAtIsNull(CourseStatus.PUBLISHED);
        Map<UUID, String> categoryMap = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getCategoryId, Category::getName, (a, b) -> a));

        List<AdminCourseMetricsResponse.TopCourseItem> topCourses = publishedList.stream()
                .sorted(Comparator.comparingInt((Course c) -> c.getEnrolledCount() != null ? c.getEnrolledCount() : 0)
                        .reversed()
                        .thenComparing(Course::getRatingAvg, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(c -> {
                    int enrolled = c.getEnrolledCount() != null ? c.getEnrolledCount() : 0;
                    java.math.BigDecimal unitPrice = (Boolean.TRUE.equals(c.getIsFree()) || c.getPrice() == null)
                            ? java.math.BigDecimal.ZERO
                            : c.getPrice();
                    java.math.BigDecimal estRevenue = unitPrice.multiply(java.math.BigDecimal.valueOf(enrolled));
                    return AdminCourseMetricsResponse.TopCourseItem.builder()
                            .courseId(c.getCourseId())
                            .title(c.getTitle())
                            .instructorId(c.getInstructorId())
                            .categoryName(categoryMap.getOrDefault(c.getCategoryId(), "Chưa phân loại"))
                            .enrolledCount(enrolled)
                            .ratingAvg(c.getRatingAvg() != null ? c.getRatingAvg() : java.math.BigDecimal.ZERO)
                            .ratingCount(c.getRatingCount() != null ? c.getRatingCount() : 0)
                            .price(unitPrice)
                            .isFree(Boolean.TRUE.equals(c.getIsFree()) || unitPrice.compareTo(java.math.BigDecimal.ZERO) == 0)
                            .estimatedRevenue(estRevenue)
                            .build();
                })
                .toList();

        return AdminCourseMetricsResponse.builder()
                .totalCourses(totalCourses)
                .publishedCourses(publishedCourses)
                .draftCourses(draftCourses)
                .pendingReviewCourses(pendingReviewCourses)
                .pendingUpdateCourses(pendingUpdateCourses)
                .suspendedCourses(suspendedCourses)
                .rejectedCourses(rejectedCourses)
                .totalEnrolledCount(totalEnrolledCount)
                .topCourses(topCourses)
                .build();
    }

    private String generateUniqueSlug(String title) {
        String baseSlug = SlugUtils.toSlug(title);
        if (baseSlug == null || baseSlug.isBlank()) {
            baseSlug = "course";
        }
        if (!courseRepository.existsBySlug(baseSlug)) {
            return baseSlug;
        }
        String candidate = baseSlug;
        int count = 1;
        while (courseRepository.existsBySlug(candidate)) {
            candidate = baseSlug + "-" + count;
            count++;
        }
        return candidate;
    }

    private Pageable sanitizeCoursePageable(Pageable pageable) {
        int pageNumber = Math.max(0, pageable != null ? pageable.getPageNumber() : 0);
        int pageSize = Math.min(Math.max(1, pageable != null ? pageable.getPageSize() : DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE);

        if (pageable == null || pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageNumber, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        }

        List<Sort.Order> mappedOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String rawProp = order.getProperty();
            if (rawProp == null || rawProp.isBlank()) continue;
            String normalized = rawProp.trim().toLowerCase();
            String canonicalProp = COURSE_SORT_PROPERTY_MAP.get(normalized);
            if (canonicalProp == null) {
                throw new IllegalArgumentException("Thuộc tính sắp xếp không hợp lệ: '" + rawProp + "'");
            }
            mappedOrders.add(new Sort.Order(order.getDirection(), canonicalProp));
        }

        Sort sort = mappedOrders.isEmpty()
                ? Sort.by(Sort.Direction.DESC, "createdAt")
                : Sort.by(mappedOrders);

        return PageRequest.of(pageNumber, pageSize, sort);
    }

    private Pageable sanitizeDraftPageable(Pageable pageable) {
        int pageNumber = Math.max(0, pageable != null ? pageable.getPageNumber() : 0);
        int pageSize = Math.min(Math.max(1, pageable != null ? pageable.getPageSize() : DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE);

        if (pageable == null || pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageNumber, pageSize, Sort.by(Sort.Direction.DESC, "submittedAt"));
        }

        List<Sort.Order> mappedOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String rawProp = order.getProperty();
            if (rawProp == null || rawProp.isBlank()) continue;
            String normalized = rawProp.trim().toLowerCase();
            String canonicalProp = DRAFT_SORT_PROPERTY_MAP.get(normalized);
            if (canonicalProp == null) {
                throw new IllegalArgumentException("Thuộc tính sắp xếp không hợp lệ: '" + rawProp + "'");
            }
            mappedOrders.add(new Sort.Order(order.getDirection(), canonicalProp));
        }

        Sort sort = mappedOrders.isEmpty()
                ? Sort.by(Sort.Direction.DESC, "submittedAt")
                : Sort.by(mappedOrders);

        return PageRequest.of(pageNumber, pageSize, sort);
    }

    private CourseModerationResponse mapToCourseModerationResponse(Course course, String categoryName, String message) {
        return CourseModerationResponse.builder()
                .courseId(course.getCourseId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .instructorId(course.getInstructorId())
                .categoryId(course.getCategoryId())
                .categoryName(categoryName)
                .level(course.getLevel())
                .price(course.getPrice())
                .isFree(course.getIsFree())
                .status(course.getStatus())
                .totalChapters(course.getTotalChapters())
                .totalLessons(course.getTotalLessons())
                .totalDurationSeconds(course.getTotalDurationSeconds())
                .thumbnailUrl(course.getThumbnailUrl())
                .publishedAt(course.getPublishedAt())
                .createdAt(course.getCreatedAt())
                .updatedAt(course.getUpdatedAt())
                .message(message)
                .build();
    }

    private String writeJsonList(List<String> list) {
        if (list == null || list.isEmpty()) return "[]";
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            return "[]";
        }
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
