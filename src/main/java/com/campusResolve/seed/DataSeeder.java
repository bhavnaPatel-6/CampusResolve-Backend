package com.campusResolve.seed;

import com.campusResolve.entity.Category;
import com.campusResolve.entity.Department;
import com.campusResolve.enums.Priority;
import com.campusResolve.repository.CategoryRepository;
import com.campusResolve.repository.DepartmentRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;

    public DataSeeder(DepartmentRepository departmentRepository, CategoryRepository categoryRepository) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
    }

    // Ye categories hamesha CRITICAL banengi
    private static final Set<String> CRITICAL = Set.of(
            "Exposed wiring", "Electrical burning smell", "Emergency outage",
            "Fire safety concern", "Contaminated water concern");

    private static final Set<String> HIGH = Set.of(
            "No drinking water", "No washroom water", "Bus breakdown", "Bus safety",
            "Power failure", "Washroom flooding", "Pipeline damage", "Internet outage",
            "Food poisoning or suspected contamination", "Faulty lab equipment",
            "Unsafe campus area", "Suspicious activity", "Building cracks");

    private static final Set<String> LOW = Set.of("General campus suggestion");

    @Override
    public void run(String... args) {
        if (departmentRepository.count() == 0) {
            seedDepartments();
        }
        if (categoryRepository.count() == 0) {
            seedCategories();
        }
    }

    private void seedDepartments() {
        departmentRepository.saveAll(List.of(
                new Department("Transport", "TRN", false),
                new Department("Hostel Administration", "HST", false),
                new Department("Mess and Canteen", "MSS", false),
                new Department("Electrical Maintenance", "ELC", false),
                new Department("Water and Plumbing", "PLB", false),
                new Department("Civil and Infrastructure", "CIV", false),
                new Department("Housekeeping and Sanitation", "HSK", false),
                new Department("IT and Network Support", "ITN", false),
                new Department("Laboratories and Technical Support", "LAB", false),
                new Department("Accounts and Fees", "ACC", false),
                new Department("Academics and Examination", "ACD", false),
                new Department("Library", "LIB", false),
                new Department("Sports and Recreation", "SPT", false),
                new Department("Security and Campus Safety", "SEC", false),
                new Department("Accessibility and Student Support", "ACS", false),
                new Department("Confidential Grievance Cell", "CGC", true),
                new Department("General / Other", "GEN", false)
        ));
    }

    private void seedCategories() {
        add("TRN", "Bus delay", "Missed stop", "Bus breakdown", "Route problem", "Overcrowding",
                "Driver conduct", "Bus safety", "Pass or route request", "Parking issue");
        add("HST", "Room allocation", "Room change", "Furniture damage", "Common-area problem",
                "Hostel equipment", "Guest or entry issue", "Check-out process",
                "Security or harassment concern", "Hostel general complaint");
        add("MSS", "Food quality", "Food quantity", "Hygiene", "Drinking water", "Menu issue",
                "Billing problem", "Refund request", "Cooking or serving delay",
                "Food poisoning or suspected contamination");
        add("ELC", "Light not working", "Ceiling fan not working", "Electrical socket problem",
                "Power failure", "Switchboard issue", "Exposed wiring", "Electrical burning smell",
                "Emergency outage", "Cable or generator problem");
        add("PLB", "No drinking water", "No washroom water", "Water leakage", "Pipeline damage",
                "Blocked drain", "Blocked toilet", "Tap or valve problem", "Washroom flooding",
                "Contaminated water concern");
        add("CIV", "Broken door", "Broken window", "Damaged desk or bench",
                "Classroom furniture damage", "Wall or floor damage", "Roof leakage",
                "Staircase damage", "Building cracks", "Lift or ramp problem");
        add("HSK", "Dirty classroom", "Dirty washroom", "Garbage not collected",
                "Overflowing dustbin", "Pest infestation", "Mosquito or insect problem",
                "Corridor cleaning", "Sanitization required", "Restroom supply shortage");
        add("ITN", "Wi-Fi not working", "Internet outage", "College portal unavailable",
                "Login problem", "Account password issue", "Email problem", "Computer not working",
                "Projector or classroom display issue", "Printer or scanner issue",
                "Network cabinet or cable problem");
        add("LAB", "Faulty lab equipment", "Missing consumables", "Lab computer problem",
                "Lab network problem", "Safety equipment missing", "Chemical supply problem",
                "Equipment calibration", "Lab room damage", "Laboratory access issue");
        add("ACC", "Incorrect fee amount", "Payment not reflected", "Duplicate transaction",
                "Refund request", "Receipt not generated", "Scholarship payment issue",
                "Fine dispute", "Account clearance issue", "Account or invoice correction");
        add("ACD", "Timetable conflict", "Attendance record problem", "Registration issue",
                "Exam form problem", "Examination venue issue", "Hall ticket issue",
                "Result problem", "Mark or grade correction", "Course or subject issue",
                "Document request");
        add("LIB", "Book unavailable", "Reservation problem", "Incorrect fine",
                "Library access issue", "Library Wi-Fi or computer issue",
                "Reading-room cleanliness", "Noise disturbance", "Damaged book or equipment",
                "Return or renewal problem");
        add("SPT", "Sports equipment issue", "Ground or court maintenance", "Facility access",
                "Gym equipment problem", "Changing room issue", "Sports room cleanliness",
                "Fixture or match scheduling problem");
        add("SEC", "Unsafe campus area", "Broken access control", "Lost property",
                "Suspicious activity", "Security response issue", "Parking security",
                "Campus lighting problem", "Fire safety concern", "Entry or exit problem");
        add("ACS", "Inaccessible building or room", "Broken ramp or lift",
                "Accessible washroom issue", "Accommodation requirement",
                "Assistive technology support", "Student-support service issue",
                "Learning support", "Accessibility information issue");
        add("CGC", "Faculty misconduct allegation", "Staff misconduct allegation",
                "Harassment or bullying", "Discrimination complaint",
                "Threat or retaliation complaint", "Sexual misconduct allegation",
                "Confidential disciplinary concern", "Personal safety concern",
                "Medical confidentiality concern", "Serious privacy issue");
        add("GEN", "Issue without a matching category", "Multiple-department issue",
                "General campus suggestion", "Unclear or miscellaneous complaint");
    }

    private void add(String departmentCode, String... names) {
        Department dept = departmentRepository.findByCode(departmentCode)
                .orElseThrow(() -> new IllegalStateException("Department not found: " + departmentCode));

        for (String name : names) {
            Priority priority = Priority.MEDIUM;
            if (CRITICAL.contains(name)) {
                priority = Priority.CRITICAL;
            } else if (HIGH.contains(name) || dept.isRestricted()) {
                priority = Priority.HIGH;
            } else if (LOW.contains(name)) {
                priority = Priority.LOW;
            }
            boolean restricted = dept.isRestricted() || name.startsWith("Food poisoning");
            categoryRepository.save(new Category(name, dept, priority, CRITICAL.contains(name), restricted));
        }
    }
}