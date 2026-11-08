package vn.edu.lms.course.dto.course.publicbrowse;

import java.util.UUID;

public record CategorySummaryResponse(
        UUID id,
        String name,
        String slug
) {}
