package vn.edu.lms.course.mapper;

import org.mapstruct.Mapper;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.dto.category.CategoryResponse;

/**
 * MapStruct Mapper cho thực thể Category.
 */
@Mapper(componentModel = "spring")
public interface CategoryMapper {

    CategoryResponse toResponse(Category category);
}
