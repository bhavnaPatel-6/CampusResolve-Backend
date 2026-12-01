package com.campusResolve.service;

import com.campusResolve.entity.CampusHoliday;
import com.campusResolve.repository.CampusHolidayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BusinessHoursServiceTest {
    private static final ZoneId ZONE = BusinessHoursService.CAMPUS_ZONE;
    private CampusHolidayRepository holidayRepository;
    private BusinessHoursService service;

    @BeforeEach
    void setUp() {
        holidayRepository = mock(CampusHolidayRepository.class);
        when(holidayRepository.findByDateBetweenOrderByDateAsc(any(), any())).thenReturn(List.of());
        service = new BusinessHoursService(holidayRepository);
    }

    @Test
    void carriesWorkingTimeAcrossSaturdayButSkipsSunday() {
        Instant fridayAtFour = LocalDate.of(2025, 1, 3).atTime(16, 0).atZone(ZONE).toInstant();

        Instant due = service.addWorkingMinutes(fridayAtFour, 120, null);

        assertEquals(LocalDate.of(2025, 1, 4).atTime(10, 0).atZone(ZONE).toInstant(), due);
    }

    @Test
    void excludesConfiguredCampusWideHolidayFromWorkingTime() {
        LocalDate holidayDate = LocalDate.of(2025, 1, 4);
        when(holidayRepository.findByDateBetweenOrderByDateAsc(any(), any()))
                .thenReturn(List.of(new CampusHoliday(null, holidayDate, "Campus holiday")));
        Instant fridayAtFour = holidayDate.minusDays(1).atTime(16, 0).atZone(ZONE).toInstant();

        Instant due = service.addWorkingMinutes(fridayAtFour, 120, null);

        assertEquals(holidayDate.plusDays(2).atTime(10, 0).atZone(ZONE).toInstant(), due);
    }

    @Test
    void countsOnlyWorkingMinutesBetweenInstants() {
        Instant saturdayAtFour = LocalDate.of(2025, 1, 4).atTime(16, 0).atZone(ZONE).toInstant();
        Instant mondayAtTen = LocalDate.of(2025, 1, 6).atTime(10, 0).atZone(ZONE).toInstant();

        assertEquals(120, service.workingMinutesBetween(saturdayAtFour, mondayAtTen, null));
    }
}
