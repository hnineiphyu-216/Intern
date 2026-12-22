package com.bib.assignment3.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bib.assignment3.model.PasswordResetOtp;

import jakarta.persistence.LockModeType;

@Repository
public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT otp FROM PasswordResetOtp otp WHERE otp.employeeId = :employeeId")
    Optional<PasswordResetOtp> findForUpdate(@Param("employeeId") Integer employeeId);
}
