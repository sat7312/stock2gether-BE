package com.back.stock2gether.users.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.back.stock2gether.users.entity.Users;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UsersRepository extends JpaRepository<Users, Long> {
    Optional<Users> findByUsername(String username);
    Optional<Users> findByRefreshToken(String refreshToken);
    boolean existsByUsername(String username);

    // 저장된 토큰이 아직 요청한 토큰일 때만 새 토큰으로 교체한다.
    // 같은 토큰으로 동시에 재발급하면 먼저 커밋한 요청만 1행이 되고, 나머지는 0행이 된다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Users u
            set u.refreshToken = :newRefreshToken,
                u.refreshTokenExpiration = :newExpiration,
                u.modifiedAt = :now
            where u.id = :userId
            and u.refreshToken = :oldRefreshToken
            """)
    int rotateRefreshToken(
            @Param("userId") Long userId,
            @Param("oldRefreshToken") String oldRefreshToken,
            @Param("newRefreshToken") String newRefreshToken,
            @Param("newExpiration") LocalDateTime newExpiration,
            @Param("now") LocalDateTime now
    );
}