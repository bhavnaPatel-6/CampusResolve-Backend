package com.campusResolve.repository;

import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LocationRepository extends JpaRepository<Location, Long> {
    List<Location> findByTypeAndActiveTrue(LocationType type);
    List<Location> findByParentIdAndActiveTrue(Long parentId);
}