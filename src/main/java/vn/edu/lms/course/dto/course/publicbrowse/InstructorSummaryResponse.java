package vn.edu.lms.course.dto.course.publicbrowse;

import java.util.UUID;

public record InstructorSummaryResponse(
        UUID id,
        String name,
        String avatar
) {}
