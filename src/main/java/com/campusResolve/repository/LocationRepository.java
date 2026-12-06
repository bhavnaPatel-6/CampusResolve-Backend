package com.campusResolve.repository;

import com.campusResolve.entity.Location;
import com.campusResolve.enums.LocationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LocationRepository extends JpaRepository<Location, Long> {
    List<Location> findByTypeAndActiveTrue(LocationType type);
    List<Location> findByParentIdAndActiveTrue(Long parentId);
    Optional<Location> findByNameAndTypeAndParentIsNull(String name, LocationType type);
    Optional<Location> findByNameAndTypeAndParentId(String name, LocationType type, Long parentId);
}