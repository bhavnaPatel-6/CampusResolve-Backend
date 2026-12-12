package com.campusResolve.repository;

import com.campusResolve.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByActiveTrue();
    List<Category> findByDepartmentId(Long departmentId);
    List<Category> findByDepartmentIdAndActiveTrue(Long departmentId);
}