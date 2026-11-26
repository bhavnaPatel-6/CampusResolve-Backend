package com.campusResolve.controller;

import com.campusResolve.common.ApiResponse;
import com.campusResolve.dto.CategoryResponse;
import com.campusResolve.entity.Category;
import com.campusResolve.repository.CategoryRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryRepository categoryRepository;

    public CategoryController(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    // GET /api/v1/categories                  -> sab categories
    // GET /api/v1/categories?departmentId=4   -> sirf us department ki
    @GetMapping
    public ApiResponse<List<CategoryResponse>> list(@RequestParam(required = false) Long departmentId) {
        List<Category> categories = (departmentId == null)
                ? categoryRepository.findByActiveTrue()
                : categoryRepository.findByDepartmentIdAndActiveTrue(departmentId);
        return ApiResponse.ok(categories.stream().map(CategoryResponse::from).toList());
    }
}