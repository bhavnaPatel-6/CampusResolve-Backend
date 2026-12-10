package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.entity.Location;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.LocationType;
import com.campusResolve.enums.Role;
import com.campusResolve.enums.StudentCategory;
import com.campusResolve.repository.LocationRepository;
import com.campusResolve.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Service
public class StudentImportRowService {

    private final UserRepository userRepository;
    private final LocationRepository locationRepository;
    private final PasswordEncoder passwordEncoder;
    private final String initialPassword;

    public StudentImportRowService(UserRepository userRepository,
                                   LocationRepository locationRepository,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${app.student-initial-password:}") String initialPassword) {
        this.userRepository = userRepository;
        this.locationRepository = locationRepository;
        this.passwordEncoder = passwordEncoder;
        this.initialPassword = initialPassword;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createStudent(String name, String rollNumber, String email, String mobileNumber,
                              String branch, String yearOfStudy, StudentCategory category,
                              String campusName) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String normalizedRoll = rollNumber.trim();
        if (userRepository.existsByEmail(normalizedEmail)
                || userRepository.existsByCollegeId(normalizedRoll)) {
            throw AppException.conflict("DUPLICATE_STUDENT", "Email or roll number already exists");
        }
        Location campus = null;
        if (campusName != null && !campusName.isBlank()) {
            String normalizedCampus = campusName.trim();
            for (Location location : locationRepository.findAll()) {
                if (location != null && location.isActive()
                        && location.getType() == LocationType.CAMPUS
                        && location.getName().equalsIgnoreCase(normalizedCampus)) {
                    campus = location;
                    break;
                }
            }
            if (campus == null) {
                throw AppException.badRequest("INVALID_CAMPUS", "Campus was not found");
            }
        }
        User user = new User(name.trim(), normalizedEmail,
                passwordEncoder.encode(initialPassword), Role.USER);
        user.setCollegeId(normalizedRoll);
        user.setMobileNumber(blankToNull(mobileNumber));
        user.setBranch(blankToNull(branch));
        user.setYearOfStudy(blankToNull(yearOfStudy));
        user.setStudentCategory(category);
        user.setCampus(campus);
        user.setEmailVerified(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.saveAndFlush(user);
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
