package vn.edu.lms.course.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Attachment;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.domain.enums.VideoStatus;
import vn.edu.lms.course.dto.lesson.*;
import vn.edu.lms.course.exception.*;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.AttachmentRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.LessonService;
import vn.edu.lms.course.service.MinioStorageService;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LessonServiceImpl implements LessonService {

    private final LessonRepository lessonRepository;
    private final ChapterRepository chapterRepository;
    private final CourseRepository courseRepository;
    private final AttachmentRepository attachmentRepository;
    private final MinioStorageService minioStorageService;
    private final CourseMapper courseMapper;

    private static final long MAX_VIDEO_SIZE_BYTES = 2L * 1024 * 1024 * 1024; // 2 GB
    private static final Pattern YOUTUBE_PATTERN = Pattern.compile(
            "^(?:https?:\\/\\/)?(?:www\\.)?(?:youtube\\.com\\/(?:watch\\?v=|embed\\/)|youtu\\.be\\/)([a-zA-Z0-9_-]{11})"
    );

    @Override
    @Transactional
    public LessonResponse createLesson(UUID chapterId, UUID instructorId, LessonCreateRequest request) {
        log.info("Creating lesson in chapter {}: title='{}', type={}", chapterId, request.title(), request.lessonType());

        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ResourceNotFoundException.chapter(chapterId));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        int sortOrder;
        if (request.sortOrder() != null) {
            sortOrder = request.sortOrder();
        } else {
            sortOrder = lessonRepository.findTopByChapterIdOrderBySortOrderDesc(chapterId)
                    .map(l -> l.getSortOrder() + 1)
                    .orElse(1);
        }

        Lesson.LessonBuilder builder = Lesson.builder()
                .chapterId(chapterId)
                .title(request.title())
                .lessonType(request.lessonType())
                .sortOrder(sortOrder)
                .isFreePreview(Boolean.TRUE.equals(request.isFreePreview()))
                .videoDurationSeconds(0);

        if (request.lessonType() == LessonType.VIDEO) {
            builder.videoStatus(VideoStatus.PENDING_UPLOAD);
        }

        Lesson saved = lessonRepository.saveAndFlush(builder.build());

        // Cập nhật tổng số bài học trên Course
        course.setTotalLessons(course.getTotalLessons() + 1);
        courseRepository.save(course);

        log.info("Lesson created successfully: id={}, chapterId={}", saved.getLessonId(), chapterId);
        return courseMapper.toLessonResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LessonResponse getLessonById(UUID lessonId, UUID instructorId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        return courseMapper.toLessonResponse(lesson);
    }

    @Override
    @Transactional
    public LessonResponse updateLesson(UUID lessonId, UUID instructorId, LessonUpdateRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        boolean typeChangedToReading = lesson.getLessonType() == LessonType.VIDEO
                && request.lessonType() == LessonType.READING;

        if (request.title() != null && !request.title().isBlank()) {
            lesson.setTitle(request.title());
        }
        if (request.isFreePreview() != null) {
            lesson.setIsFreePreview(request.isFreePreview());
        }
        if (request.readingContent() != null) {
            lesson.setReadingContent(request.readingContent());
        }
        if (request.readingEstimatedMinutes() != null) {
            lesson.setReadingEstimatedMinutes(request.readingEstimatedMinutes());
        }

        if (request.lessonType() != null) {
            lesson.setLessonType(request.lessonType());
        }

        if (typeChangedToReading) {
            if (lesson.getVideoSourceType() == VideoSourceType.MINIO && lesson.getVideoUrl() != null) {
                try {
                    minioStorageService.deleteObject(lesson.getVideoUrl());
                } catch (Exception e) {
                    log.warn("Failed to clean up video file on type switch: {}", lesson.getVideoUrl(), e);
                }
            }
            lesson.setVideoSourceType(null);
            lesson.setVideoUrl(null);
            lesson.setVideoStatus(null);
            lesson.setVideoDurationSeconds(0);
        }

        Lesson saved = lessonRepository.saveAndFlush(lesson);

        if (typeChangedToReading) {
            rollupDuration(chapter, course);
        }

        return courseMapper.toLessonResponse(saved);
    }

    @Override
    @Transactional
    public void deleteLesson(UUID lessonId, UUID instructorId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        // Xóa video MinIO nếu có
        if (lesson.getVideoSourceType() == VideoSourceType.MINIO && lesson.getVideoUrl() != null) {
            try {
                minioStorageService.deleteObject(lesson.getVideoUrl());
            } catch (Exception e) {
                log.warn("Failed to delete video file on lesson delete: {}", lesson.getVideoUrl(), e);
            }
        }

        // Xóa attachments
        List<Attachment> attachments = attachmentRepository.findByLessonIdOrderBySortOrderAsc(lessonId);
        for (Attachment attachment : attachments) {
            try {
                minioStorageService.deleteObject(attachment.getStoragePath());
            } catch (Exception e) {
                log.warn("Failed to delete attachment file: {}", attachment.getStoragePath(), e);
            }
        }
        attachmentRepository.deleteByLessonId(lessonId);

        lessonRepository.delete(lesson);

        // Rollup
        rollupDuration(chapter, course);
        course.setTotalLessons(Math.max(0, course.getTotalLessons() - 1));
        courseRepository.save(course);

        log.info("Deleted lesson {} and updated course {} totalLessons={}", lessonId, course.getCourseId(), course.getTotalLessons());
    }

    @Override
    @Transactional
    public void reorderLessons(UUID chapterId, UUID instructorId, LessonReorderRequest request) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ResourceNotFoundException.chapter(chapterId));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        List<Lesson> lessons = lessonRepository.findByChapterIdOrderBySortOrderAsc(chapterId);
        Map<UUID, Lesson> lessonMap = lessons.stream()
                .collect(Collectors.toMap(Lesson::getLessonId, Function.identity()));

        List<UUID> orderedIds = request.orderedLessonIds();
        for (int i = 0; i < orderedIds.size(); i++) {
            UUID id = orderedIds.get(i);
            Lesson lesson = lessonMap.get(id);
            if (lesson == null) {
                throw ResourceNotFoundException.lesson(id);
            }
            lesson.setSortOrder(i + 1);
        }

        lessonRepository.saveAll(lessons);
        log.info("Reordered {} lessons in chapter {}", orderedIds.size(), chapterId);
    }

    @Override
    @Transactional
    public VideoUploadUrlResponse generateVideoUploadUrl(UUID lessonId, UUID instructorId, VideoUploadUrlRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        if (lesson.getLessonType() != LessonType.VIDEO) {
            throw new BusinessRuleViolationException("BR-VIDEO-01", "Chỉ bài học dạng VIDEO mới được tạo URL tải video");
        }

        if (request.fileSizeBytes() > MAX_VIDEO_SIZE_BYTES) {
            throw new InvalidFileException(CourseErrorCode.FILE_SIZE_EXCEEDED, "Kích thước video vượt quá giới hạn tối đa 2GB");
        }

        String mimeType = resolveVideoMimeType(request.fileName());
        minioStorageService.validateVideoMimeType(mimeType);

        String storageKey = minioStorageService.buildLessonVideoObjectKey(course.getCourseId(), lessonId, request.fileName());
        String uploadUrl = minioStorageService.generatePresignedUploadUrl(storageKey, 15);

        lesson.setVideoSourceType(VideoSourceType.MINIO);
        lesson.setVideoStatus(VideoStatus.PENDING_UPLOAD);
        lesson.setVideoUrl(storageKey);
        lessonRepository.save(lesson);

        return new VideoUploadUrlResponse(uploadUrl, storageKey, 900);
    }

    @Override
    @Transactional
    public LessonResponse confirmVideoUpload(UUID lessonId, UUID instructorId, VideoConfirmRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        boolean exists = minioStorageService.doesObjectExist(request.storageKey());
        if (!exists) {
            throw new ResourceNotFoundException(CourseErrorCode.RESOURCE_NOT_FOUND,
                    "Tệp video chưa được tải lên hoặc không tồn tại trên hệ thống lưu trữ: " + request.storageKey());
        }

        lesson.setVideoSourceType(VideoSourceType.MINIO);
        lesson.setVideoUrl(request.storageKey());
        lesson.setVideoDurationSeconds(request.durationSeconds());
        lesson.setVideoStatus(VideoStatus.READY);
        Lesson saved = lessonRepository.saveAndFlush(lesson);

        rollupDuration(chapter, course);

        return courseMapper.toLessonResponse(saved);
    }

    @Override
    @Transactional
    public LessonResponse updateYoutubeVideo(UUID lessonId, UUID instructorId, VideoYoutubeRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        Chapter chapter = chapterRepository.findById(lesson.getChapterId())
                .orElseThrow(() -> ResourceNotFoundException.chapter(lesson.getChapterId()));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        Matcher matcher = YOUTUBE_PATTERN.matcher(request.youtubeUrl().trim());
        if (!matcher.find()) {
            throw new InvalidFileException("Đường dẫn YouTube không đúng định dạng chuẩn: " + request.youtubeUrl());
        }

        String videoId = matcher.group(1);
        String normalizedUrl = "https://www.youtube.com/watch?v=" + videoId;

        lesson.setVideoSourceType(VideoSourceType.YOUTUBE);
        lesson.setVideoUrl(normalizedUrl);
        lesson.setVideoDurationSeconds(request.durationSeconds());
        lesson.setVideoStatus(VideoStatus.READY);
        Lesson saved = lessonRepository.saveAndFlush(lesson);

        rollupDuration(chapter, course);

        return courseMapper.toLessonResponse(saved);
    }

    private Course findCourseAndVerifyOwnership(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (!course.getInstructorId().equals(instructorId)) {
            throw new NotCourseOwnerException(instructorId, courseId);
        }
        return course;
    }

    private void verifyCourseNotLocked(Course course) {
        if (course.getStatus() == CourseStatus.PENDING_REVIEW) {
            throw new ConflictException(CourseErrorCode.COURSE_LOCKED_PENDING_REVIEW,
                    "Khóa học đang trong quá trình xét duyệt kiểm duyệt (PENDING_REVIEW), không thể chỉnh sửa đề cương.");
        }
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            throw new ConflictException(CourseErrorCode.COURSE_ALREADY_PUBLISHED_USE_DRAFT,
                    "Khóa học đã xuất bản (PUBLISHED). Để chỉnh sửa, vui lòng khởi tạo bản nháp song song (Shadow Draft) qua API POST /api/v1/instructor/courses/{id}/shadow-draft.");
        }
    }

    private void rollupDuration(Chapter chapter, Course course) {
        int chapterDuration = lessonRepository.sumDurationByChapterId(chapter.getChapterId());
        chapter.setTotalDurationSeconds(chapterDuration);
        chapterRepository.save(chapter);

        int courseDuration = chapterRepository.sumDurationByCourseId(course.getCourseId());
        course.setTotalDurationSeconds(courseDuration);
        courseRepository.save(course);
    }

    private String resolveVideoMimeType(String filename) {
        if (filename == null) return "application/octet-stream";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".webm")) return "video/webm";
        if (lower.endsWith(".mov")) return "video/quicktime";
        if (lower.endsWith(".mkv")) return "video/x-matroska";
        return "application/octet-stream";
    }
}
