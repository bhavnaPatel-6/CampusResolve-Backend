package com.campusResolve.repository;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import com.campusResolve.enums.StudentCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);
    boolean existsByEmail(String email);
    boolean existsByCollegeId(String collegeId);
    long countByRoleAndAccountStatus(Role role, AccountStatus accountStatus);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.role = :role and user.accountStatus = :accountStatus")
    List<User> findByRoleAndAccountStatusForUpdate(@Param("role") Role role,
                                                  @Param("accountStatus") AccountStatus accountStatus);
    List<User> findByRoleAndAccountStatus(Role role, AccountStatus accountStatus);
    List<User> findByDepartmentIdAndRoleAndAccountStatus(
            Long departmentId, Role role, AccountStatus accountStatus);
    List<User> findByRoleAndAccountStatusAndAvailableForAssignmentNot(
            Role role, AccountStatus accountStatus, Boolean unavailable);
    List<User> findByRoleInAndAccountStatus(Collection<Role> roles, AccountStatus accountStatus);
    long countByRole(Role role);
    long countByRoleAndStudentCategory(Role role, StudentCategory studentCategory);

    @Query("""
            select user from User user
            where user.role = com.campusResolve.enums.Role.USER
              and (:status is null or user.accountStatus = :status)
              and (:campusId is null or user.campus.id = :campusId)
              and (:departmentId is null or user.department.id = :departmentId)
              and (:academicYear is null or lower(user.yearOfStudy) = lower(:academicYear))
              and (:studentCategory is null or user.studentCategory = :studentCategory)
              and (:search is null
                   or lower(user.name) like lower(concat('%', :search, '%'))
                   or lower(user.email) like lower(concat('%', :search, '%'))
                   or lower(user.collegeId) like lower(concat('%', :search, '%')))
            """)
    Page<User> searchStudents(@Param("status") AccountStatus status,
                              @Param("campusId") Long campusId,
                              @Param("departmentId") Long departmentId,
                              @Param("academicYear") String academicYear,
                              @Param("studentCategory") StudentCategory studentCategory,
                              @Param("search") String search,
                              Pageable pageable);
}