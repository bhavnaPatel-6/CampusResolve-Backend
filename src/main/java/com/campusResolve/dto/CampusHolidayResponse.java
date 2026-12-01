package com.campusResolve.dto;

import com.campusResolve.entity.CampusHoliday;
import java.time.LocalDate;

public record CampusHolidayResponse(Long id, Long campusId, String campusName,
                                    LocalDate date, String name) {
    public static CampusHolidayResponse from(CampusHoliday holiday) {
        return new CampusHolidayResponse(holiday.getId(),
                holiday.getCampus() == null ? null : holiday.getCampus().getId(),
                holiday.getCampus() == null ? "All campuses" : holiday.getCampus().getName(),
                holiday.getDate(), holiday.getName());
    }
}
