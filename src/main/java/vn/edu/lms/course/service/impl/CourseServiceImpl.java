package vn.edu.lms.course.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;
import vn.edu.lms.course.dto.instructor.course.*;
import vn.edu.lms.course.dto.lesson.LessonResponse;
import vn.edu.lms.course.exception.BusinessRuleViolationException;
import vn.edu.lms.course.exception.ConflictException;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.NotCourseOwnerException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.repository.specification.CourseSpecifications;
import vn.edu.lms.course.service.CourseOutboxEventHelper;
import vn.edu.lms.course.service.CourseService;
import vn.edu.lms.course.service.MinioStorageService;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.dto.course.publicbrowse.*;
import vn.edu.lms.course.dto.internal.AssessmentChapterQuizzesResponse;
import vn.edu.lms.course.exception.AccessDeniedException;
import vn.edu.lms.course.util.SlugUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final CourseOutboxEventHelper courseOutboxEventHelper;
    private final CourseMapper courseMapper;
    private final ObjectMapper objectMapper;
    private final MinioStorageService minioStorageService;
    private final vn.edu.lms.course.client.AssessmentClient assessmentClient;
    private final org.springframework.beans.factory.ObjectProvider<vn.edu.lms.course.client.AuthClient> authClientProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private vn.edu.lms.course.repository.AttachmentRepository attachmentRepository;

    @Override
    @Transactional
    public CourseSummaryResponse createCourseDraft(UUID instructorId, CourseCreateRequest request) {
        log.info("Creating course draft: title='{}', instructorId={}", request.title(), instructorId);

        if (!categoryRepository.existsById(request.categoryId())) {
            throw ResourceNotFoundException.category(request.categoryId());
        }

        String slug = generateUniqueSlug(request.title());

        Course course = Course.builder()
                .instructorId(instructorId)
                .categoryId(request.categoryId())
                .title(request.title())
                .slug(slug)
                .shortDescription(request.shortDescription())
                .description(request.description())
                .thumbnailUrl(request.thumbnailUrl())
                .trailerVideoUrl(request.trailerVideoUrl())
                .price(request.price())
                .isFree(request.isFree())
                .level(request.level())
                .learningMode(request.learningMode())
                .estimatedDurationHours(request.estimatedDurationHours())
                .language(request.language())
                .whatYouWillLearn(writeJsonString(request.whatYouWillLearn()))
                .skillsGained(writeJsonString(request.skillsGained()))
                .toolsUsed(writeJsonString(request.toolsUsed()))
                .prerequisites(writeJsonString(request.prerequisites()))
                .status(CourseStatus.DRAFT)
                .totalChapters(0)
                .totalLessons(0)
                .totalDurationSeconds(0)
                .enrolledCount(0)
                .version(0)
                .build();

        Course saved = courseRepository.saveAndFlush(course);
        log.info("Created course draft successfully: id={}, slug='{}'", saved.getCourseId(), saved.getSlug());
        return courseMapper.toCourseSummaryResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CourseSummaryResponse> getInstructorCourses(UUID instructorId, CourseStatus status, Pageable pageable) {
        Page<Course> courses;
        if (status != null) {
            courses = courseRepository.findByInstructorIdAndStatusAndDeletedAtIsNull(instructorId, status, pageable);
        } else {
            courses = courseRepository.findByInstructorIdAndDeletedAtIsNull(instructorId, pageable);
        }
        return courses.map(courseMapper::toCourseSummaryResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public CourseDetailResponse getInstructorCourseDetail(UUID courseId, UUID instructorId) {
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        List<UUID> chapterIds = chapters.stream().map(Chapter::getChapterId).toList();

        Map<UUID, List<Lesson>> lessonMap = chapterIds.isEmpty() ? Map.of() :
                lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds).stream()
                        .collect(Collectors.groupingBy(Lesson::getChapterId));

        List<ChapterResponse> chapterResponses = chapters.stream()
                .map(ch -> {
                    List<LessonResponse> lessonResponses = lessonMap.getOrDefault(ch.getChapterId(), List.of()).stream()
                            .map(courseMapper::toLessonResponse)
                            .toList();
                    return new ChapterResponse(
                            ch.getChapterId(),
                            ch.getCourseId(),
                            ch.getTitle(),
                            ch.getDescription(),
                            ch.getSortOrder(),
                            ch.getTotalDurationSeconds(),
                            ch.getCreatedAt(),
                            ch.getUpdatedAt(),
                            lessonResponses,
                            fetchChapterQuizSummaries(ch.getChapterId(), false)
                    );
                })
                .toList();

        return new CourseDetailResponse(
                course.getCourseId(),
                course.getInstructorId(),
                course.getCategoryId(),
                course.getTitle(),
                course.getSlug(),
                course.getShortDescription(),
                course.getDescription(),
                course.getThumbnailUrl(),
                course.getTrailerVideoUrl(),
                course.getPrice(),
                course.getIsFree(),
                course.getLevel(),
                course.getLearningMode(),
                course.getEstimatedDurationHours(),
                course.getLanguage(),
                readJsonList(course.getWhatYouWillLearn()),
                readJsonList(course.getSkillsGained()),
                readJsonList(course.getToolsUsed()),
                readJsonList(course.getPrerequisites()),
                course.getStatus(),
                course.getTotalChapters(),
                course.getTotalLessons(),
                course.getTotalDurationSeconds(),
                course.getEnrolledCount(),
                course.getRatingAvg(),
                course.getRatingCount(),
                course.getVersion(),
                course.getPublishedAt(),
                course.getCreatedAt(),
                course.getUpdatedAt(),
                chapterResponses
        );
    }

    @Override
    @Transactional
    public CourseSummaryResponse updateCourse(UUID courseId, UUID instructorId, CourseUpdateRequest request) {
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);

        // BR-COURSE-02: Freeze on PENDING_REVIEW
        if (course.getStatus() == CourseStatus.PENDING_REVIEW) {
            throw new ConflictException(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW,
                    "Khóa học đang trong quá trình xét duyệt kiểm duyệt (PENDING_REVIEW), không thể chỉnh sửa đề cương.");
        }

        // BR-COURSE-04: Cannot directly edit live PUBLISHED course
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            throw new ConflictException(CourseErrorCode.COURSE_ALREADY_PUBLISHED_USE_DRAFT,
                    "Khóa học đã xuất bản (PUBLISHED). Để chỉnh sửa, vui lòng khởi tạo bản nháp song song (Shadow Draft) qua API POST /api/v1/instructor/courses/{id}/shadow-draft.");
        }

        if (request.categoryId() != null && !request.categoryId().equals(course.getCategoryId())) {
            if (!categoryRepository.existsById(request.categoryId())) {
                throw ResourceNotFoundException.category(request.categoryId());
            }
            course.setCategoryId(request.categoryId());
        }

        if (request.title() != null && !request.title().isBlank() && !request.title().equals(course.getTitle())) {
            course.setTitle(request.title());
            course.setSlug(generateUniqueSlug(request.title()));
        }

        if (request.level() != null) course.setLevel(request.level());
        if (request.learningMode() != null) course.setLearningMode(request.learningMode());
        if (request.shortDescription() != null) course.setShortDescription(request.shortDescription());
        if (request.description() != null) course.setDescription(request.description());
        if (request.thumbnailUrl() != null) course.setThumbnailUrl(request.thumbnailUrl());
        if (request.trailerVideoUrl() != null) course.setTrailerVideoUrl(request.trailerVideoUrl());
        if (request.price() != null) course.setPrice(request.price());
        if (request.isFree() != null) course.setIsFree(request.isFree());
        if (request.estimatedDurationHours() != null) course.setEstimatedDurationHours(request.estimatedDurationHours());
        if (request.language() != null && !request.language().isBlank()) course.setLanguage(request.language());

        if (request.whatYouWillLearn() != null) course.setWhatYouWillLearn(writeJsonString(request.whatYouWillLearn()));
        if (request.skillsGained() != null) course.setSkillsGained(writeJsonString(request.skillsGained()));
        if (request.toolsUsed() != null) course.setToolsUsed(writeJsonString(request.toolsUsed()));
        if (request.prerequisites() != null) course.setPrerequisites(writeJsonString(request.prerequisites()));

        Course saved = courseRepository.saveAndFlush(course);
        return courseMapper.toCourseSummaryResponse(saved);
    }

    @Override
    @Transactional
    public CourseSubmitReviewResponse submitForReview(UUID courseId, UUID instructorId) {
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);

        // BR-COURSE-01: Must have >= 1 chapter and >= 1 lesson
        long chapterCount = chapterRepository.countByCourseId(courseId);
        long lessonCount = chapterRepository.countLessonsByCourseId(courseId);

        if (chapterCount < 1 || lessonCount < 1) {
            throw new BusinessRuleViolationException(
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    CourseErrorCode.COURSE_MISSING_REQUIREMENTS,
                    "Khóa học phải có tối thiểu 1 chương mục và 1 bài học trước khi nộp duyệt."
            );
        }

        course.setStatus(CourseStatus.PENDING_REVIEW);
        courseRepository.save(course);

        // Transactional Outbox Event: COURSE_SUBMITTED
        Map<String, Object> innerPayload = new LinkedHashMap<>();
        innerPayload.put("title", course.getTitle());
        innerPayload.put("submissionType", "INITIAL_CREATION");
        innerPayload.put("totalChapters", course.getTotalChapters());
        innerPayload.put("totalLessons", course.getTotalLessons());
        innerPayload.put("totalDurationSeconds", course.getTotalDurationSeconds());
        courseOutboxEventHelper.emitCourseEvent(
                courseId, course.getInstructorId(), course.getTitle(), "COURSE_SUBMITTED", innerPayload
        );

        log.info("Course {} successfully submitted for review by instructor {}", courseId, instructorId);
        return new CourseSubmitReviewResponse(
                courseId,
                course.getTitle(),
                course.getStatus(),
                OffsetDateTime.now(),
                "Khóa học đã được nộp kiểm duyệt thành công."
        );
    }

    private Course findCourseAndVerifyOwnership(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (!course.getInstructorId().equals(instructorId)) {
            throw new NotCourseOwnerException(instructorId, courseId);
        }
        return course;
    }

    private String writeJsonString(Object value) {
        if (value == null) return null;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize to JSON: {}", value, e);
            return null;
        }
    }

    private List<String> readJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            log.warn("Failed to deserialize JSON array: {}", json, e);
            return List.of();
        }
    }

    private String generateUniqueSlug(String title) {
        String baseSlug = SlugUtils.toSlug(title);
        if (baseSlug.isBlank()) {
            baseSlug = "course";
        }
        String candidateSlug = baseSlug;
        int counter = 1;
        while (courseRepository.existsBySlug(candidateSlug)) {
            candidateSlug = baseSlug + "-" + counter++;
        }
        return candidateSlug;
    }

    // =========================================================================
    // MILESTONE 2: PUBLIC BROWSE & PREVIEW SUBSYSTEM (API-07 .. API-09)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<CoursePublicSummaryResponse> searchPublicCourses(
            String keyword,
            UUID categoryId,
            CourseLevel level,
            Boolean isFree,
            Pageable pageable
    ) {
        log.info("Public search courses: keyword='{}', categoryId={}, level={}, isFree={}, page={}, size={}",
                keyword, categoryId, level, isFree, pageable.getPageNumber(), pageable.getPageSize());

        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
            throw new IllegalArgumentException("Chỉ số trang và kích thước trang không hợp lệ.");
        }

        Pageable sanitizedPageable = sanitizePageable(pageable);

        // Resolve hierarchical categories if categoryId is provided
        Collection<UUID> categoryIds = null;
        if (categoryId != null) {
            categoryIds = resolveCategoryAndDescendantIds(categoryId);
        }

        Specification<Course> spec = CourseSpecifications.publicExplore(keyword, categoryIds, level, isFree);
        Page<Course> coursePage = courseRepository.findAll(spec, sanitizedPageable);

        if (coursePage.isEmpty()) {
            return coursePage.map(c -> null);
        }

        // Batch resolve categories across the slice to eliminate N+1 queries
        Set<UUID> resolvedCatIds = coursePage.getContent().stream()
                .map(Course::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, Category> categoryMap = resolvedCatIds.isEmpty() ? Map.of() :
                categoryRepository.findAllById(resolvedCatIds).stream()
                        .collect(Collectors.toMap(Category::getCategoryId, java.util.function.Function.identity()));

        // Batch resolve unique instructor names/avatars via auth-service (1 call per distinct instructor)
        Set<UUID> instructorIds = coursePage.getContent().stream()
                .map(Course::getInstructorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, InstructorSummaryResponse> instructorMap = new HashMap<>();
        for (UUID instId : instructorIds) {
            instructorMap.put(instId, resolveInstructorSummary(instId));
        }

        return coursePage.map(course -> mapToPublicSummaryResponse(
                course,
                categoryMap.get(course.getCategoryId()),
                instructorMap.get(course.getInstructorId())
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public CoursePublicDetailResponse getPublicCourseDetail(String idOrSlug) {
        if (idOrSlug == null || idOrSlug.isBlank()) {
            throw ResourceNotFoundException.course("null");
        }

        String trimmed = idOrSlug.trim();
        Optional<Course> courseOpt;

        try {
            UUID courseId = UUID.fromString(trimmed);
            courseOpt = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId);
        } catch (IllegalArgumentException ex) {
            courseOpt = courseRepository.findBySlugAndDeletedAtIsNull(trimmed);
        }

        Course course = courseOpt.orElseThrow(() -> ResourceNotFoundException.course(trimmed));

        // Strict BR-COURSE-03 check: only PUBLISHED courses can be accessed publicly
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            log.warn("Access to non-published course rejected: id={}, status={}", course.getCourseId(), course.getStatus());
            throw ResourceNotFoundException.course(trimmed);
        }

        CategorySummaryResponse categorySummary = null;
        if (course.getCategoryId() != null) {
            categorySummary = categoryRepository.findById(course.getCategoryId())
                    .map(cat -> new CategorySummaryResponse(cat.getCategoryId(), cat.getName(), cat.getSlug()))
                    .orElse(null);
        }

        // 2-query batch curriculum loading (1 for chapters, 1 for all lessons)
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(course.getCourseId());
        Map<UUID, List<Lesson>> lessonMap = new HashMap<>();

        if (!chapters.isEmpty()) {
            List<UUID> chapterIds = chapters.stream().map(Chapter::getChapterId).toList();
            List<Lesson> allLessons = lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds);
            lessonMap = allLessons.stream().collect(Collectors.groupingBy(Lesson::getChapterId));
        }

        Map<UUID, List<Lesson>> finalLessonMap = lessonMap;
        List<PublicChapterResponse> publicChapters = chapters.stream()
                .map(chapter -> {
                    List<Lesson> lessons = finalLessonMap.getOrDefault(chapter.getChapterId(), List.of());
                    List<PublicLessonResponse> publicLessons = lessons.stream()
                            .map(l -> new PublicLessonResponse(
                                    l.getLessonId(),
                                    l.getTitle(),
                                    l.getLessonType(),
                                    l.getSortOrder(),
                                    l.getIsFreePreview(),
                                    l.getLessonType() == LessonType.VIDEO
                                            ? l.getVideoDurationSeconds()
                                            : (l.getReadingEstimatedMinutes() != null ? l.getReadingEstimatedMinutes() * 60 : 0)
                            ))
                            .toList();

                    return new PublicChapterResponse(
                            chapter.getChapterId(),
                            chapter.getTitle(),
                            chapter.getDescription(),
                            chapter.getSortOrder(),
                            chapter.getTotalDurationSeconds(),
                            publicLessons,
                            fetchChapterQuizSummaries(chapter.getChapterId(), true)
                    );
                })
                .toList();

        return new CoursePublicDetailResponse(
                course.getCourseId(),
                course.getTitle(),
                course.getSlug(),
                course.getShortDescription(),
                course.getDescription(),
                course.getThumbnailUrl(),
                course.getTrailerVideoUrl(),
                course.getPrice(),
                course.getIsFree(),
                course.getLevel(),
                course.getLearningMode(),
                course.getEstimatedDurationHours(),
                course.getLanguage(),
                readJsonList(course.getWhatYouWillLearn()),
                readJsonList(course.getSkillsGained()),
                readJsonList(course.getToolsUsed()),
                readJsonList(course.getPrerequisites()),
                course.getTotalChapters(),
                course.getTotalLessons(),
                course.getTotalDurationSeconds(),
                course.getEnrolledCount(),
                course.getRatingAvg(),
                course.getRatingCount(),
                course.getPublishedAt(),
                course.getInstructorId(),
                categorySummary,
                publicChapters
        );
    }

    @Override
    @Transactional(readOnly = true)
    public LessonPreviewVideoResponse getPreviewLessonVideoUrl(String courseIdOrSlug, UUID lessonId) {
        if (courseIdOrSlug == null || courseIdOrSlug.isBlank()) {
            throw ResourceNotFoundException.course("null");
        }
        if (lessonId == null) {
            throw ResourceNotFoundException.lesson(null);
        }

        String trimmed = courseIdOrSlug.trim();
        Optional<Course> courseOpt;
        try {
            UUID courseId = UUID.fromString(trimmed);
            courseOpt = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId);
        } catch (IllegalArgumentException ex) {
            courseOpt = courseRepository.findBySlugAndDeletedAtIsNull(trimmed);
        }

        Course course = courseOpt.orElseThrow(() -> ResourceNotFoundException.course(trimmed));

        // 1. Strictly verify course is PUBLISHED (BR-COURSE-03)
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw ResourceNotFoundException.course(trimmed);
        }

        // 2. Resolve lesson
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        // 3. Verify chapter and course ownership
        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        if (!chapter.getCourseId().equals(course.getCourseId())) {
            throw ResourceNotFoundException.lesson(lessonId);
        }

        // 4. Verify media format (HTTP 400)
        if (lesson.getLessonType() != LessonType.VIDEO) {
            throw new IllegalArgumentException("Bài học này không phải định dạng video hoặc chưa sẵn sàng để phát.");
        }

        if (lesson.getVideoUrl() == null || lesson.getVideoUrl().isBlank()) {
            throw new IllegalArgumentException("Bài học video chưa sẵn sàng để phát.");
        }

        // 5. Verify free preview eligibility (HTTP 403)
        if (!Boolean.TRUE.equals(lesson.getIsFreePreview())) {
            throw new AccessDeniedException(
                    CourseErrorCode.LESSON_NOT_FREE_PREVIEW,
                    "Bài học này không hỗ trợ học thử miễn phí (Free Preview). Vui lòng ghi danh khóa học để truy cập nội dung."
            );
        }

        // 6. Generate Pre-signed streaming URL per BR-STREAM-01
        String streamingUrl;
        Long expiresInSeconds;
        if (lesson.getVideoSourceType() == VideoSourceType.YOUTUBE) {
            streamingUrl = lesson.getVideoUrl();
            expiresInSeconds = null;
        } else {
            streamingUrl = minioStorageService.generateVideoStreamingUrl(lesson.getVideoUrl());
            expiresInSeconds = (long) MinioStorageService.DEFAULT_VIDEO_TTL_MINUTES * 60L; // 1200 seconds
        }

        return new LessonPreviewVideoResponse(
                lesson.getLessonId(),
                streamingUrl,
                lesson.getVideoSourceType() != null ? lesson.getVideoSourceType() : VideoSourceType.MINIO,
                expiresInSeconds,
                lesson.getVideoDurationSeconds()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PublicLessonContentResponse getPublicLessonContent(
            String courseIdOrSlug,
            UUID lessonId,
            UUID requesterUserId,
            String requesterRoles
    ) {
        if (courseIdOrSlug == null || courseIdOrSlug.isBlank()) {
            throw ResourceNotFoundException.course("null");
        }
        if (lessonId == null) {
            throw ResourceNotFoundException.lesson(null);
        }

        String trimmed = courseIdOrSlug.trim();
        Optional<Course> courseOpt;
        try {
            UUID courseId = UUID.fromString(trimmed);
            courseOpt = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId);
        } catch (IllegalArgumentException ex) {
            courseOpt = courseRepository.findBySlugAndDeletedAtIsNull(trimmed);
        }

        Course course = courseOpt.orElseThrow(() -> ResourceNotFoundException.course(trimmed));

        boolean isStaff = requesterRoles != null && (
                requesterRoles.contains("ROLE_ADMIN")
                        || requesterRoles.contains("ROLE_INSTRUCTOR")
                        || requesterRoles.contains("ADMIN")
                        || requesterRoles.contains("INSTRUCTOR")
        );

        if (course.getStatus() != CourseStatus.PUBLISHED && !isStaff) {
            throw ResourceNotFoundException.course(trimmed);
        }

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        if (!chapter.getCourseId().equals(course.getCourseId())) {
            throw ResourceNotFoundException.lesson(lessonId);
        }

        boolean isFreePreview = Boolean.TRUE.equals(lesson.getIsFreePreview());
        if (!isFreePreview && !isStaff && requesterUserId == null) {
            throw new AccessDeniedException(
                    CourseErrorCode.LESSON_NOT_FREE_PREVIEW,
                    "Bài học này không hỗ trợ xem trước miễn phí. Vui lòng đăng nhập và ghi danh khóa học."
            );
        }

        List<PublicLessonContentResponse.PublicAttachmentItem> attachmentItems = List.of();
        if (attachmentRepository != null) {
            attachmentItems = attachmentRepository.findByLessonIdOrderBySortOrderAsc(lessonId).stream()
                    .map(att -> {
                        String url = att.getStoragePath();
                        if (url != null && !url.isBlank() && !url.startsWith("http://") && !url.startsWith("https://")) {
                            try {
                                url = minioStorageService.generateAttachmentDownloadUrl(url);
                            } catch (Exception ex) {
                                log.warn("Could not generate presigned attachment URL for {}: {}", att.getStoragePath(), ex.getMessage());
                            }
                        }
                        return new PublicLessonContentResponse.PublicAttachmentItem(
                                att.getAttachmentId(),
                                att.getFileName(),
                                att.getFileType(),
                                att.getFileSizeBytes(),
                                url
                        );
                    })
                    .toList();
        }

        int durationSeconds = lesson.getLessonType() == LessonType.VIDEO
                ? (lesson.getVideoDurationSeconds() != null ? lesson.getVideoDurationSeconds() : 0)
                : (lesson.getReadingEstimatedMinutes() != null ? lesson.getReadingEstimatedMinutes() * 60 : 0);

        return new PublicLessonContentResponse(
                lesson.getLessonId(),
                course.getCourseId(),
                lesson.getTitle(),
                lesson.getLessonType(),
                isFreePreview,
                durationSeconds,
                lesson.getReadingEstimatedMinutes(),
                lesson.getReadingContent(),
                attachmentItems
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PublicPlatformStatsResponse getPublicPlatformStats() {
        List<Course> published = courseRepository.findByStatusAndDeletedAtIsNull(CourseStatus.PUBLISHED);
        long publishedCourses = published.size();
        long totalLessons = published.stream()
                .mapToLong(c -> c.getTotalLessons() != null ? c.getTotalLessons() : 0L)
                .sum();
        long totalChapters = published.stream()
                .mapToLong(c -> c.getTotalChapters() != null ? c.getTotalChapters() : 0L)
                .sum();
        long totalEnrollments = published.stream()
                .mapToLong(c -> c.getEnrolledCount() != null ? c.getEnrolledCount() : 0L)
                .sum();
        long totalReviews = published.stream()
                .mapToLong(c -> c.getRatingCount() != null ? c.getRatingCount() : 0L)
                .sum();

        java.math.BigDecimal averageRating = java.math.BigDecimal.ZERO;
        if (totalReviews > 0) {
            java.math.BigDecimal weightedSum = published.stream()
                    .filter(c -> c.getRatingAvg() != null && c.getRatingCount() != null && c.getRatingCount() > 0)
                    .map(c -> c.getRatingAvg().multiply(java.math.BigDecimal.valueOf(c.getRatingCount())))
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            averageRating = weightedSum.divide(java.math.BigDecimal.valueOf(totalReviews), 1, java.math.RoundingMode.HALF_UP);
        }

        Page<CoursePublicSummaryResponse> topPage = searchPublicCourses(
                null,
                null,
                null,
                null,
                PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "enrolledCount").and(Sort.by(Sort.Direction.DESC, "createdAt")))
        );

        return new PublicPlatformStatsResponse(
                publishedCourses,
                totalLessons,
                totalChapters,
                totalEnrollments,
                averageRating,
                totalReviews,
                topPage.getContent()
        );
    }

    private Set<UUID> resolveCategoryAndDescendantIds(UUID rootCategoryId) {
        Set<UUID> result = new HashSet<>();
        result.add(rootCategoryId);
        List<Category> children = categoryRepository.findByParentId(rootCategoryId);
        for (Category child : children) {
            result.add(child.getCategoryId());
            List<Category> grandChildren = categoryRepository.findByParentId(child.getCategoryId());
            for (Category gc : grandChildren) {
                result.add(gc.getCategoryId());
            }
        }
        return result;
    }

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Map<String, String> SORT_PROPERTY_MAP = Map.ofEntries(
            Map.entry("createdat", "createdAt"),
            Map.entry("created_at", "createdAt"),
            Map.entry("updatedat", "updatedAt"),
            Map.entry("updated_at", "updatedAt"),
            Map.entry("publishedat", "publishedAt"),
            Map.entry("published_at", "publishedAt"),
            Map.entry("price", "price"),
            Map.entry("ratingavg", "ratingAvg"),
            Map.entry("rating_avg", "ratingAvg"),
            Map.entry("rating", "ratingAvg"),
            Map.entry("enrolledcount", "enrolledCount"),
            Map.entry("enrolled_count", "enrolledCount"),
            Map.entry("popular", "enrolledCount"),
            Map.entry("title", "title"),
            Map.entry("courseid", "courseId"),
            Map.entry("course_id", "courseId"),
            Map.entry("id", "courseId")
    );

    private Pageable sanitizePageable(Pageable pageable) {
        int pageNumber = Math.max(0, pageable != null ? pageable.getPageNumber() : 0);
        int pageSize = Math.min(Math.max(1, pageable != null ? pageable.getPageSize() : DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE);

        if (pageable == null || pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageNumber, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        }

        List<Sort.Order> mappedOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String rawProp = order.getProperty();
            if (rawProp == null || rawProp.isBlank()) {
                continue;
            }
            String normalized = rawProp.trim().toLowerCase();
            String canonicalProp = SORT_PROPERTY_MAP.get(normalized);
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

    @Override
    @Transactional(readOnly = true)
    public List<PublicQuizSummaryResponse> getChapterQuizzes(UUID chapterId) {
        if (chapterId == null) {
            return Collections.emptyList();
        }
        Optional<Chapter> chapterOpt = chapterRepository.findById(chapterId);
        if (chapterOpt.isEmpty()) {
            return Collections.emptyList();
        }
        boolean publishedOnly = courseRepository.findById(chapterOpt.get().getCourseId())
                .map(course -> course.getStatus() == CourseStatus.PUBLISHED)
                .orElse(true);
        return fetchChapterQuizSummaries(chapterId, publishedOnly);
    }

    private List<PublicQuizSummaryResponse> fetchChapterQuizSummaries(UUID chapterId, boolean publishedOnly) {
        if (chapterId == null) {
            return Collections.emptyList();
        }
        try {
            AssessmentChapterQuizzesResponse response = assessmentClient.getQuizzesByChapter(chapterId);
            if (response == null || response.quizzes() == null) {
                return Collections.emptyList();
            }
            return response.quizzes().stream()
                    .filter(item -> item != null && (!publishedOnly || item.status() == null || "PUBLISHED".equalsIgnoreCase(item.status())))
                    .map(item -> new PublicQuizSummaryResponse(
                            item.quizId(),
                            item.title(),
                            item.status(),
                            item.totalQuestions(),
                            item.durationMinutes()
                    ))
                    .toList();
        } catch (Exception ex) {
            log.warn("Failed to fetch quizzes from assessment-service for chapterId={}: {}", chapterId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private InstructorSummaryResponse resolveInstructorSummary(UUID instructorId) {
        if (instructorId == null) {
            return new InstructorSummaryResponse(null, "Giảng viên", null);
        }
        try {
            vn.edu.lms.course.client.AuthClient authClient = authClientProvider != null
                    ? authClientProvider.getIfAvailable()
                    : null;
            if (authClient != null) {
                vn.edu.lms.course.dto.internal.AuthUserApiResponse response = authClient.getUserById(instructorId);
                if (response != null && response.data() != null) {
                    String name = response.data().fullName();
                    if (name == null || name.isBlank()) {
                        name = response.data().userName();
                    }
                    if (name != null && !name.isBlank()) {
                        return new InstructorSummaryResponse(instructorId, name.trim(), response.data().avatarUrl());
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to resolve instructor info from auth-service for instructorId={}: {}", instructorId, ex.getMessage());
        }
        return new InstructorSummaryResponse(instructorId, "Giảng viên", null);
    }

    private CoursePublicSummaryResponse mapToPublicSummaryResponse(
            Course course,
            Category category,
            InstructorSummaryResponse resolvedInstructor
    ) {
        CategorySummaryResponse catSummary = category != null
                ? new CategorySummaryResponse(category.getCategoryId(), category.getName(), category.getSlug())
                : (course.getCategoryId() != null
                    ? new CategorySummaryResponse(course.getCategoryId(), "Chưa phân loại", "uncategorized")
                    : null);

        InstructorSummaryResponse instructorSummary = resolvedInstructor != null
                ? resolvedInstructor
                : new InstructorSummaryResponse(course.getInstructorId(), "Giảng viên", null);

        return new CoursePublicSummaryResponse(
                course.getCourseId(),
                course.getTitle(),
                course.getSlug(),
                course.getShortDescription(),
                course.getThumbnailUrl(),
                course.getPrice(),
                course.getPrice(),
                course.getIsFree(),
                course.getLevel(),
                course.getRatingAvg(),
                course.getRatingCount(),
                instructorSummary,
                catSummary
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getSuggestedKeywords(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        List<Course> published = new ArrayList<>(courseRepository.findByStatusAndDeletedAtIsNull(CourseStatus.PUBLISHED));
        if (published.isEmpty()) {
            return Collections.emptyList();
        }

        published.sort(Comparator
                .comparingInt((Course c) -> c.getEnrolledCount() != null ? c.getEnrolledCount() : 0)
                .thenComparing(c -> c.getRatingAvg() != null ? c.getRatingAvg() : java.math.BigDecimal.ZERO)
                .reversed());

        // Precompute searchable text matching CourseSpecifications.publicExplore (title + shortDescription)
        List<String> searchableTexts = new ArrayList<>(published.size());
        Set<UUID> categoryIds = new HashSet<>();
        for (Course course : published) {
            String title = course.getTitle() != null ? course.getTitle() : "";
            String shortDesc = course.getShortDescription() != null ? course.getShortDescription() : "";
            searchableTexts.add((title + " " + shortDesc).toLowerCase(Locale.ROOT));
            if (course.getCategoryId() != null) {
                categoryIds.add(course.getCategoryId());
            }
        }

        Map<String, String> candidates = new LinkedHashMap<>();
        for (Course course : published) {
            collectCandidateKeywords(parseJsonStringList(course.getSkillsGained()), candidates);
            collectCandidateKeywords(parseJsonStringList(course.getToolsUsed()), candidates);
        }

        if (!categoryIds.isEmpty()) {
            List<Category> categories = categoryRepository.findAllById(categoryIds);
            for (Category category : categories) {
                if (Boolean.TRUE.equals(category.getIsActive()) && category.getName() != null) {
                    collectCandidateKeywords(List.of(category.getName()), candidates);
                }
            }
        }

        record ScoredKeyword(String label, int matchCount, long totalEnrolled) {}
        List<ScoredKeyword> scored = new ArrayList<>();

        for (Map.Entry<String, String> entry : candidates.entrySet()) {
            String keyLower = entry.getKey();
            int matchCount = 0;
            long totalEnrolled = 0;
            for (int i = 0; i < published.size(); i++) {
                if (searchableTexts.get(i).contains(keyLower)) {
                    matchCount++;
                    Integer enrolled = published.get(i).getEnrolledCount();
                    totalEnrolled += (enrolled != null ? enrolled : 0);
                }
            }
            if (matchCount > 0) {
                scored.add(new ScoredKeyword(entry.getValue(), matchCount, totalEnrolled));
            }
        }

        scored.sort(Comparator
                .comparingLong((ScoredKeyword s) -> s.matchCount() * 1_000L + s.totalEnrolled())
                .reversed()
                .thenComparingInt(s -> s.label().length())
                .thenComparing(ScoredKeyword::label, String.CASE_INSENSITIVE_ORDER));

        List<String> result = new ArrayList<>(safeLimit);
        Set<String> seenLower = new HashSet<>();
        for (ScoredKeyword item : scored) {
            if (result.size() >= safeLimit) {
                break;
            }
            String lower = item.label().toLowerCase(Locale.ROOT);
            if (seenLower.add(lower)) {
                result.add(item.label());
            }
        }

        // Fallback: nếu chưa đủ (ví dụ khóa học chưa điền skills_gained/tools_used), lấy cụm ngắn từ tiêu đề khóa học
        if (result.size() < safeLimit) {
            for (Course course : published) {
                if (result.size() >= safeLimit) {
                    break;
                }
                String snippet = extractShortTitleKeyword(course.getTitle());
                if (snippet != null && seenLower.add(snippet.toLowerCase(Locale.ROOT))) {
                    result.add(snippet);
                }
            }
        }

        return result;
    }

    private void collectCandidateKeywords(List<String> rawItems, Map<String, String> target) {
        if (rawItems == null) {
            return;
        }
        for (String item : rawItems) {
            if (item == null) {
                continue;
            }
            String cleaned = item.trim();
            if (cleaned.length() < 2 || cleaned.length() > 32) {
                continue;
            }
            target.putIfAbsent(cleaned.toLowerCase(Locale.ROOT), cleaned);
        }
    }

    private List<String> parseJsonStringList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException ex) {
            log.debug("Failed to parse JSON keyword array: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private String extractShortTitleKeyword(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String segment = title.split("[:|\\-–—]")[0].trim();
        if (segment.length() >= 2 && segment.length() <= 24) {
            return segment;
        }
        String[] words = segment.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (sb.length() + w.length() + (sb.isEmpty() ? 0 : 1) > 24) {
                break;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(w);
        }
        String out = sb.toString().trim();
        return out.length() >= 2 ? out : null;
    }
}


