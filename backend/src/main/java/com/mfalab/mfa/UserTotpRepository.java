package com.mfalab.mfa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserTotpRepository extends JpaRepository<UserTotp, Long> {

    Optional<UserTotp> findByUserId(Long userId);
}
