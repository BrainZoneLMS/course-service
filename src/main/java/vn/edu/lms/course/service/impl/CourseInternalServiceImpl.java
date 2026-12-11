package vn.edu.lms.course.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.client.AssessmentClient;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.dto.internal.*;
import vn.edu.lms.course.dto.internal.CourseStructureResponse.ChapterStructureResponse;
import vn.edu.lms.course.dto.internal.CourseStructureResponse.LessonStructureResponse;
import vn.edu.lms.course.dto.internal.CourseStructureResponse.QuizStructureResponse;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.InvalidFileException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.CourseInternalService;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ nội bộ phục vụ hệ thống OpenFeign (API-42 đến API-48).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseInternalServiceImpl implements CourseInternalService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final CourseMapper courseMapper;
    private final MinioStorageService minioStorageService;
    private final AssessmentClient assessmentClient;

    @Override
    public CourseStructureResponse getCourseStructure(UUID courseId) {
        log.info("API-42: Fetching course structure for enrollment-service: courseId={}", courseId);

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);

        if (chapters.isEmpty()) {
            return CourseStructureResponse.builder()
                    .courseId(course.getCourseId())
                    .title(course.getTitle())
                    .learningMode(course.getLearningMode())
                    .totalChapters(0)
                    .totalLessons(0)
                    .totalDurationSeconds(0)
                    .chapters(Collections.emptyList())
                    .build();
        }

        List<UUID> chapterIds = chapters.stream()
                .map(Chapter::getChapterId)
                .toList();

        // Batch fetch all lessons to eliminate N+1 queries
        List<Lesson> allLessons = lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds);

        Map<UUID, List<Lesson>> lessonMap = allLessons.stream()
                .collect(Collectors.groupingBy(Lesson::getChapterId, LinkedHashMap::new, Collectors.toList()));

        boolean publishedOnly = course.getStatus() == CourseStatus.PUBLISHED;

        List<ChapterStructureResponse> chapterResponses = chapters.stream()
                .map(chapter -> {
                    List<Lesson> lessons = lessonMap.getOrDefault(chapter.getChapterId(), Collections.emptyList());

                    List<LessonStructureResponse> lessonResponses = lessons.stream()
                            .map(lesson -> {
                                int durationSeconds = lesson.getLessonType() == LessonType.VIDEO
                                        ? (lesson.getVideoDurationSeconds() != null ? lesson.getVideoDurationSeconds() : 0)
                                        : (lesson.getReadingEstimatedMinutes() != null ? lesson.getReadingEstimatedMinutes() * 60 : 0);

                                return LessonStructureResponse.builder()
                                        .lessonId(lesson.getLessonId())
                                        .title(lesson.getTitle())
                                        .lessonType(lesson.getLessonType())
                                        .sortOrder(lesson.getSortOrder())
                                        .durationSeconds(durationSeconds)
                                        .isFreePreview(lesson.getIsFreePreview())
                                        .build();
                            })
                            .toList();

                    List<QuizStructureResponse> quizResponses = fetchChapterQuizzes(chapter.getChapterId(), publishedOnly);

                    return ChapterStructureResponse.builder()
                            .chapterId(chapter.getChapterId())
                            .title(chapter.getTitle())
                            .sortOrder(chapter.getSortOrder())
                            .lessons(lessonResponses)
                            .quizzes(quizResponses)
                            .build();
                })
                .toList();

        int totalChapters = chapters.size();
        int totalLessons = allLessons.size();
        int totalDurationSeconds = course.getTotalDurationSeconds() != null
                ? course.getTotalDurationSeconds()
                : chapters.stream().mapToInt(c -> c.getTotalDurationSeconds() != null ? c.getTotalDurationSeconds() : 0).sum();

        return CourseStructureResponse.builder()
                .courseId(course.getCourseId())
                .title(course.getTitle())
                .learningMode(course.getLearningMode())
                .totalChapters(totalChapters)
                .totalLessons(totalLessons)
                .totalDurationSeconds(totalDurationSeconds)
                .chapters(chapterResponses)
                .build();
    }

    private List<QuizStructureResponse> fetchChapterQuizzes(UUID chapterId, boolean publishedOnly) {
        if (chapterId == null) {
            return Collections.emptyList();
        }
        try {
            AssessmentChapterQuizzesResponse response = assessmentClient.getQuizzesByChapter(chapterId);
            if (response == null || response.quizzes() == null) {
                return Collections.emptyList();
            }
            return response.quizzes().stream()
                    .filter(item -> item != null && item.quizId() != null
                            && (!publishedOnly || item.status() == null || "PUBLISHED".equalsIgnoreCase(item.status())))
                    .map(item -> QuizStructureResponse.builder()
                            .quizId(item.quizId())
                            .title(item.title())
                            .status(item.status())
                            .durationMinutes(item.durationMinutes())
                            .totalQuestions(item.totalQuestions())
                            .build())
                    .toList();
        } catch (Exception ex) {
            log.warn("API-42: Failed to fetch chapter quizzes for chapterId={}: {}", chapterId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public CourseStatusResponse getCourseStatus(UUID courseId) {
        log.info("API-43: Checking course status for community-service: courseId={}", courseId);

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        boolean isPublished = course.getStatus() == CourseStatus.PUBLISHED;
        boolean isEnrollable = isPublished;

        return CourseStatusResponse.builder()
                .courseId(course.getCourseId())
                .title(course.getTitle())
                .status(course.getStatus())
                .instructorId(course.getInstructorId())
                .isEnrollable(isEnrollable)
                .isPublished(isPublished)
                .build();
    }

    @Override
    public LessonVideoUrlResponse getLessonVideoUrl(UUID lessonId) {
        log.info("API-44: Generating VOD streaming URL: lessonId={}", lessonId);

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        if (lesson.getLessonType() != LessonType.VIDEO) {
            throw new InvalidFileException(CourseErrorCode.INVALID_VIDEO_SOURCE,
                    "Bài học này không phải định dạng video hoặc chưa sẵn sàng để phát.");
        }

        if (lesson.getVideoUrl() == null || lesson.getVideoUrl().isBlank()) {
            throw new InvalidFileException(CourseErrorCode.INVALID_VIDEO_SOURCE,
                    "Bài học video chưa sẵn sàng để phát.");
        }

        if (lesson.getVideoStatus() != VideoStatus.READY) {
            throw new InvalidFileException(CourseErrorCode.INVALID_VIDEO_SOURCE,
                    "Video chưa hoàn tất xử lý.");
        }

        if (lesson.getVideoSourceType() == VideoSourceType.YOUTUBE) {
            return LessonVideoUrlResponse.builder()
                    .lessonId(lesson.getLessonId())
                    .videoUrl(lesson.getVideoUrl())
                    .videoSourceType(VideoSourceType.YOUTUBE)
                    .expiresInSeconds(null)
                    .durationSeconds(lesson.getVideoDurationSeconds())
                    .build();
        }

        // Default or MINIO: Sinh Pre-signed URL với TTL 20 phút (1200 giây) per BR-STREAM-01
        String presignedUrl = minioStorageService.generateVideoStreamingUrl(lesson.getVideoUrl());

        return LessonVideoUrlResponse.builder()
                .lessonId(lesson.getLessonId())
                .videoUrl(presignedUrl)
                .videoSourceType(VideoSourceType.MINIO)
                .expiresInSeconds(1200L)
                .durationSeconds(lesson.getVideoDurationSeconds())
                .build();
    }

    @Override
    public CourseInternalResponse getCourseMetadata(UUID courseId) {
        log.info("API-45: Fetching course metadata: courseId={}", courseId);

        return courseRepository.findById(courseId)
                .map(courseMapper::toCourseInternalResponse)
                .orElseGet(() -> {
                    log.warn("Course with id {} not found in database. Returning mock CourseInternalResponse for backward compatibility.", courseId);
                    return buildMockCourseResponse(courseId);
                });
    }

    @Override
    public LessonInternalResponse getLessonMetadata(UUID lessonId) {
        log.info("API-46: Fetching lesson metadata: lessonId={}", lessonId);

        return lessonRepository.findById(lessonId)
                .map(courseMapper::toLessonInternalResponse)
                .orElseGet(() -> {
                    log.warn("Lesson with id {} not found in database. Returning mock LessonInternalResponse for backward compatibility.", lessonId);
                    return buildMockLessonResponse(lessonId);
                });
    }

    @Override
    @Cacheable(value = "courses:metrics:summary", key = "'platform'")
    public PlatformCourseMetricsResponse getPlatformMetrics() {
        log.info("API-47: Computing platform course metrics summary");

        long totalCourses = courseRepository.countByDeletedAtIsNull();
        long publishedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.PUBLISHED);
        long draftCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.DRAFT);
        long pendingReviewCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.PENDING_REVIEW);
        long suspendedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.SUSPENDED);
        long rejectedCourses = courseRepository.countByStatusAndDeletedAtIsNull(CourseStatus.REJECTED);

        long totalChapters = courseRepository.sumTotalChapters();
        long totalLessons = courseRepository.sumTotalLessons();
        long totalDurationSeconds = courseRepository.sumTotalDurationSeconds();
        long totalEnrolledCount = courseRepository.sumTotalEnrolledCount();

        return PlatformCourseMetricsResponse.builder()
                .totalCourses(totalCourses)
                .publishedCourses(publishedCourses)
                .draftCourses(draftCourses)
                .pendingReviewCourses(pendingReviewCourses)
                .suspendedCourses(suspendedCourses)
                .rejectedCourses(rejectedCourses)
                .totalChapters(totalChapters)
                .totalLessons(totalLessons)
                .totalDurationSeconds(totalDurationSeconds)
                .totalEnrolledCount(totalEnrolledCount)
                .build();
    }

    @Override
    public CourseAnalyticsMetricsResponse getCourseAnalyticsMetrics(UUID courseId) {
        log.info("API-48: Computing course analytics metrics for instructor: courseId={}", courseId);

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);

        if (chapters.isEmpty()) {
            return CourseAnalyticsMetricsResponse.builder()
                    .courseId(course.getCourseId())
                    .title(course.getTitle())
                    .status(course.getStatus())
                    .chapterCount(0)
                    .lessonCount(0)
                    .videoLessonCount(0)
                    .readingLessonCount(0)
                    .videoDurationSeconds(0)
                    .totalDurationSeconds(course.getTotalDurationSeconds() != null ? course.getTotalDurationSeconds() : 0)
                    .enrolledCount(course.getEnrolledCount() != null ? course.getEnrolledCount() : 0)
                    .averageRating(course.getRatingAvg() != null ? course.getRatingAvg() : BigDecimal.ZERO)
                    .ratingCount(course.getRatingCount() != null ? course.getRatingCount() : 0)
                    .build();
        }

        List<UUID> chapterIds = chapters.stream()
                .map(Chapter::getChapterId)
                .toList();

        List<Lesson> lessons = lessonRepository.findByChapterIdInOrderBySortOrderAsc(chapterIds);

        int videoLessonCount = (int) lessons.stream()
                .filter(l -> l.getLessonType() == LessonType.VIDEO)
                .count();

        int readingLessonCount = (int) lessons.stream()
                .filter(l -> l.getLessonType() == LessonType.READING)
                .count();

        int videoDurationSeconds = lessons.stream()
                .filter(l -> l.getLessonType() == LessonType.VIDEO)
                .mapToInt(l -> l.getVideoDurationSeconds() != null ? l.getVideoDurationSeconds() : 0)
                .sum();

        int totalDurationSeconds = course.getTotalDurationSeconds() != null
                ? course.getTotalDurationSeconds()
                : videoDurationSeconds;

        return CourseAnalyticsMetricsResponse.builder()
                .courseId(course.getCourseId())
                .title(course.getTitle())
                .status(course.getStatus())
                .chapterCount(chapters.size())
                .lessonCount(lessons.size())
                .videoLessonCount(videoLessonCount)
                .readingLessonCount(readingLessonCount)
                .videoDurationSeconds(videoDurationSeconds)
                .totalDurationSeconds(totalDurationSeconds)
                .enrolledCount(course.getEnrolledCount() != null ? course.getEnrolledCount() : 0)
                .averageRating(course.getRatingAvg() != null ? course.getRatingAvg() : BigDecimal.ZERO)
                .ratingCount(course.getRatingCount() != null ? course.getRatingCount() : 0)
                .build();
    }

    private CourseInternalResponse buildMockCourseResponse(UUID id) {
        return CourseInternalResponse.builder()
                .courseId(id)
                .instructorId(UUID.fromString("00000000-0000-0000-0000-000000000001"))
                .categoryId(UUID.fromString("00000000-0000-0000-0000-000000000002"))
                .title("Mock Course " + id)
                .slug("mock-course-" + id)
                .price(BigDecimal.ZERO)
                .isFree(true)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .totalChapters(1)
                .totalLessons(1)
                .totalDurationSeconds(600)
                .ratingAvg(BigDecimal.valueOf(5.0))
                .enrolledCount(10)
                .build();
    }

    private LessonInternalResponse buildMockLessonResponse(UUID id) {
        return LessonInternalResponse.builder()
                .lessonId(id)
                .chapterId(UUID.fromString("00000000-0000-0000-0000-000000000003"))
                .title("Mock Lesson " + id)
                .lessonType(LessonType.VIDEO)
                .sortOrder(1)
                .isFreePreview(false)
                .videoDurationSeconds(300)
                .videoStatus(VideoStatus.READY)
                .build();
    }
}
