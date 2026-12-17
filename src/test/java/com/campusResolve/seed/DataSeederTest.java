package com.campusResolve.seed;

import com.campusResolve.entity.Category;
import com.campusResolve.entity.Department;
import com.campusResolve.enums.Priority;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.DepartmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DataSeederTest {

    @Test
    void reusesDepartmentWhenNameExistsUnderOldCode() {
        DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Department existing = new Department("Canteen", "OLD", false);
        ReflectionTestUtils.setField(existing, "id", 2L);

        when(departmentRepository.findByCode("CAN")).thenReturn(Optional.empty());
        when(departmentRepository.findByNameIgnoreCase("Canteen")).thenReturn(Optional.of(existing));
        when(departmentRepository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DataSeeder seeder = new DataSeeder(departmentRepository, categoryRepository);
        Department result = ReflectionTestUtils.invokeMethod(
                seeder, "getOrCreateDepartment", "CAN", "Canteen");

        assertEquals("CAN", result.getCode());
    }

    @Test
    void reReadsDepartmentAfterConcurrentDuplicateInsert() {
        DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Department canteen = new Department("Canteen", "CAN", false);
        ReflectionTestUtils.setField(canteen, "id", 2L);

        when(departmentRepository.findByCode("CAN"))
                .thenReturn(Optional.empty(), Optional.of(canteen));
        when(departmentRepository.save(any(Department.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        DataSeeder seeder = new DataSeeder(departmentRepository, categoryRepository);
        Department result = ReflectionTestUtils.invokeMethod(
                seeder, "getOrCreateDepartment", "CAN", "Canteen");

        assertEquals(canteen, result);
    }

    @Test
    void splitsExistingMessAndCanteenDepartmentAndAddsStoreCategories() {
        DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);

        Department oldCombinedDepartment = new Department("Mess and Canteen", "MSS", false);
        ReflectionTestUtils.setField(oldCombinedDepartment, "id", 1L);
        Map<String, Department> departmentsByCode = new HashMap<>();
        departmentsByCode.put("MSS", oldCombinedDepartment);

        List<Category> categories = new ArrayList<>(List.of(
                new Category("Billing problem", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Refund request", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Food quality", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Food quantity", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Hygiene", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Drinking water", oldCombinedDepartment, Priority.MEDIUM, false, false),
                new Category("Menu issue", oldCombinedDepartment, Priority.MEDIUM, false, false)));

        when(departmentRepository.count()).thenReturn(1L);
        when(departmentRepository.findByCode(any())).thenAnswer(invocation ->
                Optional.ofNullable(departmentsByCode.get(invocation.getArgument(0))));
        when(departmentRepository.save(any(Department.class))).thenAnswer(invocation -> {
            Department department = invocation.getArgument(0);
            if (department.getId() == null) {
                long id = department.getCode().equals("CAN") ? 2L : 3L;
                ReflectionTestUtils.setField(department, "id", id);
            }
            departmentsByCode.put(department.getCode(), department);
            return department;
        });
        when(categoryRepository.count()).thenReturn((long) categories.size());
        when(categoryRepository.findByDepartmentId(anyLong())).thenAnswer(invocation -> categories.stream()
                .filter(category -> category.getDepartment().getId().equals(invocation.getArgument(0)))
                .toList());
        when(categoryRepository.findByDepartmentIdAndActiveTrue(anyLong())).thenAnswer(invocation ->
                categories.stream()
                        .filter(Category::isActive)
                        .filter(category -> category.getDepartment().getId().equals(invocation.getArgument(0)))
                        .toList());
        when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {
            Category category = invocation.getArgument(0);
            if (!categories.contains(category)) {
                categories.add(category);
            }
            return category;
        });

        new DataSeeder(departmentRepository, categoryRepository).run();

        assertEquals("Mess", departmentsByCode.get("MSS").getName());
        assertEquals("Canteen", departmentsByCode.get("CAN").getName());
        assertEquals("Store", departmentsByCode.get("STR").getName());
        Set<String> canteenCategories = categories.stream()
                .filter(Category::isActive)
                .filter(category -> category.getDepartment().getId().equals(2L))
                .map(Category::getName)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("Billing problem", "Refund request", "Food quality", "Food quantity",
                "Hygiene", "Drinking water"), canteenCategories);
        assertEquals("Mess", categories.stream()
                .filter(category -> category.getName().equals("Menu issue"))
                .findFirst().orElseThrow().getDepartment().getName());
        assertEquals(6, categories.stream()
                .filter(category -> Set.of("Billing problem", "Refund request", "Food quality", "Food quantity",
                        "Hygiene", "Drinking water").contains(category.getName()))
                .filter(category -> category.getDepartment().getId().equals(1L))
                .filter(category -> !category.isActive())
                .count());
        assertEquals(4, categories.stream()
                .filter(Category::isActive)
                .filter(category -> category.getDepartment().getId().equals(3L))
                .count());
    }
}
