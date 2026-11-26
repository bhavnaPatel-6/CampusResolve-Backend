package com.campusResolve.repository;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRoleAndAccountStatus(Role role, AccountStatus accountStatus);
    List<User> findByRoleAndAccountStatus(Role role, AccountStatus accountStatus);
    List<User> findByRoleInAndAccountStatus(Collection<Role> roles, AccountStatus accountStatus);
}