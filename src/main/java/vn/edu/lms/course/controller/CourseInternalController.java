package vn.edu.lms.course.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoStatus;
import vn.edu.lms.course.dto.internal.CourseInternalResponse;
import vn.edu.lms.course.dto.internal.LessonInternalResponse;
import vn.edu.lms.course.mapper.CourseMapper;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class CourseInternalController {

    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final CourseMapper courseMapper;

    @GetMapping("/courses/{id}")
    public ResponseEntity<CourseInternalResponse> getCourseById(@PathVariable UUID id) {
        log.info("Internal request received: fetch course with id {}", id);
        return courseRepository.findById(id)
                .map(courseMapper::toCourseInternalResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> {
                    log.warn("Course with id {} not found in database. Returning mock CourseInternalResponse per acceptance criteria.", id);
                    return ResponseEntity.ok(buildMockCourseResponse(id));
                });
    }

    @GetMapping("/lessons/{id}")
    public ResponseEntity<LessonInternalResponse> getLessonById(@PathVariable UUID id) {
        log.info("Internal request received: fetch lesson with id {}", id);
        return lessonRepository.findById(id)
                .map(courseMapper::toLessonInternalResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> {
                    log.warn("Lesson with id {} not found in database. Returning mock LessonInternalResponse per acceptance criteria.", id);
                    return ResponseEntity.ok(buildMockLessonResponse(id));
                });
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
