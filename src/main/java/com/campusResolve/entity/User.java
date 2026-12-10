package com.campusResolve.entity;

import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    // BCrypt hash, plain password yahan kabhi nahi aata
    @Column(nullable = false)
    private String passwordHash;

    // College ki student/employee ID (optional)
    @Column(unique = true, length = 50)
    private String collegeId;

    @Column(length = 100)
    private String branch;

    @Column(name = "year_of_study", length = 30)
    private String yearOfStudy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id")
    private Location campus;

    // Legacy primary department; all-department access is stored separately.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_departments",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "department_id"))
    private Set<Department> assignedDepartments = new HashSet<>();

    @Column(name = "all_departments", nullable = false)
    private boolean allDepartments;

    @Column(name = "mobile_number", length = 20)
    private String mobileNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "student_category", length = 20)
    private com.campusResolve.enums.StudentCategory studentCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus accountStatus = AccountStatus.ACTIVE;

    private boolean emailVerified;
    @Column(name = "available_for_assignment")
    private Boolean availableForAssignment = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected User() {
    }

    public User(String name, String email, String passwordHash, Role role) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getCollegeId() { return collegeId; }
    public String getBranch() { return branch; }
    public String getYearOfStudy() { return yearOfStudy; }
    public Role getRole() { return role; }
    public Location getCampus() { return campus; }
    public Department getDepartment() { return department; }
    public Set<Department> getAssignedDepartments() { return assignedDepartments; }
    public boolean hasAllDepartments() { return allDepartments; }
    public String getMobileNumber() { return mobileNumber; }
    public com.campusResolve.enums.StudentCategory getStudentCategory() { return studentCategory; }
    public AccountStatus getAccountStatus() { return accountStatus; }
    public boolean isEmailVerified() { return emailVerified; }
    public boolean isAvailableForAssignment() { return !Boolean.FALSE.equals(availableForAssignment); }
    public Instant getCreatedAt() { return createdAt; }

    public void setCollegeId(String collegeId) { this.collegeId = collegeId; }
    public void setBranch(String branch) { this.branch = branch; }
    public void setYearOfStudy(String yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public void setCampus(Location campus) { this.campus = campus; }
    public void setDepartment(Department department) { this.department = department; }
    public void setAssignedDepartments(Set<Department> assignedDepartments) {
        this.assignedDepartments = assignedDepartments == null ? new HashSet<>() : assignedDepartments;
    }
    public void setAllDepartments(boolean allDepartments) { this.allDepartments = allDepartments; }
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }
    public void setStudentCategory(com.campusResolve.enums.StudentCategory studentCategory) {
        this.studentCategory = studentCategory;
    }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public void setAvailableForAssignment(boolean availableForAssignment) {
        this.availableForAssignment = availableForAssignment;
    }
    public void setRole(Role role) { this.role = role; }
    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setAccountStatus(AccountStatus accountStatus) { this.accountStatus = accountStatus; }
}