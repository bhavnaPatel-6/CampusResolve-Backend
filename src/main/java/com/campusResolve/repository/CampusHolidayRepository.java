package com.campusResolve.repository;

import com.campusResolve.entity.CampusHoliday;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface CampusHolidayRepository extends JpaRepository<CampusHoliday, Long> {
    List<CampusHoliday> findByDateAndCampusIdIsNullOrDateAndCampusId(
            LocalDate globalDate, LocalDate campusDate, Long campusId);
    List<CampusHoliday> findByCampusIdOrderByDateAsc(Long campusId);
    List<CampusHoliday> findByDateBetweenOrderByDateAsc(LocalDate from, LocalDate to);
}
