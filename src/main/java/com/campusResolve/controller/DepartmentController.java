package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.DepartmentResponse;
import com.campusResolve.dto.CategoryResponse;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.DepartmentRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentController {

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;

    public DepartmentController(DepartmentRepository departmentRepository, CategoryRepository categoryRepository) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public ApiResponse<List<DepartmentResponse>> list() {
        List<DepartmentResponse> data = departmentRepository.findByActiveTrue()
                .stream()
                .map(DepartmentResponse::from)
                .toList();
        return ApiResponse.ok(data);
    }

    @GetMapping("/{departmentId}/categories")
    public ApiResponse<List<CategoryResponse>> categories(@PathVariable Long departmentId) {
        return ApiResponse.ok(categoryRepository.findByDepartmentIdAndActiveTrue(departmentId)
                .stream().map(CategoryResponse::from).toList());
    }
}