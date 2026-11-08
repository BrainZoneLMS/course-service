package vn.edu.lms.course.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.dto.instructor.chapter.ChapterCreateRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterReorderRequest;
import vn.edu.lms.course.dto.instructor.chapter.ChapterResponse;
import vn.edu.lms.course.dto.instructor.chapter.ChapterUpdateRequest;
import vn.edu.lms.course.security.aop.CheckCourseOwnership;
import vn.edu.lms.course.security.aop.CheckCourseOwnership.ResourceType;
import vn.edu.lms.course.service.ChapterService;

import java.net.URI;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/instructor")
@RequiredArgsConstructor
@Validated
public class InstructorChapterController {

    private final ChapterService chapterService;

    // POST /api/v1/instructor/courses/{id}/chapters (API-14)
    @PostMapping("/courses/{id}/chapters")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<ChapterResponse> createChapter(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody ChapterCreateRequest request
    ) {
        log.info("Instructor {} creating chapter in course {}", instructorId, id);
        ChapterResponse response = chapterService.createChapter(id, instructorId, request);
        URI location = URI.create("/api/v1/instructor/chapters/" + response.chapterId());
        return ResponseEntity.created(location).body(response);
    }

    // PUT /api/v1/instructor/chapters/{id} (API-15)
    @PutMapping("/chapters/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.CHAPTER, idParamName = "id")
    public ResponseEntity<ChapterResponse> updateChapter(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody ChapterUpdateRequest request
    ) {
        log.info("Instructor {} updating chapter {}", instructorId, id);
        ChapterResponse response = chapterService.updateChapter(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // DELETE /api/v1/instructor/chapters/{id} (API-16)
    @DeleteMapping("/chapters/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.CHAPTER, idParamName = "id")
    public ResponseEntity<Void> deleteChapter(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @RequestParam(defaultValue = "true") boolean confirmCascade
    ) {
        log.info("Instructor {} deleting chapter {}", instructorId, id);
        chapterService.deleteChapter(id, instructorId, confirmCascade);
        return ResponseEntity.noContent().build();
    }

    // PUT /api/v1/instructor/courses/{id}/chapters/reorder (API-17)
    @PutMapping("/courses/{id}/chapters/reorder")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<Void> reorderChapters(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody ChapterReorderRequest request
    ) {
        log.info("Instructor {} reordering chapters for course {}", instructorId, id);
        chapterService.reorderChapters(id, instructorId, request);
        return ResponseEntity.ok().build();
    }
}
