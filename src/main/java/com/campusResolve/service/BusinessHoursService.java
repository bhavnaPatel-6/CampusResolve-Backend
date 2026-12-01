package com.campusResolve.service;

import com.campusResolve.repository.CampusHolidayRepository;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class BusinessHoursService {
    public static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final LocalTime START = LocalTime.of(9, 0);
    private static final LocalTime END = LocalTime.of(17, 0);
    private final CampusHolidayRepository holidayRepository;

    public BusinessHoursService(CampusHolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    public Instant addWorkingMinutes(Instant start, long minutes, Long campusId) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Working minutes cannot be negative");
        }
        ZonedDateTime cursor = start.atZone(CAMPUS_ZONE);
        Set<LocalDate> holidays = holidays(cursor.toLocalDate(),
                cursor.toLocalDate().plusYears(10), campusId);
        long remaining = minutes;
        int visitedDays = 0;
        while (remaining > 0) {
            if (++visitedDays > 3655) {
                throw new IllegalArgumentException("Working-time duration exceeds 10 years");
            }
            if (!isWorkingDay(cursor.toLocalDate(), holidays)) {
                cursor = nextDayStart(cursor);
                continue;
            }

            ZonedDateTime dayStart = cursor.toLocalDate().atTime(START).atZone(CAMPUS_ZONE);
            ZonedDateTime dayEnd = cursor.toLocalDate().atTime(END).atZone(CAMPUS_ZONE);
            if (cursor.isBefore(dayStart)) {
                cursor = dayStart;
            } else if (!cursor.isBefore(dayEnd)) {
                cursor = nextDayStart(cursor);
                continue;
            }

            long available = Duration.between(cursor, dayEnd).toMinutes();
            if (remaining <= available) {
                return cursor.plusMinutes(remaining).toInstant();
            }
            remaining -= available;
            cursor = nextDayStart(cursor);
        }
        return cursor.toInstant();
    }

    public long workingMinutesBetween(Instant start, Instant end, Long campusId) {
        if (!end.isAfter(start)) {
            return 0;
        }
        ZonedDateTime first = start.atZone(CAMPUS_ZONE);
        ZonedDateTime last = end.atZone(CAMPUS_ZONE);
        Set<LocalDate> holidays = holidays(first.toLocalDate(), last.toLocalDate(), campusId);
        long total = 0;
        LocalDate date = first.toLocalDate();
        while (!date.isAfter(last.toLocalDate())) {
            if (isWorkingDay(date, holidays)) {
                ZonedDateTime dayStart = date.atTime(START).atZone(CAMPUS_ZONE);
                ZonedDateTime dayEnd = date.atTime(END).atZone(CAMPUS_ZONE);
                ZonedDateTime segmentStart = first.isAfter(dayStart) && date.equals(first.toLocalDate())
                        ? first : dayStart;
                ZonedDateTime segmentEnd = last.isBefore(dayEnd) && date.equals(last.toLocalDate())
                        ? last : dayEnd;
                if (segmentEnd.isAfter(segmentStart)) {
                    total += Duration.between(segmentStart, segmentEnd).toMinutes();
                }
            }
            date = date.plusDays(1);
        }
        return total;
    }

    private Set<LocalDate> holidays(LocalDate from, LocalDate to, Long campusId) {
        return holidayRepository.findByDateBetweenOrderByDateAsc(from, to).stream()
                .filter(holiday -> holiday.getCampus() == null
                        || (campusId != null && campusId.equals(holiday.getCampus().getId())))
                .map(holiday -> holiday.getDate())
                .collect(Collectors.toSet());
    }

    private boolean isWorkingDay(LocalDate date, Set<LocalDate> holidays) {
        return date.getDayOfWeek() != DayOfWeek.SUNDAY && !holidays.contains(date);
    }

    private ZonedDateTime nextDayStart(ZonedDateTime current) {
        return current.toLocalDate().plusDays(1).atTime(START).atZone(CAMPUS_ZONE);
    }
}
