package com.campusResolve.repository;

import com.campusResolve.entity.PasswordSetupOtp;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PasswordSetupOtpRepository extends JpaRepository<PasswordSetupOtp, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select otp from PasswordSetupOtp otp where otp.user.id = :userId")
    Optional<PasswordSetupOtp> findByUserIdForUpdate(@Param("userId") Long userId);
}
