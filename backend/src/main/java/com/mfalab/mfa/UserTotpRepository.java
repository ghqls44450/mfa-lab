package com.mfalab.mfa;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserTotpRepository extends JpaRepository<UserTotp, Long> {

    Optional<UserTotp> findByUserId(Long userId);

    // 같은 코드로 동시에 요청이 와도 하나씩 차례로 검사하도록 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from UserTotp t where t.userId = :userId")
    Optional<UserTotp> findByUserIdForUpdate(@Param("userId") Long userId);
}
