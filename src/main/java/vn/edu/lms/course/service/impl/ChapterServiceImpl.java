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
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.dto.instructor.chapter.ChapterCreateRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterReorderRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;
import vn.edu.lms.course.dto.instructor.chapter.ChapterUpdateRequest;
import vn.edu.lms.course.exception.ConflictException;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.NotCourseOwnerException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.AttachmentRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.service.ChapterService;
import vn.edu.lms.course.service.MinioStorageService;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChapterServiceImpl implements ChapterService {

    private final ChapterRepository chapterRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final MinioStorageService minioStorageService;
    private final CourseMapper courseMapper;

    @Override
    @Transactional
    public ChapterResponse createChapter(UUID courseId, UUID instructorId, ChapterCreateRequest request) {
        log.info("Creating chapter for course: {}, instructor: {}", courseId, instructorId);
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);
        verifyCourseNotLocked(course);

        int sortOrder;
        if (request.sortOrder() != null) {
            sortOrder = request.sortOrder();
        } else {
            sortOrder = chapterRepository.findTopByCourseIdOrderBySortOrderDesc(courseId)
                    .map(ch -> ch.getSortOrder() + 1)
                    .orElse(1);
        }

        Chapter chapter = Chapter.builder()
                .courseId(courseId)
                .title(request.title())
                .description(request.description())
                .sortOrder(sortOrder)
                .totalDurationSeconds(0)
                .build();

        Chapter saved = chapterRepository.saveAndFlush(chapter);

        // Cập nhật số chương mục trên khóa học
        course.setTotalChapters(course.getTotalChapters() + 1);
        courseRepository.save(course);

        log.info("Created chapter id={} with sortOrder={}", saved.getChapterId(), saved.getSortOrder());
        return courseMapper.toChapterResponse(saved);
    }

    @Override
    @Transactional
    public ChapterResponse updateChapter(UUID chapterId, UUID instructorId, ChapterUpdateRequest request) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ResourceNotFoundException.chapter(chapterId));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        chapter.setTitle(request.title());
        if (request.description() != null) {
            chapter.setDescription(request.description());
        }

        Chapter saved = chapterRepository.saveAndFlush(chapter);
        return courseMapper.toChapterResponse(saved);
    }

    @Override
    @Transactional
    public void deleteChapter(UUID chapterId, UUID instructorId, boolean confirmCascade) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ResourceNotFoundException.chapter(chapterId));

        Course course = findCourseAndVerifyOwnership(chapter.getCourseId(), instructorId);
        verifyCourseNotLocked(course);

        // Dọn dẹp tài nguyên bài học và MinIO
        List<Lesson> lessons = lessonRepository.findByChapterIdOrderBySortOrderAsc(chapterId);
        for (Lesson lesson : lessons) {
            if (lesson.getVideoSourceType() == VideoSourceType.MINIO && lesson.getVideoUrl() != null) {
                try {
                    minioStorageService.deleteObject(lesson.getVideoUrl());
                } catch (Exception e) {
                    log.warn("Failed to delete video object from MinIO: {}", lesson.getVideoUrl(), e);
                }
            }

            List<Attachment> attachments = attachmentRepository.findByLessonIdOrderBySortOrderAsc(lesson.getLessonId());
            for (Attachment attachment : attachments) {
                try {
                    minioStorageService.deleteObject(attachment.getStoragePath());
                } catch (Exception e) {
                    log.warn("Failed to delete attachment object from MinIO: {}", attachment.getStoragePath(), e);
                }
            }
            attachmentRepository.deleteByLessonId(lesson.getLessonId());
        }

        lessonRepository.deleteByChapterId(chapterId);
        chapterRepository.delete(chapter);

        // Cuộn lại tổng thời lượng, tổng bài học, tổng chương
        int totalDuration = chapterRepository.sumDurationByCourseId(course.getCourseId());
        long totalLessons = chapterRepository.countLessonsByCourseId(course.getCourseId());
        long totalChapters = chapterRepository.countByCourseId(course.getCourseId());

        course.setTotalDurationSeconds(totalDuration);
        course.setTotalLessons((int) totalLessons);
        course.setTotalChapters((int) totalChapters);
        courseRepository.save(course);

        log.info("Deleted chapter {} and rolled up course {}: duration={}, lessons={}, chapters={}",
                chapterId, course.getCourseId(), totalDuration, totalLessons, totalChapters);
    }

    @Override
    @Transactional
    public void reorderChapters(UUID courseId, UUID instructorId, ChapterReorderRequest request) {
        Course course = findCourseAndVerifyOwnership(courseId, instructorId);
        verifyCourseNotLocked(course);

        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        Map<UUID, Chapter> chapterMap = chapters.stream()
                .collect(Collectors.toMap(Chapter::getChapterId, Function.identity()));

        List<UUID> orderedIds = request.orderedChapterIds();
        for (int i = 0; i < orderedIds.size(); i++) {
            UUID id = orderedIds.get(i);
            Chapter chapter = chapterMap.get(id);
            if (chapter == null) {
                throw ResourceNotFoundException.chapter(id);
            }
            chapter.setSortOrder(i + 1);
        }

        chapterRepository.saveAll(chapters);
        log.info("Successfully reordered {} chapters for course {}", orderedIds.size(), courseId);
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
}
