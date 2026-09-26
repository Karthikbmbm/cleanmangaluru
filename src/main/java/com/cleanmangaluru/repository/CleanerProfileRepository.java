package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.CleanerProfile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CleanerProfileRepository
        extends JpaRepository<CleanerProfile, Long> {

    Optional<CleanerProfile> findByUserId(Long userId);

    List<CleanerProfile> findByVerificationStatusAndAvailable(
            String verificationStatus,
            Boolean available
    );
}