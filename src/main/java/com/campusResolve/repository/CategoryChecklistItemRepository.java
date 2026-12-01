package com.campusResolve.repository;

import com.campusResolve.entity.CategoryChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CategoryChecklistItemRepository extends JpaRepository<CategoryChecklistItem, Long> {
    List<CategoryChecklistItem> findByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(Long categoryId);
    List<CategoryChecklistItem> findByCategoryIdOrderByDisplayOrderAsc(Long categoryId);
}
