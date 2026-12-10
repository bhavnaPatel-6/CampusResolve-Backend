package com.campusResolve.repository;

import com.campusResolve.entity.StudentImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentImportBatchRepository extends JpaRepository<StudentImportBatch, String> {
}
