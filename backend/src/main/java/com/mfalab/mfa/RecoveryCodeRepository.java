package com.mfalab.mfa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface RecoveryCodeRepository extends JpaRepository<RecoveryCode, Long> {

    List<RecoveryCode> findByUserId(Long userId);

    // 아직 안 쓴 코드라면 썼다고 표시하고, 바뀐 줄 수를 돌려준다. 동시에 와도 한 요청만 1을 받는다
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RecoveryCode c set c.usedAt = :now "
            + "where c.userId = :userId and c.codeHash = :codeHash and c.usedAt is null")
    int markUsed(@Param("userId") Long userId, @Param("codeHash") String codeHash, @Param("now") Instant now);
}
