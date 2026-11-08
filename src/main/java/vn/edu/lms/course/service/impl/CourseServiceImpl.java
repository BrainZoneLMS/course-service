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
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.OutboxStatus;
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
import vn.edu.lms.course.repository.OutboxEventRepository;
import vn.edu.lms.course.service.CourseService;
import vn.edu.lms.course.util.SlugUtils;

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
    private final OutboxEventRepository outboxEventRepository;
    private final CourseMapper courseMapper;
    private final ObjectMapper objectMapper;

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

        Course saved = courseRepository.save(course);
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
                            lessonResponses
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

        Course saved = courseRepository.save(course);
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
        innerPayload.put("courseId", courseId);
        innerPayload.put("title", course.getTitle());
        innerPayload.put("instructorId", course.getInstructorId());
        innerPayload.put("submissionType", "INITIAL_CREATION");
        innerPayload.put("totalChapters", course.getTotalChapters());
        innerPayload.put("totalLessons", course.getTotalLessons());
        innerPayload.put("totalDurationSeconds", course.getTotalDurationSeconds());

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", "COURSE_SUBMITTED");
        envelope.put("timestamp", OffsetDateTime.now().toString());
        envelope.put("correlationId", UUID.randomUUID().toString());
        envelope.put("producer", "course-service");
        envelope.put("version", "1.0");
        envelope.put("payload", innerPayload);

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .aggregateType("COURSE")
                .aggregateId(courseId)
                .eventType("COURSE_SUBMITTED")
                .payload(writeJsonString(envelope))
                .status(OutboxStatus.PENDING)
                .build();

        outboxEventRepository.save(outboxEvent);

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
}


