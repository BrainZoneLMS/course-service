package vn.edu.lms.course.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.domain.enums.*;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicDetailResponse;
import vn.edu.lms.course.dto.course.publicbrowse.CoursePublicSummaryResponse;
import vn.edu.lms.course.dto.course.publicbrowse.LessonPreviewVideoResponse;
import vn.edu.lms.course.exception.AccessDeniedException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;
import vn.edu.lms.course.repository.OutboxEventRepository;
import vn.edu.lms.course.service.impl.CourseServiceImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoursePublicServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ChapterRepository chapterRepository;

    @Mock
    private LessonRepository lessonRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private CourseMapper courseMapper;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private MinioStorageService minioStorageService;

    @Mock
    private vn.edu.lms.course.client.AssessmentClient assessmentClient;

    @InjectMocks
    private CourseServiceImpl courseService;

    private Course sampleCourse;
    private Category sampleCategory;
    private Chapter sampleChapter;
    private Lesson sampleLesson;

    @BeforeEach
    void setUp() {
        UUID categoryId = UUID.randomUUID();
        sampleCategory = Category.builder()
                .categoryId(categoryId)
                .name("Backend")
                .slug("backend")
                .isActive(true)
                .build();

        sampleCourse = Course.builder()
                .courseId(UUID.randomUUID())
                .instructorId(UUID.randomUUID())
                .categoryId(categoryId)
                .title("Spring Boot Mastery")
                .slug("spring-boot-mastery")
                .status(CourseStatus.PUBLISHED)
                .price(BigDecimal.valueOf(100000))
                .isFree(false)
                .level(CourseLevel.ADVANCED)
                .build();

        sampleChapter = Chapter.builder()
                .chapterId(UUID.randomUUID())
                .courseId(sampleCourse.getCourseId())
                .title("Chapter 1")
                .sortOrder(1)
                .build();

        sampleLesson = Lesson.builder()
                .lessonId(UUID.randomUUID())
                .chapterId(sampleChapter.getChapterId())
                .title("Lesson 1")
                .lessonType(LessonType.VIDEO)
                .isFreePreview(true)
                .videoUrl("courses/media/preview.mp4")
                .videoStatus(VideoStatus.READY)
                .build();
    }

    @Test
    @DisplayName("searchCourses: Phân trang & lọc Specification trả về Page CoursePublicSummaryResponse")
    void searchCourses_ExecutesSpecificationAndMapsDto() {
        Pageable pageable = PageRequest.of(0, 10);
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(sampleCourse), pageable, 1));
        when(categoryRepository.findAllById(any())).thenReturn(List.of(sampleCategory));

        Page<CoursePublicSummaryResponse> result = courseService.searchCourses(
                null, sampleCategory.getCategoryId(), null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).title()).isEqualTo("Spring Boot Mastery");
        verify(courseRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("getPublicCourseDetail: Nhận diện UUID và gom đề cương không bị N+1")
    void getPublicCourseDetail_ByUuid_LoadsCurriculumEfficiently() {
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(sampleCourse.getCourseId()))
                .thenReturn(Optional.of(sampleCourse));
        when(categoryRepository.findById(sampleCourse.getCategoryId()))
                .thenReturn(Optional.of(sampleCategory));
        when(chapterRepository.findByCourseIdOrderBySortOrderAsc(sampleCourse.getCourseId()))
                .thenReturn(List.of(sampleChapter));
        when(lessonRepository.findByChapterIdInOrderBySortOrderAsc(List.of(sampleChapter.getChapterId())))
                .thenReturn(List.of(sampleLesson));

        CoursePublicDetailResponse detail = courseService.getPublicCourseDetail(sampleCourse.getCourseId().toString());

        assertThat(detail.id()).isEqualTo(sampleCourse.getCourseId());
        assertThat(detail.chapters()).hasSize(1);
        assertThat(detail.chapters().get(0).lessons()).hasSize(1);
        // Xác minh chỉ query 2 lần CSDL cho đề cương
        verify(chapterRepository, times(1)).findByCourseIdOrderBySortOrderAsc(sampleCourse.getCourseId());
        verify(lessonRepository, times(1)).findByChapterIdInOrderBySortOrderAsc(any());
    }

    @Test
    @DisplayName("getPublicCourseDetail: Ném ResourceNotFoundException khi khóa học chưa PUBLISHED")
    void getPublicCourseDetail_UnpublishedCourse_ThrowsException() {
        sampleCourse.setStatus(CourseStatus.DRAFT);
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(sampleCourse.getCourseId()))
                .thenReturn(Optional.of(sampleCourse));

        assertThatThrownBy(() -> courseService.getPublicCourseDetail(sampleCourse.getCourseId().toString()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getFreePreviewLessonVideoUrl: Sinh URL streaming MinIO với TTL 20 phút (BR-STREAM-01)")
    void getFreePreviewVideoUrl_Success_ReturnsPresignedUrl() {
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(sampleCourse.getCourseId()))
                .thenReturn(Optional.of(sampleCourse));
        when(lessonRepository.findById(sampleLesson.getLessonId()))
                .thenReturn(Optional.of(sampleLesson));
        when(chapterRepository.findById(sampleLesson.getChapterId()))
                .thenReturn(Optional.of(sampleChapter));
        when(minioStorageService.generateVideoStreamingUrl(sampleLesson.getVideoUrl()))
                .thenReturn("http://presigned.minio.url/preview.mp4");

        LessonPreviewVideoResponse response = courseService.getFreePreviewLessonVideoUrl(
                sampleCourse.getCourseId(), sampleLesson.getLessonId());

        assertThat(response.videoUrl()).isEqualTo("http://presigned.minio.url/preview.mp4");
        assertThat(response.expiresInSeconds()).isEqualTo(1200L);
        verify(minioStorageService).generateVideoStreamingUrl(sampleLesson.getVideoUrl());
    }

    @Test
    @DisplayName("getFreePreviewLessonVideoUrl: Ném AccessDeniedException khi bài học không cho học thử")
    void getFreePreviewVideoUrl_NotFreePreview_ThrowsAccessDenied() {
        sampleLesson.setIsFreePreview(false);
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(sampleCourse.getCourseId()))
                .thenReturn(Optional.of(sampleCourse));
        when(lessonRepository.findById(sampleLesson.getLessonId()))
                .thenReturn(Optional.of(sampleLesson));
        when(chapterRepository.findById(sampleLesson.getChapterId()))
                .thenReturn(Optional.of(sampleChapter));

        assertThatThrownBy(() -> courseService.getFreePreviewLessonVideoUrl(
                sampleCourse.getCourseId(), sampleLesson.getLessonId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("không hỗ trợ học thử");
    }
}
