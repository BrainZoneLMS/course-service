package vn.edu.lms.course.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.dto.instructor.CourseDraftResponse;
import vn.edu.lms.course.dto.instructor.CourseDraftSubmitReviewRequest;
import vn.edu.lms.course.dto.instructor.CourseDraftUpdateRequest;
import vn.edu.lms.course.dto.instructor.course.*;
import vn.edu.lms.course.exception.AccessDeniedException;
import vn.edu.lms.course.security.aop.CheckCourseOwnership;
import vn.edu.lms.course.security.aop.CheckCourseOwnership.ResourceType;
import vn.edu.lms.course.service.CourseDraftService;
import vn.edu.lms.course.service.CourseService;

import java.net.URI;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/instructor/courses")
@RequiredArgsConstructor
@Validated
public class InstructorCourseController {

    private final CourseService courseService;
    private final CourseDraftService courseDraftService;

    // POST /api/v1/instructor/courses (API-10)
    @PostMapping
    public ResponseEntity<CourseSummaryResponse> createCourse(
            @RequestHeader("X-User-Id") UUID instructorId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CourseCreateRequest request
    ) {
        validateInstructorRole(roles);
        log.info("Instructor {} creating course: {}", instructorId, request.title());
        CourseSummaryResponse response = courseService.createCourseDraft(instructorId, request);
        URI location = URI.create("/api/v1/instructor/courses/" + response.courseId());
        return ResponseEntity.created(location).body(response);
    }

    // GET /api/v1/instructor/courses (API-11)
    @GetMapping
    public ResponseEntity<Page<CourseSummaryResponse>> getCourses(
            @RequestHeader("X-User-Id") UUID instructorId,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestParam(required = false) CourseStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        validateInstructorRole(roles);
        log.info("Instructor {} listing courses, status filter: {}", instructorId, status);
        Page<CourseSummaryResponse> response = courseService.getInstructorCourses(instructorId, status, pageable);
        return ResponseEntity.ok(response);
    }

    private void validateInstructorRole(String roles) {
        if (roles == null || (!roles.contains("ROLE_INSTRUCTOR") && !roles.contains("ROLE_ADMIN"))) {
            log.warn("Access denied: Caller does not possess ROLE_INSTRUCTOR. Given roles: {}", roles);
            throw new AccessDeniedException("Yêu cầu quyền ROLE_INSTRUCTOR để thực hiện thao tác quản trị khóa học.");
        }
    }

    // GET /api/v1/instructor/courses/{id} (API-12)
    @GetMapping("/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseDetailResponse> getCourseDetail(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} getting course detail: {}", instructorId, id);
        CourseDetailResponse response = courseService.getInstructorCourseDetail(id, instructorId);
        return ResponseEntity.ok(response);
    }

    // PUT /api/v1/instructor/courses/{id} (API-13)
    @PutMapping("/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseSummaryResponse> updateCourse(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody CourseUpdateRequest request
    ) {
        log.info("Instructor {} updating course: {}", instructorId, id);
        CourseSummaryResponse response = courseService.updateCourse(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // POST /api/v1/instructor/courses/{id}/submit-review (API-27)
    @PostMapping("/{id}/submit-review")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseSubmitReviewResponse> submitForReview(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} submitting course for review: {}", instructorId, id);
        CourseSubmitReviewResponse response = courseService.submitForReview(id, instructorId);
        return ResponseEntity.ok(response);
    }

    // POST /api/v1/instructor/courses/{id}/shadow-draft (API-28)
    @PostMapping("/{id}/shadow-draft")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseDraftResponse> createShadowDraft(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} initializing shadow draft for course: {}", instructorId, id);
        CourseDraftResponse response = courseDraftService.createShadowDraft(id, instructorId);
        URI location = URI.create("/api/v1/instructor/courses/" + id + "/shadow-draft");
        return ResponseEntity.created(location).body(response);
    }

    // GET /api/v1/instructor/courses/{id}/shadow-draft (API-29)
    @GetMapping("/{id}/shadow-draft")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseDraftResponse> getShadowDraft(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} retrieving shadow draft for course: {}", instructorId, id);
        CourseDraftResponse response = courseDraftService.getShadowDraft(id, instructorId);
        return ResponseEntity.ok(response);
    }

    // PUT /api/v1/instructor/courses/{id}/shadow-draft (API-30)
    @PutMapping("/{id}/shadow-draft")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseDraftResponse> updateShadowDraft(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody CourseDraftUpdateRequest request
    ) {
        log.info("Instructor {} updating shadow draft for course: {}", instructorId, id);
        CourseDraftResponse response = courseDraftService.updateShadowDraft(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // DELETE /api/v1/instructor/courses/{id}/shadow-draft (API-31)
    @DeleteMapping("/{id}/shadow-draft")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<Void> discardShadowDraft(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} discarding shadow draft for course: {}", instructorId, id);
        courseDraftService.discardShadowDraft(id, instructorId);
        return ResponseEntity.noContent().build();
    }

    // POST /api/v1/instructor/courses/{id}/shadow-draft/submit-review (API-32)
    @PostMapping("/{id}/shadow-draft/submit-review")
    @CheckCourseOwnership(resourceType = ResourceType.COURSE, idParamName = "id")
    public ResponseEntity<CourseDraftResponse> submitShadowDraftForReview(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody CourseDraftSubmitReviewRequest request
    ) {
        log.info("Instructor {} submitting shadow draft review for course: {}", instructorId, id);
        CourseDraftResponse response = courseDraftService.submitShadowDraftForReview(id, instructorId, request);
        return ResponseEntity.ok(response);
    }
}
